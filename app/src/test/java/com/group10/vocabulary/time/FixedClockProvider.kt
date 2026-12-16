package com.group10.vocabulary.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FixedClockProvider(
    initialInstant: Instant,
    private var zoneId: ZoneId = ZoneId.of("UTC"),
) : ClockProvider {

    constructor(
        localDate: LocalDate,
        localTime: LocalTime = LocalTime.of(9, 0),
        zoneId: ZoneId = ZoneId.of("UTC"),
    ) : this(
        initialInstant = ZonedDateTime.of(localDate, localTime, zoneId).toInstant(),
        zoneId = zoneId,
    )

    private var currentInstant: Instant = initialInstant
    private val dayKeyFlow = MutableStateFlow(snapshot().epochDay)

    override fun snapshot(): ClockSnapshot {
        return ClockSnapshot.from(
            instant = currentInstant,
            zoneId = zoneId,
            dayOffset = 0L,
        )
    }

    override fun observeDayKey(): Flow<Long> = dayKeyFlow.asStateFlow()

    fun setInstant(instant: Instant) {
        currentInstant = instant
        dayKeyFlow.value = snapshot().epochDay
    }

    fun setLocalDate(
        localDate: LocalDate,
        localTime: LocalTime = LocalTime.of(9, 0),
    ) {
        setInstant(ZonedDateTime.of(localDate, localTime, zoneId).toInstant())
    }

    fun advanceDays(days: Long) {
        val shifted = currentInstant.atZone(zoneId).plusDays(days).toInstant()
        setInstant(shifted)
    }

    fun setZone(newZoneId: ZoneId) {
        zoneId = newZoneId
        dayKeyFlow.value = snapshot().epochDay
    }
}
