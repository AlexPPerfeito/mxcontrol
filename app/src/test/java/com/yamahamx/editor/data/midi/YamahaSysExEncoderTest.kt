package com.yamahamx.editor.data.midi

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class YamahaSysExEncoderTest {

    @Test
    fun testVoiceChangeSysExSequence() {
        // Voice: ConcertGrand (MSB 63, LSB 0, PC 0) for Part 1 (index 0)
        val messages = YamahaSysExEncoder.createVoiceChangeMessages(0, 63, 0, 0)
        assertEquals(8, messages.size)

        // 0. CC 64 = 0 (Sustain Off) & CC 123 = 0 (All Notes Off) to avoid stuck notes
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 64, 0), messages[0])
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 123, 0), messages[1])

        // 1. Bank Select MSB SysEx: AddrHigh=0x37, AddrMid=0x00, AddrLow=0x01, Data=63 (0x3F)
        val expectedMsb = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x01.toByte(), 0x3F.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedMsb, messages[2])

        // 2. Bank Select LSB SysEx: AddrHigh=0x37, AddrMid=0x00, AddrLow=0x02, Data=0 (0x00)
        val expectedLsb = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x02.toByte(), 0x00.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedLsb, messages[3])

        // 3. Program Number SysEx: AddrHigh=0x37, AddrMid=0x00, AddrLow=0x03, Data=0 (0x00)
        val expectedPc = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x03.toByte(), 0x00.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedPc, messages[4])

        // 4. MIDI CC 0 (Bank MSB)
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 0x00.toByte(), 0x3F.toByte()), messages[5])
        // 5. MIDI CC 32 (Bank LSB)
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 0x20.toByte(), 0x00.toByte()), messages[6])
        // 6. MIDI Program Change
        assertArrayEquals(byteArrayOf(0xC0.toByte(), 0x00.toByte()), messages[7])
    }

    @Test
    fun testVoiceChangeSysExForPart10Drums() {
        // Drum Kit for Part 10 (index 9), MSB 63, LSB 32 (0x20), PC 4 (0x04)
        val messages = YamahaSysExEncoder.createVoiceChangeMessages(9, 63, 32, 4)
        assertEquals(8, messages.size)

        // CC 64 and CC 123
        assertArrayEquals(byteArrayOf(0xB9.toByte(), 64, 0), messages[0])
        assertArrayEquals(byteArrayOf(0xB9.toByte(), 123, 0), messages[1])

        // MSB
        assertArrayEquals(
            byteArrayOf(
                0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
                0x37.toByte(), 0x09.toByte(), 0x01.toByte(), 0x3F.toByte(), 0xF7.toByte()
            ),
            messages[2]
        )
        // LSB
        assertArrayEquals(
            byteArrayOf(
                0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
                0x37.toByte(), 0x09.toByte(), 0x02.toByte(), 0x20.toByte(), 0xF7.toByte()
            ),
            messages[3]
        )
        // PC
        assertArrayEquals(
            byteArrayOf(
                0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
                0x37.toByte(), 0x09.toByte(), 0x03.toByte(), 0x04.toByte(), 0xF7.toByte()
            ),
            messages[4]
        )

        // MIDI CC 0, CC 32, PC on channel 10 (index 9)
        assertArrayEquals(byteArrayOf(0xB9.toByte(), 0x00.toByte(), 0x3F.toByte()), messages[5])
        assertArrayEquals(byteArrayOf(0xB9.toByte(), 0x20.toByte(), 0x20.toByte()), messages[6])
        assertArrayEquals(byteArrayOf(0xC9.toByte(), 0x04.toByte()), messages[7])
    }

    @Test
    fun testPartVolumeSysEx() {
        // Part 1 (index 0), Volume 100 (0x64)
        val expected = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x0E.toByte(), 0x64.toByte(),
            0xF7.toByte()
        )
        val actual = YamahaSysExEncoder.setPartVolume(0, 100)
        assertArrayEquals(expected, actual)
    }

    @Test
    fun testPart16PanSysEx() {
        // Part 16 (index 15 = 0x0F), Pan Center 64 (0x40)
        val expected = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x0F.toByte(), 0x0F.toByte(), 0x40.toByte(),
            0xF7.toByte()
        )
        val actual = YamahaSysExEncoder.setPartPan(15, 64)
        assertArrayEquals(expected, actual)
    }

    @Test
    fun testReverbAndChorusSendSysEx() {
        // Part 2 (index 1), Reverb Send 40
        val expectedReverb = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x01.toByte(), 0x12.toByte(), 0x28.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedReverb, YamahaSysExEncoder.setPartReverbSend(1, 40))

        // Part 2 (index 1), Chorus Send 15
        val expectedChorus = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x01.toByte(), 0x13.toByte(), 0x0F.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedChorus, YamahaSysExEncoder.setPartChorusSend(1, 15))
    }

    @Test
    fun testNoteLimitsSysEx() {
        // Part 1 Note Limit Low = 36 (0x24) -> C1
        val expectedLow = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x08.toByte(), 0x24.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedLow, YamahaSysExEncoder.setPartNoteLimitLow(0, 36))

        // Part 1 Note Limit High = 96 (0x60) -> C6
        val expectedHigh = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x09.toByte(), 0x60.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedHigh, YamahaSysExEncoder.setPartNoteLimitHigh(0, 96))
    }

    @Test
    fun testNoteShiftSysEx() {
        // Part 1 Note Shift: 64 (0 semitones)
        val expectedCenter = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x16.toByte(), 0x40.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedCenter, YamahaSysExEncoder.setPartNoteShift(0, 64))

        // Part 1 Note Shift: 40 (-24 semitones)
        val expectedMinus24 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x16.toByte(), 0x28.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedMinus24, YamahaSysExEncoder.setPartNoteShift(0, 40))
    }

    @Test
    fun testFilterCutoffAndResonanceSysEx() {
        // Part 1 Cutoff 90 (0x5A)
        val expectedCutoff = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x2D.toByte(), 0x5A.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedCutoff, YamahaSysExEncoder.setPartCutoff(0, 90))

        // Part 1 Resonance 75 (0x4B)
        val expectedReso = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x2E.toByte(), 0x4B.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedReso, YamahaSysExEncoder.setPartResonance(0, 75))
    }

    @Test
    fun testPartAegControlChangeMessages() {
        // MIDI CC 73 (Attack Time) on Channel 0 (Ch 1)
        val expectedCc73 = byteArrayOf(0xB0.toByte(), 73.toByte(), 100.toByte())
        assertArrayEquals(expectedCc73, YamahaSysExEncoder.createControlChangeMessage(0, 73, 100))

        // MIDI CC 75 (Decay Time) on Channel 1 (Ch 2)
        val expectedCc75 = byteArrayOf(0xB1.toByte(), 75.toByte(), 50.toByte())
        assertArrayEquals(expectedCc75, YamahaSysExEncoder.createControlChangeMessage(1, 75, 50))

        // MIDI CC 72 (Release Time) on Channel 0 (Ch 1)
        val expectedCc72 = byteArrayOf(0xB0.toByte(), 72.toByte(), 80.toByte())
        assertArrayEquals(expectedCc72, YamahaSysExEncoder.createControlChangeMessage(0, 72, 80))

        // MIDI CC 65 (Portamento Switch Off) and CC 5 (Portamento Time 0) on Channel 0
        val expectedPortamentoOff = byteArrayOf(0xB0.toByte(), 65.toByte(), 0.toByte())
        assertArrayEquals(expectedPortamentoOff, YamahaSysExEncoder.createControlChangeMessage(0, 65, 0))

        val expectedPortamentoTime0 = byteArrayOf(0xB0.toByte(), 5.toByte(), 0.toByte())
        assertArrayEquals(expectedPortamentoTime0, YamahaSysExEncoder.createControlChangeMessage(0, 5, 0))
    }

    @Test
    fun testPart12LinkSysEx() {
        // Part 1-2 Link ON (AddrHigh 0x36, AddrMid 0x00, AddrLow 0x44, Data 0x01)
        val expectedOn = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x36.toByte(), 0x00.toByte(), 0x44.toByte(), 0x01.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedOn, YamahaSysExEncoder.setPart12Link(true))

        // Part 1-2 Link OFF (Data 0x00)
        val expectedOff = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x36.toByte(), 0x00.toByte(), 0x44.toByte(), 0x00.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedOff, YamahaSysExEncoder.setPart12Link(false))
    }

    @Test
    fun testPartReceiveChannelSysEx() {
        // Part 1 (index 0) Receive Channel: Channel 1 (Data = 0x00)
        val expectedCh1 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x04.toByte(), 0x00.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedCh1, YamahaSysExEncoder.setPartReceiveChannel(0, 0))

        // Part 2 (index 1) Receive Channel: Channel 1 (Layer with Part 1) -> AddrMid=0x01, Data=0x00
        val expectedLayer = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x01.toByte(), 0x04.toByte(), 0x00.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedLayer, YamahaSysExEncoder.setPartReceiveChannel(1, 0))

        // Part 16 (index 15) Receive Channel: Off (Data = 0x7F)
        val expectedOff = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x0F.toByte(), 0x04.toByte(), 0x7F.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedOff, YamahaSysExEncoder.setPartReceiveChannel(15, 127))
    }

    @Test
    fun testSafetyFlushMessages() {
        val flushCh1 = YamahaSysExEncoder.createChannelFlushMessages(0)
        assertEquals(4, flushCh1.size)
        // CC 64 Sustain = 0
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 64.toByte(), 0x00.toByte()), flushCh1[0])
        // CC 123 All Notes Off
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 123.toByte(), 0x00.toByte()), flushCh1[1])
        // CC 120 All Sound Off
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 120.toByte(), 0x00.toByte()), flushCh1[2])
        // CC 121 Reset All Controllers
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 121.toByte(), 0x00.toByte()), flushCh1[3])
    }

    @Test
    fun testSafeReceiveChannelChangeSequence() {
        // Part 2 (index 1) moving from Ch 2 (index 1) to Ch 1 (index 0 - Layer)
        val sequence = YamahaSysExEncoder.createSafeReceiveChannelChangeSequence(1, 1, 0)
        // 4 messages (old channel flush) + 1 SysEx Receive Channel + 4 messages (target channel flush) = 9
        assertEquals(9, sequence.size)
        // Check old channel CC 64 = 0 on Channel 2
        assertArrayEquals(byteArrayOf(0xB1.toByte(), 64.toByte(), 0x00.toByte()), sequence[0])
        // Check SysEx Receive Channel on Part 2 set to Channel 1 (0x00)
        assertArrayEquals(
            byteArrayOf(
                0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
                0x37.toByte(), 0x01.toByte(), 0x04.toByte(), 0x00.toByte(),
                0xF7.toByte()
            ),
            sequence[4]
        )
        // Check target channel CC 64 = 0 on Channel 1
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 64.toByte(), 0x00.toByte()), sequence[5])
    }

    @Test
    fun testCreateControlChangeMessage() {
        // Channel 1 (index 0), CC 1 (Modulation), value 127
        val modMax = YamahaSysExEncoder.createControlChangeMessage(0, 1, 127)
        assertArrayEquals(byteArrayOf(0xB0.toByte(), 0x01.toByte(), 0x7F.toByte()), modMax)

        // Channel 2 (index 1), CC 1 (Modulation), value 0
        val modZero = YamahaSysExEncoder.createControlChangeMessage(1, 1, 0)
        assertArrayEquals(byteArrayOf(0xB1.toByte(), 0x01.toByte(), 0x00.toByte()), modZero)

        // Channel 16 (index 15), CC 1 (Modulation), value 64
        val modCh16 = YamahaSysExEncoder.createControlChangeMessage(15, 1, 64)
        assertArrayEquals(byteArrayOf(0xBF.toByte(), 0x01.toByte(), 0x40.toByte()), modCh16)
    }

    @Test
    fun testPartModulationReceiveSwitchSysEx() {
        // Part 1 (index 0) Modulation Receive Switch ON (Data = 0x01)
        val expectedOnPart1 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x38.toByte(), 0x01.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedOnPart1, YamahaSysExEncoder.setPartModulationReceiveSwitch(0, true))

        // Part 1 (index 0) Modulation Receive Switch OFF (Data = 0x00)
        val expectedOffPart1 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x38.toByte(), 0x00.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedOffPart1, YamahaSysExEncoder.setPartModulationReceiveSwitch(0, false))

        // Part 2 (index 1) Modulation Receive Switch OFF (Data = 0x00)
        val expectedOffPart2 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x01.toByte(), 0x38.toByte(), 0x00.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedOffPart2, YamahaSysExEncoder.setPartModulationReceiveSwitch(1, false))
    }

    @Test
    fun testPartVolumeNativeAndSustainReceiveSwitchSysEx() {
        // Legacy setPartVolumeNative now delegates safely to official Multi Part Volume (37 <pp> 0E <vol>)
        // and NEVER writes to 37 <pp> 00 00 <vol> (which previously corrupted Bank Select MSB at 37 <pp> 01).
        val expectedPart1 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x0E.toByte(), 0x64.toByte(),
            0xF7.toByte()
        )
        @Suppress("DEPRECATION")
        assertArrayEquals(expectedPart1, YamahaSysExEncoder.setPartVolumeNative(0, 100))

        // Part 3 Volume = 80 (0x50): F0 43 10 7F 17 37 02 0E 50 F7 (verifying Part 3 base-0 = 0x02)
        val expectedPart3 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x02.toByte(), 0x0E.toByte(), 0x50.toByte(),
            0xF7.toByte()
        )
        @Suppress("DEPRECATION")
        assertArrayEquals(expectedPart3, YamahaSysExEncoder.setPartVolumeNative(2, 80))

        // Receive Sustain Switch ON (0x01) on Part 1 (0x00): F0 43 10 7F 17 37 00 3A 01 F7
        val expectedSustainOnPart1 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x3A.toByte(), 0x01.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedSustainOnPart1, YamahaSysExEncoder.setPartSustainReceiveSwitch(0, true))

        // Receive Sustain Switch ON (0x01) on Part 3 (0x02): F0 43 10 7F 17 37 02 3A 01 F7
        val expectedSustainOnPart3 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x02.toByte(), 0x3A.toByte(), 0x01.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedSustainOnPart3, YamahaSysExEncoder.setPartSustainReceiveSwitch(2, true))
    }

    @Test
    fun testCreatePartVolumeMessagesStrictlySendsVolumeOnly() {
        // Shared Ch 1 Layer (Part 4 = index 3, exclusiveCcChannel = null): ONLY 37 03 0E <vol>
        val sharedMsgs = YamahaSysExEncoder.createPartVolumeMessages(partIndex = 3, volume = 110, exclusiveCcChannel = null)
        assertEquals(1, sharedMsgs.size)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x03, 0x0E, 110, 0xF7.toByte()),
            sharedMsgs[0]
        )

        // Exclusive channel (Part 4 = index 3, Ch 4 = index 3): ONLY 37 03 0E <vol> + CC 07 on Ch 4
        val exclMsgs = YamahaSysExEncoder.createPartVolumeMessages(partIndex = 3, volume = 95, exclusiveCcChannel = 3)
        assertEquals(2, exclMsgs.size)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x03, 0x0E, 95, 0xF7.toByte()),
            exclMsgs[0]
        )
        assertArrayEquals(byteArrayOf(0xB3.toByte(), 7, 95), exclMsgs[1])
    }

    @Test
    fun testLayerControlledReverbAndChorusSends() {
        val jpopBell = com.yamahamx.editor.data.model.YamahaVoice(845, "J-Pop", "CP", "Bell", 63, 1, 22)
        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> com.yamahamx.editor.data.model.MultiPartState(
                    partIndex = 0, receiveChannel = 0, reverbSend = 40, chorusSend = 30,
                    hasCustomReverbSend = false, hasCustomChorusSend = false
                )
                1 -> com.yamahamx.editor.data.model.MultiPartState(
                    partIndex = 1, receiveChannel = 0, isLayerSelected = true, reverbSend = 55, chorusSend = 42,
                    hasCustomReverbSend = true, hasCustomChorusSend = true
                )
                3 -> com.yamahamx.editor.data.model.MultiPartState(
                    partIndex = 3, voice = jpopBell, receiveChannel = 0, isLayerSelected = true,
                    reverbSend = 64, chorusSend = 50, hasCustomReverbSend = false, hasCustomChorusSend = false
                )
                4 -> com.yamahamx.editor.data.model.MultiPartState(
                    partIndex = 4, receiveChannel = 4, isLayerSelected = false,
                    reverbSend = 70, chorusSend = 60, hasCustomReverbSend = false, hasCustomChorusSend = false
                )
                else -> com.yamahamx.editor.data.model.MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }

        // Unedited Ch 1 Layer parts (P1 & P4 J-Pop) are clamped to Reverb <= 24 and Chorus <= 16
        assertEquals(24, YamahaSysExEncoder.resolveEffectiveReverbSend(parts[0], parts))
        assertEquals(16, YamahaSysExEncoder.resolveEffectiveChorusSend(parts[0], parts))
        assertEquals(24, YamahaSysExEncoder.resolveEffectiveReverbSend(parts[3], parts))
        assertEquals(16, YamahaSysExEncoder.resolveEffectiveChorusSend(parts[3], parts))

        // Manually adjusted Ch 1 Layer part (P2) preserves explicit user sends
        assertEquals(55, YamahaSysExEncoder.resolveEffectiveReverbSend(parts[1], parts))
        assertEquals(42, YamahaSysExEncoder.resolveEffectiveChorusSend(parts[1], parts))

        // Non-layer exclusive part (P5 on Ch 5) preserves its sends untouched
        assertEquals(70, YamahaSysExEncoder.resolveEffectiveReverbSend(parts[4], parts))
        assertEquals(60, YamahaSysExEncoder.resolveEffectiveChorusSend(parts[4], parts))
    }

    @Test
    fun testPartExpressionReceiveSwitchSysEx() {
        // Part 1 (index 0, Piano) Receive Expression OFF (0x00)
        val expectedOffPart1 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x3B.toByte(), 0x00.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedOffPart1, YamahaSysExEncoder.setPartExpressionReceiveSwitch(0, false))

        // Part 2 (index 1, Layer Strings) Receive Expression ON (0x01)
        val expectedOnPart2 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x01.toByte(), 0x3B.toByte(), 0x01.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedOnPart2, YamahaSysExEncoder.setPartExpressionReceiveSwitch(1, true))
    }

    @Test
    fun testInsertionPartSwitchSysEx() {
        // Official Yamaha Data List Page 60:
        // 4th byte: bit 0 = Part 1, bit 1 = Part 2, ..., bit 6 = Part 7
        // 3rd byte: bit 0 = Part 8, ..., bit 6 = Part 14
        // 2nd byte: bit 0 = Part 15, bit 1 = Part 16
        // 1st byte: reserved 0x00

        // Test Part 1 (index 0) enabled -> 4th byte bit 0 = 1 -> 0x01
        val msgPart1 = YamahaSysExEncoder.createInsertionPartSwitchMessage(setOf(0))
        val expectedPart1 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x36.toByte(), 0x00.toByte(), 0x4C.toByte(),
            0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x01.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedPart1, msgPart1)

        // Test Part 1 + Part 2 (indices 0, 1) enabled -> 4th byte bits 0 and 1 = 0x03
        val msgPart1And2 = YamahaSysExEncoder.createInsertionPartSwitchMessage(setOf(0, 1))
        val expectedPart1And2 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x36.toByte(), 0x00.toByte(), 0x4C.toByte(),
            0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x03.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedPart1And2, msgPart1And2)

        // Test Parts 1, 2, 3 and Part 10 (indices 0, 1, 2, 9) -> 4th byte = 0x07, 3rd byte bit 2 = 0x04
        val msgParts123And10 = YamahaSysExEncoder.createInsertionPartSwitchMessage(setOf(0, 1, 2, 9))
        val expectedParts123And10 = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x36.toByte(), 0x00.toByte(), 0x4C.toByte(),
            0x00.toByte(), 0x00.toByte(), 0x04.toByte(), 0x07.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedParts123And10, msgParts123And10)
    }

    @Test
    fun testPartInsertionSwitchDirect() {
        val msgs = YamahaSysExEncoder.setPartInsertionSwitch(0, true)
        // Must contain only InsSw (0x11) and InsSw Alt (0x42). 0x18 is Portamento Switch and must NOT be sent.
        assertEquals(2, msgs.size)
        // 1. Play Mode InsSw: 0x37 0x00 0x11 0x01
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(), 0x37.toByte(), 0x00.toByte(), 0x11.toByte(), 0x01.toByte(), 0xF7.toByte()),
            msgs[0]
        )
        // 2. InsSw Alt: 0x37 0x00 0x42 0x01
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(), 0x37.toByte(), 0x00.toByte(), 0x42.toByte(), 0x01.toByte(), 0xF7.toByte()),
            msgs[1]
        )
    }

    @Test
    fun testSetPartCompressorTypeMessages() {
        val msgs = YamahaSysExEncoder.createSetPartCompressorTypeMessages(0, isVcm = true)
        assertEquals(7, msgs.size)
        // 1. Select Part 0 in Voice Edit Buffer (0D 00 00 00)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(), 0x0D.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0xF7.toByte()),
            msgs[0]
        )
        // 2. Set Voice Insert Eff Type (40 03 00 08 00) - CMP: VCM COMPRESSOR 376
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(), 0x40.toByte(), 0x03.toByte(), 0x00.toByte(), 0x08.toByte(), 0x00.toByte(), 0xF7.toByte()),
            msgs[1]
        )
        // 3. Set Voice Insert Eff Preset (40 03 02 00) - Basic
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(), 0x40.toByte(), 0x03.toByte(), 0x02.toByte(), 0x00.toByte(), 0xF7.toByte()),
            msgs[2]
        )
    }

    @Test
    fun testCompressorParametersSysEx() {
        // Part 1 (index 0) Threshold = 72 (0x48)
        val msgThresh = YamahaSysExEncoder.setPartCompressorThreshold(0, 72)
        val expectedThresh = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x30.toByte(), 0x48.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedThresh, msgThresh)

        // Part 2 (index 1) Output Gain = 64 (0x40)
        val msgGain = YamahaSysExEncoder.setPartCompressorOutputGain(1, 64)
        val expectedGain = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x01.toByte(), 0x31.toByte(), 0x40.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedGain, msgGain)

        // Part 1 (index 0) Ratio = 3 (0x03)
        val msgRatio = YamahaSysExEncoder.setPartCompressorRatio(0, 3)
        val expectedRatio = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x32.toByte(), 0x03.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedRatio, msgRatio)

        // Part 1 (index 0) Attack = 19 (0x13)
        val msgAttack = YamahaSysExEncoder.setPartCompressorAttack(0, 19)
        val expectedAttack = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x33.toByte(), 0x13.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedAttack, msgAttack)

        // Part 1 (index 0) Release = 4 (0x04)
        val msgRelease = YamahaSysExEncoder.setPartCompressorRelease(0, 4)
        val expectedRelease = byteArrayOf(
            0xF0.toByte(), 0x43.toByte(), 0x10.toByte(), 0x7F.toByte(), 0x17.toByte(),
            0x37.toByte(), 0x00.toByte(), 0x34.toByte(), 0x04.toByte(),
            0xF7.toByte()
        )
        assertArrayEquals(expectedRelease, msgRelease)
    }

    @Test
    fun testCompressorFormatting() {
        assertEquals("3.0:1", YamahaSysExEncoder.formatCompressorRatio(3))
        assertEquals("40 ms", YamahaSysExEncoder.formatCompressorAttackMs(19))
        assertEquals("45 ms", YamahaSysExEncoder.formatCompressorReleaseMs(4))
        assertEquals("+0.0 dB", YamahaSysExEncoder.formatCompressorOutputGainDb(64))
    }

    @Test
    fun testOrganVoiceDetectionAndInsertionResolutionPreservesRotary() {
        val organVoice = com.yamahamx.editor.data.model.YamahaVoice(90, "16+8+5&1/3", "ORG", "TnWhl", 63, 0, 81)
        val pianoVoice = com.yamahamx.editor.data.model.YamahaVoice(1, "ConcertGrand", "AP", "A.Piano", 63, 0, 0)
        val bellVoice = com.yamahamx.editor.data.model.YamahaVoice(62, "Bell DX", "KB", "FM", 63, 0, 49)

        org.junit.Assert.assertTrue(YamahaSysExEncoder.isOrganVoice(organVoice))
        org.junit.Assert.assertFalse(YamahaSysExEncoder.isOrganVoice(pianoVoice))
        org.junit.Assert.assertFalse(YamahaSysExEncoder.isOrganVoice(bellVoice))

        // Part 1 = Piano (Compressor ON), Part 5 (index 4) = Organ (Compressor OFF)
        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> com.yamahamx.editor.data.model.MultiPartState(partIndex = 0, voice = pianoVoice, isCompressorEnabled = true)
                4 -> com.yamahamx.editor.data.model.MultiPartState(partIndex = 4, voice = organVoice, isCompressorEnabled = false)
                else -> com.yamahamx.editor.data.model.MultiPartState(partIndex = idx, voice = pianoVoice, isCompressorEnabled = false)
            }
        }

        val resolved = YamahaSysExEncoder.resolveInsertionEnabledParts(parts)
        org.junit.Assert.assertTrue("Must respect MX61 4-part hardware Insertion FX limit", resolved.size <= 4)
        org.junit.Assert.assertTrue("Compressor part 1 must be enabled", 0 in resolved)
        org.junit.Assert.assertTrue("Organ part 5 must keep Insertion FX active for Rotary Speaker", 4 in resolved)

        // Turning Compressor OFF on Part 1 must NOT clear Part 5 Organ's bit in 36 00 4C
        val switchMsg = YamahaSysExEncoder.setPartInsertionEffectSwitch(0, false, parts)
        val byte4 = switchMsg[11].toInt() and 0x7F // bits 0..6 = Parts 1..7
        org.junit.Assert.assertEquals("Part 1 bit must be cleared when Compressor turned OFF on non-Organ", 0, byte4 and (1 shl 0))
        org.junit.Assert.assertTrue("Part 5 (Organ) bit must remain SET for Rotary Speaker", (byte4 and (1 shl 4)) != 0)
    }

    @Test
    fun testCommonAndPartArpSwitchAndArpHoldOffSysEx() {
        // Common Arp Switch OFF: F0 43 10 7F 17 30 00 14 00 F7
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x30, 0x00, 0x14, 0x00, 0xF7.toByte()),
            YamahaSysExEncoder.setCommonArpSwitch(false)
        )
        // Common Arp Hold OFF: F0 43 10 7F 17 30 00 15 01 F7
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x30, 0x00, 0x15, 0x01, 0xF7.toByte()),
            YamahaSysExEncoder.setCommonArpHold(YamahaSysExEncoder.ARP_HOLD_OFF)
        )
        // Part 1 Arp Switch OFF: F0 43 10 7F 17 38 00 00 00 F7
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x38, 0x00, 0x00, 0x00, 0xF7.toByte()),
            YamahaSysExEncoder.setPartArpSwitch(0, false)
        )
        // Part 1 Arp Hold OFF: F0 43 10 7F 17 38 00 07 01 F7
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x38, 0x00, 0x07, 0x01, 0xF7.toByte()),
            YamahaSysExEncoder.setPartArpHold(0, YamahaSysExEncoder.ARP_HOLD_OFF)
        )

        val melodicArpOff = YamahaSysExEncoder.createMelodicPartsArpOffMessages()
        // 2 Common messages + 15 melodic parts * 2 (Switch + Hold) = 32 messages
        assertEquals(32, melodicArpOff.size)
        // Must NOT touch Part 10 (index 9 = Drums)
        org.junit.Assert.assertFalse(
            "Drum Part 10 must be skipped by createMelodicPartsArpOffMessages",
            melodicArpOff.any { it.size == 10 && it[5] == 0x38.toByte() && it[6] == 0x09.toByte() }
        )
    }

    @Test
    fun testEditBufferCleanHoldMessagesPreserveModulation() {
        val msgs = YamahaSysExEncoder.createEditBufferCleanHoldMessages()
        assertEquals(48, msgs.size) // 16 channels * (CC 64, CC 66, CC 123)
        for (ch in 0..15) {
            val status = (0xB0 or ch).toByte()
            org.junit.Assert.assertTrue(msgs.any { it.contentEquals(byteArrayOf(status, 64, 0)) })
            org.junit.Assert.assertTrue(msgs.any { it.contentEquals(byteArrayOf(status, 66, 0)) })
            org.junit.Assert.assertTrue(msgs.any { it.contentEquals(byteArrayOf(status, 123, 0)) })
        }
        // Must NOT send CC 121 (Reset All Controllers) or CC 1 (Modulation) which would break Organ Rotary
        org.junit.Assert.assertFalse(msgs.any { it.size >= 3 && (it[1].toInt() and 0x7F) == 121 })
        org.junit.Assert.assertFalse(msgs.any { it.size >= 3 && (it[1].toInt() and 0x7F) == 1 })
    }

    @Test
    fun testEditBufferKnobCleanMessagesSysEx() {
        val msgs = YamahaSysExEncoder.createEditBufferKnobCleanMessages()
        // System Assign 1 = CC 16 (00 00 2C 10), System Assign 2 = CC 17 (00 00 2D 11)
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x00, 0x00, 0x2C, 0x10, 0xF7.toByte())) }
        )
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x00, 0x00, 0x2D, 0x11, 0xF7.toByte())) }
        )
        // Multi Common Pan = Center 64 (36 00 1F 40)
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x36, 0x00, 0x1F, 0x40, 0xF7.toByte())) }
        )
        // Multi Common Assign Knob 1 = 0 (36 00 2C 40) & Assign Knob 2 = 0 (36 00 2D 40)
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x36, 0x00, 0x2C, 0x40, 0xF7.toByte())) }
        )
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x36, 0x00, 0x2D, 0x40, 0xF7.toByte())) }
        )
        // Multi Common Volume = 127 (36 00 38 7F) & Official MX61 ARP Common Switch = OFF (36 30 04 00)
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x36, 0x00, 0x38, 0x7F, 0xF7.toByte())) }
        )
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x36, 0x30, 0x04, 0x00, 0xF7.toByte())) }
        )
    }

    @Test
    fun testOfficialMx61PartReceiveSwitchesBitmasks() {
        // 37 pp 1F: Default all ON = 0x7C (bit6=PB, bit5=AT, bit4=PC, bit3=Bank, bit2=CC)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x03, 0x1F, 0x7C, 0xF7.toByte()),
            YamahaSysExEncoder.setPartReceiveSwitch1(3)
        )

        // 37 pp 20: Default all ON = 0x6F (FC2=0x40, FC1=0x20, MW=0x08, Sus=0x04, Pan=0x02, Vol/Exp=0x01)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x00, 0x20, 0x6F, 0xF7.toByte()),
            YamahaSysExEncoder.setPartReceiveSwitch2(
                partIndex = 0,
                rcvVolExp = true,
                rcvPan = true,
                rcvSustain = true,
                rcvModulation = true
            )
        )

        // 37 pp 20: Vol/Exp=OFF, Pan=OFF, Sus=ON, MW=ON, FC1/FC2=ON -> 0x6C
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x20, 0x6C, 0xF7.toByte()),
            YamahaSysExEncoder.setPartReceiveSwitch2(
                partIndex = 2,
                rcvVolExp = false,
                rcvPan = false,
                rcvSustain = true,
                rcvModulation = true
            )
        )

        // 37 pp 21: Default all ON = 0x7F; Only AKN1 ON (AKN2 OFF) = 0x6F; Only AKN2 ON (AKN1 OFF) = 0x77; Both OFF = 0x67
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x21, 0x6F, 0xF7.toByte()),
            YamahaSysExEncoder.setPartReceiveSwitch3(partIndex = 2, rcvAkn1 = true, rcvAkn2 = false)
        )
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x03, 0x21, 0x77, 0xF7.toByte()),
            YamahaSysExEncoder.setPartReceiveSwitch3(partIndex = 3, rcvAkn1 = false, rcvAkn2 = true)
        )
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x01, 0x21, 0x67, 0xF7.toByte()),
            YamahaSysExEncoder.setPartReceiveSwitch3(partIndex = 1, rcvAkn1 = false, rcvAkn2 = false)
        )

        // 37 pp 3C / 3D: Part Assignable Knob 1 & 2 Values neutral 0x40
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x3C, 0x40, 0xF7.toByte()),
            YamahaSysExEncoder.setPartAssignKnob1Value(2, 64)
        )
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x03, 0x3D, 0x40, 0xF7.toByte()),
            YamahaSysExEncoder.setPartAssignKnob2Value(3, 64)
        )
    }

    @Test
    fun testAssignKnobControllerSetPartVolumeSysEx() {
        // Assign 1 -> Part 3 (index 2) Volume (Controller Set 4: Source 0x08 AKN1, Dest 00 41 Volume, Depth 0x7F +63)
        val as1Msgs = YamahaSysExEncoder.createAssignKnobPartVolumeControllerSetMessages(partIndex = 2, knobNumber = 1)
        assertEquals(4, as1Msgs.size)
        // 0D 00 00 02 (Select Part 3 Mixing Voice)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x0D, 0x00, 0x00, 0x02, 0xF7.toByte()),
            as1Msgs[0]
        )
        // 40 06 0D 08 (Ctrl Set 4 Source = AKN1)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0D, 0x08, 0xF7.toByte()),
            as1Msgs[1]
        )
        // 40 06 0E 00 41 (Ctrl Set 4 Destination = 65 Volume)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0E, 0x00, 0x41, 0xF7.toByte()),
            as1Msgs[2]
        )
        // 40 06 0C 7F (Ctrl Set 4 Depth = +63)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0C, 0x7F, 0xF7.toByte()),
            as1Msgs[3]
        )

        // Assign 2 -> Part 4 (index 3) Volume (Controller Set 5: Source 0x09 AKN2, Dest 00 41 Volume, Depth 0x7F +63)
        val as2Msgs = YamahaSysExEncoder.createAssignKnobPartVolumeControllerSetMessages(partIndex = 3, knobNumber = 2)
        assertEquals(4, as2Msgs.size)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x0D, 0x00, 0x00, 0x03, 0xF7.toByte()),
            as2Msgs[0]
        )
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x11, 0x09, 0xF7.toByte()),
            as2Msgs[1]
        )
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x12, 0x00, 0x41, 0xF7.toByte()),
            as2Msgs[2]
        )
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x10, 0x7F, 0xF7.toByte()),
            as2Msgs[3]
        )

        // Clearing Controller Set 4 on Part 2 (index 1)
        val clearMsgs = YamahaSysExEncoder.createClearAssignKnobControllerSetMessages(partIndex = 1, knobNumber = 1)
        assertEquals(3, clearMsgs.size)
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x0D, 0x00, 0x00, 0x01, 0xF7.toByte()),
            clearMsgs[0]
        )
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0C, 0x40, 0xF7.toByte()),
            clearMsgs[1]
        )
        assertArrayEquals(
            byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0E, 0x00, 0x00, 0xF7.toByte()),
            clearMsgs[2]
        )
    }

    @Test
    fun testMultiPartAssignPersistenceBlock37ppXx() {
        val parts = (0..15).map { idx ->
            when (idx) {
                0, 1, 2, 3 -> com.yamahamx.editor.data.model.MultiPartState(
                    partIndex = idx,
                    receiveChannel = 0,
                    isLayerSelected = idx > 0
                )
                else -> com.yamahamx.editor.data.model.MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }
        val common = com.yamahamx.editor.data.model.MultiCommonState(
            assign1Target = com.yamahamx.editor.data.model.AssignKnobTarget.PART_3_VOLUME,
            assign2Target = com.yamahamx.editor.data.model.AssignKnobTarget.PART_4_VOLUME
        )

        // Part 3 (index 2): 37 02 1F=7C, 37 02 20=6C, 37 02 21=6F (AKN1 ON, AKN2 OFF), 37 02 3C=40, 37 02 3D=40
        val p3Msgs = YamahaSysExEncoder.createPartMultiPartAssignMessages(parts[2], parts, common)
        assertEquals(5, p3Msgs.size)
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x1F, 0x7C, 0xF7.toByte()), p3Msgs[0])
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x20, 0x6C, 0xF7.toByte()), p3Msgs[1])
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x21, 0x6F, 0xF7.toByte()), p3Msgs[2])
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x3C, 0x40, 0xF7.toByte()), p3Msgs[3])
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x3D, 0x40, 0xF7.toByte()), p3Msgs[4])

        // Part 4 (index 3): 37 03 21=77 (AKN1 OFF, AKN2 ON)
        val p4Msgs = YamahaSysExEncoder.createPartMultiPartAssignMessages(parts[3], parts, common)
        assertEquals(5, p4Msgs.size)
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x03, 0x21, 0x77, 0xF7.toByte()), p4Msgs[2])

        // Part 1 (index 0): 37 00 21=67 (AKN1 OFF, AKN2 OFF)
        val p1Msgs = YamahaSysExEncoder.createPartMultiPartAssignMessages(parts[0], parts, common)
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x00, 0x21, 0x67, 0xF7.toByte()), p1Msgs[2])
    }

    @Test
    fun testPrepareAssignUserVoiceMessages_LoadsSysExVoiceNameArpOffAndControllerSets() {
        val jpopBell = com.yamahamx.editor.data.model.YamahaVoice(845, "J-Pop", "CP", "Bell", 63, 1, 22)
        val part3 = com.yamahamx.editor.data.model.MultiPartState(
            partIndex = 2,
            voice = jpopBell,
            receiveChannel = 0,
            isLayerSelected = true
        )

        val msgs = YamahaSysExEncoder.createPrepareAssignUserVoiceMessages(
            part = part3,
            assign1KnobMapped = true,
            assign2KnobMapped = false,
            targetVoiceName = "J-Pop AS1"
        )

        // 1. Must load source voice via SysEx-only (37 02 01/02/03) and NEVER broadcast Channel Program Change (0xC2)
        org.junit.Assert.assertTrue(msgs.any { it.contentEquals(YamahaSysExEncoder.setPartBankMSB(2, 63)) })
        org.junit.Assert.assertTrue(msgs.any { it.contentEquals(YamahaSysExEncoder.setPartBankLSB(2, 1)) })
        org.junit.Assert.assertTrue(msgs.any { it.contentEquals(YamahaSysExEncoder.setPartProgramNumber(2, 22)) })
        org.junit.Assert.assertFalse(
            "Must NOT broadcast channel Program Change when preparing Mixing Voice",
            msgs.any { it.size == 2 && (it[0].toInt() and 0xF0) == 0xC0 }
        )

        // 2. Must turn OFF Arp Switch & Arp Hold on Part 3
        org.junit.Assert.assertTrue(msgs.any { it.contentEquals(YamahaSysExEncoder.setPartArpSwitch(2, false)) })
        org.junit.Assert.assertTrue(msgs.any { it.contentEquals(YamahaSysExEncoder.setPartArpHold(2, YamahaSysExEncoder.ARP_HOLD_OFF)) })

        // 3. Must select Part 3 Mixing Voice (0D 00 00 02) and write 10 ASCII chars to 40 00 00..09
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x0D, 0x00, 0x00, 0x02, 0xF7.toByte())) }
        )
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x00, 0x00, 'J'.code.toByte(), 0xF7.toByte())) }
        )

        // 4. Must configure Controller Set 4 (Assign 1 -> Volume 00 41, Depth 0x7F)
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0D, 0x08, 0xF7.toByte())) }
        )
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0E, 0x00, 0x41, 0xF7.toByte())) }
        )
        org.junit.Assert.assertTrue(
            msgs.any { it.contentEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x40, 0x06, 0x0C, 0x7F, 0xF7.toByte())) }
        )
    }

    @Test
    fun testPart12LinkClampsJPopReverbChorusAndBlocksCh1VolumeCc7() {
        val jpopBell = com.yamahamx.editor.data.model.YamahaVoice(845, "J-Pop", "CP", "Bell", 63, 1, 22)
        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> com.yamahamx.editor.data.model.MultiPartState(partIndex = 0, receiveChannel = 0, reverbSend = 50, chorusSend = 30)
                1 -> com.yamahamx.editor.data.model.MultiPartState(partIndex = 1, voice = jpopBell, receiveChannel = 1, reverbSend = 80, chorusSend = 60)
                else -> com.yamahamx.editor.data.model.MultiPartState(partIndex = idx, receiveChannel = idx)
            }
        }

        // With part12Link = true, Part 2 (J-Pop) is treated as layered -> Reverb <= 24, Chorus <= 16
        assertEquals(24, YamahaSysExEncoder.resolveEffectiveReverbSend(parts[1], parts, part12Link = true))
        assertEquals(16, YamahaSysExEncoder.resolveEffectiveChorusSend(parts[1], parts, part12Link = true))

        // CC 07 MUST be suppressed on Ch 1 (always) and on Part 2 when part12Link = true
        org.junit.Assert.assertNull(YamahaSysExEncoder.resolveExclusiveVolumeCcChannel(0, 0, parts, part12Link = false))
        org.junit.Assert.assertNull(YamahaSysExEncoder.resolveExclusiveVolumeCcChannel(0, 0, parts, part12Link = true))
        org.junit.Assert.assertNull(YamahaSysExEncoder.resolveExclusiveVolumeCcChannel(1, 1, parts, part12Link = true))

        // When part12Link = false and Part 2 owns Ch 2 exclusively, CC 07 on Ch 2 is allowed
        assertEquals(1, YamahaSysExEncoder.resolveExclusiveVolumeCcChannel(1, 1, parts, part12Link = false))
    }

    @Test
    fun testExpressionPedalFc1AndVolExpIsolationBitmask37pp20PreservesOrganMw() {
        val piano = com.yamahamx.editor.data.model.YamahaVoice(1, "CncrtGrand", "AP", "A.Piano", 63, 0, 0)
        val strings = com.yamahamx.editor.data.model.YamahaVoice(100, "Real Strings", "STR", "Ens", 63, 1, 10)
        val organ = com.yamahamx.editor.data.model.YamahaVoice(90, "16+8+5&1/3", "ORG", "TnWhl", 63, 0, 81)
        val jpopBell = com.yamahamx.editor.data.model.YamahaVoice(845, "J-Pop", "CP", "Bell", 63, 1, 22)

        val parts = (0..15).map { idx ->
            when (idx) {
                0 -> com.yamahamx.editor.data.model.MultiPartState(partIndex = 0, voice = piano, receiveChannel = 0, isModulationEnabled = true)
                1 -> com.yamahamx.editor.data.model.MultiPartState(partIndex = 1, voice = strings, receiveChannel = 0, isLayerSelected = true, isModulationEnabled = true)
                2 -> com.yamahamx.editor.data.model.MultiPartState(partIndex = 2, voice = organ, receiveChannel = 0, isLayerSelected = true, isModulationEnabled = true)
                3 -> com.yamahamx.editor.data.model.MultiPartState(partIndex = 3, voice = jpopBell, receiveChannel = 0, isLayerSelected = true, isModulationEnabled = true)
                else -> com.yamahamx.editor.data.model.MultiPartState(partIndex = idx, receiveChannel = idx, isModulationEnabled = true)
            }
        }
        val common = com.yamahamx.editor.data.model.MultiCommonState(
            assign1Target = com.yamahamx.editor.data.model.AssignKnobTarget.PART_3_VOLUME,
            assign2Target = com.yamahamx.editor.data.model.AssignKnobTarget.PART_4_VOLUME,
            expressionPedalTarget = com.yamahamx.editor.data.model.AssignKnobTarget.PART_2_VOLUME
        )

        // Part 1 (fixed Piano): FC2(0x40) | MW(0x08) | Sus(0x04) | Pan(0x02) = 0x4E (FC1 bit5 = 0, Vol/Exp bit0 = 0)
        val p1Rcv2 = YamahaSysExEncoder.createPartReceiveSwitchMessages(parts[0], parts, common)[1]
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x00, 0x20, 0x4E, 0xF7.toByte()), p1Rcv2)

        // Part 2 (Expression Pedal target): FC2(0x40) | FC1(0x20) | MW(0x08) | Sus(0x04) | Vol/Exp(0x01) = 0x6D
        val p2Rcv2 = YamahaSysExEncoder.createPartReceiveSwitchMessages(parts[1], parts, common)[1]
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x01, 0x20, 0x6D, 0xF7.toByte()), p2Rcv2)

        // Part 3 (Organ with Rotary Speaker): FC2(0x40) | MW(0x08) | Sus(0x04) = 0x4C (FC1=0, Vol/Exp=0, MW=1 preserved!)
        val p3Rcv2 = YamahaSysExEncoder.createPartReceiveSwitchMessages(parts[2], parts, common)[1]
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x02, 0x20, 0x4C, 0xF7.toByte()), p3Rcv2)
        org.junit.Assert.assertTrue("Organ Part 3 MW bit (bit 3) must remain ON", (p3Rcv2[8].toInt() and 0x08) != 0)
        org.junit.Assert.assertEquals("Organ Part 3 FC1 bit (bit 5) must be OFF", 0, p3Rcv2[8].toInt() and 0x20)
        org.junit.Assert.assertEquals("Organ Part 3 Vol/Exp bit (bit 0) must be OFF", 0, p3Rcv2[8].toInt() and 0x01)

        // Part 4 (J-Pop Bell): FC2(0x40) | MW(0x08) | Sus(0x04) = 0x4C
        val p4Rcv2 = YamahaSysExEncoder.createPartReceiveSwitchMessages(parts[3], parts, common)[1]
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x03, 0x20, 0x4C, 0xF7.toByte()), p4Rcv2)

        // Part 5 (exclusive Ch 5, non-target): FC2(0x40) | MW(0x08) | Sus(0x04) | Pan(0x02) = 0x4E (Pan preserved, FC1/VolExp OFF)
        val p5Rcv2 = YamahaSysExEncoder.createPartReceiveSwitchMessages(parts[4], parts, common)[1]
        assertArrayEquals(byteArrayOf(0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17, 0x37, 0x04, 0x20, 0x4E, 0xF7.toByte()), p5Rcv2)

        // Live routing helper emits 37 pp 20 & legacy 37 pp 3B consistently
        val liveMsgs = YamahaSysExEncoder.createExpressionPedalRoutingMessages(parts, common)
        org.junit.Assert.assertTrue(liveMsgs.any { it.contentEquals(p2Rcv2) })
        org.junit.Assert.assertTrue(liveMsgs.any { it.contentEquals(p3Rcv2) })
        org.junit.Assert.assertTrue(liveMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartExpressionReceiveSwitch(1, true)) })
        org.junit.Assert.assertTrue(liveMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartExpressionReceiveSwitch(0, false)) })
        org.junit.Assert.assertTrue(liveMsgs.any { it.contentEquals(YamahaSysExEncoder.setPartExpressionReceiveSwitch(2, false)) })

        // J-Pop Bell stacked in Ch 1 Layer (no Compressor) is excluded from automatic Insertion FX while Organ stays enabled
        val insertParts = YamahaSysExEncoder.resolveInsertionEnabledParts(parts)
        org.junit.Assert.assertTrue("Organ Part 3 must keep Insertion FX active", 2 in insertParts)
        org.junit.Assert.assertFalse("J-Pop Bell in Ch 1 Layer without Compressor must not force Insertion FX ON", 3 in insertParts)
    }
}
