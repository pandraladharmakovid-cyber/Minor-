package com.minor.app.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory health indicators, not a promise that harmful content is blocked. */
data class ProtectionSnapshot(
    val connected: Boolean = false,
    val visualEnabled: Boolean = false,
    val model: String = "Not checked",
    val textEngine: String = "Not checked",
    val screenshotStatus: String = "Not attempted",
    val screenshotCount: Int = 0,
    val screenshotFailures: Int = 0,
    val textScans: Int = 0,
    val shieldsRequested: Int = 0
)
object ProtectionDiagnostics {
    private val mutable = MutableStateFlow(ProtectionSnapshot())
    val state: StateFlow<ProtectionSnapshot> = mutable.asStateFlow()
    @Synchronized fun update(block: (ProtectionSnapshot) -> ProtectionSnapshot) { mutable.value = block(mutable.value) }
}
