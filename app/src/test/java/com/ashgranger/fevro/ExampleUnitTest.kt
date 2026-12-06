package com.ashgranger.fevro

import com.ashgranger.fevro.data.BrowserPreferencesState
import com.ashgranger.fevro.data.ThemeMode
import com.ashgranger.fevro.engine.NewsCategory
import com.ashgranger.fevro.engine.NewsFeedService
import com.ashgranger.fevro.engine.SearchSuggestionService
import org.junit.Assert.*
import org.junit.Test

/**
 * Local JVM unit tests for browser preferences, OpenSearch suggestions, and live RSS news parsing.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun defaultPreferences_useSystemThemeAndLiveSuggestions() {
    val defaults = BrowserPreferencesState()
    assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
    assertTrue(defaults.searchSuggestionsEnabled)
  }

  @Test
  fun searchSuggestionService_matchesActiveEngineAndSkipsUrls() {
    assertTrue(SearchSuggestionService.buildSuggestionUrl("kotlin compose", "google").contains("suggestqueries.google.com"))
    assertTrue(SearchSuggestionService.buildSuggestionUrl("kotlin compose", "google").contains("kotlin%20compose"))
    assertTrue(SearchSuggestionService.buildSuggestionUrl("kotlin compose", "duckduckgo").contains("duckduckgo.com/ac"))
    assertTrue(SearchSuggestionService.buildSuggestionUrl("kotlin compose", "bing").contains("api.bing.com/osjson.aspx"))
    assertTrue(SearchSuggestionService.buildSuggestionUrl("kotlin compose", "brave").contains("search.brave.com/api/suggest"))
    assertTrue(SearchSuggestionService.buildSuggestionUrl("kotlin compose", "wikipedia").contains("action=opensearch"))
    assertTrue(SearchSuggestionService.buildSuggestionUrl("kotlin compose", "custom_engine").contains("duckduckgo.com/ac"))

    assertFalse(SearchSuggestionService.shouldFetchRemoteSuggestions("a"))
    assertFalse(SearchSuggestionService.shouldFetchRemoteSuggestions("https://example.com"))
    assertFalse(SearchSuggestionService.shouldFetchRemoteSuggestions("github.com"))
    assertTrue(SearchSuggestionService.shouldFetchRemoteSuggestions("android browser"))
  }

  @Test
  fun newsFeedService_parsesRssItemsImagesAndRelativeTime() {
    val sampleRss = """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
        <channel>
          <item>
            <title>Major Discovery in Quantum Computing - Tech Daily</title>
            <link>https://example.com/quantum-news</link>
            <description>&lt;p&gt;Researchers achieved a new milestone &amp;amp; published results.&lt;/p&gt;</description>
            <source>Tech Daily</source>
            <pubDate>Tue, 24 Nov 2026 18:00:00 GMT</pubDate>
            <media:thumbnail url="https://ichef.bbci.co.uk/ace/standard/240/cpsprodpb/photo.jpg" />
          </item>
          <item>
            <title>Invalid Javascript Link</title>
            <link>javascript:alert(1)</link>
          </item>
        </channel>
      </rss>
    """.trimIndent()

    val parsed = NewsFeedService.parseRssXml(sampleRss, NewsCategory.TECH)
    assertEquals(1, parsed.size)
    val article = parsed.first()
    assertEquals("Major Discovery in Quantum Computing", article.title)
    assertEquals("Tech Daily", article.source)
    assertEquals("Researchers achieved a new milestone & published results.", article.summary)
    assertEquals("https://ichef.bbci.co.uk/ace/standard/800/cpsprodpb/photo.jpg", article.imageUrl)
    assertTrue(article.publishedAtMillis > 0L)

    val now = article.publishedAtMillis + 90L * 60_000L
    assertEquals("1h ago", NewsFeedService.formatRelativeTime(article.publishedAtMillis, now))
  }

  @Test
  fun secureDnsResolver_lruCacheEvictsOldestAndRespectsTtl() {
    com.ashgranger.fevro.engine.SecureDnsResolver.clearCache()
    val addr = listOf(java.net.InetAddress.getByAddress(byteArrayOf(1, 1, 1, 1)))
    val now = 1_000_000L

    // TTL expiration check (clamped min TTL is 30s)
    com.ashgranger.fevro.engine.SecureDnsResolver.putCachedAddresses("short.example", addr, ttlSeconds = 30L, nowMs = now)
    assertNotNull(com.ashgranger.fevro.engine.SecureDnsResolver.getCachedAddresses("short.example", nowMs = now + 29_999L))
    assertNull(com.ashgranger.fevro.engine.SecureDnsResolver.getCachedAddresses("short.example", nowMs = now + 30_001L))

    // Bounded LRU eviction check
    com.ashgranger.fevro.engine.SecureDnsResolver.clearCache()
    for (i in 0 until 270) {
      com.ashgranger.fevro.engine.SecureDnsResolver.putCachedAddresses("host$i.example", addr, ttlSeconds = 60L, nowMs = now)
    }
    assertTrue(com.ashgranger.fevro.engine.SecureDnsResolver.cacheSize() <= 256)
    assertNull(com.ashgranger.fevro.engine.SecureDnsResolver.getCachedAddresses("host0.example", nowMs = now))
    assertNotNull(com.ashgranger.fevro.engine.SecureDnsResolver.getCachedAddresses("host269.example", nowMs = now))
    com.ashgranger.fevro.engine.SecureDnsResolver.clearCache()
  }

  @Test
  fun swiftShieldEngine_parentDomainAndAllowlistMatchingIsFastAndAccurate() {
    val shield = com.ashgranger.fevro.engine.SwiftShieldEngine()
    assertTrue(shield.activeRuleCount() > 50)
    assertTrue(shield.isSiteProtected("news.example.com"))

    // Allowlisting a parent domain exempts both root and subdomains in O(1)
    shield.updateAllowlist(listOf("example.com"))
    assertFalse(shield.isSiteProtected("example.com"))
    assertFalse(shield.isSiteProtected("sub.news.example.com"))
    assertTrue(shield.isSiteProtected("notexample.com"))

    // Dynamic rule addition & clearance
    shield.updateAllowlist(emptyList())
    shield.updateDynamicDomains(listOf("tracker.custom-test.invalid"))
    assertTrue(shield.activeRuleCount() > 50)
  }

  @Test
  fun renderingOptimizerScripts_emitsOnlyEnabledFeatureBranches() {
    assertEquals(
      "",
      com.ashgranger.fevro.engine.RenderingOptimizerScripts.buildPerformanceScript(
        lazyImages = false,
        cssPerfOpt = false,
        turboMode = false
      )
    )
    val cssOnly = com.ashgranger.fevro.engine.RenderingOptimizerScripts.buildPerformanceScript(
      lazyImages = false,
      cssPerfOpt = true,
      turboMode = false
    )
    assertTrue(cssOnly.contains("swiftweb-perf-css"))
    assertFalse(cssOnly.contains("applyImgHints"))
    assertFalse(cssOnly.contains("google_ads"))

    val webrtcOnly = com.ashgranger.fevro.engine.RenderingOptimizerScripts.buildPrivacyHardeningScript(
      blockWebRtcLeak = true,
      antiFingerprint = false
    )
    assertTrue(webrtcOnly.contains("__fevroWebRtcHardened"))
    assertFalse(webrtcOnly.contains("__fevroFpHardened"))
  }
}

