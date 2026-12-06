package com.ashgranger.fevro

import com.ashgranger.fevro.viewmodel.ActiveOverlay
import com.ashgranger.fevro.viewmodel.BrowserViewModel
import com.ashgranger.fevro.viewmodel.TabSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PipEligibilityTest {

    @Test
    fun `blocks PiP when not playing audible video on the active visible tab`() {
        val videoTab = TabSession(id = "tab-video", url = "https://m.youtube.com/watch?v=123")
        val otherTab = TabSession(id = "tab-other", url = "https://example.com")
        val startTab = TabSession(id = "tab-start", url = "")

        // Start Page must never enter PiP
        assertFalse(
            BrowserViewModel.evaluatePipEligibility(
                activeTab = startTab,
                activeOverlay = ActiveOverlay.NONE,
                hasFullscreenView = false,
                activeMediaTabId = "tab-start",
                isWebMediaPlaying = true,
                isWebVideoPlaying = true
            )
        )

        // Audio-only playback (isWebMediaPlaying=true, isWebVideoPlaying=false) must NOT enter PiP
        assertFalse(
            BrowserViewModel.evaluatePipEligibility(
                activeTab = videoTab,
                activeOverlay = ActiveOverlay.NONE,
                hasFullscreenView = false,
                activeMediaTabId = videoTab.id,
                isWebMediaPlaying = true,
                isWebVideoPlaying = false
            )
        )

        // Paused video must NOT enter PiP (even if video page is open or in fullscreen)
        assertFalse(
            BrowserViewModel.evaluatePipEligibility(
                activeTab = videoTab,
                activeOverlay = ActiveOverlay.NONE,
                hasFullscreenView = true,
                activeMediaTabId = videoTab.id,
                isWebMediaPlaying = false,
                isWebVideoPlaying = false
            )
        )

        // Switching to a different tab must NOT enter PiP
        assertFalse(
            BrowserViewModel.evaluatePipEligibility(
                activeTab = otherTab,
                activeOverlay = ActiveOverlay.NONE,
                hasFullscreenView = false,
                activeMediaTabId = videoTab.id,
                isWebMediaPlaying = true,
                isWebVideoPlaying = true
            )
        )

        // Having Settings / Tab Switcher overlay open must NOT enter PiP
        assertFalse(
            BrowserViewModel.evaluatePipEligibility(
                activeTab = videoTab,
                activeOverlay = ActiveOverlay.TAB_SWITCHER,
                hasFullscreenView = false,
                activeMediaTabId = videoTab.id,
                isWebMediaPlaying = true,
                isWebVideoPlaying = true
            )
        )

        // Actively playing audible video on the visible tab SHOULD enter PiP
        assertTrue(
            BrowserViewModel.evaluatePipEligibility(
                activeTab = videoTab,
                activeOverlay = ActiveOverlay.NONE,
                hasFullscreenView = false,
                activeMediaTabId = videoTab.id,
                isWebMediaPlaying = true,
                isWebVideoPlaying = true
            )
        )
    }

    @Test
    fun `clamps PiP aspect ratio safely within Android bounds`() {
        assertEquals(16 to 9, BrowserViewModel.computeSafePipAspectRatio(0, 0))
        assertEquals(1777 to 1000, BrowserViewModel.computeSafePipAspectRatio(1920, 1080))
        assertEquals(562 to 1000, BrowserViewModel.computeSafePipAspectRatio(1080, 1920))
        assertEquals(42 to 100, BrowserViewModel.computeSafePipAspectRatio(100, 1000))
        assertEquals(239 to 100, BrowserViewModel.computeSafePipAspectRatio(4000, 1000))
    }
}
