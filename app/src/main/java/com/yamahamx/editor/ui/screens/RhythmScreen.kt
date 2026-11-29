package com.yamahamx.editor.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.yamahamx.editor.data.model.DrumKit
import com.yamahamx.editor.data.model.RhythmPattern
import com.yamahamx.editor.data.model.RhythmTransportState
import com.yamahamx.editor.data.repository.Mx61RhythmCatalog
import com.yamahamx.editor.ui.theme.*
import com.yamahamx.editor.ui.viewmodel.RhythmViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RhythmScreen(
    viewModel: RhythmViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
            configuration.screenWidthDp > configuration.screenHeightDp

    var showDrumKitDialog by remember { mutableStateOf(false) }

    // Pulsing LED Animation for BPM synchronization
    val infiniteTransition = rememberInfiniteTransition(label = "bpmPulse")
    val beatDurationMs = (60_000f / state.bpm.coerceAtLeast(40)).roundToInt()
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = beatDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    // Filter patterns by category and search query
    val filteredPatterns = remember(state.selectedCategory, state.searchQuery) {
        Mx61RhythmCatalog.PATTERNS.filter { pattern ->
            val matchesCategory = if (state.selectedCategory == "Todos") {
                true
            } else {
                pattern.category == state.selectedCategory
            }
            val matchesSearch = if (state.searchQuery.isBlank()) {
                true
            } else {
                pattern.name.contains(state.searchQuery, ignoreCase = true) ||
                        pattern.displayIndex.contains(state.searchQuery, ignoreCase = true)
            }
            matchesCategory && matchesSearch
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SynthDarkBackground)
            .padding(8.dp)
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left Panel: Transport, BPM, Drum Kit & Volume, Auto Key
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TransportControlCard(
                        transportState = state.transportState,
                        pulseAlpha = pulseAlpha,
                        onStart = { viewModel.startRhythm() },
                        onPause = { viewModel.pauseRhythm() },
                        onResume = { viewModel.resumeRhythm() },
                        onStop = { viewModel.stopRhythm() }
                    )

                    BpmControlCard(
                        bpm = state.bpm,
                        onBpmChange = { viewModel.setBpm(it) },
                        onIncrease = { viewModel.increaseBpm(1) },
                        onDecrease = { viewModel.decreaseBpm(1) },
                        onTapTempo = { viewModel.onTapTempo() }
                    )

                    AutoKeyOnStartCard(
                        enabled = state.isAutoKeyOnStart,
                        onToggle = { viewModel.setAutoKeyOnStart(it) }
                    )

                    DrumKitAndVolumeCard(
                        selectedDrumKit = state.selectedDrumKit,
                        volume = state.drumVolume,
                        onOpenSelector = { showDrumKitDialog = true },
                        onVolumeChange = { viewModel.setDrumVolume(it) }
                    )
                }

                // Right Panel: Category Chips, Search, Rhythm Patterns List
                Column(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryFilterRow(
                        categories = Mx61RhythmCatalog.CATEGORIES,
                        selectedCategory = state.selectedCategory,
                        onSelectCategory = { viewModel.selectCategory(it) }
                    )

                    SearchPatternBar(
                        query = state.searchQuery,
                        onQueryChange = { viewModel.setSearchQuery(it) }
                    )

                    RhythmPatternList(
                        patterns = filteredPatterns,
                        selectedPattern = state.selectedPattern,
                        onSelectPattern = { viewModel.selectPattern(it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            // Portrait Layout: Top controls in scrollable container, bottom list
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransportControlCard(
                    transportState = state.transportState,
                    pulseAlpha = pulseAlpha,
                    onStart = { viewModel.startRhythm() },
                    onPause = { viewModel.pauseRhythm() },
                    onResume = { viewModel.resumeRhythm() },
                    onStop = { viewModel.stopRhythm() }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        BpmControlCard(
                            bpm = state.bpm,
                            onBpmChange = { viewModel.setBpm(it) },
                            onIncrease = { viewModel.increaseBpm(1) },
                            onDecrease = { viewModel.decreaseBpm(1) },
                            onTapTempo = { viewModel.onTapTempo() }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AutoKeyOnStartCard(
                            enabled = state.isAutoKeyOnStart,
                            onToggle = { viewModel.setAutoKeyOnStart(it) }
                        )
                    }
                }

                DrumKitAndVolumeCard(
                    selectedDrumKit = state.selectedDrumKit,
                    volume = state.drumVolume,
                    onOpenSelector = { showDrumKitDialog = true },
                    onVolumeChange = { viewModel.setDrumVolume(it) }
                )

                CategoryFilterRow(
                    categories = Mx61RhythmCatalog.CATEGORIES,
                    selectedCategory = state.selectedCategory,
                    onSelectCategory = { viewModel.selectCategory(it) }
                )

                SearchPatternBar(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.setSearchQuery(it) }
                )

                RhythmPatternList(
                    patterns = filteredPatterns,
                    selectedPattern = state.selectedPattern,
                    onSelectPattern = { viewModel.selectPattern(it) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showDrumKitDialog) {
        DrumKitSelectionDialog(
            currentKit = state.selectedDrumKit,
            onKitSelected = { kit ->
                viewModel.selectDrumKit(kit)
                showDrumKitDialog = false
            },
            onDismiss = { showDrumKitDialog = false }
        )
    }
}

@Composable
private fun TransportControlCard(
    transportState: RhythmTransportState,
    pulseAlpha: Float,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynthCardBackground),
        shape = RoundedCornerShape(8.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SynthCardBorder)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Visual LED BPM Pulse Indicator
            val ledColor = when (transportState) {
                RhythmTransportState.PLAYING -> YamahaGreen.copy(alpha = pulseAlpha)
                RhythmTransportState.PAUSED -> SynthAmber
                RhythmTransportState.STOPPED -> SynthMutedGray.copy(alpha = 0.25f)
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(ledColor)
                    .border(1.5.dp, if (transportState == RhythmTransportState.PLAYING) YamahaGreen else SynthCardBorder, CircleShape)
            )

            // START Button
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (transportState == RhythmTransportState.PLAYING) YamahaGreen else Color(0xFF1B4D2E),
                    contentColor = if (transportState == RhythmTransportState.PLAYING) Color.Black else YamahaGreen
                ),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Start", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("START", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            // PAUSE / CONTINUAR Button
            val isPaused = transportState == RhythmTransportState.PAUSED
            Button(
                onClick = {
                    if (isPaused) onResume() else onPause()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPaused) SynthAmber else Color(0xFF4A3A10),
                    contentColor = if (isPaused) Color.Black else SynthAmber
                ),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1.1f)
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (isPaused) "Continuar" else "Pausar",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isPaused) "CONTINUAR" else "PAUSAR",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }

            // STOP Button
            Button(
                onClick = onStop,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (transportState == RhythmTransportState.STOPPED) SynthRed.copy(alpha = 0.4f) else SynthRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Stop, contentDescription = "Stop", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("STOP", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun BpmControlCard(
    bpm: Int,
    onBpmChange: (Int) -> Unit,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onTapTempo: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynthCardBackground),
        shape = RoundedCornerShape(8.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SynthCardBorder)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$bpm",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = YamahaCyan
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "BPM",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SynthMutedGray
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = onDecrease,
                        modifier = Modifier.size(28.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color(0xFF232936),
                            contentColor = SynthLightText
                        )
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "-1 BPM", modifier = Modifier.size(16.dp))
                    }

                    FilledTonalIconButton(
                        onClick = onIncrease,
                        modifier = Modifier.size(28.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color(0xFF232936),
                            contentColor = SynthLightText
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "+1 BPM", modifier = Modifier.size(16.dp))
                    }

                    Button(
                        onClick = onTapTempo,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = YamahaGold,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("TAP TEMPO", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }

            Slider(
                value = bpm.toFloat(),
                onValueChange = { onBpmChange(it.roundToInt()) },
                valueRange = 40f..240f,
                colors = SliderDefaults.colors(
                    thumbColor = YamahaCyan,
                    activeTrackColor = YamahaCyan,
                    inactiveTrackColor = SynthCardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            )
        }
    }
}

@Composable
private fun AutoKeyOnStartCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynthCardBackground),
        shape = RoundedCornerShape(8.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SynthCardBorder)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto Key On Start",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) YamahaCyan else SynthLightText
                )
                Text(
                    text = "Inicia ao tocar no teclado",
                    fontSize = 10.sp,
                    color = SynthMutedGray
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = YamahaCyan,
                    checkedTrackColor = YamahaCyan.copy(alpha = 0.5f),
                    uncheckedThumbColor = SynthMutedGray,
                    uncheckedTrackColor = SynthCardBorder
                ),
                modifier = Modifier.height(24.dp)
            )
        }
    }
}

@Composable
private fun DrumKitAndVolumeCard(
    selectedDrumKit: DrumKit,
    volume: Int,
    onOpenSelector: () -> Unit,
    onVolumeChange: (Int) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynthCardBackground),
        shape = RoundedCornerShape(8.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SynthCardBorder)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Drum Kit Selector Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "DRUM KIT (Parte 10)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = SynthMutedGray
                )
                Surface(
                    color = Color(0xFF232936),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.clickable { onOpenSelector() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedDrumKit.displayName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = YamahaCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("▼", fontSize = 8.sp, color = SynthMutedGray)
                    }
                }
            }

            // Battery Volume Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.VolumeUp, contentDescription = null, tint = SynthMutedGray, modifier = Modifier.size(16.dp))
                Text(
                    text = "Vol: $volume",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SynthLightText,
                    modifier = Modifier.width(48.dp)
                )
                Slider(
                    value = volume.toFloat(),
                    onValueChange = { onVolumeChange(it.roundToInt()) },
                    valueRange = 0f..127f,
                    colors = SliderDefaults.colors(
                        thumbColor = YamahaGold,
                        activeTrackColor = YamahaGold,
                        inactiveTrackColor = SynthCardBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        categories.forEach { category ->
            val isSelected = category == selectedCategory
            Surface(
                color = if (isSelected) YamahaCyan else Color(0xFF1E2430),
                shape = RoundedCornerShape(4.dp),
                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, SynthCardBorder),
                modifier = Modifier.clickable { onSelectCategory(category) }
            ) {
                Text(
                    text = category,
                    color = if (isSelected) Color.Black else SynthMutedGray,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchPatternBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Buscar ritmo por nome ou número...", fontSize = 11.sp, color = SynthMutedGray) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = YamahaCyan, modifier = Modifier.size(16.dp)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(20.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = "Limpar", tint = SynthMutedGray, modifier = Modifier.size(14.dp))
                }
            }
        },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = YamahaCyan,
            unfocusedBorderColor = SynthCardBorder,
            focusedContainerColor = Color(0xFF161A22),
            unfocusedContainerColor = Color(0xFF161A22),
            focusedTextColor = SynthLightText,
            unfocusedTextColor = SynthLightText
        ),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
    )
}

@Composable
private fun RhythmPatternList(
    patterns: List<RhythmPattern>,
    selectedPattern: RhythmPattern,
    onSelectPattern: (RhythmPattern) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynthCardBackground),
        shape = RoundedCornerShape(8.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SynthCardBorder)),
        modifier = modifier.fillMaxWidth()
    ) {
        if (patterns.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Nenhum ritmo encontrado.", color = SynthMutedGray, fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(patterns, key = { it.number }) { pattern ->
                    val isSelected = pattern.number == selectedPattern.number
                    Surface(
                        color = if (isSelected) YamahaCyan.copy(alpha = 0.15f) else Color(0xFF1A1F2A),
                        shape = RoundedCornerShape(4.dp),
                        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, YamahaCyan) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPattern(pattern) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pattern.displayIndex,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isSelected) YamahaGold else YamahaCyan,
                                modifier = Modifier.width(36.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = pattern.name,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (isSelected) SynthLightText else Color(0xFFD0D5DD),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = Color(0xFF131720),
                                shape = RoundedCornerShape(3.dp),
                                modifier = Modifier.padding(start = 4.dp)
                            ) {
                                Text(
                                    text = pattern.category,
                                    fontSize = 9.sp,
                                    color = SynthMutedGray,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selecionado",
                                    tint = YamahaCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrumKitSelectionDialog(
    currentKit: DrumKit,
    onKitSelected: (DrumKit) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredKits = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            Mx61RhythmCatalog.DRUM_KITS
        } else {
            Mx61RhythmCatalog.DRUM_KITS.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.displayIndex.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF181C26)),
            shape = RoundedCornerShape(12.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SynthCardBorder)),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Selecionar Drum Kit (61 Kits)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = SynthLightText
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Clear, contentDescription = "Fechar", tint = SynthMutedGray)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar kit...", fontSize = 11.sp, color = SynthMutedGray) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = YamahaCyan, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = YamahaCyan,
                        unfocusedBorderColor = SynthCardBorder,
                        focusedContainerColor = Color(0xFF12151D),
                        unfocusedContainerColor = Color(0xFF12151D),
                        focusedTextColor = SynthLightText,
                        unfocusedTextColor = SynthLightText
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(filteredKits, key = { it.id }) { kit ->
                        val isSelected = kit.id == currentKit.id
                        Surface(
                            color = if (isSelected) YamahaCyan.copy(alpha = 0.2f) else Color(0xFF202634),
                            shape = RoundedCornerShape(4.dp),
                            border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, YamahaCyan) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onKitSelected(kit) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = kit.displayIndex,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isSelected) YamahaGold else YamahaCyan,
                                    modifier = Modifier.width(36.dp)
                                )
                                Text(
                                    text = kit.name,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = SynthLightText,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (kit.bankMsb == 127) "GM" else "MSB:${kit.bankMsb} LSB:${kit.bankLsb}",
                                    fontSize = 9.sp,
                                    color = SynthMutedGray
                                )
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.Default.Check, contentDescription = null, tint = YamahaCyan, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
