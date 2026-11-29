package com.yamahamx.editor.data.midi

import com.yamahamx.editor.data.repository.Mx61RhythmCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YamahaRhythmSysExTest {

    @Test
    fun testRhythmPatternSysExEncoding() {
        // Pattern 1 (idx 0): msb = 0x00, lsb = 0x00
        val p1 = YamahaSysExEncoder.setRhythmPattern(1)
        val expectedP1 = byteArrayOf(
            0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17,
            0x36, 0x00, 0x47,
            0x00, 0x00,
            0xF7.toByte()
        )
        assertEquals(YamahaSysExEncoder.toHexString(expectedP1), YamahaSysExEncoder.toHexString(p1))

        // Pattern 128 (idx 127): msb = 0x00, lsb = 0x7F
        val p128 = YamahaSysExEncoder.setRhythmPattern(128)
        val expectedP128 = byteArrayOf(
            0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17,
            0x36, 0x00, 0x47,
            0x00, 0x7F,
            0xF7.toByte()
        )
        assertEquals(YamahaSysExEncoder.toHexString(expectedP128), YamahaSysExEncoder.toHexString(p128))

        // Pattern 129 (idx 128): msb = 0x01, lsb = 0x00
        val p129 = YamahaSysExEncoder.setRhythmPattern(129)
        val expectedP129 = byteArrayOf(
            0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17,
            0x36, 0x00, 0x47,
            0x01, 0x00,
            0xF7.toByte()
        )
        assertEquals(YamahaSysExEncoder.toHexString(expectedP129), YamahaSysExEncoder.toHexString(p129))

        // Pattern 208 (idx 207): msb = 0x01, lsb = 0x4F (79)
        val p208 = YamahaSysExEncoder.setRhythmPattern(208)
        val expectedP208 = byteArrayOf(
            0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17,
            0x36, 0x00, 0x47,
            0x01, 0x4F,
            0xF7.toByte()
        )
        assertEquals(YamahaSysExEncoder.toHexString(expectedP208), YamahaSysExEncoder.toHexString(p208))
    }

    @Test
    fun testAutoKeyOnStartSysExEncoding() {
        val onMsg = YamahaSysExEncoder.setAutoKeyOnStart(true)
        val expectedOn = byteArrayOf(
            0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17,
            0x36, 0x00, 0x49,
            0x01,
            0xF7.toByte()
        )
        assertEquals(YamahaSysExEncoder.toHexString(expectedOn), YamahaSysExEncoder.toHexString(onMsg))

        val offMsg = YamahaSysExEncoder.setAutoKeyOnStart(false)
        val expectedOff = byteArrayOf(
            0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17,
            0x36, 0x00, 0x49,
            0x00,
            0xF7.toByte()
        )
        assertEquals(YamahaSysExEncoder.toHexString(expectedOff), YamahaSysExEncoder.toHexString(offMsg))
    }

    @Test
    fun testTempoSysExEncoding() {
        // 120 BPM: msb = 0, lsb = 120 (0x78)
        val t120 = YamahaSysExEncoder.setRhythmTempo(120)
        val expectedT120 = byteArrayOf(
            0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17,
            0x36, 0x30, 0x02,
            0x00, 0x78,
            0xF7.toByte()
        )
        assertEquals(YamahaSysExEncoder.toHexString(expectedT120), YamahaSysExEncoder.toHexString(t120))

        // 240 BPM: msb = 1, lsb = 112 (0x70)
        val t240 = YamahaSysExEncoder.setRhythmTempo(240)
        val expectedT240 = byteArrayOf(
            0xF0.toByte(), 0x43, 0x10, 0x7F, 0x17,
            0x36, 0x30, 0x02,
            0x01, 0x70,
            0xF7.toByte()
        )
        assertEquals(YamahaSysExEncoder.toHexString(expectedT240), YamahaSysExEncoder.toHexString(t240))
    }

    @Test
    fun testTransportConstants() {
        assertEquals(0xFA.toByte(), YamahaSysExEncoder.MIDI_REALTIME_START[0])
        assertEquals(0xFB.toByte(), YamahaSysExEncoder.MIDI_REALTIME_CONTINUE[0])
        assertEquals(0xFC.toByte(), YamahaSysExEncoder.MIDI_REALTIME_STOP[0])
    }

    @Test
    fun testPart10DrumKitAndVolume() {
        // Drum kit on Part 10 (MIDI channel index 9 -> Channel 10)
        val kitMsgs = YamahaSysExEncoder.createPart10DrumKitMessages(bankMsb = 63, bankLsb = 32, programChange = 0)
        // Should contain CC 0 on Ch 10 (0xB9 0x00 0x3F), CC 32 on Ch 10 (0xB9 0x20 0x20), and PC on Ch 10 (0xC9 0x00)
        assertTrue(kitMsgs.any { it.size == 3 && it[0] == 0xB9.toByte() && it[1] == 0x00.toByte() && it[2] == 63.toByte() })
        assertTrue(kitMsgs.any { it.size == 3 && it[0] == 0xB9.toByte() && it[1] == 0x20.toByte() && it[2] == 32.toByte() })
        assertTrue(kitMsgs.any { it.size == 2 && it[0] == 0xC9.toByte() && it[1] == 0.toByte() })

        // Volume on Part 10
        val volMsgs = YamahaSysExEncoder.createPart10VolumeMessages(100)
        assertTrue(volMsgs.any { it.size == 3 && it[0] == 0xB9.toByte() && it[1] == 7.toByte() && it[2] == 100.toByte() })
    }

    @Test
    fun testCatalogTotalsAndCategories() {
        assertEquals(208, Mx61RhythmCatalog.PATTERNS.size)
        assertEquals(61, Mx61RhythmCatalog.DRUM_KITS.size)

        val first = Mx61RhythmCatalog.PATTERNS.first()
        assertEquals(1, first.number)
        assertEquals("StndrdRock", first.name)
        assertEquals("0: Rock", first.category)

        val last = Mx61RhythmCatalog.PATTERNS.last()
        assertEquals(208, last.number)
        assertEquals("Orchestra", last.name)
        assertEquals("5: Orch", last.category)

        // GM Kit
        val gmKit = Mx61RhythmCatalog.DRUM_KITS.first { it.name == "St. GM Kit" }
        assertEquals(127, gmKit.bankMsb)
        assertEquals(0, gmKit.bankLsb)
        assertEquals(0, gmKit.programNumber)

        // Categories check (Favoritos should be first)
        assertEquals(Mx61RhythmCatalog.CATEGORY_FAVORITES, Mx61RhythmCatalog.CATEGORIES.first())
        assertEquals("Todos", Mx61RhythmCatalog.CATEGORIES[1])
    }
}
