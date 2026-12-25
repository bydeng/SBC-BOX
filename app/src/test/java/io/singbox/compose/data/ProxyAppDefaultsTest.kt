package io.singbox.compose.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyAppDefaultsTest {
    @Test
    fun appProxyDefaultsToWhitelistWithServiceAndForeignApps() {
        val settings = AppSettings()

        assertEquals(AppProxyMode.INCLUDE, settings.appProxyMode)
        assertTrue("com.android.chrome" in settings.appPackages)
        assertTrue("com.google.android.gsf" in settings.appPackages)
        assertTrue("com.google.android.gms" in settings.appPackages)
        assertTrue("com.android.vending" in settings.appPackages)
        assertTrue("com.google.android.youtube" in settings.appPackages)
        assertTrue("app.revanced.android.youtube" in settings.appPackages)
        assertTrue("org.schabi.newpipe" in settings.appPackages)
        assertTrue("org.telegram.messenger" in settings.appPackages)
        assertTrue("com.whatsapp" in settings.appPackages)
        assertTrue("mark.via.gp" in settings.appPackages)
        assertTrue("com.mmbox.xbrowser.pro" in settings.appPackages)
        assertTrue("com.yujian.ResideMenuDemo" in settings.appPackages)
    }

    @Test
    fun resolvesInstalledBrowsersGoogleServicesAndForeignAppsOnly() {
        val installed = setOf(
            "com.android.chrome",
            "com.example.custom.browser",
            "com.google.android.gsf",
            "com.google.android.gms",
            "com.android.vending",
            "com.google.android.youtube",
            "app.revanced.android.youtube",
            "org.schabi.newpipe",
            "org.telegram.messenger",
            "mark.via.gp",
            "com.mmbox.xbrowser.pro",
            "com.yujian.ResideMenuDemo",
            "com.tencent.mm",
            "com.example.domestic.news",
        )
        val browserCategory = setOf(
            "com.android.chrome",
            "com.example.custom.browser",
        )

        val selected = ProxyAppDefaults.resolveDefaultPackages(installed, browserCategory)

        assertEquals(
            setOf(
                "com.android.chrome",
                "com.example.custom.browser",
                "com.google.android.gsf",
                "com.google.android.gms",
                "com.android.vending",
                "com.google.android.youtube",
                "app.revanced.android.youtube",
                "org.schabi.newpipe",
                "org.telegram.messenger",
                "mark.via.gp",
                "com.mmbox.xbrowser.pro",
                "com.yujian.ResideMenuDemo",
            ),
            selected,
        )
        assertFalse("com.tencent.mm" in selected)
        assertFalse("com.example.domestic.news" in selected)
    }

    @Test
    fun labelsRecommendedAppCategoriesForTheAppList() {
        assertEquals(
            listOf("浏览器"),
            ProxyAppDefaults.recommendationLabels("com.example.custom.browser", true),
        )
        assertEquals(
            listOf("Google 服务"),
            ProxyAppDefaults.recommendationLabels("com.google.android.gms", false),
        )
        assertEquals(
            listOf("Google 应用"),
            ProxyAppDefaults.recommendationLabels("com.google.android.youtube", false),
        )
        assertEquals(
            listOf("国外应用"),
            ProxyAppDefaults.recommendationLabels("app.revanced.android.youtube", false),
        )
    }

    @Test
    fun startingAppProxyNormalizesOrRejectsInvalidCombinations() {
        val emptyWhitelist = AppSettings(
            appProxyMode = AppProxyMode.INCLUDE,
            appPackages = emptySet(),
            runtimeMode = RuntimeMode.VPN,
        ).resolveAppProxyStart()
        assertFalse(emptyWhitelist.allowed)
        assertEquals("白名单模式下请先勾选至少一个应用", emptyWhitelist.errorMessage)

        val proxyWithWhitelist = AppSettings(
            appProxyMode = AppProxyMode.INCLUDE,
            appPackages = setOf("com.example.browser"),
            runtimeMode = RuntimeMode.PROXY,
        ).resolveAppProxyStart()
        assertTrue(proxyWithWhitelist.allowed)
        assertEquals(RuntimeMode.VPN, proxyWithWhitelist.settings.runtimeMode)
        assertEquals("应用代理需要 VPN 模式，已自动切换", proxyWithWhitelist.notice)

        val proxyWithAllApps = AppSettings(
            appProxyMode = AppProxyMode.ALL,
            appPackages = emptySet(),
            runtimeMode = RuntimeMode.PROXY,
        ).resolveAppProxyStart()
        assertTrue(proxyWithAllApps.allowed)
        assertEquals(RuntimeMode.PROXY, proxyWithAllApps.settings.runtimeMode)
        assertEquals(null, proxyWithAllApps.notice)
    }
}
