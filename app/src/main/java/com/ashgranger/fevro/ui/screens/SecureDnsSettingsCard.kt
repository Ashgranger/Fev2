package com.ashgranger.fevro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.data.BrowserPreferencesState
import com.ashgranger.fevro.data.SecureDnsProvider
import com.ashgranger.fevro.engine.DnsTestResult
import com.ashgranger.fevro.engine.SecureDnsResolver
import com.ashgranger.fevro.ui.theme.MonoCodeStyle
import com.ashgranger.fevro.ui.theme.ShieldEmerald
import kotlinx.coroutines.launch

@Composable
internal fun SecureDnsSettingsSection(
    preferences: BrowserPreferencesState,
    onUpdatePreferences: ((BrowserPreferencesState) -> BrowserPreferencesState) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var customUrlDraft by remember(preferences.customDnsUrl) { mutableStateOf(preferences.customDnsUrl) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<DnsTestResult?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Provider selector cards
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SecureDnsProvider.entries.forEach { provider ->
                SelectableOptionCard(
                    title = provider.label,
                    subtitle = provider.subtitle,
                    selected = preferences.secureDnsProvider == provider,
                    onClick = {
                        testResult = null
                        onUpdatePreferences { it.copy(secureDnsProvider = provider) }
                    },
                    tag = "setting_dns_${provider.name.lowercase()}"
                )
            }
        }

        // Custom DoH URL entry when Custom is selected
        if (preferences.secureDnsProvider == SecureDnsProvider.CUSTOM) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Custom DNS-over-HTTPS Endpoint",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customUrlDraft,
                            onValueChange = { customUrlDraft = it },
                            placeholder = { Text("https://dns.nextdns.io/...") },
                            singleLine = true,
                            textStyle = MonoCodeStyle,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("setting_custom_dns_input")
                        )
                        Button(
                            onClick = {
                                testResult = null
                                onUpdatePreferences { it.copy(customDnsUrl = customUrlDraft.trim()) }
                            },
                            enabled = customUrlDraft.trim().startsWith("https://", ignoreCase = true),
                            modifier = Modifier.testTag("setting_custom_dns_save")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }

        // Test & Android System Private DNS Action Row
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "In-app Secure DNS encrypts downloads, search suggestions, news feeds, and filter updates. Because Android WebView uses Chromium's system DNS stack, enable Android Private DNS below to encrypt webpage DNS lookups too.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (!isTesting) {
                                isTesting = true
                                scope.launch {
                                    testResult = SecureDnsResolver.testConnection(
                                        provider = preferences.secureDnsProvider,
                                        customUrl = customUrlDraft
                                    )
                                    isTesting = false
                                }
                            }
                        },
                        enabled = !isTesting,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setting_dns_test_button")
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Test DNS")
                    }

                    OutlinedButton(
                        onClick = { SecureDnsResolver.openAndroidPrivateDnsSettings(context) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setting_android_private_dns_button")
                    ) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Private DNS")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                }

                testResult?.let { res ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (res.success) ShieldEmerald.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (res.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (res.success) ShieldEmerald else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = res.message,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (res.success) ShieldEmerald else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
