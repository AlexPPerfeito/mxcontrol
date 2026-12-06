package com.yamahamx.editor.ui.viewmodel

import com.yamahamx.editor.data.midi.YamahaSysExEncoder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RhythmViewModelTest {

    @Test
    fun testTapTempo_requiresFourTapsBeforeChangingBpmAndSendingSysEx() = runTest {
        var fakeTimeMs = 1_000L
        val sentMidi = mutableListOf<ByteArray>()
        val viewModel = RhythmViewModel(
            midiManager = null,
            context = null,
            timeProvider = { fakeTimeMs },
            onSendMidi = { sentMidi.add(it) },
            scopeOverride = this
        )

        assertEquals(120, viewModel.uiState.value.bpm)
        assertEquals(0, viewModel.uiState.value.tapCount)

        // 1st tap
        viewModel.onTapTempo()
        assertEquals(120, viewModel.uiState.value.bpm)
        assertEquals(1, viewModel.uiState.value.tapCount)
        assertTrue(sentMidi.isEmpty())

        // 2nd tap (600ms later -> 100 BPM tempo, but must NOT apply yet)
        fakeTimeMs += 600L
        viewModel.onTapTempo()
        assertEquals(120, viewModel.uiState.value.bpm)
        assertEquals(2, viewModel.uiState.value.tapCount)
        assertTrue(sentMidi.isEmpty())

        // 3rd tap (600ms later -> still must NOT apply)
        fakeTimeMs += 600L
        viewModel.onTapTempo()
        assertEquals(120, viewModel.uiState.value.bpm)
        assertEquals(3, viewModel.uiState.value.tapCount)
        assertTrue(sentMidi.isEmpty())

        // 4th tap (600ms later -> 3 intervals of 600ms = 100 BPM, now applies and sends SysEx)
        fakeTimeMs += 600L
        viewModel.onTapTempo()
        assertEquals(100, viewModel.uiState.value.bpm)
        assertEquals(4, viewModel.uiState.value.tapCount)
        assertEquals(1, sentMidi.size)
        assertArrayEquals(YamahaSysExEncoder.setRhythmTempo(100), sentMidi[0])

        // Allow timeout job to finish cleanly at end of runTest
        advanceTimeBy(RhythmViewModel.TAP_TIMEOUT_MS + 1L)
        runCurrent()
        assertEquals(0, viewModel.uiState.value.tapCount)
    }

    @Test
    fun testTapTempo_rollingAverageUpdatesOnContinuousTaps() = runTest {
        var fakeTimeMs = 1_000L
        val sentMidi = mutableListOf<ByteArray>()
        val viewModel = RhythmViewModel(
            midiManager = null,
            context = null,
            timeProvider = { fakeTimeMs },
            onSendMidi = { sentMidi.add(it) },
            scopeOverride = this
        )

        // Taps 1..4 at 600ms intervals -> 100 BPM
        viewModel.onTapTempo()
        fakeTimeMs += 600L; viewModel.onTapTempo()
        fakeTimeMs += 600L; viewModel.onTapTempo()
        fakeTimeMs += 600L; viewModel.onTapTempo()
        assertEquals(100, viewModel.uiState.value.bpm)
        assertEquals(1, sentMidi.size)

        // 5th tap at +300ms -> last 4 timestamps have intervals [600, 600, 300], avg = 500ms -> 120 BPM
        fakeTimeMs += 300L
        viewModel.onTapTempo()
        assertEquals(120, viewModel.uiState.value.bpm)
        assertEquals(4, viewModel.uiState.value.tapCount)
        assertEquals(2, sentMidi.size)
        assertArrayEquals(YamahaSysExEncoder.setRhythmTempo(120), sentMidi[1])

        // 6th tap at +300ms -> last 4 timestamps have intervals [600, 300, 300], avg = 400ms -> 150 BPM
        fakeTimeMs += 300L
        viewModel.onTapTempo()
        assertEquals(150, viewModel.uiState.value.bpm)
        assertEquals(3, sentMidi.size)
        assertArrayEquals(YamahaSysExEncoder.setRhythmTempo(150), sentMidi[2])

        advanceTimeBy(RhythmViewModel.TAP_TIMEOUT_MS + 1L)
        runCurrent()
    }

    @Test
    fun testTapTempo_resetsCountAndTimestampsAfter2000msInactivity() = runTest {
        var fakeTimeMs = 1_000L
        val sentMidi = mutableListOf<ByteArray>()
        val viewModel = RhythmViewModel(
            midiManager = null,
            context = null,
            timeProvider = { fakeTimeMs },
            onSendMidi = { sentMidi.add(it) },
            scopeOverride = this
        )

        viewModel.onTapTempo()
        fakeTimeMs += 500L
        viewModel.onTapTempo()
        assertEquals(2, viewModel.uiState.value.tapCount)

        // Advance less than 2000ms -> still counting
        advanceTimeBy(1_999L)
        runCurrent()
        assertEquals(2, viewModel.uiState.value.tapCount)

        // Reach 2000ms -> auto-resets tapCount to 0 and clears timestamps
        advanceTimeBy(1L)
        runCurrent()
        assertEquals(0, viewModel.uiState.value.tapCount)
        assertEquals(120, viewModel.uiState.value.bpm)
        assertTrue(sentMidi.isEmpty())

        // Next tap starts over at 1/4
        fakeTimeMs += 2_000L
        viewModel.onTapTempo()
        assertEquals(1, viewModel.uiState.value.tapCount)
        assertTrue(sentMidi.isEmpty())

        advanceTimeBy(RhythmViewModel.TAP_TIMEOUT_MS + 1L)
        runCurrent()
    }

    @Test
    fun testTapTempo_resetsSequenceWhenIntervalExceeds2000ms() = runTest {
        var fakeTimeMs = 0L
        val sentMidi = mutableListOf<ByteArray>()
        val viewModel = RhythmViewModel(
            midiManager = null,
            context = null,
            timeProvider = { fakeTimeMs },
            onSendMidi = { sentMidi.add(it) },
            scopeOverride = this
        )

        // 3 taps at 500ms intervals
        viewModel.onTapTempo()
        fakeTimeMs += 500L; viewModel.onTapTempo()
        fakeTimeMs += 500L; viewModel.onTapTempo()
        assertEquals(3, viewModel.uiState.value.tapCount)
        assertTrue(sentMidi.isEmpty())

        // 4th tap arrives 2001ms after the 3rd -> must reset sequence to 1/4 without changing BPM
        fakeTimeMs += 2_001L
        viewModel.onTapTempo()
        assertEquals(1, viewModel.uiState.value.tapCount)
        assertEquals(120, viewModel.uiState.value.bpm)
        assertTrue(sentMidi.isEmpty())

        // Complete 3 more taps at 400ms intervals (150 BPM)
        fakeTimeMs += 400L; viewModel.onTapTempo()
        fakeTimeMs += 400L; viewModel.onTapTempo()
        assertTrue(sentMidi.isEmpty())

        fakeTimeMs += 400L; viewModel.onTapTempo()
        assertEquals(150, viewModel.uiState.value.bpm)
        assertEquals(1, sentMidi.size)
        assertArrayEquals(YamahaSysExEncoder.setRhythmTempo(150), sentMidi[0])

        advanceTimeBy(RhythmViewModel.TAP_TIMEOUT_MS + 1L)
        runCurrent()
    }

    @Test
    fun testTapTempo_clampsCalculatedBpmTo40And240() = runTest {
        var fakeTimeMs = 1_000L
        val sentMidi = mutableListOf<ByteArray>()
        val viewModel = RhythmViewModel(
            midiManager = null,
            context = null,
            timeProvider = { fakeTimeMs },
            onSendMidi = { sentMidi.add(it) },
            scopeOverride = this
        )

        // Very fast taps (100ms = 600 BPM) -> clamped to 240 BPM
        viewModel.onTapTempo()
        fakeTimeMs += 100L; viewModel.onTapTempo()
        fakeTimeMs += 100L; viewModel.onTapTempo()
        fakeTimeMs += 100L; viewModel.onTapTempo()
        assertEquals(240, viewModel.uiState.value.bpm)

        // Reset via timeout
        advanceTimeBy(RhythmViewModel.TAP_TIMEOUT_MS + 1L)
        runCurrent()
        fakeTimeMs += 3_000L

        // Very slow taps (1900ms = ~32 BPM, still <= 2000ms) -> clamped to 40 BPM
        viewModel.onTapTempo()
        fakeTimeMs += 1_900L; viewModel.onTapTempo()
        fakeTimeMs += 1_900L; viewModel.onTapTempo()
        fakeTimeMs += 1_900L; viewModel.onTapTempo()
        assertEquals(40, viewModel.uiState.value.bpm)

        advanceTimeBy(RhythmViewModel.TAP_TIMEOUT_MS + 1L)
        runCurrent()
    }
}
