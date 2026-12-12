package com.yamahamx.editor.ui.viewmodel

import com.yamahamx.editor.data.model.MultiPartState
import com.yamahamx.editor.data.model.PerformanceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MidiInputMappingTest {

    @Test
    fun testVolumeMappingUpdatesTargetPartState() {
        val initialParts = List(16) { idx -> MultiPartState(partIndex = idx, volume = 50, receiveChannel = idx) }
        var state = PerformanceState(parts = initialParts)

        // Incoming CC 7 on channel 0 (Part 0) with value 115
        val channel = 0
        val targetPart = state.parts.firstOrNull { it.receiveChannel == channel } ?: state.parts[channel]
        val partIndex = targetPart.partIndex
        val newVol = 115.coerceIn(0, 127)

        state = state.copy(parts = state.parts.map {
            if (it.partIndex == partIndex) it.copy(volume = newVol) else it
        })

        assertEquals(115, state.parts[0].volume)
        assertEquals(50, state.parts[1].volume) // other parts untouched
    }

    @Test
    fun testPanMappingUpdatesTargetPartState() {
        val initialParts = List(16) { idx -> MultiPartState(partIndex = idx, pan = 64, receiveChannel = idx) }
        var state = PerformanceState(parts = initialParts)

        // Incoming CC 10 on channel 1 (Part 1) with value 32
        val channel = 1
        val targetPart = state.parts.firstOrNull { it.receiveChannel == channel } ?: state.parts[channel]
        val partIndex = targetPart.partIndex
        val newPan = 32.coerceIn(1, 127)

        state = state.copy(parts = state.parts.map {
            if (it.partIndex == partIndex) it.copy(pan = newPan) else it
        })

        assertEquals(64, state.parts[0].pan)
        assertEquals(32, state.parts[1].pan)
    }

    @Test
    fun testModulationMappingUpdatesTargetPartState() {
        val initialParts = List(16) { idx -> MultiPartState(partIndex = idx, modulation = 0, receiveChannel = idx) }
        var state = PerformanceState(parts = initialParts)

        // Incoming CC 1 on channel 2 (Part 2) with value 90
        val channel = 2
        val targetPart = state.parts.firstOrNull { it.receiveChannel == channel } ?: state.parts[channel]
        val partIndex = targetPart.partIndex
        val newMod = 90.coerceIn(0, 127)

        state = state.copy(parts = state.parts.map {
            if (it.partIndex == partIndex) it.copy(modulation = newMod) else it
        })

        assertEquals(90, state.parts[2].modulation)
        assertEquals(0, state.parts[0].modulation)
    }

    @Test
    fun testCustomReceiveChannelMappingResolvesCorrectPart() {
        // Part 0 listens on Ch 0, Part 1 listens on Ch 0 (Layered), Part 2 listens on Ch 4
        val parts = List(16) { idx ->
            when (idx) {
                0 -> MultiPartState(partIndex = 0, volume = 50, receiveChannel = 0)
                1 -> MultiPartState(partIndex = 1, volume = 60, receiveChannel = 0)
                2 -> MultiPartState(partIndex = 2, volume = 70, receiveChannel = 4)
                else -> MultiPartState(partIndex = idx, volume = 80, receiveChannel = idx)
            }
        }
        val state = PerformanceState(parts = parts)

        // CC arrives on channel 4 -> must resolve to Part 2
        val targetPart = state.parts.firstOrNull { it.receiveChannel == 4 }
        assertEquals(2, targetPart?.partIndex)
    }

    @Test
    fun testResolveExclusiveVolumeCcChannelPreventsCrosstalkOnSharedChannels() {
        // Part 0 (Part 1) and Part 1 (Part 2) share channel 0
        // Part 2 (Part 3) has its own channel 2
        val parts = List(16) { idx ->
            when (idx) {
                0 -> MultiPartState(partIndex = 0, receiveChannel = 0)
                1 -> MultiPartState(partIndex = 1, receiveChannel = 0)
                2 -> MultiPartState(partIndex = 2, receiveChannel = 2)
                else -> MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }

        // Shared channel 0: neither Part 0 nor Part 1 should receive CC 7 (only per-part SysEx must be used)
        val ccPart0 = PerformanceViewModel.resolveExclusiveVolumeCcChannel(0, 0, parts)
        val ccPart1 = PerformanceViewModel.resolveExclusiveVolumeCcChannel(1, 0, parts)
        org.junit.Assert.assertNull(ccPart0)
        org.junit.Assert.assertNull(ccPart1)

        // Part 2 exclusively owns channel 2: CC 7 is safe
        val ccPart2 = PerformanceViewModel.resolveExclusiveVolumeCcChannel(2, 2, parts)
        assertEquals(2, ccPart2)
    }

    @Test
    fun testResolveActiveKeyboardPartChannelsIncludesFocusedAndLayeredParts() {
        // Part 0 listens on Ch 0
        // Part 1 is not layered, listens on Ch 1
        // Part 2 (Part 3) is focused, listens on Ch 2
        // Part 3 (Part 4) is in Layer, listens on Ch 3
        val parts = List(16) { idx ->
            when (idx) {
                0 -> MultiPartState(partIndex = 0, receiveChannel = 0, isLayerSelected = false)
                1 -> MultiPartState(partIndex = 1, receiveChannel = 1, isLayerSelected = false)
                2 -> MultiPartState(partIndex = 2, receiveChannel = 2, isLayerSelected = false)
                3 -> MultiPartState(partIndex = 3, receiveChannel = 3, isLayerSelected = true)
                else -> MultiPartState(partIndex = idx, receiveChannel = idx, isLayerSelected = false)
            }
        }

        // Focused part is Part 2 (index 2)
        val activeChannels = PerformanceViewModel.resolveActiveKeyboardPartChannels(parts, focusedPartIndex = 2)

        // Must include Channel 0 (Part 0), Channel 2 (Focused Part 2), Channel 3 (Layered Part 3)
        assertTrue(activeChannels.contains(0))
        assertTrue(activeChannels.contains(2))
        assertTrue(activeChannels.contains(3))
        // Must NOT include Part 1 (Ch 1)
        org.junit.Assert.assertFalse(activeChannels.contains(1))
    }

    @Test
    fun testBuildPartVolumeDispatchMessagesNeverSendsArpSendsOrBankMsbCorruption() {
        // 4 parts layered on Ch 1 (including Part 4 = index 3 J-Pop Bell), Part 5 = exclusive Ch 5
        val parts = List(16) { idx ->
            when (idx) {
                0, 1, 2, 3 -> MultiPartState(partIndex = idx, receiveChannel = 0, isLayerSelected = idx > 0)
                else -> MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }

        // Raising Part 4 volume on shared Ch 1 Layer: ONLY 37 03 0E <vol> (no CC 7, no 37 03 00, no Arp, no Reverb/Chorus)
        val layerVolMsgs = PerformanceViewModel.buildPartVolumeDispatchMessages(
            partIndex = 3,
            targetChannel = 0,
            effectiveVol = 115,
            parts = parts
        )
        assertEquals(1, layerVolMsgs.size)
        assertEquals("PART_3_VOL", layerVolMsgs[0].first)
        org.junit.Assert.assertArrayEquals(
            com.yamahamx.editor.data.midi.YamahaSysExEncoder.setPartVolume(3, 115),
            layerVolMsgs[0].second
        )

        // Raising Part 5 volume on exclusive Ch 5: ONLY 37 04 0E <vol> + CC 07 on Ch 5
        val exclVolMsgs = PerformanceViewModel.buildPartVolumeDispatchMessages(
            partIndex = 4,
            targetChannel = 4,
            effectiveVol = 90,
            parts = parts
        )
        assertEquals(2, exclVolMsgs.size)
        assertEquals("PART_4_VOL", exclVolMsgs[0].first)
        assertEquals("PART_4_CC7", exclVolMsgs[1].first)
        org.junit.Assert.assertArrayEquals(
            com.yamahamx.editor.data.midi.YamahaSysExEncoder.setPartVolume(4, 90),
            exclVolMsgs[0].second
        )
        org.junit.Assert.assertArrayEquals(
            byteArrayOf(0xB4.toByte(), 7, 90),
            exclVolMsgs[1].second
        )
    }

    @Test
    fun testVolumeFaderNeverEmitsCc7OnCh1OrUnfocusedOffOrPart12Link() {
        // Scenario 1: Part 2 (J-Pop Bell) focused solo on Ch 1 while Part 1 was decoupled to 127 (Off)
        val focusedSoloParts = List(16) { idx ->
            when (idx) {
                0 -> MultiPartState(partIndex = 0, receiveChannel = 127)
                1 -> MultiPartState(partIndex = 1, receiveChannel = 0)
                else -> MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }
        // Moving Part 2 (J-Pop) volume on Ch 1 MUST NOT send CC 07 on Ch 1 (only SysEx 37 01 0E)
        val jpopFocusedMsgs = PerformanceViewModel.buildPartVolumeDispatchMessages(
            partIndex = 1,
            targetChannel = 0,
            effectiveVol = 120,
            parts = focusedSoloParts
        )
        assertEquals(1, jpopFocusedMsgs.size)
        assertEquals("PART_1_VOL", jpopFocusedMsgs[0].first)

        // Moving unfocused Part 1 (rxCh = 127 Off) volume MUST NOT fall back to Ch 1 CC 07
        val part1OffMsgs = PerformanceViewModel.buildPartVolumeDispatchMessages(
            partIndex = 0,
            targetChannel = 127,
            effectiveVol = 100,
            parts = focusedSoloParts
        )
        assertEquals(1, part1OffMsgs.size)
        assertEquals("PART_0_VOL", part1OffMsgs[0].first)

        // Scenario 2: Top-bar Part 1-2 Link ON (P1 on Ch 1, P2 on Ch 2 linked in hardware)
        val linkedParts = List(16) { idx -> MultiPartState(partIndex = idx, receiveChannel = idx) }
        val p1LinkedMsgs = PerformanceViewModel.buildPartVolumeDispatchMessages(
            partIndex = 0,
            targetChannel = 0,
            effectiveVol = 110,
            parts = linkedParts,
            part12Link = true
        )
        val p2LinkedMsgs = PerformanceViewModel.buildPartVolumeDispatchMessages(
            partIndex = 1,
            targetChannel = 1,
            effectiveVol = 105,
            parts = linkedParts,
            part12Link = true
        )
        assertEquals(1, p1LinkedMsgs.size)
        assertEquals("PART_0_VOL", p1LinkedMsgs[0].first)
        assertEquals(1, p2LinkedMsgs.size)
        assertEquals("PART_1_VOL", p2LinkedMsgs[0].first)
    }
}
