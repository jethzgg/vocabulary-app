package com.group10.vocabulary.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClockProviderTest {

    @Test
    fun snapshot_derivesAllFieldsFromSingleInstantAndZone() {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val instant = ZonedDateTime.of(2026, 4, 10, 23, 30, 15, 0, zone).toInstant()

        val snapshot = ClockSnapshot.from(instant = instant, zoneId = zone)

        val expectedDate = LocalDate.of(2026, 4, 10)
        assertEquals(instant.toEpochMilli(), snapshot.epochMillis)
        assertEquals(zone, snapshot.zoneId)
        assertEquals(expectedDate, snapshot.localDate)
        assertEquals(expectedDate.toEpochDay(), snapshot.epochDay)
        assertEquals(
            expectedDate.atStartOfDay(zone).toInstant().toEpochMilli(),
            snapshot.startOfDayMillis,
        )
        assertEquals(
            expectedDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            snapshot.nextDayStartMillis,
        )
        assertTrue(snapshot.epochMillis >= snapshot.startOfDayMillis)
        assertTrue(snapshot.epochMillis < snapshot.nextDayStartMillis)
    }

    @Test
    fun snapshot_handles23HourSpringForwardDstDay() {
        val zone = ZoneId.of("America/New_York")
        // 2026-03-08 is US spring-forward DST day (23 hours long)
        val instant = ZonedDateTime.of(2026, 3, 8, 12, 0, 0, 0, zone).toInstant()

        val snapshot = ClockSnapshot.from(instant = instant, zoneId = zone)

        val dayLengthHours = (snapshot.nextDayStartMillis - snapshot.startOfDayMillis) / 3_600_000L
        assertEquals(23L, dayLengthHours)
        assertEquals(LocalDate.of(2026, 3, 8), snapshot.localDate)
    }

    @Test
    fun snapshot_handles25HourFallBackDstDay() {
        val zone = ZoneId.of("America/New_York")
        // 2026-11-01 is US fall-back DST day (25 hours long)
        val instant = ZonedDateTime.of(2026, 11, 1, 12, 0, 0, 0, zone).toInstant()

        val snapshot = ClockSnapshot.from(instant = instant, zoneId = zone)

        val dayLengthHours = (snapshot.nextDayStartMillis - snapshot.startOfDayMillis) / 3_600_000L
        assertEquals(25L, dayLengthHours)
        assertEquals(LocalDate.of(2026, 11, 1), snapshot.localDate)
    }

    @Test
    fun snapshot_appliesDayOffsetAsLocalCalendarDaysAcrossDst() {
        val zone = ZoneId.of("America/New_York")
        val baseInstant = ZonedDateTime.of(2026, 3, 7, 10, 0, 0, 0, zone).toInstant()

        val shifted = ClockSnapshot.from(instant = baseInstant, zoneId = zone, dayOffset = 2L)

        assertEquals(LocalDate.of(2026, 3, 9), shifted.localDate)
        assertEquals(LocalDate.of(2026, 3, 9).toEpochDay(), shifted.epochDay)
        val expectedInstant = ZonedDateTime.of(2026, 3, 9, 10, 0, 0, 0, zone).toInstant()
        assertEquals(expectedInstant.toEpochMilli(), shifted.epochMillis)
    }

    @Test
    fun fixedClockProvider_emitsDayKeyOnlyWhenEffectiveDayChanges() = runTest {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val start = ZonedDateTime.of(2026, 4, 10, 9, 0, 0, 0, zone).toInstant()
        val clock = FixedClockProvider(initialInstant = start, zoneId = zone)

        val observed = mutableListOf<Long>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            clock.observeDayKey().take(2).toList(observed)
        }

        // Same local day should not trigger a duplicate emission
        clock.setInstant(ZonedDateTime.of(2026, 4, 10, 22, 0, 0, 0, zone).toInstant())
        // Advancing by 1 calendar day triggers second emission
        clock.advanceDays(1L)
        job.join()

        assertEquals(
            listOf(LocalDate.of(2026, 4, 10).toEpochDay(), LocalDate.of(2026, 4, 11).toEpochDay()),
            observed,
        )
        assertEquals(LocalDate.of(2026, 4, 11), clock.snapshot().localDate)
    }

    @Test
    fun systemClockProvider_refreshesDayKeyOnMidnightRollover() = runTest {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        var currentInstant: Instant = ZonedDateTime.of(2026, 4, 10, 23, 59, 0, 0, zone).toInstant()
        val clock = SystemClockProvider(
            instantProvider = { currentInstant },
            zoneIdProvider = { zone },
        )

        assertEquals(LocalDate.of(2026, 4, 10).toEpochDay(), clock.observeDayKey().first())

        val observed = mutableListOf<Long>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            clock.observeDayKey().take(2).toList(observed)
        }

        currentInstant = ZonedDateTime.of(2026, 4, 11, 0, 1, 0, 0, zone).toInstant()
        clock.refreshDayKey()
        job.join()

        assertEquals(
            listOf(LocalDate.of(2026, 4, 10).toEpochDay(), LocalDate.of(2026, 4, 11).toEpochDay()),
            observed,
        )
    }
}
