package com.minor.app.data.repository

import com.minor.app.core.ProtectionBus
import com.minor.app.data.local.EventLogStore
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.EventType
import com.minor.app.domain.model.ProtectionEvent
import com.minor.app.domain.model.RiskLevel

/** Single funnel for every protection decision → log + live bus. */
class ProtectionRepository(private val eventLog: EventLogStore) {
    suspend fun record(
        sourceApp: String, type: EventType, category: ContentCategory, detail: String, risk: RiskLevel
    ) {
        val e = ProtectionEvent(sourceApp = sourceApp, type = type, category = category, detail = detail, risk = risk)
        eventLog.append(e)
        ProtectionBus.emit(e)
    }
}
