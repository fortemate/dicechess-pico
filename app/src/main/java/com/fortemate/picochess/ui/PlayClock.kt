package com.fortemate.picochess.ui

import kotlin.time.Duration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

// The spatial composition can outlive a paused Android activity. Wait between samples
// rather than cancelling the turn and losing a roll or a partially animated move.
internal class PlayClock {
    private val active = MutableStateFlow(false)
    val running = active.asStateFlow()

    fun setActive(value: Boolean) {
        active.value = value
    }

    suspend fun awaitActive() {
        if (!active.value) active.first { it }
    }

    suspend fun step(interval: Duration) {
        delay(interval)
        awaitActive()
    }
}

// Dice Chess has one spatial game window.
internal val playClock = PlayClock()
