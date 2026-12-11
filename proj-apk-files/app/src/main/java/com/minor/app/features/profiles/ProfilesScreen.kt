package com.minor.app.features.profiles

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.minor.app.guardian.GuardianStore
import com.minor.app.guardian.PinCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfilesScreen() {
    val context = LocalContext.current
    val store = remember { GuardianStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Guardian PIN", style = MaterialTheme.typography.headlineSmall)
        Text("Change your PIN. MINOR uses a salted verifier stored outside app backup, but a short PIN can still be guessed offline. Do not rely on it as a device lock.")
        @Composable fun PinField(value: String, onChange: (String) -> Unit, label: String) {
            OutlinedTextField(value = value, onValueChange = { onChange(it.filter { c -> c in '0'..'9' }.take(8)) },
                label = { Text(label) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
        }
        PinField(current, { current = it }, "Current PIN")
        PinField(next, { next = it }, "New PIN: 6–8 digits")
        PinField(confirm, { confirm = it }, "Confirm new PIN")
        Button(enabled = !busy, onClick = {
            if (!PinCrypto.validPin(current) || !PinCrypto.validPin(next) || next != confirm) { message = "Check both PINs and confirmation."; return@Button }
            busy = true; val old = current; val replacement = next
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { store.change(old, replacement) }
                    message = when (result) {
                        GuardianStore.Result.OK -> "PIN changed."
                        GuardianStore.Result.WRONG -> "Current PIN incorrect."
                        GuardianStore.Result.LOCKED -> "Temporarily locked; wait and retry."
                        GuardianStore.Result.NOT_CONFIGURED -> "PIN is not configured."
                    }
                    current = ""; next = ""; confirm = ""
                } catch (_: Exception) { message = "Could not change PIN; existing PIN was not intentionally removed." }
                finally { busy = false }
            }
        }) { Text("Change PIN") }
        Text(message)
        Text("No in-app recovery is provided. Clearing app data resets local MINOR data including this PIN, settings, lists and calibration. Android controls and uninstall remain outside this PIN's protection.", style = MaterialTheme.typography.bodySmall)
    }
}
