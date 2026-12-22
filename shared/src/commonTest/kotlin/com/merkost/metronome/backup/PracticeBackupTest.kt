package com.merkost.metronome.backup

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TimeSignature
import com.merkost.metronome.model.UiText
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.practiceSets.PracticeSetCodec
import com.merkost.metronome.practiceSets.PracticeSetStep
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.presets.InMemoryPreferencesDataStore
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.presets.PracticePresetCodec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.backup_copied
import metronome.shared.generated.resources.backup_exported
import metronome.shared.generated.resources.backup_presets_count
import metronome.shared.generated.resources.backup_sets_count
import metronome.shared.generated.resources.backup_skipped
import metronome.shared.generated.resources.backup_incomplete
import metronome.shared.generated.resources.backup_invalid
import metronome.shared.generated.resources.backup_invalid_setup
import metronome.shared.generated.resources.backup_unsupported_setup
import metronome.shared.generated.resources.backup_no_room_presets
import metronome.shared.generated.resources.backup_unexpected_contents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PracticeBackupCodecTest {
    @Test
    fun unsupportedRhythmsAndTemposGiveADifferentReasonFromDamagedRecords() {
        val valid = PracticePresetCodec.encode(listOf(preset("p")))
        for (record in listOf(
            valid.replace("FOUR_FOUR", "NINE_EIGHT"),
            valid.replace("TRIPLET", "QUINTUPLET"),
            valid.replace("HIGH,", "STRONG,"),
            valid.replace("\t96\t", "\t260\t"),
        )) {
            val failure = assertFailsWith<BackupException> { PracticeBackupCodec.decode(frame(record, "")) }
            assertEquals(UiText.of(Res.string.backup_unsupported_setup), failure.text)
        }
        for (record in listOf("broken", valid.replace("\t96\t", "\toops\t"), valid.replace("HIGH,LOW,MUTE,LOW", "HIGH"))) {
            val failure = assertFailsWith<BackupException> { PracticeBackupCodec.decode(frame(record, "")) }
            assertEquals(UiText.of(Res.string.backup_invalid_setup), failure.text)
        }
    }

    @Test
    fun roundTripsUnicodeDelimitersReferencesAndEveryField() {
        val id = "preset-🎸:%2C,\t\n"
        val preset = preset(id, "Échauffement 🎵 %09\tA\nB: C, D")
        val set = practiceSet("set-🌙:%09,\n", id, "Routine 日常 %2C\tA\nB: C, D").copy(
            steps = listOf(
                PracticeSetStep("step-1:%09,\t\n🎶", id, PracticeStepTarget.Duration(12)),
                PracticeSetStep("step-2:%2C", id, PracticeStepTarget.Bars(32)),
                PracticeSetStep("step-3", id, PracticeStepTarget.None),
            ),
        )
        val backup = PracticeBackup(listOf(preset), listOf(set))

        assertEquals(backup, PracticeBackupCodec.decode(PracticeBackupCodec.encode(backup)))
    }

    @Test
    fun rejectionsCarryLocalizableReasons() {
        val valid = PracticeBackupCodec.encode(PracticeBackup(listOf(preset("p")), emptyList()))
        val reasons = listOf(
            "" to Res.string.backup_invalid,
            valid.dropLast(1) to Res.string.backup_incomplete,
            valid + "unexpected" to Res.string.backup_unexpected_contents,
        )
        reasons.forEach { (raw, reason) ->
            val failure = assertFailsWith<BackupException> { PracticeBackupCodec.decode(raw) }
            assertEquals(UiText.of(reason), failure.text)
        }
    }

    @Test
    fun rejectsWrongVersionMalformedLengthsTruncationAndTrailingContents() {
        val valid = PracticeBackupCodec.encode(PracticeBackup(listOf(preset("p")), emptyList()))
        val invalid = listOf(
            "",
            valid.replaceFirst("Metronome backup v1", "Metronome backup v2"),
            "Metronome backup v1\n-1\n0\n",
            "Metronome backup v1\ninvalid\n0\n",
            "Metronome backup v1\n2147483648\n0\n",
            "Metronome backup v1\n10000\n0\n",
            "Metronome backup v1\n0\n",
            valid.dropLast(1),
            valid + "unexpected",
        )
        invalid.forEach { raw -> assertFailsWith<IllegalArgumentException> { PracticeBackupCodec.decode(raw) } }
    }

    @Test
    fun rejectsOversizedInputBeforeReadingSections() {
        val raw = "Metronome backup v1\n" + "x".repeat(MaximumBackupCharacters)

        assertFailsWith<IllegalArgumentException> { PracticeBackupCodec.decode(raw) }
    }

    @Test
    fun rejectsInvalidRecordsInsteadOfPartiallyRestoringGoodRecords() {
        val valid = PracticePresetCodec.encode(listOf(preset("p")))
        val invalid = listOf(
            valid.replace("\t96\t", "\t999\t"),
            valid.replace("FOUR_FOUR", "UNKNOWN_METER"),
            valid.replace("HIGH,LOW,MUTE,LOW", "HIGH"),
            valid.replaceFirst("v1", "v9"),
            "garbage",
        )
        invalid.forEach { bad ->
            assertFailsWith<IllegalArgumentException> { PracticeBackupCodec.decode(frame("$valid\n$bad", "")) }
        }
        val set = practiceSet("s", "p").copy(steps = listOf(PracticeSetStep("step", "p", PracticeStepTarget.Duration(0))))
        assertFailsWith<IllegalArgumentException> {
            PracticeBackupCodec.decode(PracticeBackupCodec.encode(PracticeBackup(listOf(preset("p")), listOf(set))))
        }
    }

    @Test
    fun rejectsDuplicatePresetSetAndStepIdentifiers() {
        val p = preset("p")
        val s = practiceSet("s", "p")
        val backups = listOf(
            PracticeBackup(listOf(p, p.copy(name = "Other")), emptyList()),
            PracticeBackup(listOf(p), listOf(s, s.copy(name = "Other"))),
            PracticeBackup(listOf(p), listOf(s.copy(steps = s.steps + s.steps))),
        )
        backups.forEach { backup ->
            assertFailsWith<IllegalArgumentException> { PracticeBackupCodec.decode(PracticeBackupCodec.encode(backup)) }
        }
    }

    @Test
    fun rejectsSetThatReferencesAPresetMissingFromBackup() {
        val backup = PracticeBackup(listOf(preset("p")), listOf(practiceSet("s", "missing")))

        assertFailsWith<IllegalArgumentException> { PracticeBackupCodec.decode(PracticeBackupCodec.encode(backup)) }
    }

    @Test
    fun rejectsCollectionsAboveSupportedCapacity() {
        val tooManyPresets = PracticeBackup((0..PracticePreset.MAX_PRESETS).map { preset("p-$it") }, emptyList())
        val tooManySets = PracticeBackup(listOf(preset("p")), (0..PracticeSet.MAX_SETS).map { practiceSet("s-$it", "p") })
        listOf(tooManyPresets, tooManySets).forEach { backup ->
            assertFailsWith<IllegalArgumentException> { PracticeBackupCodec.decode(PracticeBackupCodec.encode(backup)) }
        }
    }

    private fun frame(presets: String, sets: String) = "Metronome backup v1\n${presets.length}\n$presets${sets.length}\n$sets"
}

class PracticeBackupRepositoryTest {
    private val presetsKey = stringPreferencesKey("PRACTICE_PRESETS")
    private val setsKey = stringPreferencesKey("PRACTICE_SETS")
    private val migrationKey = booleanPreferencesKey("PRACTICE_PRESETS_MIGRATED")
    private val backgroundKey = booleanPreferencesKey("BACKGROUND_PLAY")

    @Test
    fun importKeepsUnreadableLocalPresetsAndRemapsTheIncomingSet() = runTest {
        val unreadable = PracticePresetCodec.encode(listOf(preset("song").copy(bpm = 301)))
        val store = InMemoryPreferencesDataStore(mutablePreferencesOf(presetsKey to unreadable))
        val repository = PracticeBackupRepository(store)
        val incoming = PracticeBackup(listOf(preset("song")), listOf(practiceSet("set", "song")))
        assertEquals(BackupImportResult(1, 1), repository.import(PracticeBackupCodec.encode(incoming)))
        val raw = store.data.first()[presetsKey]!!
        assertTrue(unreadable in raw.lines())
        val imported = PracticePresetCodec.decode(raw).single()
        assertEquals("song-import-1", imported.id)
        assertEquals(imported.id, PracticeSetCodec.decode(store.data.first()[setsKey]).single().steps.single().presetId)
    }

    @Test
    fun exportedBackupsExcludeBrokenReferencesAndStillRestore() = runTest {
        val readable = preset("good")
        val goodSet = practiceSet("good-set", "good")
        val store = store(PracticeBackup(
            listOf(readable, preset("future").copy(bpm = 301)),
            listOf(goodSet, practiceSet("needs-future", "future"), practiceSet("missing", "deleted")),
        ))
        val before = store.data.first()
        val exported = PracticeBackupRepository(store).export()
        assertEquals(PracticeBackup(listOf(readable), listOf(goodSet)), PracticeBackupCodec.decode(exported.contents))
        assertEquals(BackupImportResult(1, 1), PracticeBackupRepository(InMemoryPreferencesDataStore()).import(exported.contents))
        val warning = UiText.of(
            Res.string.backup_skipped,
            UiText.quantity(Res.plurals.backup_presets_count, 1),
            UiText.quantity(Res.plurals.backup_sets_count, 2),
        )
        for (action in listOf(Res.string.backup_exported, Res.string.backup_copied)) {
            assertEquals(UiText.Joined(listOf(UiText.of(action), warning), " "), exported.successMessage(action))
        }
        assertEquals(before, store.data.first())
    }

    @Test
    fun exportCapturesAllStoredSetupsWithoutChangingPreferences() = runTest {
        val backup = PracticeBackup(listOf(preset("p")), listOf(practiceSet("s", "p")))
        val store = store(backup)
        val before = store.data.first()
        val repository = PracticeBackupRepository(store)

        val exported = repository.export()
        assertEquals(backup, PracticeBackupCodec.decode(exported.contents))
        assertEquals(UiText.of(Res.string.backup_exported), exported.successMessage(Res.string.backup_exported))
        assertEquals(before, store.data.first())
    }

    @Test
    fun collidingIdsAreRemappedAndEverySetReferenceFollowsItsImportedPreset() = runTest {
        val current = PracticeBackup(
            listOf(preset("p", "Existing").copy(sortPosition = 7), preset("p-import-1", "Also existing")),
            listOf(practiceSet("s", "p", "Existing set")),
        )
        val incoming = PracticeBackup(
            listOf(preset("p", "Imported"), preset("second", "Imported second")),
            listOf(practiceSet("s", "p", "Imported set").copy(steps = listOf(
                PracticeSetStep("step-1", "p", PracticeStepTarget.Bars(4)),
                PracticeSetStep("step-2", "second", PracticeStepTarget.Duration(3)),
            ))),
        )
        val store = store(current)
        val repository = PracticeBackupRepository(store)

        assertEquals(BackupImportResult(2, 1), repository.import(PracticeBackupCodec.encode(incoming)))
        val restored = PracticeBackupCodec.decode(repository.export().contents)

        assertEquals(current.presets, restored.presets.take(2))
        assertEquals(current.sets, restored.sets.take(1))
        assertEquals(listOf("p-import-2", "second"), restored.presets.drop(2).map { it.id })
        assertEquals(listOf(2, 3), restored.presets.drop(2).map { it.sortPosition })
        assertEquals("s-import-1", restored.sets.last().id)
        assertEquals(1, restored.sets.last().sortPosition)
        assertEquals(listOf("p-import-2", "second"), restored.sets.last().steps.map { it.presetId })
        assertFalse(store.data.first()[migrationKey] ?: true)
        assertTrue(store.data.first()[backgroundKey] == true)
    }

    @Test
    fun presetCapacityFailurePreservesBothCollectionsAndMigrationState() = runTest {
        val current = PracticeBackup((0 until PracticePreset.MAX_PRESETS).map { preset("p-$it") }, listOf(practiceSet("s", "p-0")))
        val store = store(current)
        val before = store.data.first()
        val incoming = PracticeBackup(listOf(preset("new")), listOf(practiceSet("new-set", "new")))

        val failure = assertFailsWith<BackupException> { PracticeBackupRepository(store).import(PracticeBackupCodec.encode(incoming)) }

        assertEquals(UiText.of(Res.string.backup_no_room_presets), failure.text)
        assertEquals(before, store.data.first())
    }

    @Test
    fun setCapacityFailureDoesNotAddOtherwiseValidPresets() = runTest {
        val current = PracticeBackup(listOf(preset("p")), (0 until PracticeSet.MAX_SETS).map { practiceSet("s-$it", "p") })
        val store = store(current)
        val before = store.data.first()
        val incoming = PracticeBackup(listOf(preset("new")), listOf(practiceSet("new-set", "new")))

        assertFailsWith<IllegalArgumentException> { PracticeBackupRepository(store).import(PracticeBackupCodec.encode(incoming)) }

        assertEquals(before, store.data.first())
    }

    @Test
    fun storageFailurePreservesBothCollectionsAndAllPreferences() = runTest {
        val current = PracticeBackup(listOf(preset("p")), listOf(practiceSet("s", "p")))
        val store = store(current)
        val before = store.data.first()
        val incoming = PracticeBackup(listOf(preset("new")), listOf(practiceSet("new-set", "new")))
        store.failUpdates = true

        assertFailsWith<IllegalStateException> { PracticeBackupRepository(store).import(PracticeBackupCodec.encode(incoming)) }

        assertEquals(before, store.data.first())
    }

    @Test
    fun invalidBackupFailsValidationBeforeAttemptingAnyStorageWrite() = runTest {
        val current = PracticeBackup(listOf(preset("p")), listOf(practiceSet("s", "p")))
        val store = store(current)
        val before = store.data.first()
        store.failUpdates = true
        val invalid = PracticeBackup(listOf(preset("new")), listOf(practiceSet("new-set", "missing")))

        assertFailsWith<IllegalArgumentException> { PracticeBackupRepository(store).import(PracticeBackupCodec.encode(invalid)) }

        assertEquals(before, store.data.first())
    }

    @Test
    fun emptyImportIsANoOpAndCannotSuppressPendingLegacyMigration() = runTest {
        val current = PracticeBackup(listOf(preset("p")), listOf(practiceSet("s", "p")))
        val store = store(current)
        val before = store.data.first()
        store.failUpdates = true

        assertEquals(BackupImportResult(0, 0), PracticeBackupRepository(store).import(PracticeBackupCodec.encode(PracticeBackup(emptyList(), emptyList()))))

        assertEquals(before, store.data.first())
        assertFalse(store.data.first()[migrationKey] ?: true)
    }

    private fun store(backup: PracticeBackup) = InMemoryPreferencesDataStore(
        mutablePreferencesOf(
            presetsKey to PracticePresetCodec.encode(backup.presets),
            setsKey to PracticeSetCodec.encode(backup.sets),
            migrationKey to false,
            backgroundKey to true,
        ),
    )
}

private fun preset(id: String, name: String = "Warmup") = PracticePreset(
    id = id,
    name = name,
    createdAtEpochMillis = 100L,
    lastUsedAtEpochMillis = 200L,
    isFavourite = true,
    sortPosition = 0,
    bpm = 96,
    timeSignature = TimeSignature.FOUR_FOUR,
    subdivision = Subdivision.TRIPLET,
    beats = listOf(Beat.HIGH, Beat.LOW, Beat.MUTE, Beat.LOW),
    countInEnabled = true,
)

private fun practiceSet(id: String, presetId: String, name: String = "Daily practice") = PracticeSet(
    id = id,
    name = name,
    createdAtEpochMillis = 300L,
    updatedAtEpochMillis = 400L,
    lastStartedAtEpochMillis = 500L,
    lastCompletedAtEpochMillis = 600L,
    sortPosition = 0,
    steps = listOf(PracticeSetStep("step-$id", presetId, PracticeStepTarget.Duration(2))),
)
