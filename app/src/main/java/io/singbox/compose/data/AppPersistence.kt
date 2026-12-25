package io.singbox.compose.data

import java.io.File

internal sealed interface AppPersistenceCommand {
    data class SaveProfiles(
        val profiles: List<ProxyProfile>,
    ) : AppPersistenceCommand

    data class SaveProfilesAndSelected(
        val profiles: List<ProxyProfile>,
        val selectedId: String?,
        val selectedRegionCode: String? = null,
    ) : AppPersistenceCommand

    data class SaveSubscriptionImport(
        val profiles: List<ProxyProfile>,
        val selectedId: String?,
        val subscriptionName: String,
        val subscriptions: List<SubscriptionGroup>,
        val selectedRegionCode: String? = null,
    ) : AppPersistenceCommand

    data class SaveSelected(
        val selectedId: String?,
        val selectedRegionCode: String? = null,
    ) : AppPersistenceCommand

    data class SaveSettings(
        val settings: AppSettings,
    ) : AppPersistenceCommand

    data class SaveRouting(
        val routing: RoutingSettings,
    ) : AppPersistenceCommand

    data class SaveCustomRules(
        val rules: List<CustomRouteRule>,
    ) : AppPersistenceCommand

    data class DeleteRuleFile(
        val path: String,
    ) : AppPersistenceCommand
}

internal fun AppRepository.applyPersistence(command: AppPersistenceCommand) {
    when (command) {
        is AppPersistenceCommand.SaveProfiles -> {
            saveProfiles(command.profiles)
        }
        is AppPersistenceCommand.SaveProfilesAndSelected -> {
            saveProfiles(command.profiles)
            saveSelection(command.selectedId, command.selectedRegionCode)
        }
        is AppPersistenceCommand.SaveSubscriptionImport -> {
            saveProfiles(command.profiles)
            saveSelection(command.selectedId, command.selectedRegionCode)
            saveSubscriptionName(command.subscriptionName)
            saveSubscriptions(command.subscriptions)
        }
        is AppPersistenceCommand.SaveSelected -> {
            saveSelection(command.selectedId, command.selectedRegionCode)
        }
        is AppPersistenceCommand.SaveSettings -> {
            saveSettings(command.settings)
        }
        is AppPersistenceCommand.SaveRouting -> {
            saveRouting(command.routing)
        }
        is AppPersistenceCommand.SaveCustomRules -> {
            saveCustomRules(command.rules)
        }
        is AppPersistenceCommand.DeleteRuleFile -> {
            runCatching { File(command.path).delete() }
        }
    }
}
