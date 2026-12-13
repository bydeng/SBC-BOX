package io.singbox.compose.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import io.singbox.compose.data.AppRepository
import io.singbox.compose.data.AppSettings
import io.singbox.compose.data.ConfigBuilder
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RoutingSettings
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.SubscriptionGroup
import io.singbox.compose.data.UiSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.UUID

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppRepository(application)
    private val mutableSnapshot = MutableStateFlow(repository.load())
    val snapshot = mutableSnapshot.asStateFlow()

    fun importProfiles(profiles: List<ProxyProfile>, subscription: SubscriptionDraft?) {
        if (profiles.isEmpty()) return
        mutableSnapshot.update { current ->
            if (subscription == null) {
                val existing = current.profiles.mapTo(mutableSetOf()) { it.identityKey() }
                val additions = profiles
                    .filter { existing.add(it.identityKey()) }
                    .map { it.copy(subscriptionId = null) }
                val combined = current.profiles + additions
                val selected = current.selectedProfileId
                    ?: additions.firstOrNull()?.id
                    ?: combined.firstOrNull()?.id
                repository.saveProfiles(combined)
                repository.saveSelected(selected)
                return@update current.copy(
                    profiles = combined,
                    selectedProfileId = selected,
                )
            }

            val now = System.currentTimeMillis()
            val existingGroup = current.subscriptions.firstOrNull { it.url == subscription.url }
            val group = existingGroup?.copy(
                name = subscription.name,
                updatedAt = now,
            ) ?: SubscriptionGroup(
                id = UUID.randomUUID().toString(),
                name = subscription.name,
                url = subscription.url,
                addedAt = now,
                updatedAt = now,
            )
            val importedKeys = profiles.mapTo(mutableSetOf()) { it.identityKey() }
            val retained = current.profiles.filterNot {
                it.identityKey() in importedKeys &&
                    (it.subscriptionId == null || it.subscriptionId == group.id)
            }
            val previousByKey = current.profiles
                .filter { it.subscriptionId == null || it.subscriptionId == group.id }
                .associateBy { it.identityKey() }
            val imported = profiles.map { profile ->
                val previous = previousByKey[profile.identityKey()]
                profile.copy(
                    id = previous?.id ?: profile.id,
                    latencyMs = previous?.latencyMs,
                    favorite = previous?.favorite ?: profile.favorite,
                    subscriptionId = group.id,
                )
            }
            val combined = retained + imported
            val subscriptions = current.subscriptions.filterNot { it.id == group.id } + group
            val selected = current.selectedProfileId
                ?.takeIf { id -> combined.any { it.id == id } }
                ?: imported.firstOrNull()?.id
                ?: combined.firstOrNull()?.id
            repository.saveProfiles(combined)
            repository.saveSelected(selected)
            repository.saveSubscriptionName(group.name)
            repository.saveSubscriptions(subscriptions)
            current.copy(
                profiles = combined,
                selectedProfileId = selected,
                subscriptionName = group.name,
                subscriptions = subscriptions,
            )
        }
    }

    fun selectProfile(id: String) {
        repository.saveSelected(id)
        mutableSnapshot.update { it.copy(selectedProfileId = id) }
    }

    fun deleteProfile(id: String) {
        mutableSnapshot.update { current ->
            val profiles = current.profiles.filterNot { it.id == id }
            val selected = current.selectedProfileId
                ?.takeIf { selectedId -> profiles.any { it.id == selectedId } }
                ?: profiles.firstOrNull()?.id
            repository.saveProfiles(profiles)
            repository.saveSelected(selected)
            current.copy(profiles = profiles, selectedProfileId = selected)
        }
    }

    fun updateLatency(id: String, latencyMs: Int?) {
        mutableSnapshot.update { current ->
            val profiles = current.profiles.map {
                if (it.id == id) it.copy(latencyMs = latencyMs) else it
            }
            repository.saveProfiles(profiles)
            current.copy(profiles = profiles)
        }
    }

    fun setFavorite(id: String, favorite: Boolean) {
        mutableSnapshot.update { current ->
            val profiles = current.profiles.map {
                if (it.id == id) it.copy(favorite = favorite) else it
            }
            repository.saveProfiles(profiles)
            current.copy(profiles = profiles)
        }
    }

    fun updateTheme(themeMode: io.singbox.compose.data.ThemeMode) {
        updateSettings { it.copy(themeMode = themeMode) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        updateSettings { it.copy(notificationsEnabled = enabled) }
    }

    fun markQuickTileRequested() {
        updateSettings { it.copy(quickTileRequested = true) }
    }

    fun setLanBypass(enabled: Boolean) {
        updateSettings { it.copy(lanBypass = enabled) }
    }

    fun setAppProxyMode(mode: io.singbox.compose.data.AppProxyMode) {
        updateSettings { it.copy(appProxyMode = mode) }
    }

    fun setAppPackages(packages: Set<String>) {
        updateSettings { it.copy(appPackages = packages) }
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
        updateSettings {
            it.copy(
                directDns = directDns.trim().ifBlank { "local" },
                remoteDns = remoteDns.trim().ifBlank { "https://1.1.1.1/dns-query" },
            )
        }
    }

    fun setRuntimeMode(mode: io.singbox.compose.data.RuntimeMode) {
        updateSettings { it.copy(runtimeMode = mode) }
    }

    fun setTunImplementation(mode: io.singbox.compose.data.TunImplementation) {
        updateSettings { it.copy(tunImplementation = mode) }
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
        mutableSnapshot.update { current ->
            val rules = current.customRules + rule
            repository.saveCustomRules(rules)
            current.copy(customRules = rules)
        }
    }

    fun deleteCustomRule(id: String) {
        mutableSnapshot.update { current ->
            val removed = current.customRules.firstOrNull { it.id == id }
            val rules = current.customRules.filterNot { it.id == id }
            removed?.localPath?.let { runCatching { File(it).delete() } }
            repository.saveCustomRules(rules)
            current.copy(customRules = rules)
        }
    }

    fun setCustomRuleEnabled(id: String, enabled: Boolean) {
        mutableSnapshot.update { current ->
            val rules = current.customRules.map {
                if (it.id == id) it.copy(enabled = enabled) else it
            }
            repository.saveCustomRules(rules)
            current.copy(customRules = rules)
        }
    }

    fun replaceCustomRules(updatedRules: List<CustomRouteRule>) {
        if (updatedRules.isEmpty()) return
        mutableSnapshot.update { current ->
            val replacements = updatedRules.associateBy { it.id }
            val rules = current.customRules.map { replacements[it.id] ?: it }
            repository.saveCustomRules(rules)
            current.copy(customRules = rules)
        }
    }

    fun buildConfig(): Pair<String, String>? {
        val snapshot = mutableSnapshot.value
        val profile = snapshot.selectedProfile ?: return null
        return ConfigBuilder.build(
            profile,
            snapshot.routing,
            snapshot.settings,
            snapshot.profiles,
            snapshot.customRules,
        ) to profile.name
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        mutableSnapshot.update { current ->
            val settings = transform(current.settings)
            repository.saveSettings(settings)
            current.copy(settings = settings)
        }
    }

    private fun updateRouting(transform: (RoutingSettings) -> RoutingSettings) {
        mutableSnapshot.update { current ->
            val routing = transform(current.routing)
            repository.saveRouting(routing)
            current.copy(routing = routing)
        }
    }

    private fun ProxyProfile.identityKey(): String =
        sourceUri ?: "$name|$type|$host|$port|$outbound"
}
