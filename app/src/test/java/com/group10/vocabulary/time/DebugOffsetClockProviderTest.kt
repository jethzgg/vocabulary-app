package com.group10.vocabulary.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DebugOffsetClockProviderTest {

    @Test
    fun loadsPersistedOffsetBeforeFirstDateDependentRead() = runTest {
        val store = InMemoryDayOffsetStore(initialOffset = 3)
        val baseInstant = ZonedDateTime.of(2026, 4, 10, 9, 0, 0, 0, ZoneId.of("UTC")).toInstant()
        val clock = DebugOffsetClockProvider(
            store = store,
            isDebug = true,
            instantProvider = { baseInstant },
            zoneIdProvider = { ZoneId.of("UTC") },
        )

        clock.ensureLoaded()
        val snapshot = clock.snapshot()

        assertEquals(3, clock.offsetDays.value)
        assertEquals(LocalDate.of(2026, 4, 13), snapshot.localDate)
        assertEquals(LocalDate.of(2026, 4, 13).toEpochDay(), clock.observeDayKey().first())
    }

    @Test
    fun advancePlusOnePlusSevenAndResetClockUpdateOffsetAndDayKey() = runTest {
        val store = InMemoryDayOffsetStore(initialOffset = 0)
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val baseInstant = ZonedDateTime.of(2026, 4, 10, 10, 30, 0, 0, zone).toInstant()
        val clock = DebugOffsetClockProvider(
            store = store,
            isDebug = true,
            instantProvider = { baseInstant },
            zoneIdProvider = { zone },
        )

        clock.ensureLoaded()
        assertEquals(LocalDate.of(2026, 4, 10), clock.snapshot().localDate)

        clock.advanceDays(1L)
        assertEquals(1, store.persistedValue)
        assertEquals(LocalDate.of(2026, 4, 11), clock.snapshot().localDate)
        assertEquals(LocalDate.of(2026, 4, 11).toEpochDay(), clock.observeDayKey().first())

        clock.advanceDays(7L)
        assertEquals(8, store.persistedValue)
        assertEquals(LocalDate.of(2026, 4, 18), clock.snapshot().localDate)
        assertEquals(LocalDate.of(2026, 4, 18).toEpochDay(), clock.observeDayKey().first())

        clock.resetOffset()
        assertEquals(0, store.persistedValue)
        assertEquals(LocalDate.of(2026, 4, 10), clock.snapshot().localDate)
        assertEquals(LocalDate.of(2026, 4, 10).toEpochDay(), clock.observeDayKey().first())
    }

    @Test
    fun appliesOffsetAsDstSafeLocalCalendarDaysWithExactHalfOpenBoundaries() = runTest {
        // US spring-forward DST transition: 2026-03-08 02:00 jumps to 03:00 (23-hour local day)
        val zone = ZoneId.of("America/New_York")
        val beforeDst = ZonedDateTime.of(2026, 3, 7, 10, 0, 0, 0, zone).toInstant()
        val store = InMemoryDayOffsetStore(initialOffset = 0)
        val clock = DebugOffsetClockProvider(
            store = store,
            isDebug = true,
            instantProvider = { beforeDst },
            zoneIdProvider = { zone },
        )

        clock.ensureLoaded()
        clock.advanceDays(1L)

        val dstDay = clock.snapshot()
        assertEquals(LocalDate.of(2026, 3, 8), dstDay.localDate)
        assertEquals(23L * 60L * 60L * 1000L, dstDay.nextDayStartMillis - dstDay.startOfDayMillis)
        assertEquals(
            LocalDate.of(2026, 3, 8).atStartOfDay(zone).toInstant().toEpochMilli(),
            dstDay.startOfDayMillis,
        )
        assertEquals(
            LocalDate.of(2026, 3, 9).atStartOfDay(zone).toInstant().toEpochMilli(),
            dstDay.nextDayStartMillis,
        )
    }

    @Test
    fun releaseModeLocksOffsetToZeroAndRejectsDemoMutations() = runTest {
        val store = InMemoryDayOffsetStore(initialOffset = 5)
        val baseInstant = Instant.parse("2026-04-10T09:00:00Z")
        val clock = DebugOffsetClockProvider(
            store = store,
            isDebug = false,
            instantProvider = { baseInstant },
            zoneIdProvider = { ZoneId.of("UTC") },
        )

        clock.ensureLoaded()
        assertEquals(0, clock.offsetDays.value)
        assertEquals(LocalDate.of(2026, 4, 10), clock.snapshot().localDate)

        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking { clock.advanceDays(1L) }
        }
    }

    @Test
    fun refreshDayKeyDetectsMidnightRolloverAndTimezoneChange() = runTest {
        var currentInstant = ZonedDateTime.of(2026, 4, 10, 23, 59, 0, 0, ZoneId.of("UTC")).toInstant()
        var currentZone = ZoneId.of("UTC")
        val store = InMemoryDayOffsetStore(initialOffset = 0)
        val clock = DebugOffsetClockProvider(
            store = store,
            isDebug = true,
            instantProvider = { currentInstant },
            zoneIdProvider = { currentZone },
        )

        clock.ensureLoaded()
        assertEquals(LocalDate.of(2026, 4, 10).toEpochDay(), clock.observeDayKey().first())

        // Cross midnight
        currentInstant = ZonedDateTime.of(2026, 4, 11, 0, 1, 0, 0, ZoneId.of("UTC")).toInstant()
        clock.refreshDayKey()
        assertEquals(LocalDate.of(2026, 4, 11).toEpochDay(), clock.observeDayKey().first())

        // Switch timezone ahead so local date shifts to April 12 (e.g., 23:00 UTC + 7h = next day)
        currentInstant = ZonedDateTime.of(2026, 4, 11, 20, 0, 0, 0, ZoneId.of("UTC")).toInstant()
        currentZone = ZoneId.of("Asia/Ho_Chi_Minh")
        clock.refreshDayKey()
        assertEquals(LocalDate.of(2026, 4, 12).toEpochDay(), clock.observeDayKey().first())
    }

    private class InMemoryDayOffsetStore(initialOffset: Int) : DebugDayOffsetStore {
        private val flow = MutableStateFlow(initialOffset)
        val persistedValue: Int
            get() = flow.value

        override fun observeOffsetDays(): Flow<Int> = flow.asStateFlow()

        override suspend fun setOffsetDays(days: Int) {
            flow.value = days
        }
    }
}
