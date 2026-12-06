package com.yamahamx.editor.ui.viewmodel

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yamahamx.editor.data.midi.MidiConnectionManager
import com.yamahamx.editor.data.midi.MidiVoiceEvent
import com.yamahamx.editor.data.midi.YamahaSysExEncoder
import com.yamahamx.editor.data.model.DrumKit
import com.yamahamx.editor.data.model.RhythmPattern
import com.yamahamx.editor.data.model.RhythmTransportState
import com.yamahamx.editor.data.repository.Mx61RhythmCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class RhythmUiState(
    val selectedPattern: RhythmPattern = Mx61RhythmCatalog.PATTERNS.first(),
    val selectedCategory: String = "Todos",
    val searchQuery: String = "",
    val bpm: Int = 120,
    val isAutoKeyOnStart: Boolean = false,
    val transportState: RhythmTransportState = RhythmTransportState.STOPPED,
    val selectedDrumKit: DrumKit = Mx61RhythmCatalog.DRUM_KITS.first(),
    val drumVolume: Int = 100,
    val isConnected: Boolean = false
)

class RhythmViewModel(
    private val midiManager: MidiConnectionManager,
    context: Context? = null
) : ViewModel() {

    companion object {
        const val PREFS_NAME = "mx_rhythm_prefs"
        const val KEY_FAVORITE_PATTERNS = "favorite_patterns"
    }

    private val prefs = (context?.applicationContext ?: context)
        ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(RhythmUiState())
    val uiState: StateFlow<RhythmUiState> = _uiState.asStateFlow()

    private val _favoritePatternNumbers = MutableStateFlow<Set<Int>>(loadFavorites())
    val favoritePatternNumbers: StateFlow<Set<Int>> = _favoritePatternNumbers.asStateFlow()

    private val prefsChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_FAVORITE_PATTERNS || key == null) {
            _favoritePatternNumbers.value = loadFavorites()
        }
    }

    private val tapTimestamps = mutableListOf<Long>()

    var isPart10MutedSupplier: (() -> Boolean)? = null
    var onUnmutePart10Handler: (() -> Unit)? = null

    init {
        prefs?.registerOnSharedPreferenceChangeListener(prefsChangeListener)

        viewModelScope.launch {
            midiManager.isConnected.collect { connected ->
                _uiState.update { it.copy(isConnected = connected) }
            }
        }

        // Listen for incoming Note On events from USB MIDI (synthesizer keys) for Auto Key On Start
        viewModelScope.launch {
            midiManager.midiVoiceEventFlow.collect { event ->
                if (event is MidiVoiceEvent.NoteOn && event.velocity > 0) {
                    val currentState = _uiState.value
                    if (currentState.isAutoKeyOnStart && currentState.transportState != RhythmTransportState.PLAYING) {
                        Log.d("MX_RHYTHM", "Auto Key On Start triggered by Note On (ch=${event.channel}, note=${event.note}, vel=${event.velocity})")
                        if (isPart10MutedSupplier?.invoke() == true) {
                            onUnmutePart10Handler?.invoke()
                        }
                        startRhythm()
                    }
                }
            }
        }
    }

    override fun onCleared() {
        prefs?.unregisterOnSharedPreferenceChangeListener(prefsChangeListener)
        super.onCleared()
    }

    private fun loadFavorites(): Set<Int> {
        val rawSet = prefs?.getStringSet(KEY_FAVORITE_PATTERNS, emptySet()) ?: emptySet()
        return rawSet.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun reloadFavorites() {
        _favoritePatternNumbers.value = loadFavorites()
    }

    fun addFavorite(patternNumber: Int) {
        val current = _favoritePatternNumbers.value.toMutableSet()
        if (current.add(patternNumber)) {
            prefs?.edit()?.putStringSet(KEY_FAVORITE_PATTERNS, current.map { it.toString() }.toSet())?.apply()
            _favoritePatternNumbers.value = current
        }
    }

    fun removeFavorite(patternNumber: Int) {
        val current = _favoritePatternNumbers.value.toMutableSet()
        if (current.remove(patternNumber)) {
            prefs?.edit()?.putStringSet(KEY_FAVORITE_PATTERNS, current.map { it.toString() }.toSet())?.apply()
            _favoritePatternNumbers.value = current
        }
    }

    fun isFavorite(patternNumber: Int): Boolean {
        return _favoritePatternNumbers.value.contains(patternNumber)
    }

    fun selectPattern(pattern: RhythmPattern) {
        _uiState.update { it.copy(selectedPattern = pattern) }
        val sysex = YamahaSysExEncoder.setRhythmPattern(pattern.number)
        Log.d("MX_RHYTHM", "Select Pattern #${pattern.number} (${pattern.name}): ${YamahaSysExEncoder.toHexString(sysex)}")
        midiManager.sendImmediate(sysex)
    }

    fun setAutoKeyOnStart(enabled: Boolean) {
        _uiState.update { it.copy(isAutoKeyOnStart = enabled) }
        val sysex = YamahaSysExEncoder.setAutoKeyOnStart(enabled)
        Log.d("MX_RHYTHM", "Auto Key On Start ($enabled): ${YamahaSysExEncoder.toHexString(sysex)}")
        midiManager.sendImmediate(sysex)
    }

    fun setBpm(bpm: Int) {
        val clampedBpm = bpm.coerceIn(40, 240)
        _uiState.update { it.copy(bpm = clampedBpm) }
        val sysex = YamahaSysExEncoder.setRhythmTempo(clampedBpm)
        Log.d("MX_RHYTHM", "Set BPM ($clampedBpm): ${YamahaSysExEncoder.toHexString(sysex)}")
        midiManager.sendImmediate(sysex)
    }

    fun increaseBpm(delta: Int = 1) {
        setBpm(_uiState.value.bpm + delta)
    }

    fun decreaseBpm(delta: Int = 1) {
        setBpm(_uiState.value.bpm - delta)
    }

    fun onTapTempo() {
        val now = System.currentTimeMillis()
        tapTimestamps.removeAll { now - it > 2500 }
        tapTimestamps.add(now)
        if (tapTimestamps.size >= 2) {
            val intervals = (1 until tapTimestamps.size).map { tapTimestamps[it] - tapTimestamps[it - 1] }
            val avgInterval = intervals.average()
            if (avgInterval > 0) {
                val calculatedBpm = (60_000.0 / avgInterval).roundToInt().coerceIn(40, 240)
                setBpm(calculatedBpm)
            }
        }
    }

    fun startRhythm() {
        Log.d("MX_RHYTHM", "Transport START (0xFA)")
        midiManager.sendImmediate(YamahaSysExEncoder.MIDI_REALTIME_START)
        _uiState.update { it.copy(transportState = RhythmTransportState.PLAYING) }
    }

    fun pauseRhythm() {
        Log.d("MX_RHYTHM", "Transport PAUSE (0xFC)")
        midiManager.sendImmediate(YamahaSysExEncoder.MIDI_REALTIME_STOP)
        _uiState.update { it.copy(transportState = RhythmTransportState.PAUSED) }
    }

    fun resumeRhythm() {
        Log.d("MX_RHYTHM", "Transport RESUME (0xFB)")
        midiManager.sendImmediate(YamahaSysExEncoder.MIDI_REALTIME_CONTINUE)
        _uiState.update { it.copy(transportState = RhythmTransportState.PLAYING) }
    }

    fun stopRhythm() {
        Log.d("MX_RHYTHM", "Transport STOP (0xFC)")
        midiManager.sendImmediate(YamahaSysExEncoder.MIDI_REALTIME_STOP)
        _uiState.update { it.copy(transportState = RhythmTransportState.STOPPED) }
    }

    fun selectDrumKit(drumKit: DrumKit) {
        _uiState.update { it.copy(selectedDrumKit = drumKit) }
        val msgs = YamahaSysExEncoder.createPart10DrumKitMessages(
            bankMsb = drumKit.bankMsb,
            bankLsb = drumKit.bankLsb,
            programChange = drumKit.programNumber
        )
        Log.d("MX_RHYTHM", "Select Drum Kit #${drumKit.id} (${drumKit.name}, MSB=${drumKit.bankMsb}, LSB=${drumKit.bankLsb}, PC=${drumKit.programNumber}): ${msgs.size} messages")
        midiManager.sendSequence(msgs, delayMs = 5L)
    }

    fun setDrumVolume(volume: Int) {
        val clampedVol = volume.coerceIn(0, 127)
        _uiState.update { it.copy(drumVolume = clampedVol) }
        val msgs = YamahaSysExEncoder.createPart10VolumeMessages(clampedVol)
        Log.d("MX_RHYTHM", "Set Part 10 Drum Volume: $clampedVol")
        midiManager.sendSequence(msgs, delayMs = 2L)
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }
}
