package com.yamahamx.editor.data.model

data class RhythmPattern(
    val number: Int,
    val name: String,
    val category: String
) {
    val displayIndex: String get() = number.toString().padStart(3, '0')
    val displayName: String get() = "$displayIndex $name"
}

data class DrumKit(
    val id: Int,
    val name: String,
    val bankMsb: Int,
    val bankLsb: Int,
    val programNumber: Int
) {
    val displayIndex: String get() = id.toString().padStart(3, '0')
    val displayName: String get() = "$displayIndex $name"
}

enum class RhythmTransportState {
    STOPPED,
    PLAYING,
    PAUSED
}
