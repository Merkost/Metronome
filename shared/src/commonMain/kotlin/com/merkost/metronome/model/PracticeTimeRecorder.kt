package com.merkost.metronome.model

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

internal class PracticeTimeRecorder(
    private val write: suspend (Map<Long, Long>) -> Unit,
    private val now: () -> Instant = Clock.System::now,
    private val timeZone: () -> TimeZone = TimeZone::currentSystemDefault,
) {
    private val mutex = Mutex()
    private val pending = mutableMapOf<Long, Long>()
    private var recorded = 0L

    fun checkpointDue(elapsed: Long): Boolean = elapsed - recorded >= 30_000L

    suspend fun persist(elapsed: Long) {
        val zone = timeZone()
        val endedAt = now().toEpochMilliseconds()
        mutex.withLock {
            if (elapsed > recorded) {
                record(elapsed - recorded, endedAt, zone)
                recorded = elapsed
            }
            if (pending.isNotEmpty()) {
                withContext(NonCancellable) {
                    write(pending.toMap())
                    pending.clear()
                }
            }
        }
    }

    private fun record(duration: Long, endedAt: Long, zone: TimeZone) {
        var end = endedAt
        val start = end - duration
        while (end > start) {
            val day = Instant.fromEpochMilliseconds(end - 1).toLocalDateTime(zone).date
            val from = maxOf(start, day.atStartOfDayIn(zone).toEpochMilliseconds())
            val key = day.toEpochDays()
            pending[key] = (pending[key] ?: 0L) + (end - from)
            end = from
        }
    }

    suspend fun reset(clear: suspend () -> Unit) = mutex.withLock {
        clear()
        pending.clear()
    }
}
