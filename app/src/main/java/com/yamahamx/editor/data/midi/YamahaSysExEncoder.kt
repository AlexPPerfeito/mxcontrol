package com.yamahamx.editor.data.midi

import com.yamahamx.editor.data.model.AssignKnobTarget
import com.yamahamx.editor.data.model.MultiCommonState
import com.yamahamx.editor.data.model.MultiPartState
import com.yamahamx.editor.data.model.YamahaVoice
import java.util.Locale

/**
 * Resolved Yamaha MX49/MX61 hardware Receive Switches for a single Multi Part
 * (`37 pp 20` and `37 pp 21` in the official MX49/MX61 Data List, Page 61).
 */
data class PartReceiveSwitches(
    val rcvVolumeExpression: Boolean,
    val rcvPan: Boolean,
    val rcvSustain: Boolean,
    val rcvModulation: Boolean,
    val rcvAssignKnob1: Boolean,
    val rcvAssignKnob2: Boolean,
    val rcvFc1: Boolean = true
)

/**
 * Yamaha MX49 / MX61 System Exclusive (SysEx) Parameter Change and MIDI message encoder.
 *
 * Base SysEx format:
 * F0 43 10 7F 17 AddrHigh AddrMid AddrLow Data F7
 *
 * Manufacturer ID: 0x43 (Yamaha)
 * Device ID: 0x10
 * Model ID: 0x7F 0x17 (MX49 / MX61)
 */
object YamahaSysExEncoder {

    const val SYSEX_START: Byte = 0xF0.toByte()
    const val SYSEX_END: Byte = 0xF7.toByte()
    const val YAMAHA_ID: Byte = 0x43.toByte()
    const val DEVICE_NUMBER: Byte = 0x10.toByte()
    const val MODEL_ID_1: Byte = 0x7F.toByte()
    const val MODEL_ID_2: Byte = 0x17.toByte()

    // High Addresses
    const val ADDR_HIGH_SYSTEM: Byte = 0x00.toByte()
    const val ADDR_HIGH_MULTI_COMMON: Byte = 0x36.toByte()
    const val ADDR_HIGH_MULTI_PART: Byte = 0x37.toByte()

    // System Controller Number Addresses (AddrHigh = 0x00, AddrMid = 0x00, Data List Page 58)
    const val ADDR_LOW_SYSTEM_CC_ASSIGN_1: Byte = 0x2C.toByte() // Default 0x10 (CC 16)
    const val ADDR_LOW_SYSTEM_CC_ASSIGN_2: Byte = 0x2D.toByte() // Default 0x11 (CC 17)
    const val DEFAULT_ASSIGN_1_CC: Int = 16 // 0x10
    const val DEFAULT_ASSIGN_2_CC: Int = 17 // 0x11

    // Multi Common Low Addresses (AddrHigh = 0x36, AddrMid = 0x00, Data List Page 59)
    const val ADDR_LOW_COMMON_PAN: Byte = 0x1F.toByte()           // 01..7F (Center 0x40)
    const val ADDR_LOW_COMMON_CUTOFF: Byte = 0x2A.toByte()        // 00..7F (Offset 0 = 0x40)
    const val ADDR_LOW_COMMON_RESONANCE: Byte = 0x2B.toByte()     // 00..7F (Offset 0 = 0x40)
    const val ADDR_LOW_COMMON_ASSIGN_KNOB_1: Byte = 0x2C.toByte() // 00..7F (Offset 0 = 0x40)
    const val ADDR_LOW_COMMON_ASSIGN_KNOB_2: Byte = 0x2D.toByte() // 00..7F (Offset 0 = 0x40)
    const val ADDR_LOW_COMMON_VOLUME: Byte = 0x38.toByte()        // 00..7F (Default 0x7F)
    const val ADDR_LOW_COMMON_PART_1_2_LINK: Byte = 0x44.toByte()

    // Arpeggio Common Switch (AddrHigh = 0x36, AddrMid = 0x30, AddrLow = 0x04, Data List Page 60)
    const val ADDR_LOW_COMMON_ARP_SWITCH: Byte = 0x04.toByte()    // 0x00 = off, 0x01 = on

    // Multi Master EQ Addresses (AddrHigh = 0x36, AddrMid = 0x10)
    const val ADDR_MID_MASTER_EQ: Byte = 0x10.toByte()
    const val ADDR_LOW_MEQ_BAND_1_GAIN: Byte = 0x00.toByte() // Low Gain
    const val ADDR_LOW_MEQ_BAND_2_GAIN: Byte = 0x04.toByte() // Low-Mid Gain
    const val ADDR_LOW_MEQ_BAND_3_GAIN: Byte = 0x08.toByte() // Mid Gain
    const val ADDR_LOW_MEQ_BAND_4_GAIN: Byte = 0x0C.toByte() // High-Mid Gain
    const val ADDR_LOW_MEQ_BAND_5_GAIN: Byte = 0x10.toByte() // High Gain

    private val MASTER_EQ_GAIN_OFFSETS = byteArrayOf(
        ADDR_LOW_MEQ_BAND_1_GAIN,
        ADDR_LOW_MEQ_BAND_2_GAIN,
        ADDR_LOW_MEQ_BAND_3_GAIN,
        ADDR_LOW_MEQ_BAND_4_GAIN,
        ADDR_LOW_MEQ_BAND_5_GAIN
    )

    // Multi Part Low Addresses
    const val ADDR_LOW_PART_BANK_MSB: Byte = 0x01.toByte()
    const val ADDR_LOW_PART_BANK_LSB: Byte = 0x02.toByte()
    const val ADDR_LOW_PART_PROGRAM_NUMBER: Byte = 0x03.toByte()
    const val ADDR_LOW_PART_RECEIVE_CHANNEL: Byte = 0x04.toByte() // 0x00..0x0F (Ch 1..16), 0x7F (Off)
    const val ADDR_LOW_PART_NOTE_LIMIT_LOW: Byte = 0x08.toByte()
    const val ADDR_LOW_PART_NOTE_LIMIT_HIGH: Byte = 0x09.toByte()
    const val ADDR_LOW_PART_VOLUME: Byte = 0x0E.toByte()
    const val ADDR_LOW_PART_PAN: Byte = 0x0F.toByte()
    const val ADDR_LOW_PART_REVERB_SEND: Byte = 0x12.toByte()
    const val ADDR_LOW_PART_CHORUS_SEND: Byte = 0x13.toByte()
    const val ADDR_LOW_PART_NOTE_SHIFT: Byte = 0x16.toByte()
    // Official MX49/MX61 Multi Part Receive Switch Bitmasks (Data List Page 61)
    // 37 pp 1F: bit6=PB, bit5=AT, bit4=PC, bit3=Bank, bit2=CC (Default 0x7C)
    // 37 pp 20: bit6=FC2, bit5=FC1, bit3=MW, bit2=Sustain/Sostenuto, bit1=Pan, bit0=Vol/Exp (Default 0x6F)
    // 37 pp 21: bit6=ASW2, bit5=ASW1, bit4=AKN2, bit3=AKN1, bit2=RB, bit1=BC, bit0=FS (Default 0x7F)
    const val ADDR_LOW_PART_RCV_SWITCH_1: Byte = 0x1F.toByte()
    const val ADDR_LOW_PART_RCV_SWITCH_2: Byte = 0x20.toByte()
    const val ADDR_LOW_PART_RCV_SWITCH_3: Byte = 0x21.toByte()
    const val ADDR_LOW_PART_CUTOFF: Byte = 0x2D.toByte()
    const val ADDR_LOW_PART_RESONANCE: Byte = 0x2E.toByte()
    const val ADDR_LOW_PART_RCV_MODULATION_SWITCH: Byte = 0x38.toByte()
    const val ADDR_LOW_PART_RCV_SUSTAIN_SWITCH: Byte = 0x3A.toByte() // 0x00 (Off), 0x01 (On)
    const val ADDR_LOW_PART_RCV_EXPRESSION_SWITCH: Byte = 0x3B.toByte() // 0x00 (Off), 0x01 (On)
    const val ADDR_LOW_PART_ASSIGN_KNOB_1_VALUE: Byte = 0x3C.toByte() // -64..+63 (Center 0x40)
    const val ADDR_LOW_PART_ASSIGN_KNOB_2_VALUE: Byte = 0x3D.toByte() // -64..+63 (Center 0x40)

    // Multi Common Insertion Switch (AddrHigh = 0x36, AddrMid = 0x00, AddrLow = 0x4C, 4 bytes bitmask)
    const val ADDR_LOW_COMMON_INSERTION_PART_SWITCH: Byte = 0x4C.toByte()

    // Multi Part Play Mode Insertion Switch (AddrHigh = 0x37, AddrMid = partIndex)
    const val ADDR_LOW_PART_PLAY_MODE_INS_SW: Byte = 0x11.toByte() // 0x00 = off, 0x01 = on
    const val ADDR_LOW_PART_INS_SW_ALT: Byte = 0x42.toByte()

    // Multi Part Insertion Effect / Compressor Parameters (AddrHigh = 0x37, AddrMid = partIndex)
    const val ADDR_LOW_PART_COMP_THRESHOLD: Byte = 0x30.toByte()
    const val ADDR_LOW_PART_COMP_OUTPUT_GAIN: Byte = 0x31.toByte()
    const val ADDR_LOW_PART_COMP_RATIO: Byte = 0x32.toByte()
    const val ADDR_LOW_PART_COMP_ATTACK: Byte = 0x33.toByte()
    const val ADDR_LOW_PART_COMP_RELEASE: Byte = 0x34.toByte()

    // Voice Insert Eff / Mixing Voice Edit Buffer Constants (Data List Pages 52, 58, 62, 63)
    const val ADDR_HIGH_PART_SET_CONTROL: Byte = 0x0D.toByte()
    const val ADDR_HIGH_VOICE_COMMON: Byte = 0x40.toByte()
    const val ADDR_MID_VOICE_COMMON: Byte = 0x00.toByte()
    const val ADDR_MID_VOICE_INSERTION_A: Byte = 0x03.toByte()
    const val ADDR_MID_VOICE_CONTROLLER: Byte = 0x06.toByte()

    // Official Yamaha MX49/MX61 User Normal Voice Bank (U001..U128 -> MSB 63, LSB 8, PC 0..127)
    const val USER_VOICE_BANK_MSB: Int = 63
    const val USER_VOICE_BANK_LSB: Int = 8
    const val MAX_USER_VOICE_SLOTS: Int = 128

    // Normal Voice Common Controller Sets 4 (default AKN1) & 5 (default AKN2) (Data List Page 63)
    const val ADDR_LOW_CTRL_SET_4_DEPTH: Byte = 0x0C.toByte()
    const val ADDR_LOW_CTRL_SET_4_SOURCE: Byte = 0x0D.toByte()
    const val ADDR_LOW_CTRL_SET_4_DEST: Byte = 0x0E.toByte() // 2 bytes
    const val ADDR_LOW_CTRL_SET_5_DEPTH: Byte = 0x10.toByte()
    const val ADDR_LOW_CTRL_SET_5_SOURCE: Byte = 0x11.toByte()
    const val ADDR_LOW_CTRL_SET_5_DEST: Byte = 0x12.toByte() // 2 bytes

    // Controller Set Source Codes (Data List Page 63)
    const val CTRL_SOURCE_AKN1: Byte = 0x08.toByte() // Assignable Knob 1
    const val CTRL_SOURCE_AKN2: Byte = 0x09.toByte() // Assignable Knob 2

    // Controller Set Destination Codes (Control List, Data List Page 52)
    const val CTRL_DEST_OFF_MSB: Byte = 0x00.toByte()
    const val CTRL_DEST_OFF_LSB: Byte = 0x00.toByte()       // 0 = off
    const val CTRL_DEST_VOLUME_MSB: Byte = 0x00.toByte()
    const val CTRL_DEST_VOLUME_LSB: Byte = 0x41.toByte()    // 65 = Volume (Common)
    const val CTRL_DEPTH_NEUTRAL: Byte = 0x40.toByte()      // 0
    const val CTRL_DEPTH_MAX_POSITIVE: Byte = 0x7F.toByte() // +63

    // Yamaha VCM / Classic Compressor Tables
    val COMPRESSOR_RATIO_LABELS = arrayOf("1.0:1", "1.5:1", "2.0:1", "3.0:1", "5.0:1", "7.0:1", "10:1", "20:1")
    val COMPRESSOR_ATTACK_VALUES = intArrayOf(
        1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 14, 16, 18, 20, 23, 26, 30, 35, 40,
        50, 60, 70, 80, 100, 120, 140, 160, 180, 200
    )
    val COMPRESSOR_RELEASE_VALUES = intArrayOf(
        10, 15, 25, 35, 45, 55, 65, 75, 85, 100, 115, 140, 170, 230, 340, 680,
        850, 1000, 1200, 1500, 1700, 2000, 2400, 3000
    )

    /**
     * Creates a single Parameter Change SysEx message.
     */
    fun buildParamChange(
        addrHigh: Byte,
        addrMid: Byte,
        addrLow: Byte,
        data: Byte
    ): ByteArray {
        return byteArrayOf(
            SYSEX_START,
            YAMAHA_ID,
            DEVICE_NUMBER,
            MODEL_ID_1,
            MODEL_ID_2,
            addrHigh,
            addrMid,
            addrLow,
            data,
            SYSEX_END
        )
    }

    /**
     * Creates a multi-byte Parameter Change SysEx message (e.g. 4-byte bitmask).
     */
    fun buildMultiByteParamChange(
        addrHigh: Byte,
        addrMid: Byte,
        addrLow: Byte,
        data: ByteArray
    ): ByteArray {
        val header = byteArrayOf(
            SYSEX_START,
            YAMAHA_ID,
            DEVICE_NUMBER,
            MODEL_ID_1,
            MODEL_ID_2,
            addrHigh,
            addrMid,
            addrLow
        )
        return header + data + byteArrayOf(SYSEX_END)
    }

    // --- Multi Common Messages ---

    fun setPart12Link(enabled: Boolean): ByteArray {
        val data = if (enabled) 0x01.toByte() else 0x00.toByte()
        return buildParamChange(ADDR_HIGH_MULTI_COMMON, 0x00.toByte(), ADDR_LOW_COMMON_PART_1_2_LINK, data)
    }

    // --- Multi Part Messages (partIndex: 0..15 for Parts 1..16) ---

    /**
     * Builds the Yamaha MX Master EQ Band Gain SysEx Parameter Change message:
     * `F0 43 10 7F 17 36 10 <addrLow> <dataByte> F7`
     *
     * @param bandIndex 0..4 corresponding to Bands 1..5 (Low, Low-Mid, Mid, High-Mid, High).
     *   Addresses: Band 1 = 0x00, Band 2 = 0x04, Band 3 = 0x08, Band 4 = 0x0C, Band 5 = 0x10.
     * @param uiGainValue 0..127 (center 64 = 0.0 dB, 0 = -12.0 dB, 127 = +12.0 dB).
     *   Mapped to Yamaha MX hardware data byte range 52..76 (0x34..0x4C, center 0x40 = 64 = 0 dB).
     */
    fun setMasterEqBandGain(bandIndex: Int, uiGainValue: Int): ByteArray {
        val clampedBand = bandIndex.coerceIn(0, 4)
        val addrLow = MASTER_EQ_GAIN_OFFSETS[clampedBand]
        val clampedUi = uiGainValue.coerceIn(0, 127)
        val dbOffset = when {
            clampedUi == 64 -> 0
            clampedUi > 64 -> kotlin.math.round(((clampedUi - 64) / 63f) * 12f).toInt()
            else -> kotlin.math.round(((clampedUi - 64) / 64f) * 12f).toInt()
        }
        val hardwareByte = (64 + dbOffset).coerceIn(52, 76).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_COMMON, ADDR_MID_MASTER_EQ, addrLow, hardwareByte)
    }

    /**
     * Converts a 0..127 UI EQ fader value (center 64 = 0.0 dB) to decibels (-12.0 .. +12.0 dB) in 0.5 dB steps.
     */
    fun rawToEqDb(rawValue: Int): Float {
        val clamped = rawValue.coerceIn(0, 127)
        val rawDb = when {
            clamped == 64 -> 0f
            clamped > 64 -> ((clamped - 64) / 63f) * 12f
            else -> ((clamped - 64) / 64f) * 12f
        }
        return kotlin.math.round(rawDb * 2f) / 2f
    }

    /**
     * Formats a 0..127 UI EQ fader value into a real-time dB label (e.g. "+2.5 dB", "0.0 dB", "-4.0 dB").
     */
    fun formatEqGainDb(rawValue: Int): String {
        val db = rawToEqDb(rawValue)
        return when {
            db > 0f -> String.format(java.util.Locale.US, "+%.1f dB", db)
            db < 0f -> String.format(java.util.Locale.US, "%.1f dB", db)
            else -> "0.0 dB"
        }
    }

    fun setPartBankMSB(partIndex: Int, msb: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = msb.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_BANK_MSB, clampedData)
    }

    fun setPartBankLSB(partIndex: Int, lsb: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = lsb.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_BANK_LSB, clampedData)
    }

    fun setPartProgramNumber(partIndex: Int, programNumber: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = programNumber.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_PROGRAM_NUMBER, clampedData)
    }

    /**
     * Sets the MIDI Receive Channel for a part.
     * @param channel 0..15 for MIDI channels 1..16, or 127 (0x7F) for Off.
     */
    fun setPartReceiveChannel(partIndex: Int, channel: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val channelByte = if (channel in 0..15) channel.toByte() else 0x7F.toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_RECEIVE_CHANNEL, channelByte)
    }

    /**
     * Creates the sequence of SysEx and MIDI messages required to switch Voices on the Yamaha MX:
     * 1. Pre-change silence: CC 64 = 0 (Sustain Off) and CC 123 = 0 (All Notes Off)
     * 2. Bank Select MSB (SysEx AddrLow: 0x01)
     * 3. Bank Select LSB (SysEx AddrLow: 0x02)
     * 4. Program Number (SysEx AddrLow: 0x03, Base-0: 0..127)
     * 5. Optional Channel Voice Bank Select MSB (CC 0), LSB (CC 32) and Program Change (0xC0) —
     *    omit (`includeChannelVoiceMessages = false`) when the target MIDI channel is shared (e.g. Ch 1 Layer)
     *    so Program Change never broadcasts onto other layered Parts.
     */
    fun createVoiceChangeMessages(
        partIndex: Int,
        msb: Int,
        lsb: Int,
        programChange: Int,
        includeChannelVoiceMessages: Boolean = true
    ): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15)
        val clampedMsb = msb.coerceIn(0, 127)
        val clampedLsb = lsb.coerceIn(0, 127)
        val clampedPc = programChange.coerceIn(0, 127)

        val channelStatus = (0xB0 or clampedPart).toByte()
        val pcStatus = (0xC0 or clampedPart).toByte()

        val msgs = mutableListOf(
            // Pre-change silence: CC 64 = 0 (Sustain Off) and CC 123 = 0 (All Notes Off)
            // Prevents stuck / ringing notes (such as bell / J-Pop timbres) without cutting reverb tail abruptly
            createControlChangeMessage(clampedPart, 64, 0),
            createControlChangeMessage(clampedPart, 123, 0),
            // SysEx Multi Part Parameter Change Sequence
            setPartBankMSB(clampedPart, clampedMsb),
            setPartBankLSB(clampedPart, clampedLsb),
            setPartProgramNumber(clampedPart, clampedPc)
        )
        if (includeChannelVoiceMessages) {
            // Standard MIDI Channel Voice Messages
            msgs.add(byteArrayOf(channelStatus, 0x00.toByte(), clampedMsb.toByte()))
            msgs.add(byteArrayOf(channelStatus, 0x20.toByte(), clampedLsb.toByte()))
            msgs.add(byteArrayOf(pcStatus, clampedPc.toByte()))
        }
        return msgs
    }

    // Controlled maximum Reverb & Chorus sends for Ch 1 Layer parts when not manually adjusted by the user
    // Prevents excessive delay/reverb tail ringing and summing distortion across 4 stacked layers (e.g. J-Pop Bell)
    const val MAX_DEFAULT_LAYER_REVERB_SEND: Int = 24
    const val MAX_DEFAULT_LAYER_CHORUS_SEND: Int = 16

    fun setPartVolume(partIndex: Int, volume: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = volume.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_VOLUME, clampedData)
    }

    /**
     * Builds the clean, strictly isolated volume dispatch sequence for a Multi Part:
     * 1. Official Yamaha MX49/MX61 Multi Part Volume SysEx (`F0 43 10 7F 17 37 <pp> 0E <vol> F7`).
     * 2. Standard MIDI `CC 07 (Main Volume)` ONLY when [exclusiveCcChannel] is non-null (0..15),
     *    meaning no other Part shares that MIDI channel.
     *
     * Never writes to `37 <pp> 00..01` (which would overwrite Part Mode / Bank Select MSB),
     * and never touches Arp Switch, Arp Hold, Reverb Send (`37 <pp> 12`), or Chorus Send (`37 <pp> 13`).
     */
    fun createPartVolumeMessages(
        partIndex: Int,
        volume: Int,
        exclusiveCcChannel: Int? = null
    ): List<ByteArray> {
        if (partIndex !in 0..15) return emptyList()
        val clampedVol = volume.coerceIn(0, 127)
        val msgs = mutableListOf<ByteArray>()
        msgs.add(setPartVolume(partIndex, clampedVol))
        if (exclusiveCcChannel != null && exclusiveCcChannel in 0..15) {
            msgs.add(createControlChangeMessage(exclusiveCcChannel, 7, clampedVol))
        }
        return msgs
    }

    /**
     * Deprecated legacy alias. Previously emitted `37 <pp> 00 00 <vol>`, which auto-incremented
     * over `37 <pp> 00` (Part Mode) and `37 <pp> 01` (Bank Select MSB), corrupting the Part's Voice
     * header and causing glitches/ringing on fader moves. Now delegates safely to official
     * Multi Part Volume (`37 <pp> 0E <vol>`).
     */
    @Deprecated(
        message = "Use setPartVolume(partIndex, volume) or createPartVolumeMessages(...) instead",
        replaceWith = ReplaceWith("setPartVolume(partIndex, volume)")
    )
    fun setPartVolumeNative(partIndex: Int, volume: Int): ByteArray {
        if (partIndex !in 0..15) return ByteArray(0)
        return setPartVolume(partIndex, volume)
    }

    /**
     * Returns the MIDI channel (1..15) on which channel-scoped `CC 07 (Main Volume)` may safely be sent
     * to change the volume of [partIndex] alone, or `null` when ONLY per-part SysEx (`37 <pp> 0E <vol>`)
     * must be used.
     *
     * Strictly returns `null` when:
     * - [partIndex] or [receiveChannel] is out of 0..15 (e.g. Off = 127);
     * - [receiveChannel] is `0` (`Ch 1` — the shared live keyboard / layer / spillover channel where
     *   Part 1 has `rcvVolExp = OFF` while Layer Parts have `rcvVolExp = ON`, so `CC 07` on Ch 1 can
     *   bleed across parts and push voices like J-Pop Bell into distortion);
     * - [part12Link] is enabled and [partIndex] is Part 1 or Part 2 (linked in hardware);
     * - any other Part shares [receiveChannel].
     */
    fun resolveExclusiveVolumeCcChannel(
        partIndex: Int,
        receiveChannel: Int,
        parts: List<MultiPartState>,
        part12Link: Boolean = false
    ): Int? {
        if (partIndex !in 0..15 || receiveChannel !in 0..15) return null
        if (receiveChannel == 0) return null
        if (part12Link && partIndex in 0..1) return null
        val shared = parts.any { other ->
            other.partIndex != partIndex && other.receiveChannel == receiveChannel
        }
        return if (shared) null else receiveChannel
    }

    /**
     * Returns true when [receiveChannel] is an exclusive MIDI channel (0..15) owned solely by [partIndex]
     * (no other Part shares it, and not coupled via hardware `Part 1-2 Link` on Parts 1..2).
     * Used to prevent channel-scoped MIDI CCs (e.g. AEG Release CC 72 / Attack CC 73 / Decay CC 75)
     * from bleeding across stacked Parts in `Ch 1 (Layer)`.
     */
    fun isExclusiveChannelForPart(
        partIndex: Int,
        receiveChannel: Int,
        parts: List<MultiPartState>,
        part12Link: Boolean = false
    ): Boolean {
        if (partIndex !in 0..15 || receiveChannel !in 0..15) return false
        if (part12Link && partIndex in 0..1) return false
        return parts.none { other ->
            val otherIdx = other.partIndex.coerceIn(0, 15)
            val otherRx = if (otherIdx == 0 && (other.receiveChannel == 127 || other.receiveChannel !in 0..15)) 0 else other.receiveChannel
            otherIdx != partIndex && otherRx == receiveChannel
        }
    }

    /**
     * Returns true when [part] is actively layered on Keyboard Channel 1 (`receiveChannel == 0`)
     * alongside at least one other active Part, explicitly flagged `isLayerSelected`, or coupled
     * via hardware `Part 1-2 Link` (`part12Link == true` for Part 1 & Part 2).
     */
    fun isPartInCh1Layer(
        part: MultiPartState,
        allParts: List<MultiPartState>,
        part12Link: Boolean = false
    ): Boolean {
        val pIdx = part.partIndex.coerceIn(0, 15)
        if (part12Link && pIdx in 0..1) return true
        val rxCh = if (pIdx == 0 && (part.receiveChannel == 127 || part.receiveChannel !in 0..15)) 0 else part.receiveChannel
        if (rxCh != 0) return false
        if (part.isLayerSelected) return true
        val ch1Count = allParts.count { other ->
            val otherIdx = other.partIndex.coerceIn(0, 15)
            val otherRx = if (otherIdx == 0 && (other.receiveChannel == 127 || other.receiveChannel !in 0..15)) 0 else other.receiveChannel
            otherRx == 0
        }
        return ch1Count > 1
    }

    /**
     * Resolves the Reverb Send (`37 <pp> 12`) to transmit for [part]:
     * - If [part] is in a Ch 1 Layer (or Part 1-2 Link) and the user has NOT manually edited its Reverb Send,
     *   clamps to [MAX_DEFAULT_LAYER_REVERB_SEND] (24) to prevent long ringing tails and bus saturation.
     * - Otherwise preserves the exact user value (0..127).
     */
    fun resolveEffectiveReverbSend(
        part: MultiPartState,
        allParts: List<MultiPartState>,
        part12Link: Boolean = false
    ): Int {
        val raw = part.reverbSend.coerceIn(0, 127)
        return if (isPartInCh1Layer(part, allParts, part12Link) && !part.hasCustomReverbSend) {
            raw.coerceAtMost(MAX_DEFAULT_LAYER_REVERB_SEND)
        } else {
            raw
        }
    }

    /**
     * Resolves the Chorus Send (`37 <pp> 13`) to transmit for [part]:
     * - If [part] is in a Ch 1 Layer (or Part 1-2 Link) and the user has NOT manually edited its Chorus Send,
     *   clamps to [MAX_DEFAULT_LAYER_CHORUS_SEND] (16) to prevent delay/chorus buildup and distortion.
     * - Otherwise preserves the exact user value (0..127).
     */
    fun resolveEffectiveChorusSend(
        part: MultiPartState,
        allParts: List<MultiPartState>,
        part12Link: Boolean = false
    ): Int {
        val raw = part.chorusSend.coerceIn(0, 127)
        return if (isPartInCh1Layer(part, allParts, part12Link) && !part.hasCustomChorusSend) {
            raw.coerceAtMost(MAX_DEFAULT_LAYER_CHORUS_SEND)
        } else {
            raw
        }
    }

    fun setPartPan(partIndex: Int, pan: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = pan.coerceIn(1, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_PAN, clampedData)
    }

    fun setPartReverbSend(partIndex: Int, reverb: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = reverb.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_REVERB_SEND, clampedData)
    }

    fun setPartChorusSend(partIndex: Int, chorus: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = chorus.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_CHORUS_SEND, clampedData)
    }

    fun setPartNoteShift(partIndex: Int, noteShift: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = noteShift.coerceIn(40, 88).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_NOTE_SHIFT, clampedData)
    }

    fun setPartNoteLimitLow(partIndex: Int, noteLimitLow: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = noteLimitLow.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_NOTE_LIMIT_LOW, clampedData)
    }

    fun setPartNoteLimitHigh(partIndex: Int, noteLimitHigh: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = noteLimitHigh.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_NOTE_LIMIT_HIGH, clampedData)
    }

    fun setPartCutoff(partIndex: Int, cutoff: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = cutoff.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_CUTOFF, clampedData)
    }

    fun setPartResonance(partIndex: Int, resonance: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = resonance.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_RESONANCE, clampedData)
    }

    /**
     * Sets the Modulation Wheel Receive Switch for a part (0x37 [part] 0x38 [0 or 1]).
     * When disabled (false / 0x00), the part ignores all incoming Modulation Wheel (CC 1) messages,
     * including from the physical keyboard's modulation wheel and external controllers.
     */
    fun setPartModulationReceiveSwitch(partIndex: Int, enabled: Boolean): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val data = if (enabled) 0x01.toByte() else 0x00.toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_RCV_MODULATION_SWITCH, data)
    }

    /**
     * Sets the Expression Pedal (CC 11) Receive Switch for a part (0x37 [part] 0x3B [0 or 1]).
     * - `enabled = true` (0x01): Part responds to Expression Pedal (CC 11), e.g., intentional Layer parts (Part 2 Strings/Pad).
     * - `enabled = false` (0x00): Part is isolated from Expression Pedal (CC 11), e.g., Part 1 Piano, fixed Organs, or external controller parts.
     */
    fun setPartExpressionReceiveSwitch(partIndex: Int, enabled: Boolean): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val data = if (enabled) 0x01.toByte() else 0x00.toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_RCV_EXPRESSION_SWITCH, data)
    }

    /**
     * Sets the Sustain Pedal (CC 64) Receive Switch for a part:
     * `F0 43 10 7F 17 37 <partByte> 3A <00|01> F7` (0x01 = ON, 0x00 = OFF).
     */
    fun setPartSustainReceiveSwitch(partIndex: Int, enabled: Boolean): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val data = if (enabled) 0x01.toByte() else 0x00.toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_RCV_SUSTAIN_SWITCH, data)
    }

    // --- Compressor & Insertion FX (VCM / Classic Compressor) ---

    fun formatCompressorThresholdDb(threshold: Int): String {
        val db = -48.0 + (threshold.coerceIn(0, 127) / 127.0) * 48.0
        return String.format(Locale.US, "%.1f dB", db)
    }

    fun formatCompressorOutputGainDb(gain: Int): String {
        val db = ((gain.coerceIn(0, 127) - 64) / 64.0) * 12.0
        return String.format(Locale.US, "%+.1f dB", db)
    }

    fun formatCompressorRatio(ratioIndex: Int): String {
        val idx = ratioIndex.coerceIn(0, COMPRESSOR_RATIO_LABELS.size - 1)
        return COMPRESSOR_RATIO_LABELS[idx]
    }

    fun formatCompressorAttackMs(attackIndex: Int): String {
        val idx = attackIndex.coerceIn(0, COMPRESSOR_ATTACK_VALUES.size - 1)
        return "${COMPRESSOR_ATTACK_VALUES[idx]} ms"
    }

    fun formatCompressorReleaseMs(releaseIndex: Int): String {
        val idx = releaseIndex.coerceIn(0, COMPRESSOR_RELEASE_VALUES.size - 1)
        return "${COMPRESSOR_RELEASE_VALUES[idx]} ms"
    }

    /**
     * Builds SysEx for Common Insertion Part Switch (Address 36 00 4C, 4 bytes).
     * Official Yamaha MX Data List (Page 60):
     * 1st byte (bit 6-0): reserved (0x00)
     * 2nd byte: bit 1 = Part 16, bit 0 = Part 15
     * 3rd byte: bit 6 = Part 14, bit 5 = Part 13, ..., bit 0 = Part 8
     * 4th byte: bit 6 = Part 7,  bit 5 = Part 6,  ..., bit 0 = Part 1
     */
    fun createInsertionPartSwitchMessage(enabledPartIndices: Set<Int>): ByteArray {
        val byte1 = 0x00.toByte()

        var b2 = 0
        if (15 in enabledPartIndices) b2 = b2 or (1 shl 1) // Part 16
        if (14 in enabledPartIndices) b2 = b2 or (1 shl 0) // Part 15
        val byte2 = (b2 and 0x7F).toByte()

        var b3 = 0
        for (i in 7..13) { // Parts 8..14
            if (i in enabledPartIndices) {
                b3 = b3 or (1 shl (i - 7))
            }
        }
        val byte3 = (b3 and 0x7F).toByte()

        var b4 = 0
        for (i in 0..6) { // Parts 1..7
            if (i in enabledPartIndices) {
                b4 = b4 or (1 shl i)
            }
        }
        val byte4 = (b4 and 0x7F).toByte()

        return buildMultiByteParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_INSERTION_PART_SWITCH,
            byteArrayOf(byte1, byte2, byte3, byte4)
        )
    }

    // Maximum number of Parts that can have Insertion Effects active simultaneously on Yamaha MX49/MX61
    const val MAX_INSERTION_PARTS = 4

    /**
     * Returns true when [voice] is an Organ / Rotary-dependent voice (preset ORG category, Tonewheel,
     * or named Organ/Rotary) that relies on its native Voice Insertion Effect (VCM Rotary Speaker)
     * and Modulation Wheel (CC 1) to control Rotary Speed (Slow/Fast).
     */
    fun isOrganVoice(voice: YamahaVoice): Boolean {
        val cat = voice.category.trim()
        val subCat = voice.subCategory.trim()
        val name = voice.name.trim()
        return cat.equals("ORG", ignoreCase = true) ||
            subCat.contains("Org", ignoreCase = true) ||
            subCat.equals("TnWhl", ignoreCase = true) ||
            name.contains("Organ", ignoreCase = true) ||
            name.contains("Rotar", ignoreCase = true)
    }

    /**
     * Returns true when [voice] is a Bell / J-Pop Chromatic Percussion voice whose native Voice Insertion Effect
     * (delay / modulation / boost) can cause long wet tails and bus saturation when stacked inside a `Ch 1 (Layer)`
     * and the physical keyboard volume is pushed high after closing the app.
     */
    fun isBellLayerVoice(voice: YamahaVoice): Boolean {
        if (isOrganVoice(voice)) return false
        val cat = voice.category.trim()
        val subCat = voice.subCategory.trim()
        val name = voice.name.trim()
        return (cat.equals("CP", ignoreCase = true) &&
            (subCat.contains("Bell", ignoreCase = true) || subCat.equals("SynBl", ignoreCase = true))) ||
            name.contains("J-Pop", ignoreCase = true) ||
            name.contains("JPop", ignoreCase = true)
    }

    /**
     * Resolves which Parts (up to [MAX_INSERTION_PARTS] = 4, the Yamaha MX49/MX61 hardware DSP limit)
     * should have their Insertion Effect enabled in Multi Common Insertion Part Switch (`36 00 4C`):
     *
     * 1. Parts with Compressor explicitly enabled (`isCompressorEnabled == true`).
     * 2. Parts with Organ voices (`isOrganVoice(part.voice)`) so VCM Rotary Speaker is ALWAYS preserved.
     * 3. Active keyboard/layer melodic parts (routed to Ch 1 / Layer) and primary melodic Parts 1..4
     *    (excluding Drum Part 10 unless Compressor is enabled, and excluding Bell / J-Pop voices when stacked in
     *    a Ch 1 Layer without Compressor so their native Insertion delay/gain does not saturate the layer bus).
     */
    fun resolveInsertionEnabledParts(
        parts: List<MultiPartState>,
        excludedPartIndices: Set<Int> = emptySet(),
        part12Link: Boolean = false
    ): Set<Int> {
        val selected = LinkedHashSet<Int>()

        // 1. Explicit Compressor parts always get priority
        for (part in parts) {
            val idx = part.partIndex.coerceIn(0, 15)
            if (idx !in excludedPartIndices && part.isCompressorEnabled) {
                selected.add(idx)
                if (selected.size >= MAX_INSERTION_PARTS) return selected
            }
        }

        // 2. Organ voices ALWAYS preserve their native Insertion Effect (VCM Rotary Speaker)
        for (part in parts) {
            val idx = part.partIndex.coerceIn(0, 15)
            if (idx !in excludedPartIndices && isOrganVoice(part.voice)) {
                selected.add(idx)
                if (selected.size >= MAX_INSERTION_PARTS) return selected
            }
        }

        // 3. Active keyboard/layer melodic parts (e.g. User Bank organs or EPs routed to Ch 1),
        //    excluding Bell / J-Pop voices in multi-part Ch 1 Layers so native Insertion FX cannot cause tail saturation
        for (part in parts) {
            val idx = part.partIndex.coerceIn(0, 15)
            val skipBellLayerInsert = isBellLayerVoice(part.voice) && isPartInCh1Layer(part, parts, part12Link)
            if (idx !in excludedPartIndices && idx != 9 && !skipBellLayerInsert && (part.receiveChannel == 0 || part.isLayerSelected)) {
                selected.add(idx)
                if (selected.size >= MAX_INSERTION_PARTS) return selected
            }
        }

        // 4. Primary melodic parts (Parts 1..4, factory MX default)
        for (part in parts) {
            val idx = part.partIndex.coerceIn(0, 15)
            val skipBellLayerInsert = isBellLayerVoice(part.voice) && isPartInCh1Layer(part, parts, part12Link)
            if (idx !in excludedPartIndices && idx in 0..3 && !skipBellLayerInsert) {
                selected.add(idx)
                if (selected.size >= MAX_INSERTION_PARTS) return selected
            }
        }

        return selected
    }

    /**
     * Updates Insertion Part Switch for a single part given the current multi-part state list,
     * while preserving Insertion Effects on other Compressor parts and Organ/native parts (max 4).
     */
    fun setPartInsertionEffectSwitch(partIndex: Int, enabled: Boolean, currentParts: List<MultiPartState>): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15)
        val updatedParts = currentParts.map { part ->
            if (part.partIndex == clampedPart) part.copy(isCompressorEnabled = enabled) else part
        }
        val targetPart = updatedParts.firstOrNull { it.partIndex == clampedPart }
        // If user explicitly turned Compressor OFF on a non-Organ part, exclude it from the bitmask;
        // if it is an Organ part, keep its Insertion FX bit ON so its native Rotary Speaker stays active.
        val excluded = if (!enabled && (targetPart == null || !isOrganVoice(targetPart.voice))) {
            setOf(clampedPart)
        } else {
            emptySet()
        }
        val indices = resolveInsertionEnabledParts(updatedParts, excludedPartIndices = excluded)
        return createInsertionPartSwitchMessage(indices)
    }

    /**
     * Directly switches InsSw inside the Part (02:Part -> 01:Play Mode -> InsSw):
     * - Multi Part Insertion Switch (0x37 [partIndex] 0x11 [00|01])
     * - Multi Part InsSw Alternative offset (0x37 [partIndex] 0x42 [00|01])
     * Note: Never modify offset 0x18 (which is Portamento Switch on Yamaha MX).
     */
    fun setPartInsertionSwitch(partIndex: Int, enabled: Boolean): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val data = if (enabled) 0x01.toByte() else 0x00.toByte()
        return listOf(
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_PLAY_MODE_INS_SW, data),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_INS_SW_ALT, data)
        )
    }

    /**
     * Configures Voice Insert Eff (02:Part -> 05:Voice Insert Eff) as CMP: VCM COMPRESSOR 376
     * (Category CMP, Algorithm VCM COMPRESSOR 376, Type MSB = 0x08, Type LSB = 0x00, Preset = 0x00 Basic).
     * Transmits to:
     * 1. Mixing Part Voice Edit Buffer (0D 00 00 [partIndex])
     * 2. Voice Insert Eff Type in Edit Buffer (40 03 00 [08] [00])
     * 3. Voice Insert Eff Preset in Edit Buffer (40 03 02 [00])
     * 4. Multi Part block (0x37 [partIndex] 0x40 [08] and 0x41 [00])
     * 5. Multi Part block (0x37 [partIndex] 0x30 [08] and 0x31 [00])
     */
    fun createSetPartCompressorTypeMessages(partIndex: Int, isVcm: Boolean = true): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val typeMsb: Byte = 0x08.toByte() // CMP Category
        val typeLsb: Byte = if (isVcm) 0x00.toByte() else 0x10.toByte() // 0x00 = VCM 376, 0x10 = Classic Comp

        return listOf(
            buildParamChange(ADDR_HIGH_PART_SET_CONTROL, 0x00.toByte(), 0x00.toByte(), clampedPart),
            buildMultiByteParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_INSERTION_A, 0x00.toByte(), byteArrayOf(typeMsb, typeLsb)),
            buildParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_INSERTION_A, 0x02.toByte(), 0x00.toByte()),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x40.toByte(), typeMsb),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x41.toByte(), typeLsb),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x30.toByte(), typeMsb),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x31.toByte(), typeLsb)
        )
    }

    fun setPartCompressorThreshold(partIndex: Int, threshold: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = threshold.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_THRESHOLD, clampedData)
    }

    fun setPartCompressorThresholdAll(partIndex: Int, threshold: Int): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = threshold.coerceIn(0, 127).toByte()
        return listOf(
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_THRESHOLD, clampedData),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x44.toByte(), clampedData),
            buildMultiByteParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_INSERTION_A, 0x04.toByte(), byteArrayOf(0x00.toByte(), clampedData))
        )
    }

    fun setPartCompressorOutputGain(partIndex: Int, outputGain: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = outputGain.coerceIn(0, 127).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_OUTPUT_GAIN, clampedData)
    }

    fun setPartCompressorOutputGainAll(partIndex: Int, outputGain: Int): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = outputGain.coerceIn(0, 127).toByte()
        return listOf(
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_OUTPUT_GAIN, clampedData),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x45.toByte(), clampedData),
            buildMultiByteParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_INSERTION_A, 0x06.toByte(), byteArrayOf(0x00.toByte(), clampedData))
        )
    }

    fun setPartCompressorRatio(partIndex: Int, ratio: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = ratio.coerceIn(0, COMPRESSOR_RATIO_LABELS.size - 1).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_RATIO, clampedData)
    }

    fun setPartCompressorRatioAll(partIndex: Int, ratio: Int): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = ratio.coerceIn(0, COMPRESSOR_RATIO_LABELS.size - 1).toByte()
        return listOf(
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_RATIO, clampedData),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x46.toByte(), clampedData),
            buildMultiByteParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_INSERTION_A, 0x08.toByte(), byteArrayOf(0x00.toByte(), clampedData))
        )
    }

    fun setPartCompressorAttack(partIndex: Int, attack: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = attack.coerceIn(0, COMPRESSOR_ATTACK_VALUES.size - 1).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_ATTACK, clampedData)
    }

    fun setPartCompressorAttackAll(partIndex: Int, attack: Int): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = attack.coerceIn(0, COMPRESSOR_ATTACK_VALUES.size - 1).toByte()
        return listOf(
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_ATTACK, clampedData),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x47.toByte(), clampedData),
            buildMultiByteParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_INSERTION_A, 0x0A.toByte(), byteArrayOf(0x00.toByte(), clampedData))
        )
    }

    fun setPartCompressorRelease(partIndex: Int, release: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = release.coerceIn(0, COMPRESSOR_RELEASE_VALUES.size - 1).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_RELEASE, clampedData)
    }

    fun setPartCompressorReleaseAll(partIndex: Int, release: Int): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val clampedData = release.coerceIn(0, COMPRESSOR_RELEASE_VALUES.size - 1).toByte()
        return listOf(
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_COMP_RELEASE, clampedData),
            buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, 0x48.toByte(), clampedData),
            buildMultiByteParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_INSERTION_A, 0x0C.toByte(), byteArrayOf(0x00.toByte(), clampedData))
        )
    }

    // --- Safety Flush & Anti-Stuck Notes Commands ---

    /**
     * Builds safety flush messages for a specific MIDI channel (0..15):
     * - CC 64 = 0 (Release Sustain Pedal)
     * - CC 123 = 0 (All Notes Off)
     * - CC 120 = 0 (All Sound Off)
     * - CC 121 = 0 (Reset All Controllers)
     */
    fun createChannelFlushMessages(channel: Int): List<ByteArray> {
        if (channel !in 0..15) return emptyList()
        val status = (0xB0 or channel).toByte()
        return listOf(
            byteArrayOf(status, 64.toByte(), 0x00.toByte()),  // CC 64: Sustain Pedal OFF
            byteArrayOf(status, 123.toByte(), 0x00.toByte()), // CC 123: All Notes Off
            byteArrayOf(status, 120.toByte(), 0x00.toByte()), // CC 120: All Sound Off
            byteArrayOf(status, 121.toByte(), 0x00.toByte())  // CC 121: Reset All Controllers
        )
    }

    /**
     * Builds safety flush messages across all 16 MIDI channels to eliminate any stuck notes.
     */
    fun createAllChannelsFlushMessages(): List<ByteArray> {
        val list = mutableListOf<ByteArray>()
        for (ch in 0..15) {
            list.addAll(createChannelFlushMessages(ch))
        }
        return list
    }

    /**
     * Creates a safe sequence for changing the Receive Channel of a Part without leaving hanging notes:
     * 1. Flush old channel (CC 64=0, CC 123=0, CC 120=0)
     * 2. Send Receive Channel SysEx Parameter Change
     * 3. Flush target channel (CC 64=0, CC 123=0)
     */
    fun createSafeReceiveChannelChangeSequence(
        partIndex: Int,
        oldChannel: Int,
        newChannel: Int
    ): List<ByteArray> {
        val list = mutableListOf<ByteArray>()

        // 1. Flush old channel if valid
        if (oldChannel in 0..15) {
            list.addAll(createChannelFlushMessages(oldChannel))
        }

        // 2. SysEx Parameter Change for Receive Channel (0x37 [part] 0x04 [channel])
        list.add(setPartReceiveChannel(partIndex, newChannel))

        // 3. Flush target channel if valid
        if (newChannel in 0..15) {
            list.addAll(createChannelFlushMessages(newChannel))
        }

        return list
    }

    /**
     * Builds Panic messages (All Sound Off, All Notes Off, Reset All Controllers) for all 16 channels.
     */
    fun buildPanicMessages(): List<ByteArray> {
        return createAllChannelsFlushMessages()
    }

    /**
     * Builds a standard MIDI Control Change (CC) message.
     * @param channel 0..15 (MIDI Channels 1..16)
     * @param controller 0..127 (e.g. 1 for Modulation Wheel / Rotary Speed, 64 for Sustain Pedal)
     * @param value 0..127
     */
    fun createControlChangeMessage(channel: Int, controller: Int, value: Int): ByteArray {
        val status = (0xB0 or channel.coerceIn(0, 15)).toByte()
        val cc = controller.coerceIn(0, 127).toByte()
        val data = value.coerceIn(0, 127).toByte()
        return byteArrayOf(status, cc, data)
    }

    /**
     * Builds a standard MIDI Note Off (0x80..0x8F) message for releasing spillover notes on a target MIDI channel.
     * @param channel 0..15 (MIDI Channels 1..16)
     * @param note 0..127
     * @param velocity 0..127 (default 0)
     */
    fun createNoteOffMessage(channel: Int, note: Int, velocity: Int = 0): ByteArray {
        val status = (0x80 or channel.coerceIn(0, 15)).toByte()
        val n = note.coerceIn(0, 127).toByte()
        val v = velocity.coerceIn(0, 127).toByte()
        return byteArrayOf(status, n, v)
    }

    /**
     * Formats bytes to hex string for logging and debugging.
     */
    fun toHexString(bytes: ByteArray): String {
        return bytes.joinToString(" ") { String.format("%02X", it) }
    }

    // Rhythm Pattern Addresses (AddrHigh = 0x36, AddrMid = 0x00, AddrLow = 0x47 / 0x49)
    const val ADDR_LOW_COMMON_RHYTHM_PATTERN_NO: Byte = 0x47.toByte()
    const val ADDR_LOW_COMMON_AUTO_KEY_ON_START: Byte = 0x49.toByte()

    // Multi Tempo Address (AddrHigh = 0x36, AddrMid = 0x30, AddrLow = 0x02)
    const val ADDR_MID_COMMON_TEMPO: Byte = 0x30.toByte()
    const val ADDR_LOW_COMMON_TEMPO: Byte = 0x02.toByte()

    // Realtime Transport constants
    val MIDI_REALTIME_START: ByteArray = byteArrayOf(0xFA.toByte())
    val MIDI_REALTIME_CONTINUE: ByteArray = byteArrayOf(0xFB.toByte())
    val MIDI_REALTIME_STOP: ByteArray = byteArrayOf(0xFC.toByte())

    /**
     * Sets the Rhythm Pattern Number (1..208) on Yamaha MX Multi Common.
     * SysEx Address: 36 00 47 (2 bytes: MSB, LSB)
     * idx = patternNumber - 1 (0..207)
     * msb = idx / 128 (0x00 or 0x01)
     * lsb = idx % 128 (0x00..0x7F)
     */
    fun setRhythmPattern(patternNumber: Int): ByteArray {
        val clampedIdx = (patternNumber - 1).coerceIn(0, 207)
        val msb = (clampedIdx / 128).toByte()
        val lsb = (clampedIdx % 128).toByte()
        return buildMultiByteParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_RHYTHM_PATTERN_NO,
            byteArrayOf(msb, lsb)
        )
    }

    /**
     * Sets Auto Key On Start (starts rhythm pattern playback when keys are pressed).
     * SysEx Address: 36 00 49 (1 byte: 0 = Off, 1 = On)
     */
    fun setAutoKeyOnStart(enabled: Boolean): ByteArray {
        return buildParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_AUTO_KEY_ON_START,
            if (enabled) 0x01.toByte() else 0x00.toByte()
        )
    }

    /**
     * Sets Performance / Rhythm Tempo (5..300 BPM).
     * SysEx Address: 36 30 02 (2 bytes: MSB, LSB)
     * msb = bpm / 128
     * lsb = bpm % 128
     */
    fun setRhythmTempo(bpm: Int): ByteArray {
        val clampedBpm = bpm.coerceIn(5, 300)
        val msb = (clampedBpm / 128).toByte()
        val lsb = (clampedBpm % 128).toByte()
        return buildMultiByteParamChange(
            ADDR_HIGH_MULTI_COMMON,
            ADDR_MID_COMMON_TEMPO,
            ADDR_LOW_COMMON_TEMPO,
            byteArrayOf(msb, lsb)
        )
    }

    /**
     * Sets the Drum Kit on Part 10 (MIDI Channel 10 = index 9) using both SysEx and standard MIDI CC/PC.
     */
    fun createPart10DrumKitMessages(bankMsb: Int, bankLsb: Int, programChange: Int): List<ByteArray> {
        return createVoiceChangeMessages(
            partIndex = 9,
            msb = bankMsb,
            lsb = bankLsb,
            programChange = programChange
        )
    }

    /**
     * Sets the Volume on Part 10 (MIDI Channel 10 = index 9) using official Multi Part SysEx (0x0E) and CC 7.
     */
    fun createPart10VolumeMessages(volume: Int): List<ByteArray> {
        return createPartVolumeMessages(partIndex = 9, volume = volume, exclusiveCcChannel = 9)
    }

    // Performance Common Arpeggio Addresses (AddrHigh = 0x30, AddrMid = 0x00)
    const val ADDR_HIGH_PERF_COMMON: Byte = 0x30.toByte()
    const val ADDR_LOW_PERF_COMMON_ARP_SWITCH: Byte = 0x14.toByte() // 0x00 = Off, 0x01 = On
    const val ADDR_LOW_PERF_COMMON_ARP_HOLD: Byte = 0x15.toByte()   // 0x00 = sync-off, 0x01 = off, 0x02 = on

    // Multi Part Arpeggio Addresses (AddrHigh = 0x38, AddrMid = partIndex)
    const val ADDR_HIGH_MULTI_PART_ARP: Byte = 0x38.toByte()
    const val ADDR_LOW_PART_ARP_SWITCH: Byte = 0x00.toByte() // 0x00 = Off, 0x01 = On
    const val ADDR_LOW_PART_ARP_HOLD: Byte = 0x07.toByte()   // 0x00 = sync-off, 0x01 = off, 0x02 = on

    // Arp Hold data values per Yamaha MX49/MX61 Data List
    const val ARP_HOLD_SYNC_OFF: Int = 0x00
    const val ARP_HOLD_OFF: Int = 0x01
    const val ARP_HOLD_ON: Int = 0x02

    // Multi Common Addresses for Keyboard Mode and Split Point
    const val ADDR_LOW_COMMON_KEYBOARD_MODE: Byte = 0x41.toByte()
    const val ADDR_LOW_COMMON_SPLIT_POINT: Byte = 0x42.toByte()

    // Multi Part Synthesis Addresses (AddrHigh = 0x37, AddrMid = partIndex)
    // NOTE: Do NOT write 2-byte Detune to 0x10 — offset 0x10 is Dry Level and offset 0x11 is Part Insertion Switch (InsSw).
    // Writing 0x08 0x00 at 0x10 overwrites 0x11 with 0x00 and disables Organ Rotary Speaker Insertion FX.
    const val ADDR_LOW_PART_AEG_ATTACK: Byte = 0x23.toByte()
    const val ADDR_LOW_PART_AEG_DECAY: Byte = 0x24.toByte()
    const val ADDR_LOW_PART_AEG_RELEASE: Byte = 0x26.toByte()

    /**
     * Sets Performance Common Arpeggio Switch (0x30 0x00 0x14 [0=Off, 1=On]).
     * SysEx: F0 43 10 7F 17 30 00 14 <data> F7
     */
    fun setCommonArpSwitch(enabled: Boolean): ByteArray {
        return buildParamChange(
            ADDR_HIGH_PERF_COMMON,
            0x00.toByte(),
            ADDR_LOW_PERF_COMMON_ARP_SWITCH,
            if (enabled) 0x01.toByte() else 0x00.toByte()
        )
    }

    /**
     * Sets Performance Common Arpeggio Hold (0x30 0x00 0x15 [0=sync-off, 1=off, 2=on]).
     * SysEx: F0 43 10 7F 17 30 00 15 <mode> F7
     */
    fun setCommonArpHold(mode: Int = ARP_HOLD_OFF): ByteArray {
        return buildParamChange(
            ADDR_HIGH_PERF_COMMON,
            0x00.toByte(),
            ADDR_LOW_PERF_COMMON_ARP_HOLD,
            mode.coerceIn(0, 2).toByte()
        )
    }

    /**
     * Sets the Arpeggio Switch for a Part (0x38 [partIndex] 0x00 [0=Off, 1=On]).
     * SysEx: F0 43 10 7F 17 38 <pp> 00 <data> F7
     */
    fun setPartArpSwitch(partIndex: Int, enabled: Boolean): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        return buildParamChange(
            ADDR_HIGH_MULTI_PART_ARP,
            clampedPart,
            ADDR_LOW_PART_ARP_SWITCH,
            if (enabled) 0x01.toByte() else 0x00.toByte()
        )
    }

    /**
     * Sets the Arpeggio Hold for a Part (0x38 [partIndex] 0x07 [0=sync-off, 1=off, 2=on]).
     * SysEx: F0 43 10 7F 17 38 <pp> 07 <mode> F7
     */
    fun setPartArpHold(partIndex: Int, mode: Int = ARP_HOLD_OFF): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        return buildParamChange(
            ADDR_HIGH_MULTI_PART_ARP,
            clampedPart,
            ADDR_LOW_PART_ARP_HOLD,
            mode.coerceIn(0, 2).toByte()
        )
    }

    /**
     * Builds messages to turn OFF Common Arp Switch/Hold and a single melodic Part's Arp Switch/Hold
     * (skips Drum Part 10 = index 9).
     */
    fun createMelodicPartArpOffMessages(partIndex: Int): List<ByteArray> {
        if (partIndex !in 0..15 || partIndex == 9) return emptyList()
        return listOf(
            setMultiCommonArpSwitch(false),
            setCommonArpSwitch(false),
            setCommonArpHold(ARP_HOLD_OFF),
            setPartArpSwitch(partIndex, false),
            setPartArpHold(partIndex, ARP_HOLD_OFF)
        )
    }

    /**
     * Builds messages to turn OFF Common Arp Switch/Hold and both Arpeggio Switch and Arp Hold
     * on all melodic parts (Parts 1..9 and 11..16, excluding Drum Part 10).
     * Must be transmitted AFTER Voice Change messages so Voice-linked Arp settings cannot re-enable Arp/Hold.
     */
    fun createMelodicPartsArpOffMessages(): List<ByteArray> {
        val list = mutableListOf<ByteArray>()
        // Common Arp Switch = OFF & Common Arp Hold = OFF
        list.add(setCommonArpSwitch(false))
        list.add(setCommonArpHold(ARP_HOLD_OFF))
        for (i in 0..15) {
            if (i != 9) { // skip Part 10 (drums)
                list.add(setPartArpSwitch(i, false))
                list.add(setPartArpHold(i, ARP_HOLD_OFF))
            }
        }
        return list
    }

    /**
     * Builds clean Sustain/Hold/Notes release messages across all 16 MIDI channels for Edit Buffer
     * preparation before `[STORE]` on the Yamaha MX:
     * - CC 64 = 0 (Damper / Sustain Pedal OFF)
     * - CC 66 = 0 (Sostenuto Pedal OFF)
     * - CC 123 = 0 (All Notes Off)
     *
     * Intentionally omits CC 121 (Reset All Controllers) and CC 1 (Modulation) so Organ Rotary Speaker
     * modulation state is preserved without interference.
     */
    fun createEditBufferCleanHoldMessages(): List<ByteArray> {
        val list = mutableListOf<ByteArray>()
        for (ch in 0..15) {
            list.add(createControlChangeMessage(ch, 64, 0))  // Sustain Pedal OFF
            list.add(createControlChangeMessage(ch, 66, 0))  // Sostenuto Pedal OFF
            list.add(createControlChangeMessage(ch, 123, 0)) // All Notes Off
        }
        return list
    }

    /**
     * Sets Multi Common Keyboard Mode (0 = Single, 1 = Layer, 2 = Split).
     * SysEx: F0 43 10 7F 17 36 00 41 <mode> F7
     */
    fun setKeyboardMode(mode: Int): ByteArray {
        return buildParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_KEYBOARD_MODE,
            mode.coerceIn(0, 2).toByte()
        )
    }

    /**
     * Sets Multi Common Split Point (MIDI Note 1..127, default C3 = 60 / 0x3C or 0x48).
     * SysEx: F0 43 10 7F 17 36 00 42 <note> F7
     */
    fun setSplitPoint(note: Int): ByteArray {
        return buildParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_SPLIT_POINT,
            note.coerceIn(1, 127).toByte()
        )
    }

    /**
     * Sets Part AEG Attack Time via SysEx (0..127, default 64 = 0x40).
     * SysEx: F0 43 10 7F 17 37 <pp> 23 <attack> F7
     */
    fun setPartAegAttack(partIndex: Int, attack: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        return buildParamChange(
            ADDR_HIGH_MULTI_PART,
            clampedPart,
            ADDR_LOW_PART_AEG_ATTACK,
            attack.coerceIn(0, 127).toByte()
        )
    }

    /**
     * Sets Part AEG Decay Time via SysEx (0..127, default 64 = 0x40).
     * SysEx: F0 43 10 7F 17 37 <pp> 24 <decay> F7
     */
    fun setPartAegDecay(partIndex: Int, decay: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        return buildParamChange(
            ADDR_HIGH_MULTI_PART,
            clampedPart,
            ADDR_LOW_PART_AEG_DECAY,
            decay.coerceIn(0, 127).toByte()
        )
    }

    /**
     * Sets Part AEG Release Time via SysEx (0..127, default 64 = 0x40).
     * SysEx: F0 43 10 7F 17 37 <pp> 26 <release> F7
     */
    fun setPartAegRelease(partIndex: Int, release: Int): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        return buildParamChange(
            ADDR_HIGH_MULTI_PART,
            clampedPart,
            ADDR_LOW_PART_AEG_RELEASE,
            release.coerceIn(0, 127).toByte()
        )
    }

    // =========================================================================
    // OFFICIAL MX49/MX61 KNOB CLEANUP, RECEIVE SWITCHES & ASSIGN 1/2 ROUTING
    // Verified against Yamaha MX49/MX61 Data List (Pages 52, 58, 59, 60, 61, 63)
    // =========================================================================

    /**
     * Sets System Control Number for Assign 1 (`00 00 2C <cc>`, Data List Page 58).
     * Default is CC 16 (`0x10`) so Assign 1 never collides with CC 7 (Volume) or CC 10 (Pan).
     */
    fun setSystemAssign1ControlNumber(ccNumber: Int = DEFAULT_ASSIGN_1_CC): ByteArray {
        return buildParamChange(
            ADDR_HIGH_SYSTEM,
            0x00.toByte(),
            ADDR_LOW_SYSTEM_CC_ASSIGN_1,
            ccNumber.coerceIn(0, 95).toByte()
        )
    }

    /**
     * Sets System Control Number for Assign 2 (`00 00 2D <cc>`, Data List Page 58).
     * Default is CC 17 (`0x11`) so Assign 2 never collides with CC 7 (Volume) or CC 10 (Pan).
     */
    fun setSystemAssign2ControlNumber(ccNumber: Int = DEFAULT_ASSIGN_2_CC): ByteArray {
        return buildParamChange(
            ADDR_HIGH_SYSTEM,
            0x00.toByte(),
            ADDR_LOW_SYSTEM_CC_ASSIGN_2,
            ccNumber.coerceIn(0, 95).toByte()
        )
    }

    /**
     * Sets Multi Common Pan Offset (`36 00 1F <pan>`, Data List Page 59). Center = 64 (`0x40`).
     */
    fun setMultiCommonPan(pan: Int = 64): ByteArray {
        return buildParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_PAN,
            pan.coerceIn(1, 127).toByte()
        )
    }

    /**
     * Sets Multi Common Assign Knob 1 Offset (`36 00 2C <val>`, Data List Page 59). Neutral = 64 (`0x40`).
     */
    fun setMultiCommonAssignKnob1(value: Int = 64): ByteArray {
        return buildParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_ASSIGN_KNOB_1,
            value.coerceIn(0, 127).toByte()
        )
    }

    /**
     * Sets Multi Common Assign Knob 2 Offset (`36 00 2D <val>`, Data List Page 59). Neutral = 64 (`0x40`).
     */
    fun setMultiCommonAssignKnob2(value: Int = 64): ByteArray {
        return buildParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_ASSIGN_KNOB_2,
            value.coerceIn(0, 127).toByte()
        )
    }

    /**
     * Sets Multi Common Volume (`36 00 38 <vol>`, Data List Page 59). Default = 127 (`0x7F`).
     */
    fun setMultiCommonVolume(volume: Int = 127): ByteArray {
        return buildParamChange(
            ADDR_HIGH_MULTI_COMMON,
            0x00.toByte(),
            ADDR_LOW_COMMON_VOLUME,
            volume.coerceIn(0, 127).toByte()
        )
    }

    /**
     * Sets official MX49/MX61 Arpeggio Common Switch (`36 30 04 <00|01>`, Data List Page 60).
     */
    fun setMultiCommonArpSwitch(enabled: Boolean): ByteArray {
        return buildParamChange(
            ADDR_HIGH_MULTI_COMMON,
            ADDR_MID_COMMON_TEMPO, // 0x30
            ADDR_LOW_COMMON_ARP_SWITCH,
            if (enabled) 0x01.toByte() else 0x00.toByte()
        )
    }

    /**
     * Cleans residual Multi Common Knob offsets (Pan, Cutoff, Resonance, Assign 1 & 2, Common Volume)
     * and enforces standard System CC numbers for Assign 1 (CC 16) and Assign 2 (CC 17) so physical knobs
     * never carry over coupled Pan/Volume functions from a previous Performance in the Edit Buffer.
     */
    fun createEditBufferKnobCleanMessages(): List<ByteArray> {
        return listOf(
            setSystemAssign1ControlNumber(DEFAULT_ASSIGN_1_CC),
            setSystemAssign2ControlNumber(DEFAULT_ASSIGN_2_CC),
            setMultiCommonPan(64),
            buildParamChange(ADDR_HIGH_MULTI_COMMON, 0x00.toByte(), ADDR_LOW_COMMON_CUTOFF, 0x40.toByte()),
            buildParamChange(ADDR_HIGH_MULTI_COMMON, 0x00.toByte(), ADDR_LOW_COMMON_RESONANCE, 0x40.toByte()),
            setMultiCommonAssignKnob1(64),
            setMultiCommonAssignKnob2(64),
            setMultiCommonVolume(127),
            setMultiCommonArpSwitch(false)
        )
    }

    /**
     * Official MX49/MX61 Multi Part Receive Switch Byte 1 (`37 pp 1F`, Data List Page 61).
     * - bit 6 (0x40): Receive Pitch Bend
     * - bit 5 (0x20): Receive Aftertouch
     * - bit 4 (0x10): Receive Program Change
     * - bit 3 (0x08): Receive Bank Select
     * - bit 2 (0x04): Receive Control Change
     * Default = 0x7C (all enabled).
     */
    fun setPartReceiveSwitch1(
        partIndex: Int,
        rcvPb: Boolean = true,
        rcvAt: Boolean = true,
        rcvPc: Boolean = true,
        rcvBank: Boolean = true,
        rcvCc: Boolean = true
    ): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        var mask = 0
        if (rcvPb) mask = mask or 0x40
        if (rcvAt) mask = mask or 0x20
        if (rcvPc) mask = mask or 0x10
        if (rcvBank) mask = mask or 0x08
        if (rcvCc) mask = mask or 0x04
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_RCV_SWITCH_1, (mask and 0x7F).toByte())
    }

    /**
     * Official MX49/MX61 Multi Part Receive Switch Byte 2 (`37 pp 20`, Data List Page 61).
     * - bit 6 (0x40): Receive FC2
     * - bit 5 (0x20): Receive FC1
     * - bit 4 (0x10): reserved (0)
     * - bit 3 (0x08): Receive Modulation Wheel (CC 1)
     * - bit 2 (0x04): Receive Sustain / Sostenuto (CC 64 / CC 66)
     * - bit 1 (0x02): Receive Pan (CC 10)
     * - bit 0 (0x01): Receive Volume / Expression (CC 7 / CC 11)
     * Default = 0x6F (all enabled).
     */
    fun setPartReceiveSwitch2(
        partIndex: Int,
        rcvVolExp: Boolean,
        rcvPan: Boolean,
        rcvSustain: Boolean,
        rcvModulation: Boolean,
        rcvFc1: Boolean = true,
        rcvFc2: Boolean = true
    ): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        var mask = 0
        if (rcvFc2) mask = mask or 0x40
        if (rcvFc1) mask = mask or 0x20
        if (rcvModulation) mask = mask or 0x08
        if (rcvSustain) mask = mask or 0x04
        if (rcvPan) mask = mask or 0x02
        if (rcvVolExp) mask = mask or 0x01
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_RCV_SWITCH_2, (mask and 0x7F).toByte())
    }

    /**
     * Official MX49/MX61 Multi Part Receive Switch Byte 3 (`37 pp 21`, Data List Page 61).
     * - bit 6 (0x40): Receive Assignable Switch 2 (ASW2)
     * - bit 5 (0x20): Receive Assignable Switch 1 (ASW1)
     * - bit 4 (0x10): Receive Assignable Knob 2 (AKN2)
     * - bit 3 (0x08): Receive Assignable Knob 1 (AKN1)
     * - bit 2 (0x04): Receive Ribbon (RB)
     * - bit 1 (0x02): Receive Breath Controller (BC)
     * - bit 0 (0x01): Receive Foot Switch (FS)
     * Default = 0x7F (all enabled).
     */
    fun setPartReceiveSwitch3(
        partIndex: Int,
        rcvAkn1: Boolean,
        rcvAkn2: Boolean,
        rcvFs: Boolean = true,
        rcvBc: Boolean = true,
        rcvRb: Boolean = true,
        rcvAsw1: Boolean = true,
        rcvAsw2: Boolean = true
    ): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        var mask = 0
        if (rcvAsw2) mask = mask or 0x40
        if (rcvAsw1) mask = mask or 0x20
        if (rcvAkn2) mask = mask or 0x10
        if (rcvAkn1) mask = mask or 0x08
        if (rcvRb) mask = mask or 0x04
        if (rcvBc) mask = mask or 0x02
        if (rcvFs) mask = mask or 0x01
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_RCV_SWITCH_3, (mask and 0x7F).toByte())
    }

    /**
     * Sets Multi Part Assignable Knob 1 Value (`37 pp 3C <val>`, Data List Page 61). Neutral = 64 (`0x40`).
     */
    fun setPartAssignKnob1Value(partIndex: Int, value: Int = 64): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_ASSIGN_KNOB_1_VALUE, value.coerceIn(0, 127).toByte())
    }

    /**
     * Sets Multi Part Assignable Knob 2 Value (`37 pp 3D <val>`, Data List Page 61). Neutral = 64 (`0x40`).
     */
    fun setPartAssignKnob2Value(partIndex: Int, value: Int = 64): ByteArray {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        return buildParamChange(ADDR_HIGH_MULTI_PART, clampedPart, ADDR_LOW_PART_ASSIGN_KNOB_2_VALUE, value.coerceIn(0, 127).toByte())
    }

    /**
     * Canonical rule for whether [part] should receive Expression Pedal (`FC1` / `CC 11`) / shared Volume (`CC 7`):
     * - When `common.expressionPedalTarget` explicitly targets a Part (P1..P4), returns `true` ONLY for that active Part
     *   and `false` for all other Parts.
     * - When set to `VOICE_DEFAULT`: OFF for Part 1 (main Piano) and fixed Organs (preserving Rotary/Organ stability);
     *   ON for intentional Layer parts (unless isolated by Assign 1/2 knob volume assignment).
     */
    fun shouldPartReceiveExpression(
        part: MultiPartState,
        common: MultiCommonState
    ): Boolean {
        val exprIdx = common.expressionPedalTarget.targetPartIndex
        if (exprIdx != null) {
            val pIdx = part.partIndex.coerceIn(0, 15)
            val rxCh = if (pIdx == 0 && (part.receiveChannel == 127 || part.receiveChannel !in 0..15)) 0 else part.receiveChannel
            return (rxCh in 0..15) && (pIdx == exprIdx)
        }
        if (part.partIndex == 0) return false
        if (isOrganVoice(part.voice)) return false

        val cat = part.voice.category.trim()
        val subCat = part.voice.subCategory.trim()
        val isPart2Layer = part.partIndex == 1 && (
            common.part12Link ||
                part.receiveChannel == 0 ||
                part.isLayerSelected ||
                cat.equals("STR", ignoreCase = true) ||
                cat.equals("PAD", ignoreCase = true) ||
                subCat.equals("Layer", ignoreCase = true)
            )
        return part.isLayerSelected || isPart2Layer
    }

    /**
     * Resolves the official MX49/MX61 Receive Switch flags (`37 pp 20` & `37 pp 21`) for [part]
     * given the full Performance parts list, Expression Pedal target, and Assign 1/2 knob assignments:
     *
     * - `rcvAssignKnob1`: When Assign 1 targets a specific Part (P1..P4 Volume), ON ONLY for that Part and OFF for all others.
     *   When set to `VOICE_DEFAULT`, ON for all active parts.
     * - `rcvAssignKnob2`: Same strict isolation for Assign 2.
     * - `rcvFc1` (bit 5 of `37 pp 20`) & `rcvVolumeExpression` (bit 0 of `37 pp 20`):
     *   * When `common.expressionPedalTarget` targets a specific Part (e.g. Part 2), BOTH `rcvFc1` and `rcvVolumeExpression`
     *     are ON ONLY for that active target Part and OFF on all other Parts — without touching `rcvModulation` (bit 3,
     *     essential for Organ Rotary Speaker), `rcvSustain` (bit 2), or `rcvPan` (bit 1).
     *   * When `expressionPedalTarget == VOICE_DEFAULT`, `rcvFc1` stays ON (default) and `rcvVolumeExpression` is OFF
     *     when the Part is controlled by Assign 1/2 on a shared channel, otherwise follows [shouldPartReceiveExpression].
     * - `rcvPan`: On shared channels (e.g. multiple parts in Ch 1 Layer), ON only for Part 1 (or the first active part on that channel)
     *   so turning Pan / CC 10 never bleeds onto layered parts; ON for parts owning an exclusive channel.
     */
    fun resolvePartReceiveSwitches(
        part: MultiPartState,
        allParts: List<MultiPartState>,
        common: MultiCommonState
    ): PartReceiveSwitches {
        val pIdx = part.partIndex.coerceIn(0, 15)
        val rxCh = if (pIdx == 0 && (part.receiveChannel == 127 || part.receiveChannel !in 0..15)) 0 else part.receiveChannel
        val isActive = rxCh in 0..15
        val isSharedChannel = isActive && allParts.count { other ->
            val otherRx = if (other.partIndex == 0 && (other.receiveChannel == 127 || other.receiveChannel !in 0..15)) 0 else other.receiveChannel
            otherRx == rxCh
        } > 1

        val assign1Idx = common.assign1Target.targetPartIndex
        val assign2Idx = common.assign2Target.targetPartIndex
        val exprIdx = common.expressionPedalTarget.targetPartIndex
        val isTargetedByAssign = (assign1Idx == pIdx) || (assign2Idx == pIdx)

        val rcvAkn1 = when {
            assign1Idx != null -> pIdx == assign1Idx
            else -> isActive
        }
        val rcvAkn2 = when {
            assign2Idx != null -> pIdx == assign2Idx
            else -> isActive
        }
        val rcvPan = when {
            !isActive -> false
            isSharedChannel -> pIdx == 0
            else -> true
        }
        val rcvFc1 = if (exprIdx != null) {
            isActive && (pIdx == exprIdx)
        } else {
            true
        }
        val rcvVolExp = when {
            !isActive -> false
            exprIdx != null -> pIdx == exprIdx
            isTargetedByAssign && isSharedChannel -> false
            else -> shouldPartReceiveExpression(part, common)
        }

        return PartReceiveSwitches(
            rcvVolumeExpression = rcvVolExp,
            rcvPan = rcvPan,
            rcvSustain = isActive,
            rcvModulation = part.isModulationEnabled,
            rcvAssignKnob1 = rcvAkn1,
            rcvAssignKnob2 = rcvAkn2,
            rcvFc1 = rcvFc1
        )
    }

    /**
     * Builds the 3 official MX49/MX61 Receive Switch SysEx messages (`37 pp 1F`, `37 pp 20`, `37 pp 21`)
     * for [part].
     */
    fun createPartReceiveSwitchMessages(
        part: MultiPartState,
        allParts: List<MultiPartState>,
        common: MultiCommonState
    ): List<ByteArray> {
        val pIdx = part.partIndex.coerceIn(0, 15)
        val sw = resolvePartReceiveSwitches(part, allParts, common)
        return listOf(
            setPartReceiveSwitch1(partIndex = pIdx),
            setPartReceiveSwitch2(
                partIndex = pIdx,
                rcvVolExp = sw.rcvVolumeExpression,
                rcvPan = sw.rcvPan,
                rcvSustain = sw.rcvSustain,
                rcvModulation = sw.rcvModulation,
                rcvFc1 = sw.rcvFc1
            ),
            setPartReceiveSwitch3(
                partIndex = pIdx,
                rcvAkn1 = sw.rcvAssignKnob1,
                rcvAkn2 = sw.rcvAssignKnob2
            )
        )
    }

    /**
     * Configures the Mixing Voice Edit Buffer Controller Set for a specific Part so that
     * physical **Knob Assign 1** (`knobNumber == 1`, Controller Set 4) or **Knob Assign 2**
     * (`knobNumber == 2`, Controller Set 5) controls the Part's output **Volume** (`Dest = 65` / `00 41`, Common).
     *
     * Verified against Official Yamaha MX49/MX61 Data List:
     * 1. `0D 00 00 <pp>` — Part Set Control for Mix Voice (Page 58)
     * 2. `40 06 <srcAddr> <08|09>` — Controller Set 4/5 Source = `AKN1 (0x08)` or `AKN2 (0x09)` (Page 63)
     * 3. `40 06 <destAddr> 00 41` — Controller Set 4/5 Destination = `65: Volume` (Page 52 & 63)
     * 4. `40 06 <depthAddr> <depth>` — Controller Set 4/5 Depth = `+63 (0x7F)` (Page 63)
     *
     * Preserves Controller Sets 1..3 & 6 untouched so Modulation Wheel (Organ Rotary Speaker / Vibrato) stays intact.
     */
    fun createAssignKnobPartVolumeControllerSetMessages(
        partIndex: Int,
        knobNumber: Int,
        depth: Int = CTRL_DEPTH_MAX_POSITIVE.toInt()
    ): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val isKnob1 = knobNumber == 1
        val depthAddr = if (isKnob1) ADDR_LOW_CTRL_SET_4_DEPTH else ADDR_LOW_CTRL_SET_5_DEPTH
        val sourceAddr = if (isKnob1) ADDR_LOW_CTRL_SET_4_SOURCE else ADDR_LOW_CTRL_SET_5_SOURCE
        val destAddr = if (isKnob1) ADDR_LOW_CTRL_SET_4_DEST else ADDR_LOW_CTRL_SET_5_DEST
        val sourceCode = if (isKnob1) CTRL_SOURCE_AKN1 else CTRL_SOURCE_AKN2

        return listOf(
            buildParamChange(ADDR_HIGH_PART_SET_CONTROL, 0x00.toByte(), 0x00.toByte(), clampedPart),
            buildParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_CONTROLLER, sourceAddr, sourceCode),
            buildMultiByteParamChange(
                ADDR_HIGH_VOICE_COMMON,
                ADDR_MID_VOICE_CONTROLLER,
                destAddr,
                byteArrayOf(CTRL_DEST_VOLUME_MSB, CTRL_DEST_VOLUME_LSB)
            ),
            buildParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_CONTROLLER, depthAddr, depth.coerceIn(0, 127).toByte())
        )
    }

    /**
     * Clears Controller Set 4 (`knobNumber == 1`) or Controller Set 5 (`knobNumber == 2`) in the
     * Mixing Voice Edit Buffer for [partIndex] (`Dest = 00 00 off`, `Depth = 0x40 neutral`),
     * removing any previously bound Volume assignment without touching Sets 1..3 (MW / Rotary).
     */
    fun createClearAssignKnobControllerSetMessages(
        partIndex: Int,
        knobNumber: Int
    ): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val isKnob1 = knobNumber == 1
        val depthAddr = if (isKnob1) ADDR_LOW_CTRL_SET_4_DEPTH else ADDR_LOW_CTRL_SET_5_DEPTH
        val destAddr = if (isKnob1) ADDR_LOW_CTRL_SET_4_DEST else ADDR_LOW_CTRL_SET_5_DEST

        return listOf(
            buildParamChange(ADDR_HIGH_PART_SET_CONTROL, 0x00.toByte(), 0x00.toByte(), clampedPart),
            buildParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_CONTROLLER, depthAddr, CTRL_DEPTH_NEUTRAL),
            buildMultiByteParamChange(
                ADDR_HIGH_VOICE_COMMON,
                ADDR_MID_VOICE_CONTROLLER,
                destAddr,
                byteArrayOf(CTRL_DEST_OFF_MSB, CTRL_DEST_OFF_LSB)
            )
        )
    }

    /**
     * Builds the complete `[STORE]`-persistent Multi Part (`37 <pp> xx`) knob & Receive Switch block
     * for [part] according to the official Yamaha MX49/MX61 Data List (Pages 60–62, 62-byte block `00..3D`):
     * - `37 <pp> 1F`: Receive Switch 1 (`PB, AT, PC, Bank, CC`)
     * - `37 <pp> 20`: Receive Switch 2 (`FC2, FC1, MW, Sustain/Sostenuto, Pan, Vol/Exp`)
     * - `37 <pp> 21`: Receive Switch 3 (`ASW2, ASW1, AKN2, AKN1, RB, BC, FS`) — strict per-part AKN1/AKN2 isolation
     * - `37 <pp> 3C`: Multi Part Assignable Knob 1 Value (`-64..+63`, neutral `0x40 = 0`)
     * - `37 <pp> 3D`: Multi Part Assignable Knob 2 Value (`-64..+63`, neutral `0x40 = 0`)
     *
     * Note on Yamaha MX49/MX61 hardware architecture:
     * The `Multi Part` (`37 <pp> xx`) block contains Receive Switches (`1F/20/21`) and initial knob offset
     * values (`3C/3D`), all of which are permanently saved when pressing `[STORE]` in Performance mode.
     * `3C`/`3D` are bipolar offset values (`0x40 = 0`, neutral center) — NOT modulation depth — so keeping
     * them at `0x40` ensures the target Part starts cleanly at its stored Mixer Volume (`37 <pp> 0E`) without
     * clipping, while untargeted parts are hardware-isolated via `37 <pp> 21` (`AKN1/AKN2 = OFF`).
     * Controller Set `Source/Destination/Depth` (`40 06 xx`) resides in Normal Voice Common (Page 63).
     */
    fun createPartMultiPartAssignMessages(
        part: MultiPartState,
        allParts: List<MultiPartState>,
        common: MultiCommonState
    ): List<ByteArray> {
        val pIdx = part.partIndex.coerceIn(0, 15)
        return buildList {
            addAll(createPartReceiveSwitchMessages(part, allParts, common))
            add(setPartAssignKnob1Value(pIdx, 64))
            add(setPartAssignKnob2Value(pIdx, 64))
        }
    }

    /**
     * Builds the complete Assign 1 & 2 routing update sequence for live changes or post-Voice-Change sync:
     * 1. Enforces System CC 16/17 (`00 00 2C/2D`) and resets Multi Common Assign 1/2 offsets (`36 00 2C/2D`).
     * 2. Clears Controller Set 4/5 on any previously targeted Part that is no longer targeted.
     * 3. Updates `[STORE]`-persistent Multi Part Receive Switches (`37 pp 1F/20/21`) and neutral Assign Knob
     *    offsets (`37 pp 3C/3D`) across all 16 parts to enforce strict per-part isolation on shared MIDI channels.
     * 4. Configures Controller Set 4 (Assign 1 -> Volume) and/or Controller Set 5 (Assign 2 -> Volume)
     *    on the newly targeted Part(s) in the Mixing Voice Edit Buffer (`0D 00 00 <pp>` + `40 06 xx`).
     */
    fun createAssignKnobsRoutingMessages(
        parts: List<MultiPartState>,
        common: MultiCommonState,
        clearedAssign1PartIndex: Int? = null,
        clearedAssign2PartIndex: Int? = null
    ): List<ByteArray> {
        val msgs = mutableListOf<ByteArray>()
        msgs.add(setSystemAssign1ControlNumber(DEFAULT_ASSIGN_1_CC))
        msgs.add(setSystemAssign2ControlNumber(DEFAULT_ASSIGN_2_CC))
        msgs.add(setMultiCommonAssignKnob1(64))
        msgs.add(setMultiCommonAssignKnob2(64))

        val target1 = common.assign1Target.targetPartIndex
        val target2 = common.assign2Target.targetPartIndex

        if (clearedAssign1PartIndex != null && clearedAssign1PartIndex != target1) {
            msgs.addAll(createClearAssignKnobControllerSetMessages(clearedAssign1PartIndex, knobNumber = 1))
        }
        if (clearedAssign2PartIndex != null && clearedAssign2PartIndex != target2) {
            msgs.addAll(createClearAssignKnobControllerSetMessages(clearedAssign2PartIndex, knobNumber = 2))
        }

        for (part in parts) {
            msgs.addAll(createPartMultiPartAssignMessages(part, parts, common))
        }

        if (target1 != null) {
            msgs.addAll(createAssignKnobPartVolumeControllerSetMessages(target1, knobNumber = 1))
        }
        if (target2 != null) {
            msgs.addAll(createAssignKnobPartVolumeControllerSetMessages(target2, knobNumber = 2))
        }

        return msgs
    }

    /**
     * Builds the live Expression Pedal (`FC1` / `CC 11`) isolation update sequence across all 16 parts:
     * updates `[STORE]`-persistent Multi Part Receive Switches (`37 pp 1F/20/21` with bits 5 `FC1` & 0 `Vol/Exp`
     * isolated strictly to `common.expressionPedalTarget`) plus legacy `37 pp 3B` compatibility switch.
     */
    fun createExpressionPedalRoutingMessages(
        parts: List<MultiPartState>,
        common: MultiCommonState
    ): List<ByteArray> {
        val msgs = mutableListOf<ByteArray>()
        for (part in parts) {
            val sw = resolvePartReceiveSwitches(part, parts, common)
            msgs.addAll(createPartMultiPartAssignMessages(part, parts, common))
            msgs.add(setPartExpressionReceiveSwitch(part.partIndex, sw.rcvVolumeExpression))
        }
        return msgs
    }

    /**
     * Writes the sanitized 10-character ASCII Voice Name into the Mixing Voice Edit Buffer
     * (`0D 00 00 <pp>` followed by Normal Voice Common Name `40 00 00..09`, MX49/MX61 Data List Page 62).
     */
    fun buildMixingVoiceNameMessages(partIndex: Int, voiceName: String): List<ByteArray> {
        val clampedPart = partIndex.coerceIn(0, 15).toByte()
        val asciiBytes = YamahaMxSysExStorage.performanceNameToAsciiBytes(voiceName)
        val msgs = mutableListOf<ByteArray>()
        msgs.add(buildParamChange(ADDR_HIGH_PART_SET_CONTROL, 0x00.toByte(), 0x00.toByte(), clampedPart))
        for (i in 0 until YamahaMxSysExStorage.MAX_NAME_LENGTH) {
            msgs.add(buildParamChange(ADDR_HIGH_VOICE_COMMON, ADDR_MID_VOICE_COMMON, i.toByte(), asciiBytes[i]))
        }
        return msgs
    }

    /**
     * Prepares a Part's Mixing Voice Edit Buffer on the Yamaha MX49/MX61 so the musician can store it
     * directly into a destination **User Voice** (`MSB 63, LSB 8, PC 0..127` / `U001..U128`) with
     * `Controller Set 4 (Assign 1 -> Volume)` and/or `Controller Set 5 (Assign 2 -> Volume)` already wired:
     *
     * 1. Loads the source Voice into Part `<pp>` via SysEx-only (`37 <pp> 01/02/03`) without broadcasting
     *    MIDI Program Change onto shared channels.
     * 2. Turns OFF Arp Switch/Hold on melodic parts so `Param with Voice` never latches notes.
     * 3. Selects Part `<pp>` in the Mixing Voice Edit Buffer (`0D 00 00 <pp>`) and writes the sanitized
     *    10-character Voice Name (`40 00 00..09`).
     * 4. Configures Controller Set 4 (`AKN1 -> Volume`) and/or Controller Set 5 (`AKN2 -> Volume`) in `40 06 xx`.
     *
     * Note per official Yamaha MX49/MX61 Data List: the MX49/MX61 exposes no remote SysEx `Store` opcode
     * to commit a Mixing Voice to User Voice Flash memory; once this sequence finishes (showing the `"E"`
     * edit indicator on the MX LCD), the musician executes physical `[STORE]` on the Voice into `U001..U128`.
     */
    fun createPrepareAssignUserVoiceMessages(
        part: MultiPartState,
        assign1KnobMapped: Boolean,
        assign2KnobMapped: Boolean,
        targetVoiceName: String = part.voice.name
    ): List<ByteArray> {
        val pIdx = part.partIndex.coerceIn(0, 15)
        val msgs = mutableListOf<ByteArray>()

        // 1. Load source Voice via SysEx-only (no shared-channel CC/PC broadcast)
        msgs.addAll(
            createVoiceChangeMessages(
                partIndex = pIdx,
                msb = part.voice.msb,
                lsb = part.voice.lsb,
                programChange = part.voice.programChange,
                includeChannelVoiceMessages = false
            )
        )

        // 2. Ensure Arp Switch/Hold stay OFF on melodic parts
        if (pIdx != 9) {
            msgs.addAll(createMelodicPartArpOffMessages(pIdx))
        }

        // 3. Set Mixing Voice Common Name (0D 00 00 <pp> + 40 00 00..09)
        msgs.addAll(buildMixingVoiceNameMessages(pIdx, targetVoiceName))

        // 4. Write Controller Set 4 (Assign 1 -> Volume) and/or Controller Set 5 (Assign 2 -> Volume)
        if (assign1KnobMapped) {
            msgs.addAll(createAssignKnobPartVolumeControllerSetMessages(pIdx, knobNumber = 1))
        }
        if (assign2KnobMapped) {
            msgs.addAll(createAssignKnobPartVolumeControllerSetMessages(pIdx, knobNumber = 2))
        }

        return msgs
    }
}

