package com.yamahamx.editor.data.midi

import com.yamahamx.editor.data.model.MultiCommonState
import com.yamahamx.editor.data.model.MultiPartState
import com.yamahamx.editor.data.model.PerformanceState
import com.yamahamx.editor.data.model.YamahaVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YamahaMxSysExStorageTest {

    @Test
    fun testCalculateYamahaChecksum_KnownVycroSequences() {
        // From Vycro MX Dump Request: 00 3E 37 00 00 -> Checksum 0x0B
        val block1 = byteArrayOf(0x00.toByte(), 0x3E.toByte(), 0x37.toByte(), 0x00.toByte(), 0x00.toByte())
        val cs1 = YamahaMxSysExStorage.calculateYamahaChecksum(block1)
        assertEquals(0x0B.toByte(), cs1)

        // From Vycro MX Current Performance Dump: 00 00 0E 5F 00 -> Checksum 0x13
        val block2 = byteArrayOf(0x00.toByte(), 0x00.toByte(), 0x0E.toByte(), 0x5F.toByte(), 0x00.toByte())
        val cs2 = YamahaMxSysExStorage.calculateYamahaChecksum(block2)
        assertEquals(0x13.toByte(), cs2)
    }

    @Test
    fun testCalculateYamahaChecksum_MathematicalProperty() {
        // Yamaha checksum rule: (sum(bytes & 0x7F) + checksum) & 0x7F == 0
        val testArrays = listOf(
            byteArrayOf(0x00),
            byteArrayOf(0x01),
            byteArrayOf(0x7F.toByte()),
            byteArrayOf(0x10, 0x20, 0x30, 0x40),
            byteArrayOf(0x08, 0x7F.toByte(), 0x10, 0x64.toByte(), 0x3E.toByte(), 0x25.toByte()),
            ByteArray(62) { (it * 7 % 128).toByte() }
        )

        for (arr in testArrays) {
            val cs = YamahaMxSysExStorage.calculateYamahaChecksum(arr)
            var sum = 0
            for (b in arr) {
                sum += (b.toInt() and 0x7F)
            }
            val total = (sum + cs.toInt()) and 0x7F
            assertEquals("Checksum failed to zero-out lower 7 bits for array", 0, total)
        }
    }

    @Test
    fun testCalculateYamahaChecksum_BoundaryValues() {
        // Sum & 0x7F == 0 -> Checksum = 0
        val zeroSum = byteArrayOf(0x00.toByte(), 0x80.toByte())
        assertEquals(0x00.toByte(), YamahaMxSysExStorage.calculateYamahaChecksum(zeroSum))

        // Sum & 0x7F == 1 -> Checksum = 127 (0x7F)
        val oneSum = byteArrayOf(0x01.toByte())
        assertEquals(0x7F.toByte(), YamahaMxSysExStorage.calculateYamahaChecksum(oneSum))

        // Sum & 0x7F == 127 -> Checksum = 1 (0x01)
        val max7BitSum = byteArrayOf(0x7F.toByte())
        assertEquals(0x01.toByte(), YamahaMxSysExStorage.calculateYamahaChecksum(max7BitSum))
    }

    @Test
    fun testSanitizeMxPerformanceName_AccentsAndDiacritics() {
        // Strips accents while preserving letters
        val sanitized = YamahaMxSysExStorage.sanitizeMxPerformanceName("Órgão Rock")
        assertEquals("Orgao Rock", sanitized)
        assertEquals(10, sanitized.length)
    }

    @Test
    fun testSanitizeMxPerformanceName_TruncationTo10Chars() {
        val longName = "Concert Grand Piano 2026"
        val sanitized = YamahaMxSysExStorage.sanitizeMxPerformanceName(longName)
        assertEquals("Concert Gr", sanitized)
        assertEquals(10, sanitized.length)
    }

    @Test
    fun testSanitizeMxPerformanceName_PaddingTo10Chars() {
        val shortName = "Jazz Org"
        val sanitized = YamahaMxSysExStorage.sanitizeMxPerformanceName(shortName)
        assertEquals("Jazz Org  ", sanitized)
        assertEquals(10, sanitized.length)
    }

    @Test
    fun testSanitizeMxPerformanceName_BlankOrEmpty() {
        val blank = YamahaMxSysExStorage.sanitizeMxPerformanceName("   ")
        assertEquals("USER PERF ", blank)
        assertEquals(10, blank.length)
    }

    @Test
    fun testPerformanceNameToAsciiBytes_ValidAsciiRange() {
        val bytes = YamahaMxSysExStorage.performanceNameToAsciiBytes("Eléctrico!")
        assertEquals(10, bytes.size)
        for (b in bytes) {
            val code = b.toInt() and 0xFF
            assertTrue("Byte out of printable ASCII: $code", code in 32..126)
        }
    }

    @Test
    fun testBuildFullPerformanceEditBufferMessages_GeneratesExpectedSequence() {
        val parts = (0..15).map { MultiPartState(partIndex = it) }
        val state = PerformanceState(parts = parts, common = MultiCommonState(performanceName = "Praise St"))

        val messages = YamahaMxSysExStorage.buildFullPerformanceEditBufferMessages(state, "Praise St")

        // In Mode A, we send 20 name SysEx messages (10 for 0x30, 10 for 0x36) + standard performance sync + Arp/Hold/Sustain cleanup.
        assertTrue("Message count should be between 250 and 650, was: ${messages.size}", messages.size in 250..650)

        // Verify all messages are non-empty
        for (msg in messages) {
            assertTrue("Message cannot be empty", msg.isNotEmpty())
        }
    }

    @Test
    fun testBuildFullPerformanceEditBufferMessages_NoPortamentoMessages() {
        val parts = (0..15).map { MultiPartState(partIndex = it) }
        val state = PerformanceState(parts = parts, common = MultiCommonState(performanceName = "Lead Synth"))

        val messages = YamahaMxSysExStorage.buildFullPerformanceEditBufferMessages(state, "Lead Synth")

        for (msg in messages) {
            // Check Control Change messages (0xB0..0xBF)
            val status = msg[0].toInt() and 0xFF
            if (status in 0xB0..0xBF && msg.size >= 3) {
                val ccNumber = msg[1].toInt() and 0x7F
                // Must NOT send CC 65 (Portamento Switch) or CC 5 (Portamento Time)
                assertTrue("Must not transmit CC 65 (Portamento Switch)", ccNumber != 65)
                assertTrue("Must not transmit CC 5 (Portamento Time)", ccNumber != 5)
            }

            // Check SysEx messages (F0 43 10 7F 17 37 [part] [elem] [val] F7)
            if (status == 0xF0 && msg.size >= 9) {
                // Address High: msg[5], Address Mid: msg[6], Address Low: msg[7]
                val addrHigh = msg[5].toInt() and 0xFF
                val addrLow = msg[7].toInt() and 0xFF
                if (addrHigh == 0x37) {
                    // ADDR_LOW_PART_PORTAMENTO_SWITCH is 0x18
                    assertTrue("Must not transmit SysEx Portamento Switch (0x37 [part] 0x18)", addrLow != 0x18)
                }
            }
        }
    }

    @Test
    fun testBuildStandardPerformanceSyncMessages_NoPortamentoMessages() {
        val parts = (0..15).map { MultiPartState(partIndex = it) }
        val state = PerformanceState(parts = parts, common = MultiCommonState(performanceName = "Clean Perf"))

        val messages = YamahaMxSysExStorage.buildStandardPerformanceSyncMessages(state)

        for (msg in messages) {
            val status = msg[0].toInt() and 0xFF
            if (status in 0xB0..0xBF && msg.size >= 3) {
                val ccNumber = msg[1].toInt() and 0x7F
                assertTrue("Standard sync must not transmit CC 65", ccNumber != 65)
                assertTrue("Standard sync must not transmit CC 5", ccNumber != 5)
            }

            if (status == 0xF0 && msg.size >= 9) {
                val addrHigh = msg[5].toInt() and 0xFF
                val addrLow = msg[7].toInt() and 0xFF
                if (addrHigh == 0x37) {
                    assertTrue("Standard sync must not transmit SysEx 0x18", addrLow != 0x18)
                }
            }
        }
    }

    @Test
    fun testOrganRotaryPreservedInEditBufferSync() {
        val organVoice = YamahaVoice(90, "16+8+5&1/3", "ORG", "TnWhl", 63, 0, 81)
        val pianoVoice = YamahaVoice(1, "ConcertGrand", "AP", "A.Piano", 63, 0, 0)
        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> MultiPartState(
                    partIndex = 0,
                    voice = pianoVoice,
                    isCompressorEnabled = false,
                    isModulationEnabled = true
                )
                1 -> MultiPartState(
                    partIndex = 1,
                    voice = organVoice,
                    receiveChannel = 0,
                    isLayerSelected = true,
                    isCompressorEnabled = false,
                    isModulationEnabled = true,
                    modulation = 127 // Rotary FAST
                )
                else -> MultiPartState(partIndex = idx, voice = pianoVoice, isCompressorEnabled = false)
            }
        }
        val state = PerformanceState(parts = parts, common = MultiCommonState(performanceName = "Organ Live"))
        val messages = YamahaMxSysExStorage.buildFullPerformanceEditBufferMessages(state, "Organ Live")

        // 1. Must NEVER write to 0x37 <pp> 0x10 (removed 2-byte Detune that clobbered 0x11 InsSw)
        assertFalse(
            "Must NOT transmit SysEx 0x37 <pp> 0x10 (clobbers Dry Level / 0x11 InsSw)",
            messages.any {
                it.size >= 9 &&
                    it[0] == 0xF0.toByte() &&
                    it[5] == 0x37.toByte() &&
                    it[7] == 0x10.toByte()
            }
        )

        // 2. Must NEVER force InsSw OFF (37 01 11 00 or 37 01 42 00) on the Organ part
        assertFalse(
            "Must NOT force Organ Part 2 InsSw (0x11) OFF",
            messages.any {
                it.contentEquals(
                    YamahaSysExEncoder.buildParamChange(0x37, 0x01, 0x11, 0x00)
                )
            }
        )
        assertFalse(
            "Must NOT force Organ Part 2 InsSw Alt (0x42) OFF",
            messages.any {
                it.contentEquals(
                    YamahaSysExEncoder.buildParamChange(0x37, 0x01, 0x42, 0x00)
                )
            }
        )

        // 3. Organ Part 2 MUST have InsSw ON (37 01 11 01) WITHOUT overwriting its Voice Insertion Type with Compressor
        assertTrue(
            "Organ Part 2 must have InsSw ON (37 01 11 01)",
            messages.any { it.contentEquals(YamahaSysExEncoder.buildParamChange(0x37, 0x01, 0x11, 0x01)) }
        )
        assertFalse(
            "Must NOT overwrite Organ Voice Insert Eff Type with VCM Compressor when isCompressorEnabled == false",
            messages.any {
                it.size >= 10 &&
                    it[0] == 0xF0.toByte() &&
                    it[5] == 0x40.toByte() &&
                    it[6] == 0x03.toByte() &&
                    it[7] == 0x00.toByte()
            }
        )

        // 4. Multi Common Insertion Part Switch (36 00 4C) MUST have Organ Part 2 bit (bit 1 of byte 4) SET
        val commonInsMsg = messages.lastOrNull {
            it.size == 13 &&
                it[0] == 0xF0.toByte() &&
                it[5] == 0x36.toByte() &&
                it[6] == 0x00.toByte() &&
                it[7] == 0x4C.toByte()
        }
        assertTrue("Multi Common Insertion Part Switch (36 00 4C) must be present", commonInsMsg != null)
        val byte4 = commonInsMsg!![11].toInt() and 0x7F
        assertTrue("Organ Part 2 bit (bit 1) must be SET in 36 00 4C", (byte4 and (1 shl 1)) != 0)

        // 5. Part Receive Modulation Switch (37 01 38 01) MUST be ON for Organ Part 2
        assertTrue(
            "Organ Part 2 Receive Modulation Switch (37 01 38 01) must be ON",
            messages.any { it.contentEquals(YamahaSysExEncoder.setPartModulationReceiveSwitch(1, true)) }
        )

        // 6. Active Modulation CC 1 = 127 on Ch 0 must be restored and NO CC 121 (Reset All Controllers) sent
        assertTrue(
            "Active Organ Modulation CC 1 = 127 must be restored on rxCh 0",
            messages.any { it.contentEquals(YamahaSysExEncoder.createControlChangeMessage(0, 1, 127)) }
        )
        assertFalse(
            "Edit Buffer sync must NOT send CC 121 (would reset Organ Modulation/Rotary)",
            messages.any { it.size == 3 && (it[0].toInt() and 0xF0) == 0xB0 && (it[1].toInt() and 0x7F) == 121 }
        )
    }

    @Test
    fun testEditBufferCleanStateBeforeStore_NoStuckArpHoldOrSustainOrRelease() {
        val bellVoice = YamahaVoice(62, "Bell DX", "KB", "FM", 63, 0, 49)
        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> MultiPartState(partIndex = 0, voice = bellVoice, receiveChannel = 0, release = 64)
                1 -> MultiPartState(partIndex = 1, voice = bellVoice, receiveChannel = 0, isLayerSelected = true, release = 64)
                15 -> MultiPartState(partIndex = 15, voice = bellVoice, receiveChannel = 127, release = 64) // Off
                else -> MultiPartState(partIndex = idx, receiveChannel = idx, release = 64)
            }
        }
        val state = PerformanceState(parts = parts, common = MultiCommonState(performanceName = "Clean Bell"))
        val messages = YamahaMxSysExStorage.buildFullPerformanceEditBufferMessages(state, "Clean Bell")

        // Find index of the LAST Voice Program Change SysEx (0x37 <pp> 0x03)
        val lastVoiceChangeIdx = messages.indexOfLast {
            it.size == 10 &&
                it[0] == 0xF0.toByte() &&
                it[5] == 0x37.toByte() &&
                it[7] == YamahaSysExEncoder.ADDR_LOW_PART_PROGRAM_NUMBER
        }
        assertTrue("Voice Change messages must be present", lastVoiceChangeIdx >= 0)

        // 1. Common Arp Switch OFF (30 00 14 00) & Common Arp Hold OFF (30 00 15 01) MUST occur AFTER all Voice Changes
        val commonArpOffIdx = messages.indexOfLast { it.contentEquals(YamahaSysExEncoder.setCommonArpSwitch(false)) }
        val commonArpHoldOffIdx = messages.indexOfLast {
            it.contentEquals(YamahaSysExEncoder.setCommonArpHold(YamahaSysExEncoder.ARP_HOLD_OFF))
        }
        assertTrue("Common Arp Switch OFF must be sent AFTER all Voice Changes", commonArpOffIdx > lastVoiceChangeIdx)
        assertTrue("Common Arp Hold OFF must be sent AFTER all Voice Changes", commonArpHoldOffIdx > lastVoiceChangeIdx)

        // 2. All melodic Parts (0..15 excluding Drum Part 10 = index 9) MUST have Arp Switch OFF & Arp Hold OFF AFTER Voice Changes
        for (p in 0..15) {
            if (p == 9) {
                assertFalse(
                    "Drum Part 10 must NOT have Arp Switch forced OFF",
                    messages.any { it.contentEquals(YamahaSysExEncoder.setPartArpSwitch(9, false)) }
                )
            } else {
                val partArpOffIdx = messages.indexOfLast { it.contentEquals(YamahaSysExEncoder.setPartArpSwitch(p, false)) }
                val partHoldOffIdx = messages.indexOfLast {
                    it.contentEquals(YamahaSysExEncoder.setPartArpHold(p, YamahaSysExEncoder.ARP_HOLD_OFF))
                }
                assertTrue("Part ${p + 1} Arp Switch OFF must appear AFTER Voice Changes", partArpOffIdx > lastVoiceChangeIdx)
                assertTrue("Part ${p + 1} Arp Hold OFF must appear AFTER Voice Changes", partHoldOffIdx > lastVoiceChangeIdx)
            }
        }

        // 3. Clean Sustain (CC 64 = 0), Sostenuto (CC 66 = 0), All Notes Off (CC 123 = 0) & neutral Release (CC 72 = 64) AFTER Voice Changes
        for (ch in 0..15) {
            assertTrue(
                "CC 64 = 0 must be sent on ch $ch after Voice Changes",
                messages.indexOfLast { it.contentEquals(YamahaSysExEncoder.createControlChangeMessage(ch, 64, 0)) } > lastVoiceChangeIdx
            )
            assertTrue(
                "CC 66 = 0 must be sent on ch $ch after Voice Changes",
                messages.indexOfLast { it.contentEquals(YamahaSysExEncoder.createControlChangeMessage(ch, 66, 0)) } > lastVoiceChangeIdx
            )
            assertTrue(
                "CC 123 = 0 must be sent on ch $ch after Voice Changes",
                messages.indexOfLast { it.contentEquals(YamahaSysExEncoder.createControlChangeMessage(ch, 123, 0)) } > lastVoiceChangeIdx
            )
            assertTrue(
                "Neutral CC 72 = 64 must be sent on unedited ch $ch after Voice Changes",
                messages.indexOfLast { it.contentEquals(YamahaSysExEncoder.createControlChangeMessage(ch, 72, 64)) } > lastVoiceChangeIdx
            )
        }

        // 4. AEG Release SysEx = neutral 64 (0x40) written to Edit Buffer for Bell parts
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartAegRelease(0, 64)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartAegRelease(1, 64)) })

        // 5. Disabled Part 16 (rxCh = 127) has Receive Sustain OFF, active Bell Parts 1 & 2 have Receive Sustain ON
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartSustainReceiveSwitch(0, true)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartSustainReceiveSwitch(1, true)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartSustainReceiveSwitch(15, false)) })
    }
}
