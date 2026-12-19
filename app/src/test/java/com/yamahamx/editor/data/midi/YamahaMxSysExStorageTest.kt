package com.yamahamx.editor.data.midi

import com.yamahamx.editor.data.model.AssignKnobTarget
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

        // In Mode A, we send 20 name SysEx messages (10 for 0x30, 10 for 0x36) + standard performance sync + Receive Switches/Knob cleanup + Arp/Hold/Sustain cleanup.
        assertTrue("Message count should be between 250 and 750, was: ${messages.size}", messages.size in 250..750)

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

    @Test
    fun testAssign1And2LayerVolumeIsolationAndEditBufferCleanupBeforeStore() {
        val piano = YamahaVoice(1, "CncrtGrand", "AP", "A.Piano", 63, 0, 0)
        val strings = YamahaVoice(100, "Real Strings", "STR", "Ens", 63, 1, 10)
        val pad = YamahaVoice(200, "Warm Pad", "PAD", "Syn", 63, 2, 20)
        val brass = YamahaVoice(300, "Power Brass", "BRS", "Ens", 63, 3, 30)

        // All 4 parts layered on Ch 1 (receiveChannel = 0)
        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> MultiPartState(partIndex = 0, voice = piano, receiveChannel = 0, isLayerSelected = false)
                1 -> MultiPartState(partIndex = 1, voice = strings, receiveChannel = 0, isLayerSelected = true)
                2 -> MultiPartState(partIndex = 2, voice = pad, receiveChannel = 0, isLayerSelected = true)
                3 -> MultiPartState(partIndex = 3, voice = brass, receiveChannel = 0, isLayerSelected = true)
                else -> MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }
        val common = MultiCommonState(
            performanceName = "4LayerLive",
            assign1Target = AssignKnobTarget.PART_3_VOLUME,
            assign2Target = AssignKnobTarget.PART_4_VOLUME
        )
        val state = PerformanceState(parts = parts, common = common)
        val messages = YamahaMxSysExStorage.buildFullPerformanceEditBufferMessages(state, "4LayerLive")

        // 1. Clean Multi Common Pan=64, Assign1/2=64, Volume=127 & System Assign CC 16/17
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setSystemAssign1ControlNumber(16)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setSystemAssign2ControlNumber(17)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setMultiCommonPan(64)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setMultiCommonAssignKnob1(64)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setMultiCommonAssignKnob2(64)) })

        // 2. Receive Switch 1 (37 pp 1F = 0x7C) enabled for all 4 parts so P4 is NEVER locked/stuck
        for (p in 0..3) {
            assertTrue(
                "Part ${p + 1} must have Receive Switch 1 = 0x7C (CC enabled)",
                messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch1(p)) }
            )
        }

        // 3. Receive Switch 2 (37 pp 20): secondary shared Ch 1 layers (P2, P3, P4) have Receive Pan OFF (no Pan bleed);
        //    P3 & P4 (targeted by Assign 1 & 2) also have Receive Vol/Exp OFF so CC 7/11 does not fight with Assign 1/2
        assertTrue(
            "P1 (Ch 1 primary) keeps Pan ON, Vol/Exp OFF -> 0x6E",
            messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch2(0, rcvVolExp = false, rcvPan = true, rcvSustain = true, rcvModulation = true)) }
        )
        assertTrue(
            "P2 (Ch 1 Layer Strings) has Vol/Exp ON (Expression pedal), Pan OFF -> 0x6D",
            messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch2(1, rcvVolExp = true, rcvPan = false, rcvSustain = true, rcvModulation = true)) }
        )
        assertTrue(
            "P3 (Ch 1 Layer targeted by Assign 1) has Vol/Exp OFF and Pan OFF -> 0x6C",
            messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch2(2, rcvVolExp = false, rcvPan = false, rcvSustain = true, rcvModulation = true)) }
        )
        assertTrue(
            "P4 (Ch 1 Layer targeted by Assign 2) has Vol/Exp OFF and Pan OFF -> 0x6C",
            messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch2(3, rcvVolExp = false, rcvPan = false, rcvSustain = true, rcvModulation = true)) }
        )

        // 4. Receive Switch 3 (37 pp 21): STRICT AKN1/AKN2 isolation!
        //    ONLY Part 3 has AKN1=ON (0x6F); ONLY Part 4 has AKN2=ON (0x77); P1 & P2 have BOTH OFF (0x67)
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch3(0, rcvAkn1 = false, rcvAkn2 = false)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch3(1, rcvAkn1 = false, rcvAkn2 = false)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch3(2, rcvAkn1 = true, rcvAkn2 = false)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch3(3, rcvAkn1 = false, rcvAkn2 = true)) })

        // 5. [STORE]-persistent Multi Part Receive Switches (37 pp 1F/20/21) & neutral 37 pp 3C/3D
        //    AND Mixing Voice Controller Sets (40 06 xx) MUST ALL be written AFTER the last Voice Change
        val lastVoiceChangeIdx = messages.indexOfLast {
            it.size == 10 && it[0] == 0xF0.toByte() && it[5] == 0x37.toByte() && it[7] == YamahaSysExEncoder.ADDR_LOW_PART_PROGRAM_NUMBER
        }
        val p3Rcv3Idx = messages.indexOfLast {
            it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch3(2, rcvAkn1 = true, rcvAkn2 = false))
        }
        val p4Rcv3Idx = messages.indexOfLast {
            it.contentEquals(YamahaSysExEncoder.setPartReceiveSwitch3(3, rcvAkn1 = false, rcvAkn2 = true))
        }
        assertTrue("Part 3 37 02 21 (AKN1 ON) must be written AFTER all Voice Changes", p3Rcv3Idx > lastVoiceChangeIdx)
        assertTrue("Part 4 37 03 21 (AKN2 ON) must be written AFTER all Voice Changes", p4Rcv3Idx > lastVoiceChangeIdx)

        val p3SelectIdx = messages.indexOfLast {
            it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x0D, 0x00, 0x00, 0x02, 0xF7.toByte()))
        }
        val p4SelectIdx = messages.indexOfLast {
            it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x0D, 0x00, 0x00, 0x03, 0xF7.toByte()))
        }
        assertTrue("Part 3 Assign 1 Controller Set must be applied AFTER Voice Changes", p3SelectIdx > lastVoiceChangeIdx)
        assertTrue("Part 4 Assign 2 Controller Set must be applied AFTER Voice Changes", p4SelectIdx > lastVoiceChangeIdx)
        assertTrue(
            "Controller Set 4 Dest = Volume (00 41) must be present",
            messages.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0E, 0x00, 0x41, 0xF7.toByte())) }
        )
        assertTrue(
            "Controller Set 5 Dest = Volume (00 41) must be present",
            messages.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x12, 0x00, 0x41, 0xF7.toByte())) }
        )

        // 6. Must NEVER emit legacy bogus 37 <pp> 00 00 <vol> (corrupted Part Mode / Bank Select MSB 37 <pp> 01)
        assertFalse(
            "Edit Buffer sync must NEVER write to 37 <pp> 00 (clobbers Bank Select MSB)",
            messages.any { it.size >= 10 && it[0] == 0xF0.toByte() && it[5] == 0x37.toByte() && it[7] == 0x00.toByte() }
        )
    }

    @Test
    fun testLayerCh1ControlledReverbAndChorusSendsAndCleanVolumeSysEx() {
        val jpopBell = YamahaVoice(845, "J-Pop", "CP", "Bell", 63, 1, 22)
        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> MultiPartState(
                    partIndex = 0, receiveChannel = 0, reverbSend = 40, chorusSend = 32,
                    hasCustomReverbSend = false, hasCustomChorusSend = false
                )
                1 -> MultiPartState(
                    partIndex = 1, receiveChannel = 0, isLayerSelected = true, reverbSend = 48, chorusSend = 30,
                    hasCustomReverbSend = true, hasCustomChorusSend = true
                )
                3 -> MultiPartState(
                    partIndex = 3, voice = jpopBell, receiveChannel = 0, isLayerSelected = true,
                    volume = 110, reverbSend = 64, chorusSend = 50,
                    hasCustomReverbSend = false, hasCustomChorusSend = false
                )
                else -> MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }
        val state = PerformanceState(parts = parts, common = MultiCommonState(performanceName = "JPopLayer"))
        val messages = YamahaMxSysExStorage.buildStandardPerformanceSyncMessages(state)

        // Unedited Ch 1 Layer Part 4 (J-Pop Bell) must have Reverb clamped to 24 (0x18) & Chorus to 16 (0x10)
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartReverbSend(3, 24)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartChorusSend(3, 16)) })

        // Manually adjusted Ch 1 Layer Part 2 preserves explicit Reverb 48 & Chorus 30
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartReverbSend(1, 48)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartChorusSend(1, 30)) })

        // Part 4 volume sent strictly via 37 03 0E <110> and NEVER via 37 03 00 00 <110>
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartVolume(3, 110)) })
        assertFalse(
            "Must NOT write 37 <pp> 00 during sync",
            messages.any { it.size >= 10 && it[0] == 0xF0.toByte() && it[5] == 0x37.toByte() && it[7] == 0x00.toByte() }
        )

        // Must NEVER emit CC 07 on Ch 1 (0xB0 0x07 xx) nor broadcast Program Change on Ch 1 (0xC0 xx) when Ch 1 is layered
        assertFalse(
            "Must NOT emit CC 07 on Ch 1 (0xB0 0x07)",
            messages.any { it.size == 3 && it[0] == 0xB0.toByte() && it[1] == 0x07.toByte() }
        )
        assertFalse(
            "Must NOT broadcast Channel Program Change (0xC0) on shared Ch 1 Layer",
            messages.any { it.size == 2 && it[0] == 0xC0.toByte() }
        )
    }

    @Test
    fun testAssignUserVoicePlanAndAutomaticRedirectionToMsb63Lsb8() {
        val piano = YamahaVoice(1, "CncrtGrand", "AP", "A.Piano", 63, 0, 0)
        val strings = YamahaVoice(100, "Real Strings", "STR", "Ens", 63, 1, 10)
        val pad = YamahaVoice(200, "Warm Pad", "PAD", "Syn", 63, 2, 20)
        val jpopBell = YamahaVoice(845, "J-Pop", "CP", "Bell", 63, 1, 22)

        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> MultiPartState(partIndex = 0, voice = piano, receiveChannel = 0)
                1 -> MultiPartState(partIndex = 1, voice = strings, receiveChannel = 0, isLayerSelected = true)
                2 -> MultiPartState(partIndex = 2, voice = pad, receiveChannel = 0, isLayerSelected = true)
                3 -> MultiPartState(partIndex = 3, voice = jpopBell, receiveChannel = 0, isLayerSelected = true)
                else -> MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }
        val state = PerformanceState(
            parts = parts,
            common = MultiCommonState(
                performanceName = "Worship4L",
                assign1Target = AssignKnobTarget.PART_3_VOLUME,
                assign2Target = AssignKnobTarget.PART_4_VOLUME
            )
        )

        // 1. Resolve default plan: P3 -> U001 (slot 0), P4 -> U002 (slot 1)
        val defaultPlan = YamahaMxSysExStorage.resolveMappedAssignParts(state)
        assertEquals(2, defaultPlan.size)
        assertEquals(2, defaultPlan[0].partIndex)
        assertEquals(0, defaultPlan[0].destinationSlotIndex)
        assertEquals("U001", defaultPlan[0].slotLabel)
        assertTrue(defaultPlan[0].assign1Mapped)
        assertFalse(defaultPlan[0].assign2Mapped)

        assertEquals(3, defaultPlan[1].partIndex)
        assertEquals(1, defaultPlan[1].destinationSlotIndex)
        assertEquals("U002", defaultPlan[1].slotLabel)
        assertFalse(defaultPlan[1].assign1Mapped)
        assertTrue(defaultPlan[1].assign2Mapped)

        // 2. Choose custom User Voice slots: P3 -> U015 (index 14), P4 -> U128 (index 127)
        val customPlan = YamahaMxSysExStorage.resolveMappedAssignParts(
            state = state,
            slotAssignments = mapOf(2 to 14, 3 to 127),
            customNames = mapOf(2 to "WarmPad A1", 3 to "JPop Bell2")
        )
        assertEquals("U015", customPlan[0].slotLabel)
        assertEquals("U128", customPlan[1].slotLabel)

        // 3. Prepare Mixing Voices SysEx includes both Controller Set 4 (P3) and Controller Set 5 (P4)
        val prepMsgs = YamahaMxSysExStorage.buildPrepareAssignUserVoicesMessages(state, customPlan)
        assertTrue(prepMsgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x0D, 0x00, 0x00, 0x02, 0xF7.toByte())) })
        assertTrue(prepMsgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0E, 0x00, 0x41, 0xF7.toByte())) })
        assertTrue(prepMsgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x0D, 0x00, 0x00, 0x03, 0xF7.toByte())) })
        assertTrue(prepMsgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x12, 0x00, 0x41, 0xF7.toByte())) })

        // 4. Automatically redirect Performance parts to User Voice (MSB 63, LSB 8, PC 14 / 127)
        val redirected = YamahaMxSysExStorage.redirectPerformancePartsToUserVoices(state, customPlan)
        // P1 & P2 untouched
        assertEquals(63, redirected.parts[0].voice.msb)
        assertEquals(0, redirected.parts[0].voice.lsb)
        assertEquals(1, redirected.parts[1].voice.lsb)
        // P3 -> User Voice U015 (MSB 63, LSB 8, PC 14)
        assertEquals(63, redirected.parts[2].voice.msb)
        assertEquals(8, redirected.parts[2].voice.lsb)
        assertEquals(14, redirected.parts[2].voice.programChange)
        assertEquals("USR", redirected.parts[2].voice.category)
        assertEquals("US015", redirected.parts[2].voice.subCategory)
        // P4 -> User Voice U128 (MSB 63, LSB 8, PC 127)
        assertEquals(63, redirected.parts[3].voice.msb)
        assertEquals(8, redirected.parts[3].voice.lsb)
        assertEquals(127, redirected.parts[3].voice.programChange)
        assertEquals("US128", redirected.parts[3].voice.subCategory)

        // 5. Final Performance Edit Buffer sync transmits MSB 63, LSB 8, PC 14/127 for P3 & P4
        val perfMsgs = YamahaMxSysExStorage.buildFullPerformanceEditBufferMessages(redirected, "Worship4L")
        assertTrue(perfMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartBankMSB(2, 63)) })
        assertTrue(perfMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartBankLSB(2, 8)) })
        assertTrue(perfMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartProgramNumber(2, 14)) })
        assertTrue(perfMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartBankMSB(3, 63)) })
        assertTrue(perfMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartBankLSB(3, 8)) })
        assertTrue(perfMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartProgramNumber(3, 127)) })
    }

    @Test
    fun testAssignUserVoicePlanMergesSamePartMappedToBothKnobs() {
        val parts = (0..15).map { MultiPartState(partIndex = it, receiveChannel = it) }
        val state = PerformanceState(
            parts = parts,
            common = MultiCommonState(
                assign1Target = AssignKnobTarget.PART_2_VOLUME,
                assign2Target = AssignKnobTarget.PART_2_VOLUME
            )
        )
        val plan = YamahaMxSysExStorage.resolveMappedAssignParts(state)
        assertEquals(1, plan.size)
        assertEquals(1, plan[0].partIndex)
        assertTrue(plan[0].assign1Mapped)
        assertTrue(plan[0].assign2Mapped)
        assertEquals("Assign 1 + Assign 2", plan[0].knobsLabel)
    }

    @Test
    fun testExpressionPedalIsolatedOnPart2AndJPopLayerCleanBeforeStore() {
        val piano = YamahaVoice(1, "CncrtGrand", "AP", "A.Piano", 63, 0, 0)
        val strings = YamahaVoice(100, "Real Strings", "STR", "Ens", 63, 1, 10)
        val organ = YamahaVoice(90, "16+8+5&1/3", "ORG", "TnWhl", 63, 0, 81)
        val jpopBell = YamahaVoice(845, "J-Pop", "CP", "Bell", 63, 1, 22)

        // Tester standard layout on Ch 1 (Layer):
        // P1 = Piano fixed, P2 = Strings on Expression Pedal (with custom long Release 92),
        // P3 = Organ (Rotary MW ON) on Assign 1, P4 = J-Pop Bell on Assign 2 (neutral Release 64)
        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> MultiPartState(partIndex = 0, voice = piano, receiveChannel = 0, isModulationEnabled = true)
                1 -> MultiPartState(partIndex = 1, voice = strings, receiveChannel = 0, isLayerSelected = true, release = 92, isModulationEnabled = true)
                2 -> MultiPartState(partIndex = 2, voice = organ, receiveChannel = 0, isLayerSelected = true, isModulationEnabled = true)
                3 -> MultiPartState(partIndex = 3, voice = jpopBell, receiveChannel = 0, isLayerSelected = true, release = 64, isModulationEnabled = true)
                else -> MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }
        val state = PerformanceState(
            parts = parts,
            common = MultiCommonState(
                performanceName = "WorshipMX",
                assign1Target = AssignKnobTarget.PART_3_VOLUME,
                assign2Target = AssignKnobTarget.PART_4_VOLUME,
                expressionPedalTarget = AssignKnobTarget.PART_2_VOLUME
            )
        )

        val messages = YamahaMxSysExStorage.buildFullPerformanceEditBufferMessages(state, "WorshipMX")
        val lastVoiceChangeIdx = messages.indexOfLast {
            it.size == 10 && it[0] == 0xF0.toByte() && it[5] == 0x37.toByte() && it[7] == YamahaSysExEncoder.ADDR_LOW_PART_PROGRAM_NUMBER
        }

        // 1. 37 pp 20 bitmask isolated strictly to Part 2 (FC1 bit 5 & Vol/Exp bit 0 ON only on P2), AFTER all Voice Changes
        val p1Rcv2 = YamahaSysExEncoder.setPartReceiveSwitch2(0, rcvVolExp = false, rcvPan = true, rcvSustain = true, rcvModulation = true, rcvFc1 = false) // 0x4E
        val p2Rcv2 = YamahaSysExEncoder.setPartReceiveSwitch2(1, rcvVolExp = true, rcvPan = false, rcvSustain = true, rcvModulation = true, rcvFc1 = true)  // 0x6D
        val p3Rcv2 = YamahaSysExEncoder.setPartReceiveSwitch2(2, rcvVolExp = false, rcvPan = false, rcvSustain = true, rcvModulation = true, rcvFc1 = false) // 0x4C (Organ MW ON!)
        val p4Rcv2 = YamahaSysExEncoder.setPartReceiveSwitch2(3, rcvVolExp = false, rcvPan = false, rcvSustain = true, rcvModulation = true, rcvFc1 = false) // 0x4C

        assertTrue("P1 37 00 20 = 0x4E must be sent after Voice Changes", messages.indexOfLast { it.contentEquals(p1Rcv2) } > lastVoiceChangeIdx)
        assertTrue("P2 37 01 20 = 0x6D must be sent after Voice Changes", messages.indexOfLast { it.contentEquals(p2Rcv2) } > lastVoiceChangeIdx)
        assertTrue("P3 Organ 37 02 20 = 0x4C (MW preserved) must be sent after Voice Changes", messages.indexOfLast { it.contentEquals(p3Rcv2) } > lastVoiceChangeIdx)
        assertTrue("P4 J-Pop 37 03 20 = 0x4C must be sent after Voice Changes", messages.indexOfLast { it.contentEquals(p4Rcv2) } > lastVoiceChangeIdx)

        // 2. J-Pop Bell on Ch 1 Layer (no Compressor): Insertion Switch OFF (37 03 11 00 & bit 3 cleared in 36 00 4C)
        //    while Organ Part 3 keeps Insertion FX ON (bit 2 SET in 36 00 4C)
        assertTrue(
            "J-Pop Bell in Ch 1 Layer without Compressor must explicitly turn InsSw OFF (37 03 11 00)",
            messages.any { it.contentEquals(YamahaSysExEncoder.buildParamChange(0x37, 0x03, 0x11, 0x00)) }
        )
        val commonInsMsg = messages.last {
            it.size == 13 && it[0] == 0xF0.toByte() && it[5] == 0x36.toByte() && it[6] == 0x00.toByte() && it[7] == 0x4C.toByte()
        }
        val byte4 = commonInsMsg[11].toInt() and 0x7F
        assertTrue("Organ Part 3 bit (bit 2) must be SET in 36 00 4C", (byte4 and (1 shl 2)) != 0)
        assertEquals("J-Pop Bell Part 4 bit (bit 3) must be CLEARED in 36 00 4C", 0, byte4 and (1 shl 3))

        // 3. Part 2 custom Release (92) is sent via per-part SysEx (37 01 26 5C) and MUST NOT bleed via CC 72 = 92 on shared Ch 1
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartAegRelease(1, 92)) })
        assertTrue(messages.any { it.contentEquals(YamahaSysExEncoder.setPartAegRelease(3, 64)) })
        assertFalse(
            "Must NOT broadcast Part 2 custom Release CC 72 = 92 onto shared Ch 1 Layer (would contaminate J-Pop Bell)",
            messages.any { it.contentEquals(YamahaSysExEncoder.createControlChangeMessage(0, 72, 92)) }
        )
    }
}
