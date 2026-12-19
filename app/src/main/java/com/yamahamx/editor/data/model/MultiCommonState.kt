package com.yamahamx.editor.data.model

/**
 * Target assignment for physical Yamaha MX Assignable Knobs (ASSIGN 1 / ASSIGN 2)
 * and Expression Pedal (`FC1` / `CC 11`) when multiple Parts are layered on the same MIDI channel (e.g. Ch 1 Layer).
 *
 * - [VOICE_DEFAULT]: Preserves each Voice's native factory Assign 1/2 function (`Receive AKN1/2 = ON` on active parts)
 *   and default Expression Pedal (`FC1` / `Vol/Exp`) layer behavior.
 * - [PART_1_VOLUME]..[PART_4_VOLUME]:
 *   * For Assign 1/2: Exclusively routes `AKN1`/`AKN2` (`37 pp 21` bits 3/4) to the chosen Part and binds
 *     Controller Set 4 (Assign 1) or Set 5 (Assign 2) (`0D 00 00 <pp>` + `40 06 xx`) to `Volume` (Dest 65 = 0x00 0x41).
 *   * For Expression Pedal (`expressionPedalTarget`): Exclusively enables `Receive FC1` (bit 5) and `Receive Vol/Exp`
 *     (bit 0) in Multi Part Receive Switch 2 (`37 pp 20`, persisted directly on Performance `[STORE]`) on the chosen Part
 *     and disables both bits on all other Parts without altering `MW` (bit 3), `Sustain` (bit 2), or `Pan` (bit 1).
 */
enum class AssignKnobTarget(
    val storageKey: String,
    val targetPartIndex: Int?
) {
    VOICE_DEFAULT("DEFAULT", null),
    PART_1_VOLUME("PART_1_VOLUME", 0),
    PART_2_VOLUME("PART_2_VOLUME", 1),
    PART_3_VOLUME("PART_3_VOLUME", 2),
    PART_4_VOLUME("PART_4_VOLUME", 3);

    val partNumber: Int?
        get() = targetPartIndex?.plus(1)

    companion object {
        fun fromStorageKey(key: String?): AssignKnobTarget {
            if (key.isNullOrBlank()) return VOICE_DEFAULT
            return entries.firstOrNull { it.storageKey.equals(key.trim(), ignoreCase = true) } ?: VOICE_DEFAULT
        }
    }
}

/**
 * State representing Multi Common settings of the Yamaha MX synthesizer.
 */
data class MultiCommonState(
    val part12Link: Boolean = false, // AddrHigh: 0x36, AddrMid: 0x00, AddrLow: 0x44 (0=Off, 1=On)
    val masterVolume: Int = 127,
    val performanceName: String = "Init Performance",
    val masterEqGains: List<Int> = List(5) { 64 }, // 5-Band Master EQ Gains (0..127, Center 64 = 0.0 dB)
    val assign1Target: AssignKnobTarget = AssignKnobTarget.VOICE_DEFAULT,
    val assign2Target: AssignKnobTarget = AssignKnobTarget.VOICE_DEFAULT,
    val expressionPedalTarget: AssignKnobTarget = AssignKnobTarget.VOICE_DEFAULT
)
