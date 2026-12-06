package com.ashgranger.fevro.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.viewmodel.PendingWebDialog

/**
 * Renders native Material 3 dialogs for JavaScript alert(), confirm(), prompt(),
 * and HTTP Basic/Digest authentication challenges from websites and routers.
 */
@Composable
fun WebInteractionDialogHost(
    dialog: PendingWebDialog,
    onJsAlertDismiss: (String) -> Unit,
    onJsConfirmResult: (String, Boolean) -> Unit,
    onJsPromptResult: (String, String?) -> Unit,
    onHttpAuthResult: (String, String?, String?) -> Unit
) {
    when (dialog) {
        is PendingWebDialog.JsAlert -> {
            AlertDialog(
                onDismissRequest = { onJsAlertDismiss(dialog.id) },
                title = {
                    Text(
                        text = dialog.host.ifBlank { "Page message" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Text(
                        text = dialog.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { onJsAlertDismiss(dialog.id) },
                        modifier = Modifier.testTag("js_alert_ok_button")
                    ) {
                        Text("OK")
                    }
                }
            )
        }

        is PendingWebDialog.JsConfirm -> {
            AlertDialog(
                onDismissRequest = { onJsConfirmResult(dialog.id, false) },
                title = {
                    Text(
                        text = dialog.host.ifBlank { "Confirm" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Text(
                        text = dialog.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { onJsConfirmResult(dialog.id, true) },
                        modifier = Modifier.testTag("js_confirm_ok_button")
                    ) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { onJsConfirmResult(dialog.id, false) },
                        modifier = Modifier.testTag("js_confirm_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        is PendingWebDialog.JsPrompt -> {
            var inputValue by remember(dialog.id) { mutableStateOf(dialog.defaultValue) }
            AlertDialog(
                onDismissRequest = { onJsPromptResult(dialog.id, null) },
                title = {
                    Text(
                        text = dialog.host.ifBlank { "Prompt" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (dialog.message.isNotBlank()) {
                            Text(
                                text = dialog.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = inputValue,
                            onValueChange = { inputValue = it },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("js_prompt_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onJsPromptResult(dialog.id, inputValue) },
                        modifier = Modifier.testTag("js_prompt_ok_button")
                    ) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { onJsPromptResult(dialog.id, null) },
                        modifier = Modifier.testTag("js_prompt_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        is PendingWebDialog.HttpAuth -> {
            var username by remember(dialog.id) { mutableStateOf("") }
            var password by remember(dialog.id) { mutableStateOf("") }
            var showPassword by remember(dialog.id) { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { onHttpAuthResult(dialog.id, null, null) },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = {
                    Text(
                        text = "Sign in to ${dialog.host.ifBlank { "site" }}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (dialog.realm.isNotBlank()) {
                            Text(
                                text = dialog.realm,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("http_auth_username_input")
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showPassword) "Hide password" else "Show password"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("http_auth_password_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onHttpAuthResult(dialog.id, username, password) },
                        modifier = Modifier.testTag("http_auth_signin_button")
                    ) {
                        Text("Sign In")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { onHttpAuthResult(dialog.id, null, null) },
                        modifier = Modifier.testTag("http_auth_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
