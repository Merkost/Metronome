package com.merkost.metronome.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

internal class PracticeTimer(
    private val scope: CoroutineScope,
    private val clock: PracticeClock,
    private val stopEnabled: () -> Boolean,
    private val onFinished: () -> Unit,
) {
    private val duration = MutableStateFlow<Long?>(null)
    private val remaining = MutableStateFlow(0L)
    private val stopped = MutableStateFlow(false)
    private val stopAt = MutableStateFlow<Long?>(null)
    val goal = duration.asStateFlow()
    val timeLeft = remaining.asStateFlow()
    val stoppedPlayback = stopped.asStateFlow()

    private var deadline = 0L
    private var ticks: Job? = null
    private var dismissal: Job? = null
    private var awaitingClose = false
    var sheetVisible = false
        set(value) {
            field = value
            if (!value && awaitingClose) dismiss(cancelStop = false)
        }

    fun start(minutes: Int) {
        val interval = minutes.coerceAtLeast(1) * 60_000L
        schedule(interval, clock.elapsed() + interval)
    }

    fun extend(minutes: Int) {
        val current = duration.value ?: return
        val added = minutes.coerceAtLeast(1) * 60_000L
        schedule(current + added, deadline + added)
    }

    private fun schedule(interval: Long, end: Long) {
        ticks?.cancel()
        dismissal?.cancel()
        awaitingClose = false
        stopped.value = false
        deadline = end
        stopAt.value = end
        duration.value = interval
        remaining.value = (end - clock.elapsed()).coerceAtLeast(0L)
        ticks = scope.launch {
            var finished = false
            clock.changes.collectLatest { position ->
                if (finished) return@collectLatest
                while (true) {
                    val left = (end - clock.elapsed()).coerceAtLeast(0L)
                    remaining.value = left
                    if (left == 0L) break
                    if (position.startedAt == null) return@collectLatest
                    delay((left - 1L) % 1000L + 1L)
                }
                finished = true
                if (!stopEnabled() || position.startedAt == null) stopAt.compareAndSet(end, null)
                onFinished()
                dismissal = scope.launch {
                    delay(8000L)
                    if (sheetVisible) awaitingClose = true else dismiss(cancelStop = false)
                }
            }
        }
    }

    fun consumeStop(): Boolean {
        val end = stopAt.value ?: return false
        if (clock.elapsed() < end || !stopAt.compareAndSet(end, null) || !stopEnabled()) return false
        stopped.value = duration.value != null
        return true
    }

    fun onPaused() {
        val end = stopAt.value ?: return
        if (clock.elapsed() >= end) stopAt.compareAndSet(end, null)
    }

    fun dismiss(cancelStop: Boolean = true) {
        if (cancelStop) stopAt.value = null
        ticks?.cancel()
        ticks = null
        dismissal?.cancel()
        dismissal = null
        awaitingClose = false
        stopped.value = false
        duration.value = null
        remaining.value = 0L
    }
}
