package com.ashgranger.fevro

import com.ashgranger.fevro.engine.BrowserEngineGuards
import com.ashgranger.fevro.engine.RenderingOptimizerScripts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserEngineAuditTest {

    @Test
    fun desktopMode_rewritesMobileSubdomainsToDesktopUrls() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&app=desktop",
            BrowserEngineGuards.rewriteUrlForDesktopMode("https://m.youtube.com/watch?v=dQw4w9WgXcQ", desktopEnabled = true)
        )
        assertEquals(
            "https://en.wikipedia.org/wiki/Kotlin",
            BrowserEngineGuards.rewriteUrlForDesktopMode("https://en.m.wikipedia.org/wiki/Kotlin", desktopEnabled = true)
        )
        assertEquals(
            "https://www.facebook.com/profile",
            BrowserEngineGuards.rewriteUrlForDesktopMode("https://m.facebook.com/profile", desktopEnabled = true)
        )
        assertEquals(
            "https://www.imdb.com/title/tt0133093/",
            BrowserEngineGuards.rewriteUrlForDesktopMode("https://m.imdb.com/title/tt0133093/", desktopEnabled = true)
        )
        assertEquals(
            "https://nytimes.com/section/tech",
            BrowserEngineGuards.rewriteUrlForDesktopMode("https://mobile.nytimes.com/section/tech", desktopEnabled = true)
        )
        assertEquals(
            "https://www.bbc.com/news",
            BrowserEngineGuards.rewriteUrlForDesktopMode("https://m.bbc.com/news", desktopEnabled = true)
        )
    }

    @Test
    fun desktopMode_toggleOffClearsYouTubeDesktopQueryFlag() {
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            BrowserEngineGuards.rewriteUrlForDesktopMode(
                "https://www.youtube.com/watch?v=abc123&app=desktop&persist_app=1",
                desktopEnabled = false
            )
        )
    }

    @Test
    fun userAgent_extractsRealChromiumVersionForDesktopAndMobile() {
        val deviceUa =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.135 Mobile Safari/537.36"
        val desktopUa = BrowserEngineGuards.buildDesktopUserAgent(deviceUa)
        val mobileUa = BrowserEngineGuards.buildMobileUserAgent(deviceUa)

        assertTrue(desktopUa.contains("X11; Linux x86_64"))
        assertTrue(desktopUa.contains("Chrome/134.0.6998.135"))
        assertFalse(desktopUa.contains("Mobile"))
        assertTrue(mobileUa.contains("Android"))
        assertTrue(mobileUa.contains("Chrome/134.0.6998.135"))
        assertTrue(mobileUa.contains("Mobile"))
    }

    @Test
    fun httpsFirstUpgrade_upgradesPublicHttpAndPreservesLocalLan() {
        assertEquals(
            "https://example.com/news?a=1",
            BrowserEngineGuards.upgradeToHttpsIfEligible("http://example.com/news?a=1", httpsOnlyMode = true)
        )
        assertEquals(
            "http://192.168.1.1/login",
            BrowserEngineGuards.upgradeToHttpsIfEligible("http://192.168.1.1/login", httpsOnlyMode = true)
        )
        assertEquals(
            "http://localhost:8080/api",
            BrowserEngineGuards.upgradeToHttpsIfEligible("http://localhost:8080/api", httpsOnlyMode = true)
        )
        assertEquals(
            "http://example.com/news",
            BrowserEngineGuards.upgradeToHttpsIfEligible("http://example.com/news", httpsOnlyMode = false)
        )
    }

    @Test
    fun securityGuards_blockDangerousSchemesAndUnsafeRedirects() {
        assertTrue(BrowserEngineGuards.isBlockedNavigationScheme("javascript"))
        assertTrue(BrowserEngineGuards.isBlockedNavigationScheme("file"))
        assertTrue(BrowserEngineGuards.isBlockedNavigationScheme("content"))
        assertTrue(BrowserEngineGuards.isBlockedNavigationScheme("data"))
        assertFalse(BrowserEngineGuards.isBlockedNavigationScheme("https"))

        assertTrue(BrowserEngineGuards.isBlockedSubresourceScheme("file"))
        assertTrue(BrowserEngineGuards.isBlockedSubresourceScheme("content"))
        assertFalse(BrowserEngineGuards.isBlockedSubresourceScheme("https"))

        assertTrue(BrowserEngineGuards.shouldStripSensitiveHeadersOnRedirect("site-a.com", "cdn.site-b.com"))
        assertFalse(BrowserEngineGuards.shouldStripSensitiveHeadersOnRedirect("site-a.com", "site-a.com"))

        assertTrue(BrowserEngineGuards.isUnsafeRedirectTarget("downloads.example.com", "http", "127.0.0.1"))
        assertTrue(BrowserEngineGuards.isUnsafeRedirectTarget("downloads.example.com", "http", "192.168.0.10"))
        assertTrue(BrowserEngineGuards.isUnsafeRedirectTarget("downloads.example.com", "file", "localhost"))
        assertFalse(BrowserEngineGuards.isUnsafeRedirectTarget("downloads.example.com", "https", "cdn.example.com"))
    }

    @Test
    fun localHtmlCspWrapper_injectsStrictContentSecurityPolicy() {
        val raw = "<html><head><title>Doc</title></head><body><img src=\"https://evil.test/p\"></body></html>"
        val wrapped = BrowserEngineGuards.wrapLocalHtmlWithCsp(raw)
        assertTrue(wrapped.contains("Content-Security-Policy"))
        assertTrue(wrapped.contains("default-src 'none'"))
        assertTrue(wrapped.contains("connect-src 'none'"))
    }

    @Test
    fun dangerousExecutableDownloads_alwaysRequireConfirmation() {
        assertTrue(BrowserEngineGuards.isDangerousExecutableDownload("installer.apk", "application/octet-stream"))
        assertTrue(BrowserEngineGuards.isDangerousExecutableDownload("file.bin", "application/vnd.android.package-archive"))
        assertTrue(BrowserEngineGuards.isDangerousExecutableDownload("payload.jar", "application/java-archive"))
        assertFalse(BrowserEngineGuards.isDangerousExecutableDownload("report.pdf", "application/pdf"))
    }

    @Test
    fun scripts_includeDesktopViewportAndAvoidLayoutThrashInnerText() {
        assertTrue(RenderingOptimizerScripts.DESKTOP_MODE_JS.contains("DESKTOP_WIDTH = 1180"))
        assertTrue(RenderingOptimizerScripts.DESKTOP_MODE_JS.contains("userAgentData"))
        assertFalse(RenderingOptimizerScripts.READER_ARTICLE_DETECT_JS.contains("innerText"))
        assertTrue(RenderingOptimizerScripts.PASSWORD_FORM_OBSERVER_JS.contains("window.location.protocol !== 'https:'"))
        assertTrue(RenderingOptimizerScripts.buildPasswordAutofillScript("u", "p").contains("window.location.protocol !== 'https:'"))
    }
}
