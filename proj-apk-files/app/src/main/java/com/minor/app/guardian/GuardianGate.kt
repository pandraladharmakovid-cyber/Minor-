package com.minor.app.guardian

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.minor.app.di.AppContainer
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.EventType
import com.minor.app.domain.model.RiskLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GuardianGate(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val store = remember { GuardianStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var configured by remember { mutableStateOf(store.configured()) }
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (configured) "Guardian Unlock 🛡️" else "Set Up Guardian PIN 🛡️", style = MaterialTheme.typography.headlineSmall)
        Text(if (configured) "Enter your 6–8 digit Guardian PIN to manage MINOR child-safety controls."
             else "Create a 6–8 digit Guardian PIN so only parents can modify MINOR protection settings.")
        OutlinedTextField(value = pin, onValueChange = { pin = it.filter { c -> c in '0'..'9' }.take(8) },
            label = { Text("Guardian PIN (6–8 digits)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
        if (!configured) OutlinedTextField(value = confirm, onValueChange = { confirm = it.filter { c -> c in '0'..'9' }.take(8) },
            label = { Text("Confirm PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
        Button(enabled = !busy, onClick = {
            if (!PinCrypto.validPin(pin)) { message = "Please enter 6 to 8 digits."; return@Button }
            if (!configured && pin != confirm) { message = "PINs do not match."; return@Button }
            busy = true
            val entered = pin
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        if (!store.configured()) {
                            store.create(entered)
                            GuardianStore.Result.OK
                        } else store.verify(entered)
                    }
                    if (result == GuardianStore.Result.OK) withContext(Dispatchers.IO) {
                        AppContainer.get().prefs.clearLegacyPin()
                    } else if (result == GuardianStore.Result.WRONG || result == GuardianStore.Result.LOCKED) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                AppContainer.get().protectionRepo.record(
                                    "minor.pin", EventType.INTRUDER, ContentCategory.SAFE,
                                    "Incorrect Guardian PIN attempt", RiskLevel.HIGH
                                )
                            }
                        }
                    }
                    pin = ""; confirm = ""; configured = store.configured()
                    when (result) {
                        GuardianStore.Result.OK -> onUnlocked()
                        GuardianStore.Result.WRONG -> message = "Incorrect PIN. After 5 failed attempts, unlock pauses for 30 seconds."
                        GuardianStore.Result.LOCKED -> message = "Temporarily locked after failed attempts. Wait 30 seconds and retry."
                        GuardianStore.Result.NOT_CONFIGURED -> message = "PIN not configured yet."
                    }
                } catch (_: Exception) { message = "Could not verify PIN." }
                finally { busy = false }
            }
        }) { Text(if (configured) "Unlock Dashboard" else "Save PIN & Continue") }
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
    }
}
