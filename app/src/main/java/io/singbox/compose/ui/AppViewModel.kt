package io.singbox.compose.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.singbox.compose.core.ConnectionStateBus
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.AppNetworking
import io.singbox.compose.data.AppPersistenceCommand
import io.singbox.compose.data.AppRepository
import io.singbox.compose.data.AppSettings
import io.singbox.compose.data.BuiltInRuleUpdater
import io.singbox.compose.data.ConfigBuildResult
import io.singbox.compose.data.ConfigBuilder
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.DnsDefaults
import io.singbox.compose.data.NodeSortOrder
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RegionCatalog
import io.singbox.compose.data.RoutingSettings
import io.singbox.compose.data.SerialActor
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.SubscriptionMerger
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.data.applyPersistence
import io.singbox.compose.data.identityKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppRepository(application)
    private val stateLock = Any()
    private val mutableSnapshot = MutableStateFlow(UiSnapshot())
    val snapshot = mutableSnapshot.asStateFlow()
    private val mutableLoaded = MutableStateFlow(false)
    val loaded = mutableLoaded.asStateFlow()
    private val persistence = SerialActor<AppPersistenceCommand>(
        scope = viewModelScope,
        onError = { error -> Log.e(TAG, "Persist state failed", error) },
        handler = { command -> repository.applyPersistence(command) },
    )

    init {
        viewModelScope.launch {
            val loadedSnapshot = withContext(Dispatchers.IO) {
                repository.load()
            }
            synchronized(stateLock) {
                mutableSnapshot.value = loadedSnapshot
            }
            mutableLoaded.value = true
        }
    }

    suspend fun awaitLoaded() {
        loaded.first { it }
    }

    fun importProfiles(profiles: List<ProxyProfile>, subscription: SubscriptionDraft?) {
        if (profiles.isEmpty()) return
        mutate(
            transform = { current ->
                if (subscription == null) {
                    val existing = current.profiles.mapTo(mutableSetOf()) { it.identityKey() }
                    val additions = profiles
                        .filter { existing.add(it.identityKey()) }
                        .map { it.copy(subscriptionId = null) }
                    val combined = current.profiles + additions
                    val selected = current.selectedProfileId
                        ?: additions.firstOrNull()?.id
                        ?: combined.firstOrNull()?.id
                    val region = current.selectedRegionCode?.takeIf { code ->
                        RegionCatalog.regionGroups(combined).any { it.code == code }
                    }
                    current.copy(
                        profiles = combined,
                        selectedProfileId = selected,
                        selectedRegionCode = region,
                    )
                } else {
                    val merged = SubscriptionMerger.merge(
                        currentProfiles = current.profiles,
                        currentSubscriptions = current.subscriptions,
                        importedProfiles = profiles,
                        draft = subscription,
                        selectedProfileId = current.selectedProfileId,
                    )
                    val region = current.selectedRegionCode?.takeIf { code ->
                        RegionCatalog.regionGroups(merged.profiles).any { it.code == code }
                    }
                    current.copy(
                        profiles = merged.profiles,
                        selectedProfileId = merged.selectedProfileId,
                        selectedRegionCode = region,
                        subscriptionName = merged.subscription.name,
                        subscriptions = merged.subscriptions,
                    )
                }
            },
            commands = { _, after ->
                if (subscription == null) {
                    listOf(
                        AppPersistenceCommand.SaveProfilesAndSelected(
                            profiles = after.profiles,
                            selectedId = after.selectedProfileId,
                            selectedRegionCode = after.selectedRegionCode,
                        ),
                    )
                } else {
                    listOf(
                        AppPersistenceCommand.SaveSubscriptionState(
                            profiles = after.profiles,
                            selectedId = after.selectedProfileId,
                            selectedRegionCode = after.selectedRegionCode,
                            subscriptionName = after.subscriptionName,
                            subscriptions = after.subscriptions,
                        ),
                    )
                }
            },
        )
    }

    fun selectProfile(id: String) {
        mutate(
            transform = { current ->
                if (current.profiles.none { it.id == id }) {
                    current
                } else {
                    current.copy(selectedProfileId = id, selectedRegionCode = null)
                }
            },
            commands = { _, after ->
                listOf(
                    AppPersistenceCommand.SaveSelected(
                        selectedId = after.selectedProfileId,
                        selectedRegionCode = after.selectedRegionCode,
                    ),
                )
            },
        )
    }

    fun selectRegion(code: String) {
        val normalized = RegionCatalog.normalizeCode(code) ?: return
        mutate(
            transform = { current ->
                val valid = RegionCatalog.regionGroups(current.profiles)
                    .any { it.code == normalized && it.profiles.isNotEmpty() }
                if (!valid) current else current.copy(selectedRegionCode = normalized)
            },
            commands = { _, after ->
                listOf(
                    AppPersistenceCommand.SaveSelected(
                        selectedId = after.selectedProfileId,
                        selectedRegionCode = after.selectedRegionCode,
                    ),
                )
            },
        )
    }

    fun deleteProfile(id: String) {
        mutate(
            transform = { current ->
                val profiles = current.profiles.filterNot { it.id == id }
                val selected = current.selectedProfileId
                    ?.takeIf { selectedId -> profiles.any { it.id == selectedId } }
                    ?: profiles.firstOrNull()?.id
                val region = current.selectedRegionCode?.takeIf { code ->
                    RegionCatalog.regionGroups(profiles)
                        .any { it.code == code && it.profiles.isNotEmpty() }
                }
                current.copy(
                    profiles = profiles,
                    selectedProfileId = selected,
                    selectedRegionCode = region,
                )
            },
            commands = { _, after ->
                listOf(
                    AppPersistenceCommand.SaveProfilesAndSelected(
                        profiles = after.profiles,
                        selectedId = after.selectedProfileId,
                        selectedRegionCode = after.selectedRegionCode,
                    ),
                )
            },
        )
    }

    fun deleteSubscription(id: String) {
        mutate(
            transform = { current ->
                if (current.subscriptions.none { it.id == id }) {
                    current
                } else {
                    val removed = SubscriptionMerger.remove(
                        currentProfiles = current.profiles,
                        currentSubscriptions = current.subscriptions,
                        subscriptionId = id,
                        selectedProfileId = current.selectedProfileId,
                    )
                    val region = current.selectedRegionCode?.takeIf { code ->
                        RegionCatalog.regionGroups(removed.profiles)
                            .any { it.code == code && it.profiles.isNotEmpty() }
                    }
                    current.copy(
                        profiles = removed.profiles,
                        selectedProfileId = removed.selectedProfileId,
                        selectedRegionCode = region,
                        subscriptionName = removed.subscriptions
                            .maxByOrNull { it.updatedAt }
                            ?.name
                            .orEmpty(),
                        subscriptions = removed.subscriptions,
                    )
                }
            },
            commands = { _, after ->
                listOf(
                    AppPersistenceCommand.SaveSubscriptionState(
                        profiles = after.profiles,
                        selectedId = after.selectedProfileId,
                        selectedRegionCode = after.selectedRegionCode,
                        subscriptionName = after.subscriptionName,
                        subscriptions = after.subscriptions,
                    ),
                )
            },
        )
    }

    fun updateLatencies(values: Map<String, Int>) {
        if (values.isEmpty()) return
        mutate(
            transform = { current ->
                current.copy(
                    profiles = current.profiles.map { profile ->
                        values[profile.id]?.let { profile.copy(latencyMs = it) } ?: profile
                    },
                )
            },
            commands = { _, after ->
                listOf(AppPersistenceCommand.SaveProfiles(after.profiles))
            },
        )
    }

    fun setFavorite(id: String, favorite: Boolean) {
        mutate(
            transform = { current ->
                current.copy(
                    profiles = current.profiles.map {
                        if (it.id == id) it.copy(favorite = favorite) else it
                    },
                )
            },
            commands = { _, after ->
                listOf(AppPersistenceCommand.SaveProfiles(after.profiles))
            },
        )
    }

    fun updateTheme(themeMode: io.singbox.compose.data.ThemeMode) {
        updateSettings { it.copy(themeMode = themeMode) }
    }

    fun updateThemeStyle(themeStyle: io.singbox.compose.data.ThemeStyle) {
        updateSettings { it.copy(themeStyle = themeStyle) }
    }

    fun markQuickTileRequested() {
        updateSettings { it.copy(quickTileRequested = true) }
    }

    fun setAppProxy(mode: io.singbox.compose.data.AppProxyMode, packages: Set<String>) {
        updateSettings { it.copy(appProxyMode = mode, appPackages = packages) }
    }

    fun confirmAppListAccess() {
        updateSettings { it.copy(appListAccessConfirmed = true) }
    }

    fun setBlockedWifi(networks: Set<String>) {
        updateSettings { it.copy(blockedWifiSsids = networks) }
    }

    fun setDnsSettings(directDns: String, remoteDns: String) {
        val normalizedDirect = directDns.trim().ifBlank { DnsDefaults.DIRECT_DNS }
        val normalizedRemote = remoteDns.trim().ifBlank { DnsDefaults.REMOTE_DNS }
        if (ConfigBuilder.dnsValidationError(normalizedDirect) != null ||
            ConfigBuilder.dnsValidationError(normalizedRemote) != null
        ) {
            return
        }
        updateSettings {
            it.copy(
                directDns = normalizedDirect,
                remoteDns = normalizedRemote,
            )
        }
    }

    fun setRuntimeMode(mode: io.singbox.compose.data.RuntimeMode) {
        updateSettings { it.copy(runtimeMode = mode) }
    }

    fun setTunImplementation(mode: io.singbox.compose.data.TunImplementation) {
        updateSettings { it.copy(tunImplementation = mode) }
    }

    fun setIpv6Enabled(enabled: Boolean) {
        updateSettings { it.copy(ipv6Enabled = enabled) }
    }

    fun setNodeSortOrder(order: NodeSortOrder) {
        updateSettings { it.copy(nodeSortOrder = order) }
    }

    fun setAllowLan(enabled: Boolean) {
        updateSettings { it.copy(allowLan = enabled) }
    }

    fun setProxyPort(port: Int) {
        updateSettings {
            it.copy(
                proxyPort = port.coerceIn(
                    AppNetworking.MIN_PROXY_PORT,
                    AppNetworking.MAX_PROXY_PORT,
                ),
            )
        }
    }

    fun clearConnectionRestart(matchingFingerprint: String? = null) {
        mutate(
            transform = { current ->
                if (!current.restartRequired) {
                    current
                } else if (matchingFingerprint != null &&
                    ConfigBuilder.configFingerprint(current) != matchingFingerprint
                ) {
                    current
                } else {
                    current.copy(restartRequired = false)
                }
            },
        )
    }

    fun setRoutingMode(mode: io.singbox.compose.data.RoutingMode) {
        updateRouting { it.copy(mode = mode) }
    }

    fun setBlockQuic(enabled: Boolean) = updateRouting { it.copy(blockQuic = enabled) }

    fun setBypassLan(enabled: Boolean) = updateRouting { it.copy(bypassLan = enabled) }

    fun setBlockAds(enabled: Boolean) = updateRouting { it.copy(blockAds = enabled) }

    fun setGooglePlay(enabled: Boolean) = updateRouting { it.copy(googlePlay = enabled) }

    fun setChinaDomains(enabled: Boolean) = updateRouting { it.copy(chinaDomains = enabled) }

    fun setChinaIp(enabled: Boolean) = updateRouting { it.copy(chinaIp = enabled) }

    fun addCustomRule(rule: CustomRouteRule) {
        mutate(
            transform = { current ->
                current.copy(customRules = current.customRules + rule)
            },
            commands = { _, after ->
                listOf(AppPersistenceCommand.SaveCustomRules(after.customRules))
            },
        )
    }

    fun deleteCustomRule(id: String) {
        mutate(
            transform = { current ->
                current.copy(customRules = current.customRules.filterNot { it.id == id })
            },
            commands = { before, after ->
                buildList {
                    add(AppPersistenceCommand.SaveCustomRules(after.customRules))
                    before.customRules.firstOrNull { it.id == id }
                        ?.localPath
                        ?.takeIf(String::isNotBlank)
                        ?.let { add(AppPersistenceCommand.DeleteRuleFile(it)) }
                }
            },
        )
    }

    fun setCustomRuleEnabled(id: String, enabled: Boolean) {
        mutate(
            transform = { current ->
                current.copy(
                    customRules = current.customRules.map {
                        if (it.id == id) it.copy(enabled = enabled) else it
                    },
                )
            },
            commands = { _, after ->
                listOf(AppPersistenceCommand.SaveCustomRules(after.customRules))
            },
        )
    }

    fun replaceCustomRules(updatedRules: List<CustomRouteRule>) {
        if (updatedRules.isEmpty()) return
        mutate(
            transform = { current ->
                val replacements = updatedRules.associateBy { it.id }
                current.copy(
                    customRules = current.customRules.map {
                        replacements[it.id] ?: it
                    },
                )
            },
            commands = { _, after ->
                listOf(AppPersistenceCommand.SaveCustomRules(after.customRules))
            },
        )
    }

    suspend fun refreshDueBuiltInRules(): Int {
        val updated = BuiltInRuleUpdater.updateDue(
            context = getApplication<Application>(),
            rules = mutableSnapshot.value.customRules,
        )
        if (updated.isEmpty()) return 0
        replaceCustomRules(updated)
        return updated.size
    }

    suspend fun buildConfig(): ConfigBuildResult? = withContext(Dispatchers.IO) {
        val snapshot = mutableSnapshot.value
        val profile = snapshot.selectedProfile ?: return@withContext null
        val built = ConfigBuilder.buildDetailed(
            profile,
            snapshot.routing,
            snapshot.settings,
            snapshot.profiles,
            snapshot.customRules,
            selectedRegionCode = snapshot.selectedRegionCode,
        )
        ConfigBuildResult(
            config = built.config,
            nodeName = snapshot.selectedLineName.ifBlank { profile.name },
            profileTags = built.outboundTagsByProfileId,
            fingerprint = ConfigBuilder.configFingerprint(snapshot),
        )
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        mutate(
            transform = { current -> current.copy(settings = transform(current.settings)) },
            commands = { _, after ->
                listOf(AppPersistenceCommand.SaveSettings(after.settings))
            },
        )
    }

    private fun updateRouting(transform: (RoutingSettings) -> RoutingSettings) {
        mutate(
            transform = { current -> current.copy(routing = transform(current.routing)) },
            commands = { _, after ->
                listOf(AppPersistenceCommand.SaveRouting(after.routing))
            },
        )
    }

    private fun mutate(
        transform: (UiSnapshot) -> UiSnapshot,
        commands: (before: UiSnapshot, after: UiSnapshot) -> List<AppPersistenceCommand> =
            { _, _ -> emptyList() },
    ) {
        synchronized(stateLock) {
            val before = mutableSnapshot.value
            var after = transform(before)
            if (after == before) return
            val status = ConnectionStateBus.state.value.status
            if (!after.restartRequired &&
                (status == VpnStatus.CONNECTED || status == VpnStatus.CONNECTING) &&
                ConfigBuilder.configFingerprint(before) != ConfigBuilder.configFingerprint(after)
            ) {
                after = after.copy(restartRequired = true)
            }
            mutableSnapshot.value = after
            commands(before, after).forEach { command ->
                if (!persistence.enqueue(command)) {
                    Log.w(TAG, "State persistence queue is closed: ${command::class.simpleName}")
                }
            }
        }
    }

    override fun onCleared() {
        persistence.close()
        super.onCleared()
    }

    private companion object {
        const val TAG = "AppViewModel"
    }
}
