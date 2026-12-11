package com.minor.app.core

import com.minor.app.domain.model.ProtectionEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** In-process event bus: services emit events, UI collects them live. */
object ProtectionBus {
    private val _events = MutableSharedFlow<ProtectionEvent>(extraBufferCapacity = 256)
    val events: SharedFlow<ProtectionEvent> = _events
    fun emit(event: ProtectionEvent) { _events.tryEmit(event) }
}
