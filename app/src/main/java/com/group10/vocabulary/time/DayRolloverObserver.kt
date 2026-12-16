package com.group10.vocabulary.time

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Rebinds day-dependent queries whenever the device crosses local midnight,
 * changes time/timezone, or the app returns to foreground.
 */
class DayRolloverObserver(
    private val context: Context,
    private val clock: ClockProvider,
    private val scope: CoroutineScope,
    private val onDaySignal: () -> Unit,
) : DefaultLifecycleObserver {

    private var receiverRegistered = false
    private var midnightJob: Job? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            onDaySignal()
            scheduleMidnightWakeup()
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        registerSystemReceiver()
        onDaySignal()
        scheduleMidnightWakeup()
    }

    override fun onResume(owner: LifecycleOwner) {
        onDaySignal()
    }

    override fun onStop(owner: LifecycleOwner) {
        midnightJob?.cancel()
        midnightJob = null
        unregisterSystemReceiver()
    }

    private fun registerSystemReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context.applicationContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        receiverRegistered = true
    }

    private fun unregisterSystemReceiver() {
        if (!receiverRegistered) return
        try {
            context.applicationContext.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was already unregistered.
        }
        receiverRegistered = false
    }

    private fun scheduleMidnightWakeup() {
        midnightJob?.cancel()
        midnightJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                val snapshot = clock.snapshot()
                val millisUntilMidnight = (snapshot.nextDayStartMillis - snapshot.epochMillis)
                    .coerceAtLeast(MIN_WAKEUP_DELAY_MS)
                delay(millisUntilMidnight + MIDNIGHT_BUFFER_MS)
                onDaySignal()
            }
        }
    }

    private companion object {
        const val MIN_WAKEUP_DELAY_MS = 1_000L
        const val MIDNIGHT_BUFFER_MS = 50L
    }
}
