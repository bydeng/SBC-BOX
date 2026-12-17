package io.singbox.compose.ui.flclash

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ShareLinkParser
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.SubscriptionImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class FlClashImportMode {
    SUBSCRIPTION,
    LOCAL_NODES,
}

@Composable
internal fun FlClashImportDialog(
    onDismiss: () -> Unit,
    onImport: (List<ProxyProfile>, SubscriptionDraft?) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(FlClashImportMode.SUBSCRIPTION) }
    var content by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val source = content.trim()
    val isSubscription = mode == FlClashImportMode.SUBSCRIPTION
    val valid = if (isSubscription) {
        source.startsWith("https://", ignoreCase = true) &&
            !ShareLinkParser.isHttpsProxyLink(source)
    } else {
        content.isNotBlank()
    }

    fun submit() {
        if (!valid || loading) return
        scope.launch {
            loading = true
            error = null
            try {
                if (isSubscription) {
                    val subscription = SubscriptionDraft(
                        SubscriptionImporter.nameFromUrl(source),
                        source,
                    )
                    val nodes = SubscriptionImporter.fetch(subscription.url)
                    onImport(nodes, subscription)
                } else {
                    val nodes = withContext(Dispatchers.Default) {
                        ShareLinkParser.parseMany(content)
                    }
                    onImport(nodes, null)
                }
            } catch (failure: Exception) {
                error = failure.message ?: "导入失败"
            } finally {
                loading = false
            }
        }
    }

    FlClashDialog(
        title = "导入订阅或节点",
        onDismissRequest = { if (!loading) onDismiss() },
        confirmText = when {
            loading -> "正在导入"
            isSubscription -> "导入订阅"
            else -> "导入到本地节点"
        },
        onConfirm = ::submit,
        confirmEnabled = valid && !loading,
        dismissText = "关闭",
        infoText = if (isSubscription) {
            "输入 HTTPS 订阅地址，导入后创建独立订阅分组。"
        } else {
            "粘贴节点分享链接或 Base64 节点列表，导入后统一归入“本地节点”。"
        },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(FlClashDimens.CardCorner),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    FlClashImportMode.SUBSCRIPTION to "导入订阅",
                    FlClashImportMode.LOCAL_NODES to "导入节点",
                ).forEach { (value, label) ->
                    val active = mode == value
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                mode = value
                                content = ""
                                error = null
                            },
                        shape = RoundedCornerShape(FlClashDimens.PillCorner),
                        color = if (active) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            androidx.compose.ui.graphics.Color.Transparent
                        },
                        contentColor = if (active) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        OutlinedTextField(
            value = content,
            onValueChange = {
                content = it
                error = null
            },
            modifier = if (isSubscription) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 150.dp)
            },
            placeholder = {
                Text(
                    if (isSubscription) {
                        "https://…/subscription"
                    } else {
                        "vless://…、trojan://… 或粘贴多行节点"
                    },
                )
            },
            singleLine = isSubscription,
            minLines = if (isSubscription) 1 else 5,
            maxLines = if (isSubscription) 1 else 8,
            shape = RoundedCornerShape(FlClashDimens.CardCorner),
        )
        error?.let { message ->
            Text(
                message,
                modifier = Modifier.padding(top = 9.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlClashPillButton(
                text = "从剪贴板粘贴",
                onClick = {
                    clipboard.getText()?.text?.let { content = it }
                    error = null
                },
            )
            Spacer(Modifier.weight(1f))
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}
