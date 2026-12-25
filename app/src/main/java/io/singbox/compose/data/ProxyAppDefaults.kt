package io.singbox.compose.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

object ProxyAppDefaults {
    const val POLICY_VERSION = 1
    const val PLAY_STORE_PACKAGE = "com.android.vending"

    private val browserPackages = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "org.mozilla.fenix.nightly",
        "org.mozilla.focus",
        "org.mozilla.klar",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.brave.browser_beta",
        "com.brave.browser_nightly",
        "com.opera.browser",
        "com.opera.browser.beta",
        "com.opera.mini.native",
        "com.vivaldi.browser",
        "com.vivaldi.browser.snapshot",
        "com.duckduckgo.mobile.android",
        "com.ecosia.android",
        "com.kiwibrowser.browser",
        "com.yandex.browser",
        "com.sec.android.app.sbrowser",
        "com.sec.android.app.sbrowser.beta",
        "com.android.browser",
        "com.miui.browser",
        "com.huawei.browser",
        "com.heytap.browser",
        "com.vivo.browser",
        "com.bbk.browser",
        "com.tencent.mtt",
        "com.UCMobile",
        "com.UCMobile.intl",
        "com.quark.browser",
        "com.baidu.searchbox",
        "com.baidu.searchbox.lite",
        "com.qihoo.browser",
        "mark.via",
        "mark.via.gp",
        "com.mmbox.xbrowser",
        "com.mmbox.xbrowser.pro",
        "com.yujian.ResideMenuDemo",
        "com.rainsee.create",
        "com.ktllq.play",
    )

    private val googleServicePackages = setOf(
        "com.google.android.gsf",
        "com.google.android.gsf.login",
        "com.google.android.gms",
        "com.google.android.gms.setup",
        PLAY_STORE_PACKAGE,
        "com.google.android.feedback",
        "com.google.android.play.games",
    )

    private val googleAppPackages = setOf(
        "com.google.android.googlequicksearchbox",
        "com.google.android.gm",
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "com.google.android.apps.youtube.music",
        "com.google.android.apps.bard",
        "com.google.android.apps.maps",
        "com.google.android.apps.photos",
        "com.google.android.apps.docs",
        "com.google.android.apps.docs.editors.docs",
        "com.google.android.apps.docs.editors.sheets",
        "com.google.android.apps.docs.editors.slides",
        "com.google.android.calendar",
        "com.google.android.contacts",
        "com.google.android.apps.messaging",
        "com.google.android.apps.tachyon",
        "com.google.android.apps.subscriptions.red",
        "com.google.android.apps.nbu.files",
        "com.google.android.keep",
        "com.google.android.apps.authenticator2",
        "com.google.android.inputmethod.latin",
        "com.google.android.videos",
        "com.google.android.apps.wellbeing",
    )

    private val foreignAppPackages = setOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.telegram.plus",
        "org.thunderdog.challegram",
        "tw.nekomimi.nekogram",
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.facebook.katana",
        "com.facebook.orca",
        "com.facebook.lite",
        "com.instagram.android",
        "com.instagram.barcelona",
        "com.twitter.android",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.netflix.mediaclient",
        "com.disney.disneyplus",
        "com.amazon.avod.thirdpartyclient",
        "com.hulu.plus",
        "com.wbd.stream",
        "com.spotify.music",
        "com.discord",
        "com.Slack",
        "org.thoughtcrime.securesms",
        "com.viber.voip",
        "jp.naver.line.android",
        "com.snapchat.android",
        "com.reddit.frontpage",
        "com.linkedin.android",
        "com.github.android",
        "com.gitlab.android",
        "com.valve.android.steam",
        "tv.twitch.android.app",
        "com.soundcloud.android",
        "com.aspiro.tidal",
        "deezer.android.app",
        "com.audible.application",
        "au.com.shiftyjelly.pocketcasts",
        "com.shazam.android",
        "com.cbs.app",
        "com.peacocktv.peacockandroid",
        "com.crunchyroll.crunchyroid",
        "com.viki.android",
        "com.dazn",
        "bbc.iplayer.android",
        "com.plexapp.android",
        "org.videolan.vlc",
        "org.xbmc.kodi",
        "app.revanced.android.youtube",
        "app.revanced.android.apps.youtube.music",
        "com.vanced.android.youtube",
        "com.vanced.android.apps.youtube.music",
        "org.schabi.newpipe",
        "com.github.libretube",
        "ch.protonmail.android",
        "com.microsoft.office.outlook",
        "com.microsoft.office.officehubrow",
        "com.microsoft.teams",
        "com.microsoft.copilot",
        "com.microsoft.todos",
        "com.microsoft.skydrive",
        "com.microsoft.office.word",
        "com.microsoft.office.excel",
        "com.microsoft.office.powerpoint",
        "com.dropbox.android",
        "com.box.android",
        "com.notion.id",
        "md.obsidian",
        "com.onepassword.android",
        "com.x8bit.bitwarden",
        "com.atlassian.android.jira.core",
        "com.atlassian.android.bitbucket",
        "com.atlassian.android.confluence",
        "us.zoom.videomeetings",
        "com.cisco.webex.meetings",
        "com.openai.chatgpt",
        "com.anthropic.claude",
        "ai.perplexity.app.android",
        "com.poe.android",
        "ai.character.app",
        "com.adobe.reader",
        "com.adobe.lrmobile",
        "com.adobe.psmobile",
        "com.lemon.lvoverseas",
        "com.canva.editor",
        "com.duolingo",
        "com.evernote",
        "com.todoist",
        "com.trello",
        "com.airbnb.android",
        "com.ubercab",
        "com.waze",
        "com.here.app.maps",
        "com.tripadvisor.tripadvisor",
        "com.yelp.android",
        "com.agoda.mobile.consumer",
        "com.klook",
        "com.doordash.driver",
        "com.grubhub.android",
        "com.instacart.client.consumer",
        "org.wikipedia",
        "im.vector.app",
        "io.element.android.x",
        "org.joinmastodon.android",
        "xyz.blueskyweb.app",
        "com.vkontakte.android",
        "com.amazon.mShop.android.shopping",
        "com.walmart.android",
        "com.target.ui",
        "com.alibaba.aliexpresshd",
        "com.contextlogic.wish",
        "com.einnovation.temu",
        "com.ebay.mobile",
        "com.paypal.android.p2pmobile",
        "com.transferwise.android",
        "com.revolut.revolut",
        "com.binance.dev",
        "com.coinbase.android",
        "com.crypto.cryptofi",
        "com.kraken.invest.app",
        "com.booking",
        "com.pinterest",
        "com.tumblr",
        "com.quora.android",
        "com.medium.reader",
        "com.substack.app",
    )

    val fallbackPackages: Set<String> =
        browserPackages + googleServicePackages + googleAppPackages + foreignAppPackages

    internal fun isRecommendedPackage(packageName: String): Boolean =
        packageName in browserPackages ||
            packageName in googleServicePackages ||
            packageName in googleAppPackages ||
            packageName in foreignAppPackages

    internal fun recommendationLabels(
        packageName: String,
        browserCategory: Boolean,
    ): List<String> = buildList {
        if (browserCategory || packageName in browserPackages) add("浏览器")
        if (packageName in googleServicePackages) add("Google 服务")
        if (packageName in googleAppPackages) add("Google 应用")
        if (packageName in foreignAppPackages) add("国外应用")
    }

    internal fun resolveDefaultPackages(
        installedPackages: Set<String>,
        browserCategoryPackages: Set<String>,
    ): Set<String> = installedPackages
        .asSequence()
        .filter { packageName ->
            packageName in browserCategoryPackages || isRecommendedPackage(packageName)
        }
        .toSet()

    internal fun browserCategoryPackages(
        packageManager: PackageManager,
    ): Set<String> {
        val browserIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
        return runCatching {
            packageManager.queryIntentActivities(browserIntent, PackageManager.MATCH_ALL)
                .asSequence()
                .map { it.activityInfo.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    fun resolveInstalledDefaults(context: Context): Set<String> {
        val packageManager = context.packageManager
        val installedPackages = runCatching {
            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .asSequence()
                .map { it.packageName }
                .filter { it != context.packageName }
                .toSet()
        }.getOrElse {
            return fallbackPackages
        }
        if (installedPackages.isEmpty()) return fallbackPackages

        val browserApps = browserCategoryPackages(packageManager)

        return resolveDefaultPackages(installedPackages, browserApps)
            .ifEmpty { fallbackPackages }
    }
}

data class AppProxyStartDecision(
    val allowed: Boolean,
    val settings: AppSettings,
    val errorMessage: String? = null,
    val notice: String? = null,
)

fun AppSettings.resolveAppProxyStart(): AppProxyStartDecision {
    if (appProxyMode == AppProxyMode.INCLUDE && appPackages.isEmpty()) {
        return AppProxyStartDecision(
            allowed = false,
            settings = this,
            errorMessage = "白名单模式下请先勾选至少一个应用",
        )
    }
    if (appProxyMode != AppProxyMode.ALL &&
        appPackages.isNotEmpty() &&
        runtimeMode == RuntimeMode.PROXY
    ) {
        return AppProxyStartDecision(
            allowed = true,
            settings = copy(runtimeMode = RuntimeMode.VPN),
            notice = "应用代理需要 VPN 模式，已自动切换",
        )
    }
    return AppProxyStartDecision(allowed = true, settings = this)
}
