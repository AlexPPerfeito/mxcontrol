package com.yamahamx.editor.data.midi

import com.yamahamx.editor.data.model.MultiPartState
import com.yamahamx.editor.data.model.PerformanceState
import com.yamahamx.editor.data.model.YamahaVoice
import java.text.Normalizer
import java.util.Locale

/**
 * Planned destination **User Voice** (`U001..U128`, MIDI Bank MSB 63, Bank LSB 8, PC 0..127)
 * for a Part whose volume is controlled by physical Knob Assign 1 and/or Assign 2.
 */
data class AssignUserVoicePlanItem(
    val partIndex: Int, // 0..3 (P1..P4)
    val sourceVoice: YamahaVoice,
    val assign1Mapped: Boolean,
    val assign2Mapped: Boolean,
    val destinationSlotIndex: Int, // 0..127 -> U001..U128
    val targetVoiceName: String
) {
    val partNumber: Int get() = partIndex + 1
    val slotNumber: Int get() = destinationSlotIndex.coerceIn(0, 127) + 1
    val slotLabel: String get() = "U${slotNumber.toString().padStart(3, '0')}"
    val isSourceAlreadyUserVoice: Boolean
        get() = sourceVoice.msb == YamahaSysExEncoder.USER_VOICE_BANK_MSB &&
            sourceVoice.lsb == YamahaSysExEncoder.USER_VOICE_BANK_LSB
    val knobsLabel: String
        get() = when {
            assign1Mapped && assign2Mapped -> "Assign 1 + Assign 2"
            assign1Mapped -> "Assign 1"
            else -> "Assign 2"
        }
}

/**
 * State representing the status of saving a Performance to the physical Yamaha MX hardware.
 */
sealed class SaveToHardwareState {
    object Idle : SaveToHardwareState()

    data class Progress(
        val percentage: Int, // 0..100
        val currentStep: String
    ) : SaveToHardwareState()

    data class Success(
        val message: String
    ) : SaveToHardwareState()

    data class Error(
        val message: String,
        val isConnectionError: Boolean = false
    ) : SaveToHardwareState()
}

/**
 * Yamaha MX49 / MX61 / MX88 Performance Storage Engine.
 *
 * Exclusively uses the 100% safe Assisted Edit Buffer Sync architecture:
 * Transmits all parameters to the active temporary buffer (Edit Buffer), allowing the user
 * to confirm and store safely via the physical `[STORE]` button on the Yamaha MX hardware panel.
 */
object YamahaMxSysExStorage {

    const val MAX_NAME_LENGTH = 10

    // Addresses for Performance Common in Edit Buffer
    const val ADDR_HIGH_PERF_COMMON: Byte = 0x30.toByte()
    const val ADDR_MID_PERF_COMMON: Byte = 0x00.toByte()

    /**
     * Calculates the Yamaha standard checksum:
     * Checksum = (128 - (sum & 0x7F)) & 0x7F
     *
     * In Yamaha SysEx Bulk Dumps and requests, the checksum covers the bytes starting
     * from the Byte Count (or Address) through the end of the Data payload.
     * When the checksum is added to the 7-bit sum of these bytes, the lower 7 bits equal 0.
     *
     * @param addressAndData The byte sequence over which the checksum is computed.
     * @return The 7-bit checksum byte (0x00..0x7F).
     */
    fun calculateYamahaChecksum(addressAndData: ByteArray): Byte {
        var sum = 0
        for (b in addressAndData) {
            sum += (b.toInt() and 0x7F)
        }
        return ((128 - (sum and 0x7F)) and 0x7F).toByte()
    }

    /**
     * Sanitizes a string into a clean, ASCII-compliant 10-character name for the Yamaha MX LCD display:
     * 1. Strips diacritics / accents (e.g. "Órgão" -> "Orgao", "Eléctrico" -> "Electrico").
     * 2. Removes non-printable or non-ASCII characters.
     * 3. Truncates to at most 10 characters.
     * 4. Pads with spaces up to exactly 10 characters if shorter.
     */
    fun sanitizeMxPerformanceName(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return "USER PERF "

        // Decompose accents (NFD) and remove combining diacritical marks
        val normalized = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        val withoutDiacritics = normalized.replace("\\p{M}+".toRegex(), "")

        // Filter for printable ASCII characters (code 32..126)
        val asciiOnly = withoutDiacritics.filter { it.code in 32..126 }
        val clean = if (asciiOnly.isBlank()) "USER PERF" else asciiOnly

        val truncated = if (clean.length > MAX_NAME_LENGTH) clean.substring(0, MAX_NAME_LENGTH) else clean
        return truncated.padEnd(MAX_NAME_LENGTH, ' ')
    }

    /**
     * Returns exactly 10 ASCII bytes representing the sanitized Performance name.
     */
    fun performanceNameToAsciiBytes(name: String): ByteArray {
        val sanitized = sanitizeMxPerformanceName(name)
        return sanitized.toByteArray(Charsets.US_ASCII)
    }

    /**
     * Generates SysEx Parameter Change messages to set the Performance Name on the MX LCD:
     * - Performance Mode Common Name: Address 0x30 0x00 0x00..0x09
     * - Multi Mode Common Name: Address 0x36 0x00 0x00..0x09
     */
    fun buildPerformanceNameMessages(name: String): List<ByteArray> {
        val asciiBytes = performanceNameToAsciiBytes(name)
        val messages = mutableListOf<ByteArray>()

        // 1. Performance Mode Common Name (0x30 0x00 [00..09])
        for (i in 0 until MAX_NAME_LENGTH) {
            messages.add(
                YamahaSysExEncoder.buildParamChange(
                    ADDR_HIGH_PERF_COMMON,
                    ADDR_MID_PERF_COMMON,
                    i.toByte(),
                    asciiBytes[i]
                )
            )
        }

        // 2. Multi Mode Common Name (0x36 0x00 [00..09])
        for (i in 0 until MAX_NAME_LENGTH) {
            messages.add(
                YamahaSysExEncoder.buildParamChange(
                    YamahaSysExEncoder.ADDR_HIGH_MULTI_COMMON,
                    0x00.toByte(),
                    i.toByte(),
                    asciiBytes[i]
                )
            )
        }

        return messages
    }

    /**
     * Builds the standard proven Performance synchronization sequence (identical to the sequence
     * used when loading a Performance from Setlist).
     *
     * Transmits:
     * - Part 1-2 Link status (0x36 0x00 0x44)
     * - Master EQ 5-Band Gains (0x36 0x10)
     * - For each of the 16 Parts:
     *   * Receive Channel (0x37 Part 0x04)
     *   * Voice Change (Bank MSB, LSB, Program Change via SysEx and MIDI CC 0, 32, PC)
     *   * Volume via per-part SysEx (standard + native) and MIDI CC 7 (when channel is exclusive)
     *   * Sustain Switch = ON (0x37 Part 0x3A)
     *   * Pan (0x37 Part 0x0F)
     *   * Note Limits Low & High (0x37 Part 0x08, 0x09)
     *   * Effects: Reverb & Chorus Sends (0x37 Part 0x12, 0x13)
     *   * Note Shift / Transpose (0x37 Part 0x16)
     *   * Filter Cutoff & Resonance (0x37 Part 0x2D, 0x2E)
     *   * Envelopes (AEG Attack CC 73, Decay CC 75, Release CC 72) - only if edited
     *   * Expression Pedal isolation (0x37 Part 0x3B)
     *   * Compressor / Insertion Effect configuration (VCM 376 parameters or bypass)
     * - Multi Common Insertion Part Switch bitmask (0x36 0x00 0x4C)
     *
     * Note: Never modifies Portamento (no CC 65, CC 5, or SysEx offset 0x18), preserving the
     * native factory portamento programming of each selected Voice.
     */
    fun buildStandardPerformanceSyncMessages(state: PerformanceState): List<ByteArray> {
        val batchMessages = mutableListOf<ByteArray>()
        val normalizedParts = state.parts.map { part ->
            val pIdx = part.partIndex.coerceIn(0, 15)
            val rxCh = if (pIdx == 0 && (part.receiveChannel == 127 || part.receiveChannel !in 0..15)) 0 else part.receiveChannel
            if (rxCh == part.receiveChannel) part else part.copy(receiveChannel = rxCh)
        }
        val enabledInsertParts = YamahaSysExEncoder.resolveInsertionEnabledParts(
            parts = normalizedParts,
            part12Link = state.common.part12Link
        )

        // 1. Part 1-2 Link status, Keyboard Mode, Split Point & Clean Multi Common / System Knob Offsets
        batchMessages.add(YamahaSysExEncoder.setPart12Link(state.common.part12Link))
        val p1 = state.parts.getOrNull(0)
        val p2 = state.parts.getOrNull(1)
        val isSplit = state.common.part12Link && p1 != null && p2 != null && p1.noteLimitHigh < p2.noteLimitLow
        val kbMode = if (isSplit) 2 else if (state.common.part12Link) 1 else 0
        batchMessages.add(YamahaSysExEncoder.setKeyboardMode(kbMode))
        val splitNote = (p1?.noteLimitHigh ?: 60).coerceIn(1, 127)
        batchMessages.add(YamahaSysExEncoder.setSplitPoint(splitNote))
        batchMessages.addAll(YamahaSysExEncoder.createEditBufferKnobCleanMessages())

        // 2. Master 5-Band EQ Gains
        state.common.masterEqGains.forEachIndexed { bandIdx, gain ->
            if (bandIdx in 0..4) {
                batchMessages.add(YamahaSysExEncoder.setMasterEqBandGain(bandIdx, gain))
            }
        }

        // 3. Multi Part Parameters for Parts 1 to 16
        normalizedParts.forEach { part ->
            val pIdx = part.partIndex.coerceIn(0, 15)
            val rxCh = part.receiveChannel

            // Receive Channel (protect Part 1 from being disabled)
            batchMessages.add(YamahaSysExEncoder.setPartReceiveChannel(pIdx, rxCh))

            // Ensure active receive channel is silent before Voice Change when routed away from its natural channel
            if (rxCh in 0..15 && rxCh != pIdx) {
                batchMessages.add(YamahaSysExEncoder.createControlChangeMessage(rxCh, 64, 0))
                batchMessages.add(YamahaSysExEncoder.createControlChangeMessage(rxCh, 123, 0))
            }

            // Voice Change sequence: omit channel-scoped CC 0/32/PC when the natural channel is shared (e.g. Ch 1 Layer)
            // so Program Change never broadcasts onto layered Parts (e.g. J-Pop Bell) and re-triggers Param with Voice.
            val isNaturalChannelShared = (pIdx == 0 && (state.common.part12Link || normalizedParts.any { it.partIndex != 0 && (it.receiveChannel == 0 || it.isLayerSelected) })) ||
                normalizedParts.any { it.partIndex != pIdx && it.receiveChannel == pIdx }
            val voiceChangeMsgs = YamahaSysExEncoder.createVoiceChangeMessages(
                partIndex = pIdx,
                msb = part.voice.msb,
                lsb = part.voice.lsb,
                programChange = part.voice.programChange,
                includeChannelVoiceMessages = !isNaturalChannelShared
            )
            batchMessages.addAll(voiceChangeMsgs)

            // Volume (effective volume = 0 when muted or silenced by solo) via official Multi Part SysEx (37 pp 0E)
            val effectiveVol = part.effectiveVolume(state.anySoloActive)
            batchMessages.add(YamahaSysExEncoder.setPartVolume(pIdx, effectiveVol))

            // CC 7 ONLY on exclusive non-Ch1 channels (never on shared Ch 1 or when Part 1-2 Link is active)
            YamahaSysExEncoder.resolveExclusiveVolumeCcChannel(
                partIndex = pIdx,
                receiveChannel = rxCh,
                parts = normalizedParts,
                part12Link = state.common.part12Link
            )?.let { exclusiveCh ->
                batchMessages.add(YamahaSysExEncoder.createControlChangeMessage(exclusiveCh, 7, effectiveVol))
            }

            // Receive Sustain (CC 64): ON for active parts, OFF for disabled (rxCh Off) parts
            batchMessages.add(YamahaSysExEncoder.setPartSustainReceiveSwitch(pIdx, rxCh in 0..15))

            // Receive Modulation Wheel (CC 1) Switch: explicitly preserve in Edit Buffer for Organ Rotary Speaker
            batchMessages.add(YamahaSysExEncoder.setPartModulationReceiveSwitch(pIdx, part.isModulationEnabled))

            // Pan
            batchMessages.add(YamahaSysExEncoder.setPartPan(pIdx, part.pan))

            // Note Limits (Splits)
            batchMessages.add(YamahaSysExEncoder.setPartNoteLimitLow(pIdx, part.noteLimitLow))
            batchMessages.add(YamahaSysExEncoder.setPartNoteLimitHigh(pIdx, part.noteLimitHigh))

            // Effects: Controlled Reverb & Chorus Sends (clamped <=24 / <=16 for unedited Ch 1 Layer / Part 1-2 Link parts)
            val effectiveRev = YamahaSysExEncoder.resolveEffectiveReverbSend(part, normalizedParts, state.common.part12Link)
            val effectiveCho = YamahaSysExEncoder.resolveEffectiveChorusSend(part, normalizedParts, state.common.part12Link)
            batchMessages.add(YamahaSysExEncoder.setPartReverbSend(pIdx, effectiveRev))
            batchMessages.add(YamahaSysExEncoder.setPartChorusSend(pIdx, effectiveCho))

            // Note Shift / Transpose (never write 2-byte Detune at 0x10 which overwrites 0x11 InsSw)
            batchMessages.add(YamahaSysExEncoder.setPartNoteShift(pIdx, part.noteShift))

            // Filter Cutoff & Resonance
            batchMessages.add(YamahaSysExEncoder.setPartCutoff(pIdx, part.cutoff))
            batchMessages.add(YamahaSysExEncoder.setPartResonance(pIdx, part.resonance))

            // Envelope (AEG): Attack, Decay, Release (via Part SysEx into Edit Buffer — ensures clean neutral 64 unless edited)
            batchMessages.add(YamahaSysExEncoder.setPartAegAttack(pIdx, part.attack))
            batchMessages.add(YamahaSysExEncoder.setPartAegDecay(pIdx, part.decay))
            batchMessages.add(YamahaSysExEncoder.setPartAegRelease(pIdx, part.release))

            // Envelope CCs ONLY on exclusive non-shared channels (never broadcast CC 72/73/75 on shared Ch 1 Layer
            // so a Pad/Strings custom Release never bleeds onto Bell / J-Pop parts; per-part SysEx 37 pp 23/24/26 above handles shared channels).
            val isExclusiveEnvChannel = YamahaSysExEncoder.isExclusiveChannelForPart(
                partIndex = pIdx,
                receiveChannel = rxCh,
                parts = normalizedParts,
                part12Link = state.common.part12Link
            )
            if (isExclusiveEnvChannel && (part.attack != 64 || part.decay != 64 || part.release != 64)) {
                batchMessages.add(YamahaSysExEncoder.createControlChangeMessage(rxCh, 73, part.attack))
                batchMessages.add(YamahaSysExEncoder.createControlChangeMessage(rxCh, 75, part.decay))
                batchMessages.add(YamahaSysExEncoder.createControlChangeMessage(rxCh, 72, part.release))
            }

            // Expression Pedal (CC 11) Isolation (legacy compatibility 37 pp 3B)
            val resolvedSwitches = YamahaSysExEncoder.resolvePartReceiveSwitches(part, normalizedParts, state.common)
            batchMessages.add(YamahaSysExEncoder.setPartExpressionReceiveSwitch(pIdx, resolvedSwitches.rcvVolumeExpression))

            // Insertion Effect / Compressor Parameters & Type:
            // Preserve native Voice Insertion Effects (e.g. Organ VCM Rotary Speaker) — NEVER force InsSw OFF on Organs!
            // For Bell / J-Pop voices stacked in a Ch 1 Layer without Compressor, turn InsSw OFF so native Insertion Delay/Boost cannot saturate.
            if (part.isCompressorEnabled) {
                batchMessages.addAll(YamahaSysExEncoder.createSetPartCompressorTypeMessages(pIdx, isVcm = true))
                batchMessages.addAll(YamahaSysExEncoder.setPartInsertionSwitch(pIdx, true))
                batchMessages.addAll(YamahaSysExEncoder.setPartCompressorThresholdAll(pIdx, part.compressorThreshold))
                batchMessages.addAll(YamahaSysExEncoder.setPartCompressorOutputGainAll(pIdx, part.compressorOutputGain))
                batchMessages.addAll(YamahaSysExEncoder.setPartCompressorRatioAll(pIdx, part.compressorRatio))
                batchMessages.addAll(YamahaSysExEncoder.setPartCompressorAttackAll(pIdx, part.compressorAttack))
                batchMessages.addAll(YamahaSysExEncoder.setPartCompressorReleaseAll(pIdx, part.compressorRelease))
            } else if (pIdx in enabledInsertParts) {
                // Enable Part InsSw WITHOUT changing the Voice's native Insertion Effect Type (keeps Rotary Speaker intact)
                batchMessages.addAll(YamahaSysExEncoder.setPartInsertionSwitch(pIdx, true))
            } else if (YamahaSysExEncoder.isBellLayerVoice(part.voice) && YamahaSysExEncoder.isPartInCh1Layer(part, normalizedParts, state.common.part12Link)) {
                batchMessages.addAll(YamahaSysExEncoder.setPartInsertionSwitch(pIdx, false))
            }
        }

        // 4. Multi Common Insertion Part Switch (bitmask for Parts 1..16, max 4 parts — preserves Organ Rotary & Compressor)
        batchMessages.add(YamahaSysExEncoder.createInsertionPartSwitchMessage(enabledInsertParts))

        // 4b. AFTER all Voice Changes: write [STORE]-persistent Multi Part (37 pp 1F/20/21/3C/3D) Assign & FC1 isolation
        //     and apply Mixing Voice Controller Sets (0D 00 00 <pp> + 40 06 xx) so they are never overwritten by Voice load.
        normalizedParts.forEach { part ->
            batchMessages.addAll(YamahaSysExEncoder.createPartMultiPartAssignMessages(part, normalizedParts, state.common))
        }
        state.common.assign1Target.targetPartIndex?.let { targetPart ->
            batchMessages.addAll(YamahaSysExEncoder.createAssignKnobPartVolumeControllerSetMessages(targetPart, knobNumber = 1))
        }
        state.common.assign2Target.targetPartIndex?.let { targetPart ->
            batchMessages.addAll(YamahaSysExEncoder.createAssignKnobPartVolumeControllerSetMessages(targetPart, knobNumber = 2))
        }

        // 5. AFTER all Voice Changes: turn OFF Common Arp Switch/Hold and melodic Parts Arp Switch/Hold
        //    so Voice-linked Arp settings ("Param with Voice") cannot leave Arp or Arp Hold ON in the Edit Buffer.
        batchMessages.addAll(YamahaSysExEncoder.createMelodicPartsArpOffMessages())

        // 6. Clean Sustain / Sostenuto / All Notes Off + neutral Release CC 72 on unedited / shared channels (without CC 121)
        batchMessages.addAll(YamahaSysExEncoder.createEditBufferCleanHoldMessages())
        val channelsWithCustomRelease = normalizedParts
            .filter {
                it.release != 64 && YamahaSysExEncoder.isExclusiveChannelForPart(
                    partIndex = it.partIndex,
                    receiveChannel = it.receiveChannel,
                    parts = normalizedParts,
                    part12Link = state.common.part12Link
                )
            }
            .map { it.receiveChannel }
            .toSet()
        for (ch in 0..15) {
            if (ch !in channelsWithCustomRelease) {
                batchMessages.add(YamahaSysExEncoder.createControlChangeMessage(ch, 72, 64))
            }
        }

        // 7. Restore active Modulation (CC 1 / Rotary Speed) for enabled parts with non-zero modulation
        state.parts.forEach { part ->
            val rxCh = if (part.partIndex == 0 && (part.receiveChannel == 127 || part.receiveChannel !in 0..15)) 0 else part.receiveChannel
            if (part.isModulationEnabled && part.modulation > 0 && rxCh in 0..15) {
                batchMessages.add(YamahaSysExEncoder.createControlChangeMessage(rxCh, 1, part.modulation))
            }
        }

        return batchMessages
    }

    /**
     * Builds the complete list of SysEx and MIDI messages to synchronize the full Performance
     * into the Yamaha MX Edit Buffer (Mode A):
     *
     * 1. Performance & Multi Common Name on MX LCD (20 messages: 10 to 0x30, 10 to 0x36)
     * 2. Standard proven Performance synchronization sequence (identical to Setlist load)
     *
     * No Portamento messages (CC 65, CC 5, or SysEx 0x18) are ever sent, preserving the native
     * factory Portamento of each Voice.
     */
    fun buildFullPerformanceEditBufferMessages(
        state: PerformanceState,
        performanceName: String = state.common.performanceName
    ): List<ByteArray> {
        val messages = mutableListOf<ByteArray>()

        // 1. Performance & Multi Common Name (LCD screen)
        messages.addAll(buildPerformanceNameMessages(performanceName))

        // 2. Proven standard Performance synchronization sequence
        messages.addAll(buildStandardPerformanceSyncMessages(state))

        return messages
    }

    /**
     * Builds a canonical Yamaha MX49/MX61 **User Voice** reference (`Bank MSB 63, Bank LSB 8, PC 0..127`)
     * for [slotIndex] (`0..127` corresponding to `U001..U128`).
     */
    fun buildUserVoiceForSlot(slotIndex: Int, customName: String): YamahaVoice {
        val clampedSlot = slotIndex.coerceIn(0, YamahaSysExEncoder.MAX_USER_VOICE_SLOTS - 1)
        val sanitized = sanitizeMxPerformanceName(customName).trim().ifBlank {
            "User ${clampedSlot + 1}"
        }
        val slotCode = "US${(clampedSlot + 1).toString().padStart(3, '0')}"
        return YamahaVoice(
            id = 2000 + clampedSlot,
            name = sanitized,
            category = "USR",
            subCategory = slotCode,
            msb = YamahaSysExEncoder.USER_VOICE_BANK_MSB,
            lsb = YamahaSysExEncoder.USER_VOICE_BANK_LSB,
            programChange = clampedSlot
        )
    }

    /**
     * Resolves the ordered list of distinct Parts (0..3) currently mapped to Assign 1 and/or Assign 2 Volume,
     * paired with their destination **User Voice** slots (`0..127` = `U001..U128`) and sanitized 10-char names.
     *
     * - If both Assign 1 and Assign 2 target the same Part, they merge into a single [AssignUserVoicePlanItem]
     *   with `assign1Mapped = true` and `assign2Mapped = true`.
     * - If a mapped Part is already a User Voice (`MSB 63, LSB 8`), its current `programChange` slot is chosen
     *   by default; otherwise the next unused default slot starting from `0` (`U001`) is assigned.
     */
    fun resolveMappedAssignParts(
        state: PerformanceState,
        slotAssignments: Map<Int, Int> = emptyMap(),
        customNames: Map<Int, String> = emptyMap()
    ): List<AssignUserVoicePlanItem> {
        val target1 = state.common.assign1Target.targetPartIndex
        val target2 = state.common.assign2Target.targetPartIndex
        val orderedPartIndices = LinkedHashSet<Int>()
        if (target1 != null && target1 in 0..15) orderedPartIndices.add(target1)
        if (target2 != null && target2 in 0..15) orderedPartIndices.add(target2)

        val usedSlots = HashSet<Int>()
        val items = mutableListOf<AssignUserVoicePlanItem>()

        for (pIdx in orderedPartIndices) {
            val part = state.parts.getOrNull(pIdx) ?: continue
            val requestedSlot = slotAssignments[pIdx]?.coerceIn(0, 127)
            val defaultSlot = when {
                requestedSlot != null -> requestedSlot
                part.voice.msb == YamahaSysExEncoder.USER_VOICE_BANK_MSB &&
                    part.voice.lsb == YamahaSysExEncoder.USER_VOICE_BANK_LSB &&
                    part.voice.programChange !in usedSlots -> part.voice.programChange.coerceIn(0, 127)
                else -> (0..127).firstOrNull { it !in usedSlots } ?: 0
            }
            usedSlots.add(defaultSlot)

            val rawName = customNames[pIdx]?.takeIf { it.isNotBlank() } ?: part.voice.name
            val sanitizedName = sanitizeMxPerformanceName(rawName).trim().ifBlank { "USER V${pIdx + 1}" }

            items.add(
                AssignUserVoicePlanItem(
                    partIndex = pIdx,
                    sourceVoice = part.voice,
                    assign1Mapped = (target1 == pIdx),
                    assign2Mapped = (target2 == pIdx),
                    destinationSlotIndex = defaultSlot,
                    targetVoiceName = sanitizedName
                )
            )
        }
        return items
    }

    /**
     * Automatically updates each mapped Part in [state] to point to its chosen **User Voice**
     * (`MSB 63, LSB 8, PC = destinationSlotIndex`), leaving all other Parts and parameters untouched.
     */
    fun redirectPerformancePartsToUserVoices(
        state: PerformanceState,
        plan: List<AssignUserVoicePlanItem>
    ): PerformanceState {
        if (plan.isEmpty()) return state
        val planByPart = plan.associateBy { it.partIndex }
        val updatedParts = state.parts.map { part ->
            val item = planByPart[part.partIndex]
            if (item != null) {
                part.copy(voice = buildUserVoiceForSlot(item.destinationSlotIndex, item.targetVoiceName))
            } else {
                part
            }
        }
        return state.copy(parts = updatedParts)
    }

    /**
     * Builds the ordered SysEx sequence to load and configure the Mixing Voice Edit Buffer(s)
     * (`0D 00 00 <pp>`, `40 00 00..09`, `40 06 xx`) for all planned Assign 1/2 Parts prior to
     * physical Voice `[STORE]` into `U001..U128`.
     */
    fun buildPrepareAssignUserVoicesMessages(
        state: PerformanceState,
        plan: List<AssignUserVoicePlanItem>
    ): List<ByteArray> {
        val messages = mutableListOf<ByteArray>()
        for (item in plan) {
            val part = state.parts.getOrNull(item.partIndex) ?: continue
            messages.addAll(
                YamahaSysExEncoder.createPrepareAssignUserVoiceMessages(
                    part = part,
                    assign1KnobMapped = item.assign1Mapped,
                    assign2KnobMapped = item.assign2Mapped,
                    targetVoiceName = item.targetVoiceName
                )
            )
        }
        return messages
    }
}
