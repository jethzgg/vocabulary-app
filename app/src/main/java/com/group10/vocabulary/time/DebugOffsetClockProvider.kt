package com.group10.vocabulary.time

import com.group10.vocabulary.BuildConfig
import com.group10.vocabulary.data.UserPreferencesStore
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface DebugDayOffsetStore {
    fun observeOffsetDays(): Flow<Int>
    suspend fun setOffsetDays(days: Int)
}

class PreferencesDayOffsetStore(
    private val preferences: UserPreferencesStore,
) : DebugDayOffsetStore {
    override fun observeOffsetDays(): Flow<Int> = preferences.debugDayOffset

    override suspend fun setOffsetDays(days: Int) {
        preferences.setDebugDayOffset(days)
    }
}

/**
 * ClockProvider supporting Debug-only day offsets persisted via [DebugDayOffsetStore].
 * In Release builds ([isDebug] == false), the effective offset is permanently locked to 0.
 */
class DebugOffsetClockProvider(
    private val store: DebugDayOffsetStore,
    val isDebug: Boolean = BuildConfig.DEBUG,
    private val instantProvider: () -> Instant = Instant::now,
    private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
) : ClockProvider {

    private val loaded = AtomicBoolean(!isDebug)
    private val mutex = Mutex()

    private val _isLoaded = MutableStateFlow(!isDebug)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val _offsetDays = MutableStateFlow(0)
    val offsetDays: StateFlow<Int> = _offsetDays.asStateFlow()

    private val _dayKey = MutableStateFlow(computeSnapshot(0).epochDay)

    suspend fun ensureLoaded() {
        if (!isDebug) {
            _offsetDays.value = 0
            _dayKey.value = computeSnapshot(0).epochDay
            loaded.set(true)
            _isLoaded.value = true
            return
        }
        mutex.withLock {
            if (!loaded.get()) {
                val initial = store.observeOffsetDays().first().coerceAtLeast(0)
                _offsetDays.value = initial
                _dayKey.value = computeSnapshot(initial).epochDay
                loaded.set(true)
                _isLoaded.value = true
            } else {
                _dayKey.value = computeSnapshot(_offsetDays.value).epochDay
            }
        }
    }

    override fun snapshot(): ClockSnapshot {
        val effectiveOffset = if (isDebug) _offsetDays.value else 0
        val current = computeSnapshot(effectiveOffset)
        _dayKey.value = current.epochDay
        return current
    }

    override fun observeDayKey(): Flow<Long> = _dayKey.asStateFlow()

    suspend fun advanceDays(days: Long) {
        check(isDebug) { "Demo clock is only available in Debug builds." }
        require(days > 0L) { "days must be positive, was $days" }
        ensureLoaded()
        mutex.withLock {
            val nextOffset = Math.addExact(_offsetDays.value, Math.toIntExact(days))
            store.setOffsetDays(nextOffset)
            _offsetDays.value = nextOffset
            _dayKey.value = computeSnapshot(nextOffset).epochDay
        }
    }

    suspend fun resetOffset() {
        check(isDebug) { "Demo clock is only available in Debug builds." }
        ensureLoaded()
        mutex.withLock {
            store.setOffsetDays(0)
            _offsetDays.value = 0
            _dayKey.value = computeSnapshot(0).epochDay
        }
    }

    fun refreshDayKey() {
        val effectiveOffset = if (isDebug) _offsetDays.value else 0
        _dayKey.value = computeSnapshot(effectiveOffset).epochDay
    }

    private fun computeSnapshot(offsetDays: Int): ClockSnapshot =
        ClockSnapshot.from(
            instant = instantProvider(),
            zoneId = zoneIdProvider(),
            dayOffset = offsetDays.toLong(),
        )
}
