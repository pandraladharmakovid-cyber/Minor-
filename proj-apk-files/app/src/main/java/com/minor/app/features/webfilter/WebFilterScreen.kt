package com.minor.app.features.webfilter

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.minor.app.filter.DomainRules
import com.minor.app.filter.FilterSnapshot
import com.minor.app.filter.FilterState
import com.minor.app.filter.MinorDnsVpnService
import com.minor.app.filter.RuleStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Guardian-controlled Crawl + ML DNS Web Protection. */
@Composable
fun WebFilterScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by FilterState.state.collectAsState()
    var rules by remember { mutableStateOf(RuleStore.load(context)) }
    var bundledCount by remember { mutableIntStateOf(RuleStore.bundledCount(context)) }
    var message by remember { mutableStateOf("") }
    var testName by remember { mutableStateOf("pornhub.com") }
    var testResult by remember { mutableStateOf("") }
    var privacyAccepted by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        RuleStore.warmup(context)
        withContext(Dispatchers.IO) {
            RuleStore.current(context)
            bundledCount = RuleStore.bundledCount(context)
        }
    }

    fun startVpn() {
        try {
            FilterState.set(FilterSnapshot(phase = "Starting", note = "Initializing MINOR DNS protection"))
            ContextCompat.startForegroundService(context,
                Intent(context, MinorDnsVpnService::class.java).setAction(MinorDnsVpnService.ACTION_START))
        } catch (e: Exception) {
            FilterState.set(FilterSnapshot(phase = "Error", note = "Could not start the VPN service"))
            message = "Start failed: ${e.javaClass.simpleName}"
        }
    }
    val vpnPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && VpnService.prepare(context) == null) startVpn()
        else message = "VPN permission was not granted."
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Web & Adult Domain Filter", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Status: ${status.phase}", style = MaterialTheme.typography.titleMedium)
                Text(status.note)
                Text("Queries ${status.received}  •  Blocked ${status.blocked}  •  Allowed ${status.forwarded}")
                Text("Protected by ${"%,d".format(bundledCount)} crawled adult domains + on-device ML mirror detector + Family DNS.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Blocks adult websites across browsers and apps using three layers: a 950,000+ crawled adult-domain database, an on-device Naive-Bayes domain classifier trained to catch new mirror domains, and Cloudflare Family DNS (1.1.1.3). Tip: Turn off 'Secure DNS' in Chrome Settings → Privacy so Chrome uses MINOR's DNS tunnel, and keep Accessibility on for URL-bar protection.")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Checkbox(checked = privacyAccepted, onCheckedChange = { privacyAccepted = it })
            Text("Enable local DNS filtering and forward allowed domain lookups to Cloudflare Family (1.1.1.3).")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                message = ""
                if (!privacyAccepted) { message = "Please accept the DNS filter consent checkbox above."; return@Button }
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { RuleStore.save(context, rules) }
                        val permission = VpnService.prepare(context)
                        if (permission == null) startVpn() else vpnPermission.launch(permission)
                    } catch (e: Exception) { message = "Cannot start: ${e.message ?: "check custom rules"}" }
                }
            }) { Text("Start filter") }
            OutlinedButton(onClick = {
                context.stopService(Intent(context, MinorDnsVpnService::class.java))
                FilterState.update { it.copy(phase = "Stopped", note = "Stopped by guardian") }
            }) { Text("Stop") }
        }
        OutlinedButton(onClick = {
            try { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) }
            catch (_: Exception) { message = "Open Android Settings → Network & Internet → VPN." }
        }) { Text("Open Android VPN settings") }

        Text("Domain block checker", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(value = testName, onValueChange = { testName = it }, singleLine = true,
            label = { Text("Enter any domain to verify protection") }, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = {
            scope.launch {
                testResult = withContext(Dispatchers.IO) {
                    try {
                        val name = DomainRules.normalize(testName)
                        val customHit = rules.isNotBlank() && DomainRules.parse(rules).blocks(name)
                        val fullHit = customHit || RuleStore.isBlocked(context, name)
                        if (fullHit) "🛡️ BLOCKED: $name is blocked by MINOR Web Protection"
                        else "✅ ALLOWED: $name is permitted"
                    } catch (e: Exception) { "Invalid domain: ${e.message}" }
                }
            }
        }) { Text("Check domain") }
        if (testResult.isNotEmpty()) Text(testResult, style = MaterialTheme.typography.bodyMedium)

        Text("Custom extra domains (optional)", style = MaterialTheme.typography.titleLarge)
        Text("All ${"%,d".format(bundledCount)} crawled adult domains are active automatically — no manual pasting required. You can optionally add extra site domains below (one domain per line, subdomains included automatically).")
        OutlinedTextField(value = rules, onValueChange = { rules = it },
            label = { Text("Optional extra domains to block") }, minLines = 4, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    try {
                        val count = withContext(Dispatchers.IO) { RuleStore.save(context, rules); DomainRules.parse(rules).size() }
                        message = "Saved $count custom domain rule(s) on top of ${"%,d".format(bundledCount)} crawled domains."
                    } catch (e: Exception) { message = "Not saved: ${e.message}" }
                }
            }) { Text("Save custom domains") }
            OutlinedButton(onClick = { rules = ""; message = "Cleared custom box (crawled adult domains remain active)." }) {
                Text("Clear custom")
            }
        }
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(20.dp))
    }
}
