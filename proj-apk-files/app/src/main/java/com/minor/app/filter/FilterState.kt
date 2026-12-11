package com.minor.app.filter

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-local diagnostics only; neither domains nor browsing history are stored here. */
data class FilterSnapshot(
    val phase: String = "Stopped",
    val received: Int = 0,
    val blocked: Int = 0,
    val forwarded: Int = 0,
    val failures: Int = 0,
    val note: String = "Not running"
)
object FilterState {
    private val mutable = MutableStateFlow(FilterSnapshot())
    val state: StateFlow<FilterSnapshot> = mutable.asStateFlow()
    @Synchronized fun set(value: FilterSnapshot) { mutable.value = value }
    @Synchronized fun update(f: (FilterSnapshot) -> FilterSnapshot) { mutable.value = f(mutable.value) }
}
