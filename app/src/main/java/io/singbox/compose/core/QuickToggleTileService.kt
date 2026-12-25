package io.singbox.compose.core

import android.annotation.SuppressLint
import android.app.StatusBarManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import io.singbox.compose.MainActivity
import io.singbox.compose.R
import io.singbox.compose.data.AppRepository
import io.singbox.compose.data.ConfigBuilder
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.data.resolveAppProxyStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class QuickToggleTileService : TileService() {
    companion object {
        fun requestAdd(context: Context, onFinished: () -> Unit) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val manager = context.getSystemService(StatusBarManager::class.java)
                manager.requestAddTileService(
                    ComponentName(context, QuickToggleTileService::class.java),
                    "连接 SBC",
                    Icon.createWithResource(context, R.drawable.ic_quick_tile_sbc),
                    context.mainExecutor,
                ) { result ->
                    val message = when (result) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "已添加快捷磁贴"
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "快捷磁贴已存在"
                        else -> "未添加快捷磁贴"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    onFinished()
                }
            } else {
                Toast.makeText(
                    context,
                    "请从系统控制中心添加 SBC-BOX 快捷开关",
                    Toast.LENGTH_LONG,
                ).show()
                onFinished()
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null
    private val starting = AtomicBoolean(false)

    override fun onStartListening() {
        super.onStartListening()
        observeJob?.cancel()
        observeJob = scope.launch {
            ConnectionStateBus.state
                .map { it.status to it.nodeName }
                .distinctUntilChanged()
                .collectLatest { updateTile(ConnectionStateBus.state.value) }
        }
    }

    override fun onStopListening() {
        observeJob?.cancel()
        super.onStopListening()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        when (ConnectionStateBus.state.value.status) {
            VpnStatus.CONNECTED, VpnStatus.CONNECTING -> ServiceController.stop(this)
            else -> if (starting.compareAndSet(false, true)) {
                scope.launch {
                    try {
                        val outcome = withContext(Dispatchers.IO) {
                            try {
                                Result.success(
                                    prepareStart(),
                                )
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                Result.failure(error)
                            }
                        }
                        val failure = outcome.exceptionOrNull()
                        val result = outcome.getOrNull()
                        when {
                            failure != null -> {
                                val message = failure.message ?: "连接配置无效"
                                ConnectionStateBus.setError(message)
                                Toast.makeText(
                                    this@QuickToggleTileService,
                                    "无法连接：$message",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                            result?.error != null -> {
                                val message = result.error
                                ConnectionStateBus.setError(message)
                                Toast.makeText(
                                    this@QuickToggleTileService,
                                    "无法连接：$message",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                            result?.prepared == null -> openApp()
                            else -> {
                                result.notice?.let { message ->
                                    Toast.makeText(
                                        this@QuickToggleTileService,
                                        message,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                startPreparedProfile(result.prepared)
                            }
                        }
                    } finally {
                        starting.set(false)
                    }
                }
            }
        }
    }

    private fun prepareStart(): PreparedOutcome {
        val repository = AppRepository(this)
        val snapshot = repository.load()
        val profile = snapshot.selectedProfile ?: return PreparedOutcome()
        val decision = snapshot.settings.resolveAppProxyStart()
        if (!decision.allowed) {
            return PreparedOutcome(error = decision.errorMessage ?: "无法开始连接")
        }
        if (decision.settings.runtimeMode != snapshot.settings.runtimeMode) {
            repository.saveRuntimeMode(decision.settings.runtimeMode)
        }
        val built = ConfigBuilder.buildDetailed(
            profile,
            snapshot.routing,
            decision.settings,
            snapshot.profiles,
            snapshot.customRules,
            selectedRegionCode = snapshot.selectedRegionCode,
        )
        return PreparedOutcome(
            prepared = PreparedStart(
                config = built.config,
                nodeName = snapshot.selectedLineName.ifBlank { profile.name },
                runtimeMode = decision.settings.runtimeMode,
                profileTags = built.outboundTagsByProfileId,
            ),
            notice = decision.notice,
        )
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun startPreparedProfile(prepared: PreparedStart) {
        if (prepared.runtimeMode == RuntimeMode.PROXY ||
            VpnService.prepare(this) == null
        ) {
            ServiceController.start(
                this,
                prepared.config,
                prepared.nodeName,
                prepared.profileTags,
            )
        } else {
            val intent = Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(
                    ServiceController.EXTRA_INTERNAL_START_TOKEN,
                    AppRepository(this).issueInternalStartToken(),
                )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    PendingIntent.getActivity(
                        this,
                        31,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = ServiceController.openAppIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    32,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile(state: VpnConnectionState) {
        val tile = qsTile ?: return
        when (state.status) {
            VpnStatus.CONNECTED -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "SBC 已连接"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = state.nodeName.ifBlank { "已连接" }
                }
            }
            VpnStatus.CONNECTING -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "SBC 连接中"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = state.nodeName.ifBlank { "正在连接" }
                }
            }
            VpnStatus.ERROR -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "SBC 连接失败"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "点按重试"
                }
            }
            VpnStatus.DISCONNECTED -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "连接 SBC"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "未连接"
                }
            }
        }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_quick_tile_sbc)
        tile.updateTile()
    }

    private data class PreparedStart(
        val config: String,
        val nodeName: String,
        val runtimeMode: RuntimeMode,
        val profileTags: Map<String, String>,
    )

    private data class PreparedOutcome(
        val prepared: PreparedStart? = null,
        val error: String? = null,
        val notice: String? = null,
    )
}
