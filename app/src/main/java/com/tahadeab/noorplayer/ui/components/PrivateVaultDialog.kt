package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.security.PinCheck
import com.tahadeab.noorplayer.security.VaultAuth

@Composable
fun PrivateVaultDialog(
    hasPin: Boolean,
    onUnlock: (String) -> PinCheck,
    onCreatePin: (String, (Boolean) -> Unit) -> Unit,
    biometricEnabled: Boolean = false,
    biometricAvailable: Boolean = false,
    onBiometricUnlock: () -> Unit = {},
    onBiometricEnabledChange: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val wrongPin = stringResource(R.string.vault_pin_wrong)
    val invalidPin = stringResource(R.string.vault_pin_invalid)
    val mismatch = stringResource(R.string.vault_pin_mismatch)

    fun digitsOnly(value: String): String =
        value.filter { it.isDigit() }.take(8)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(if (hasPin) R.string.vault_dialog_title else R.string.vault_dialog_setup_title),
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(if (hasPin) R.string.vault_dialog_desc_secure else R.string.vault_dialog_setup_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasPin && biometricAvailable) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.vault_biometric_enable),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = onBiometricEnabledChange,
                            modifier = Modifier.testTag("vault_biometric_switch")
                        )
                    }
                    if (biometricEnabled) {
                        TextButton(
                            onClick = onBiometricUnlock,
                            modifier = Modifier.testTag("vault_biometric_unlock")
                        ) {
                            Text(stringResource(R.string.vault_biometric_unlock))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = digitsOnly(it)
                        errorMessage = null
                    },
                    label = {
                        Text(
                            stringResource(
                                if (hasPin) R.string.vault_pin_label_long else R.string.vault_pin_new_label
                            )
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_pin_input")
                )

                if (!hasPin) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = {
                            confirmInput = digitsOnly(it)
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.vault_pin_confirm_label)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = errorMessage != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_pin_confirm_input")
                    )
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(errorMessage!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && pinInput.isNotEmpty(),
                onClick = {
                    if (hasPin) {
                        when (val result = onUnlock(pinInput)) {
                            is PinCheck.Ok -> Unit
                            is PinCheck.Wrong -> errorMessage = context.getString(
                                R.string.vault_pin_attempts_left,
                                result.remainingAttempts
                            )
                            is PinCheck.LockedOut -> errorMessage = context.getString(
                                R.string.vault_pin_locked,
                                ((result.remainingMs + 999) / 1000).toInt().coerceAtLeast(1)
                            )
                            PinCheck.NotConfigured -> errorMessage = wrongPin
                        }
                    } else {
                        when {
                            !VaultAuth.isValidPin(pinInput) -> errorMessage = invalidPin
                            pinInput != confirmInput -> errorMessage = mismatch
                            else -> {
                                busy = true
                                onCreatePin(pinInput) { ok ->
                                    busy = false
                                    if (!ok) errorMessage = invalidPin
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("unlock_vault_button")
            ) {
                Text(
                    stringResource(
                        if (hasPin) R.string.vault_unlock_action else R.string.vault_pin_create_action
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.testTag("cancel_vault_button")) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
