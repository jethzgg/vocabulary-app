package com.group10.vocabulary.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ClockSnapshot(
    val epochMillis: Long,
    val zoneId: ZoneId,
    val localDate: LocalDate,
    val epochDay: Long,
    val startOfDayMillis: Long,
    val nextDayStartMillis: Long,
) {
    companion object {
        fun from(
            instant: Instant,
            zoneId: ZoneId,
            dayOffset: Long = 0L,
        ): ClockSnapshot {
            val effectiveZoned = instant.atZone(zoneId).plusDays(dayOffset)
            val effectiveDate = effectiveZoned.toLocalDate()
            val startOfDay = effectiveDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val nextDayStart = effectiveDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            return ClockSnapshot(
                epochMillis = effectiveZoned.toInstant().toEpochMilli(),
                zoneId = zoneId,
                localDate = effectiveDate,
                epochDay = effectiveDate.toEpochDay(),
                startOfDayMillis = startOfDay,
                nextDayStartMillis = nextDayStart,
            )
        }
    }
}

interface ClockProvider {
    fun snapshot(): ClockSnapshot
    fun observeDayKey(): Flow<Long>
}

class SystemClockProvider(
    private val instantProvider: () -> Instant = Instant::now,
    private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
) : ClockProvider {

    private val dayKeyFlow = MutableStateFlow(snapshot().epochDay)

    override fun snapshot(): ClockSnapshot {
        return ClockSnapshot.from(
            instant = instantProvider(),
            zoneId = zoneIdProvider(),
            dayOffset = 0L,
        )
    }

    override fun observeDayKey(): Flow<Long> = dayKeyFlow.asStateFlow()

    fun refreshDayKey() {
        dayKeyFlow.value = snapshot().epochDay
    }
}
