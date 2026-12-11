package com.minor.app.care

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory diagnostics; no camera images or recognized identities. */
data class EyeSnapshot(
    val phase: String = "Stopped",
    val detail: String = "Camera session is off",
    val active: Boolean = false,
    val fraction: Float = 0f,
    val rotation: Int = -1,
    val lastFaceAt: Long = 0L,
    val warnings: Int = 0
)
object EyeSessionState {
    private val mutable = MutableStateFlow(EyeSnapshot())
    val state: StateFlow<EyeSnapshot> = mutable.asStateFlow()
    @Synchronized fun set(v: EyeSnapshot) { mutable.value = v }
    @Synchronized fun update(f: (EyeSnapshot) -> EyeSnapshot) { mutable.value = f(mutable.value) }
}
