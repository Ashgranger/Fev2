package com.ashgranger.fevro

import android.webkit.WebViewClient
import com.ashgranger.fevro.engine.NetworkConnectivityMonitor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineConnectivityTest {

    @Test
    fun `classifies offline and online web errors accurately`() {
        assertTrue(
            NetworkConnectivityMonitor.isOfflinePageError(
                isDeviceOnline = false,
                errorCode = WebViewClient.ERROR_HOST_LOOKUP,
                description = "net::ERR_NAME_NOT_RESOLVED"
            )
        )
        assertTrue(
            NetworkConnectivityMonitor.isOfflinePageError(
                isDeviceOnline = true,
                errorCode = WebViewClient.ERROR_CONNECT,
                description = "net::ERR_INTERNET_DISCONNECTED"
            )
        )
        assertTrue(
            NetworkConnectivityMonitor.isOfflinePageError(
                isDeviceOnline = true,
                errorCode = WebViewClient.ERROR_IO,
                description = "net::ERR_NETWORK_CHANGED"
            )
        )
        assertFalse(
            NetworkConnectivityMonitor.isOfflinePageError(
                isDeviceOnline = true,
                errorCode = WebViewClient.ERROR_FAILED_SSL_HANDSHAKE,
                description = "net::ERR_SSL_PROTOCOL_ERROR"
            )
        )
        assertFalse(
            NetworkConnectivityMonitor.isOfflinePageError(
                isDeviceOnline = true,
                errorCode = WebViewClient.ERROR_REDIRECT_LOOP,
                description = "net::ERR_TOO_MANY_REDIRECTS"
            )
        )
    }
}
