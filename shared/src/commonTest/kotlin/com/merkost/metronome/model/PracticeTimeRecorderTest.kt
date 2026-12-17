package com.merkost.metronome.model

import com.merkost.metronome.presets.InMemoryPreferencesDataStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class PracticeTimeRecorderTest {
    @Test
    fun midnightSplitsAtTheLocalBoundaryAndRetriesKeepTheirDates() = runTest {
        val wednesday = 20_803L
        val store = AppDatastoreImpl(InMemoryPreferencesDataStore()) { wednesday }
        var failing = true
        var end = Instant.parse("2026-12-15T13:01:00.000700Z")
        val recorder = PracticeTimeRecorder(
            write = {
                if (failing) error("unavailable")
                store.addPracticeTime(it)
            },
            now = { end },
            timeZone = { TimeZone.of("Australia/Sydney") },
        )
        assertTrue(runCatching { recorder.persist(120_000L) }.isFailure)
        assertEquals(0L, store.totalTime.first())
        failing = false
        end = Instant.parse("2026-12-15T18:30:00Z")
        recorder.persist(121_234L)
        recorder.persist(121_234L)
        assertEquals(121_234L, store.totalTime.first())
        assertEquals(61_234L, store.todayPracticeTime.first())
        assertEquals(2, store.practiceStreak.first())
        assertEquals(listOf(60_000L, 61_234L), store.practiceWeek.first().days.filter { it.practiced }.map { it.millis })
    }

    @Test
    fun aWriteWaitingForThePreviousSaveKeepsTheTimeOfThePause() = runTest {
        val writes = mutableListOf<Map<Long, Long>>()
        val gate = CompletableDeferred<Unit>()
        var end = Instant.parse("2026-12-15T12:59:58Z")
        val recorder = PracticeTimeRecorder(
            write = { writes += it; gate.await() },
            now = { end },
            timeZone = { TimeZone.of("Australia/Sydney") },
        )
        val checkpoint = launch(start = CoroutineStart.UNDISPATCHED) { recorder.persist(30_000L) }
        end = Instant.parse("2026-12-15T12:59:59.500Z")
        val pause = launch(start = CoroutineStart.UNDISPATCHED) { recorder.persist(31_500L) }
        end = Instant.parse("2026-12-15T13:00:09Z")
        gate.complete(Unit)
        checkpoint.join()
        pause.join()
        assertEquals(2, writes.size)
        assertEquals(writes.first().keys, writes.last().keys)
        assertEquals(1_500L, writes.last().values.single())
    }

    @Test
    fun daylightSavingDaysUseTheActualDurationAndExactMidnightDoesNotAddANewDay() = runTest {
        var written = emptyMap<Long, Long>()
        val recorder = PracticeTimeRecorder(
            write = { written = it },
            now = { Instant.parse("2026-10-04T13:00:00Z") },
            timeZone = { TimeZone.of("Australia/Sydney") },
        )
        recorder.persist(24L * 3_600_000L)
        assertEquals(listOf(3_600_000L, 23L * 3_600_000L), written.keys.sorted().map { written[it] })
    }
}
