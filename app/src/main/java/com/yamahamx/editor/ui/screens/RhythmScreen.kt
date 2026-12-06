package com.yamahamx.editor.ui.screens

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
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
    isPart10Muted: Boolean = false,
    onUnmutePart10: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val favoriteNumbers by viewModel.favoritePatternNumbers.collectAsState()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
            configuration.screenWidthDp > configuration.screenHeightDp

    LaunchedEffect(isPart10Muted, onUnmutePart10) {
        viewModel.isPart10MutedSupplier = { isPart10Muted }
        viewModel.onUnmutePart10Handler = onUnmutePart10
    }

    var showDrumKitDialog by remember { mutableStateOf(false) }
    var showUnmutePart10Dialog by remember { mutableStateOf(false) }
    var showManualBpmDialog by remember { mutableStateOf(false) }
    var patternToAddFavorite by remember { mutableStateOf<RhythmPattern?>(null) }
    var patternToRemoveFavorite by remember { mutableStateOf<RhythmPattern?>(null) }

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
    val filteredPatterns = remember(state.selectedCategory, state.searchQuery, favoriteNumbers) {
        Mx61RhythmCatalog.PATTERNS.filter { pattern ->
            val matchesCategory = when (state.selectedCategory) {
                Mx61RhythmCatalog.CATEGORY_FAVORITES -> favoriteNumbers.contains(pattern.number)
                "Todos" -> true
                else -> pattern.category == state.selectedCategory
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

    val handleStartClick = {
        if (isPart10Muted) {
            showUnmutePart10Dialog = true
        } else {
            viewModel.startRhythm()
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
                        onStart = handleStartClick,
                        onPause = { viewModel.pauseRhythm() },
                        onResume = { viewModel.resumeRhythm() },
                        onStop = { viewModel.stopRhythm() }
                    )

                    BpmControlCard(
                        bpm = state.bpm,
                        tapCount = state.tapCount,
                        onBpmChange = { viewModel.setBpm(it) },
                        onIncrease = { viewModel.increaseBpm(1) },
                        onDecrease = { viewModel.decreaseBpm(1) },
                        onTapTempo = { viewModel.onTapTempo() },
                        onBpmClick = { showManualBpmDialog = true }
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
                        favoriteNumbers = favoriteNumbers,
                        isFavoritesTab = state.selectedCategory == Mx61RhythmCatalog.CATEGORY_FAVORITES,
                        onSelectPattern = { viewModel.selectPattern(it) },
                        onLongClickPattern = { pattern ->
                            if (state.selectedCategory == Mx61RhythmCatalog.CATEGORY_FAVORITES) {
                                patternToRemoveFavorite = pattern
                            } else {
                                patternToAddFavorite = pattern
                            }
                        },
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
                    onStart = handleStartClick,
                    onPause = { viewModel.pauseRhythm() },
                    onResume = { viewModel.resumeRhythm() },
                    onStop = { viewModel.stopRhythm() }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.weight(1.12f)) {
                        BpmControlCard(
                            bpm = state.bpm,
                            tapCount = state.tapCount,
                            onBpmChange = { viewModel.setBpm(it) },
                            onIncrease = { viewModel.increaseBpm(1) },
                            onDecrease = { viewModel.decreaseBpm(1) },
                            onTapTempo = { viewModel.onTapTempo() },
                            onBpmClick = { showManualBpmDialog = true }
                        )
                    }
                    Box(modifier = Modifier.weight(0.88f)) {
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
                    favoriteNumbers = favoriteNumbers,
                    isFavoritesTab = state.selectedCategory == Mx61RhythmCatalog.CATEGORY_FAVORITES,
                    onSelectPattern = { viewModel.selectPattern(it) },
                    onLongClickPattern = { pattern ->
                        if (state.selectedCategory == Mx61RhythmCatalog.CATEGORY_FAVORITES) {
                            patternToRemoveFavorite = pattern
                        } else {
                            patternToAddFavorite = pattern
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Drum Kit Selection Dialog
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

    // Dialog: Part 10 Muted Warning
    if (showUnmutePart10Dialog) {
        AlertDialog(
            onDismissRequest = { showUnmutePart10Dialog = false },
            title = {
                Text(
                    text = "Parte 10 (Bateria) Mutada",
                    fontWeight = FontWeight.Bold,
                    color = SynthLightText,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "A Parte 10 (Bateria) está mutada no Mixer. Deseja liberar o som da Parte 10 agora?",
                    color = Color(0xFFD0D5DD),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnmutePart10Dialog = false
                        onUnmutePart10()
                        viewModel.startRhythm()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = YamahaCyan,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Liberar e Tocar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnmutePart10Dialog = false }) {
                    Text("Cancelar", color = SynthMutedGray)
                }
            },
            containerColor = Color(0xFF1B202D),
            shape = RoundedCornerShape(12.dp)
        )
    }

    // Dialog: Add to Favorites (Long press on general tabs)
    if (patternToAddFavorite != null) {
        val pattern = patternToAddFavorite!!
        AlertDialog(
            onDismissRequest = { patternToAddFavorite = null },
            title = {
                Text(
                    text = "Adicionar aos Favoritos",
                    fontWeight = FontWeight.Bold,
                    color = YamahaGold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "Deseja adicionar o ritmo '${pattern.displayIndex} ${pattern.name}' aos Favoritos?",
                    color = Color(0xFFD0D5DD),
                    fontSize = 13.5.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addFavorite(pattern.number)
                        patternToAddFavorite = null
                        Toast.makeText(context, "Ritmo '${pattern.name}' adicionado aos Favoritos!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = YamahaGold,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { patternToAddFavorite = null }) {
                    Text("Cancelar", color = SynthMutedGray)
                }
            },
            containerColor = Color(0xFF1B202D),
            shape = RoundedCornerShape(12.dp)
        )
    }

    // Dialog: Remove from Favorites (Long press on Favorites tab)
    if (patternToRemoveFavorite != null) {
        val pattern = patternToRemoveFavorite!!
        AlertDialog(
            onDismissRequest = { patternToRemoveFavorite = null },
            title = {
                Text(
                    text = "Remover dos Favoritos",
                    fontWeight = FontWeight.Bold,
                    color = SynthRed,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "Deseja apagar o ritmo '${pattern.displayIndex} ${pattern.name}' dos Favoritos?",
                    color = Color(0xFFD0D5DD),
                    fontSize = 13.5.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeFavorite(pattern.number)
                        patternToRemoveFavorite = null
                        Toast.makeText(context, "Ritmo '${pattern.name}' removido dos Favoritos.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SynthRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Apagar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { patternToRemoveFavorite = null }) {
                    Text("Cancelar", color = SynthMutedGray)
                }
            },
            containerColor = Color(0xFF1B202D),
            shape = RoundedCornerShape(12.dp)
        )
    }

    // Dialog: Manual BPM Input
    if (showManualBpmDialog) {
        var manualBpmValue by remember(showManualBpmDialog) {
            val bpmStr = state.bpm.toString()
            mutableStateOf(TextFieldValue(bpmStr, selection = TextRange(0, bpmStr.length)))
        }
        var isError by remember { mutableStateOf(false) }
        val focusRequester = remember { FocusRequester() }

        val confirmManualBpm: () -> Unit = {
            val parsed = manualBpmValue.text.trim().toIntOrNull()
            if (parsed != null) {
                val novoBpm = parsed.coerceIn(40, 240)
                viewModel.setBpm(novoBpm)
                showManualBpmDialog = false
                isError = false
            } else {
                isError = true
            }
        }

        AlertDialog(
            onDismissRequest = {
                showManualBpmDialog = false
                isError = false
            },
            title = {
                Text(
                    text = "Definir BPM Manualmente",
                    fontWeight = FontWeight.Bold,
                    color = YamahaCyan,
                    fontSize = 16.sp
                )
            },
            text = {
                LaunchedEffect(Unit) {
                    delay(100)
                    runCatching { focusRequester.requestFocus() }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Digite o tempo desejado entre 40 e 240 BPM:",
                        color = Color(0xFFD0D5DD),
                        fontSize = 13.5.sp
                    )
                    OutlinedTextField(
                        value = manualBpmValue,
                        onValueChange = { newValue ->
                            val digitsOnly = newValue.text.filter { it.isDigit() }.take(3)
                            val clampedStart = newValue.selection.start.coerceIn(0, digitsOnly.length)
                            val clampedEnd = newValue.selection.end.coerceIn(0, digitsOnly.length)
                            manualBpmValue = newValue.copy(
                                text = digitsOnly,
                                selection = TextRange(clampedStart, clampedEnd)
                            )
                            isError = false
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { confirmManualBpm() }
                        ),
                        singleLine = true,
                        isError = isError,
                        supportingText = if (isError) {
                            { Text("Digite um valor numérico (40 a 240).", color = SynthRed, fontSize = 11.sp) }
                        } else null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = YamahaCyan,
                            unfocusedBorderColor = SynthCardBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = YamahaCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = confirmManualBpm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = YamahaCyan,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showManualBpmDialog = false
                        isError = false
                    }
                ) {
                    Text("Cancelar", color = SynthMutedGray)
                }
            },
            containerColor = Color(0xFF1B202D),
            shape = RoundedCornerShape(12.dp)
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
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(SynthCardBorder)),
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
    tapCount: Int = 0,
    onBpmChange: (Int) -> Unit,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onTapTempo: () -> Unit,
    onBpmClick: () -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynthCardBackground),
        shape = RoundedCornerShape(8.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(SynthCardBorder)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Linha superior: Mostrador numérico clicável de BPM e botões - e + bem espaçados
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Container visual clicável para edição manual do BPM (Surface sem parâmetro onClick)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1B202D))
                        .clickable { onBpmClick() }
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$bpm BPM",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = YamahaCyan,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar BPM manualmente",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Botões - e + separados e bem espaçados
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = onDecrease,
                        modifier = Modifier.size(30.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color(0xFF232936),
                            contentColor = SynthLightText
                        )
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "-1 BPM", modifier = Modifier.size(16.dp))
                    }

                    FilledTonalIconButton(
                        onClick = onIncrease,
                        modifier = Modifier.size(30.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color(0xFF232936),
                            contentColor = SynthLightText
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "+1 BPM", modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Linha inferior: Slider de BPM e botão TAP ao lado direito
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        .weight(1f)
                        .height(20.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                val tapLabel = if (tapCount in 1..3) "TAP $tapCount/4" else "TAP"
                Button(
                    onClick = onTapTempo,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = YamahaGold,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = tapLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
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
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(SynthCardBorder)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto Key On Start",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) YamahaCyan else SynthLightText,
                    maxLines = 1
                )
                Text(
                    text = "Inicia ao tocar tecla",
                    fontSize = 9.5.sp,
                    color = SynthMutedGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = YamahaCyan,
                    checkedTrackColor = YamahaCyan.copy(alpha = 0.5f),
                    uncheckedThumbColor = SynthMutedGray,
                    uncheckedTrackColor = SynthCardBorder
                ),
                modifier = Modifier.height(22.dp)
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
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(SynthCardBorder)),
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
                Icon(
                    Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = SynthMutedGray,
                    modifier = Modifier.size(16.dp)
                )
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
            val isFavorites = category == Mx61RhythmCatalog.CATEGORY_FAVORITES
            val containerColor = when {
                isSelected && isFavorites -> YamahaGold
                isSelected -> YamahaCyan
                isFavorites -> Color(0xFF2E2412)
                else -> Color(0xFF1E2430)
            }
            val textColor = when {
                isSelected -> Color.Black
                isFavorites -> YamahaGold
                else -> SynthMutedGray
            }
            Surface(
                color = containerColor,
                shape = RoundedCornerShape(4.dp),
                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, if (isFavorites) YamahaGold.copy(alpha = 0.4f) else SynthCardBorder),
                modifier = Modifier.clickable { onSelectCategory(category) }
            ) {
                Text(
                    text = category,
                    color = textColor,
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
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = TextStyle(
            color = SynthLightText,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Normal
        ),
        cursorBrush = SolidColor(YamahaCyan),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF161A22))
                    .border(1.dp, SynthCardBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = YamahaCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Buscar ritmo por nome ou número...",
                            color = SynthMutedGray,
                            fontSize = 11.5.sp
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = "Limpar",
                            tint = SynthMutedGray,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RhythmPatternList(
    patterns: List<RhythmPattern>,
    selectedPattern: RhythmPattern,
    favoriteNumbers: Set<Int>,
    isFavoritesTab: Boolean,
    onSelectPattern: (RhythmPattern) -> Unit,
    onLongClickPattern: (RhythmPattern) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SynthCardBackground),
        shape = RoundedCornerShape(8.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(SynthCardBorder)),
        modifier = modifier.fillMaxWidth()
    ) {
        if (patterns.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isFavoritesTab) "Nenhum ritmo adicionado aos Favoritos.\nPressione e segure um ritmo em outra aba para adicioná-lo!" else "Nenhum ritmo encontrado.",
                    color = SynthMutedGray,
                    fontSize = 12.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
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
                    val isFavorite = favoriteNumbers.contains(pattern.number)
                    Surface(
                        color = if (isSelected) YamahaCyan.copy(alpha = 0.15f) else Color(0xFF1A1F2A),
                        shape = RoundedCornerShape(4.dp),
                        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, YamahaCyan) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onSelectPattern(pattern) },
                                onLongClick = { onLongClickPattern(pattern) }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 7.dp),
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
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pattern.name,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (isSelected) SynthLightText else Color(0xFFD0D5DD),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isFavorite) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Favorito",
                                    tint = YamahaGold,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .padding(end = 4.dp)
                                )
                            }
                            Surface(
                                color = Color(0xFF131720),
                                shape = RoundedCornerShape(3.dp),
                                modifier = Modifier.padding(start = 2.dp)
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
            border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(SynthCardBorder)),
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

                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = SynthLightText, fontSize = 12.5.sp),
                    cursorBrush = SolidColor(YamahaCyan),
                    decorationBox = { innerTextField ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF12151D))
                                .border(1.dp, SynthCardBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = YamahaCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text("Buscar kit...", fontSize = 11.5.sp, color = SynthMutedGray)
                                }
                                innerTextField()
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(20.dp)) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpar", tint = SynthMutedGray, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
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
