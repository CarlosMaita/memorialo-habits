package com.memorialo.app.core.time

import android.os.SystemClock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

interface TimeProvider {
    fun nowEpochMs(): Long
    fun elapsedRealtimeMs(): Long
    fun todayLocalDate(): LocalDate
    fun currentZoneId(): ZoneId
    fun nowIsoTimestamp(): String = Instant.ofEpochMilli(nowEpochMs()).toString()
}

class AndroidTimeProvider : TimeProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
    override fun todayLocalDate(): LocalDate = LocalDate.now(currentZoneId())
    override fun currentZoneId(): ZoneId = ZoneId.systemDefault()
}
