package com.yamahamx.editor.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamahamx.editor.R
import com.yamahamx.editor.data.midi.AssignUserVoicePlanItem
import com.yamahamx.editor.data.midi.SaveToHardwareState
import com.yamahamx.editor.data.midi.YamahaMxSysExStorage
import com.yamahamx.editor.data.midi.YamahaSysExEncoder
import com.yamahamx.editor.data.model.AssignKnobTarget
import com.yamahamx.editor.data.model.MultiCommonState
import com.yamahamx.editor.data.model.MultiPartState
import com.yamahamx.editor.data.model.PerformanceState
import com.yamahamx.editor.data.model.YamahaVoice
import com.yamahamx.editor.ui.theme.*

private enum class AssignSaveWizardStep {
    SELECT_SLOTS,
    STORE_VOICES_ON_MX
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToKeyboardDialog(
    initialPerformanceName: String,
    isConnected: Boolean,
    saveState: SaveToHardwareState,
    assign1Target: AssignKnobTarget = AssignKnobTarget.VOICE_DEFAULT,
    assign2Target: AssignKnobTarget = AssignKnobTarget.VOICE_DEFAULT,
    expressionPedalTarget: AssignKnobTarget = AssignKnobTarget.VOICE_DEFAULT,
    parts: List<MultiPartState> = emptyList(),
    userVoices: List<YamahaVoice> = emptyList(),
    onConfigureAssignKnobs: (() -> Unit)? = null,
    onPrepareAssignVoices: ((plan: List<AssignUserVoicePlanItem>, onCompleted: () -> Unit) -> Unit)? = null,
    onRedirectAndSyncPerformance: ((name: String, plan: List<AssignUserVoicePlanItem>) -> Unit)? = null,
    onSyncEditBuffer: (name: String) -> Unit,
    onResetState: () -> Unit,
    onDismiss: () -> Unit
) {
    var rawName by remember { mutableStateOf(initialPerformanceName) }
    var wizardStep by remember { mutableStateOf(AssignSaveWizardStep.SELECT_SLOTS) }
    var slotAssignments by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var customVoiceNames by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var activeSlotPickerPartIndex by remember { mutableStateOf<Int?>(null) }
    var showSkipUserVoiceWarning by remember { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenWidthDp > configuration.screenHeightDp
    val screenHeight = configuration.screenHeightDp.dp

    val sanitizedName = remember(rawName) {
        YamahaMxSysExStorage.sanitizeMxPerformanceName(rawName)
    }

    val hasCustomAssign = assign1Target != AssignKnobTarget.VOICE_DEFAULT ||
        assign2Target != AssignKnobTarget.VOICE_DEFAULT
    val hasCustomExpression = expressionPedalTarget != AssignKnobTarget.VOICE_DEFAULT

    val pseudoState = remember(parts, assign1Target, assign2Target, expressionPedalTarget) {
        PerformanceState(
            parts = parts.ifEmpty { List(16) { MultiPartState(partIndex = it) } },
            common = MultiCommonState(
                assign1Target = assign1Target,
                assign2Target = assign2Target,
                expressionPedalTarget = expressionPedalTarget
            )
        )
    }

    val mappedPlan = remember(pseudoState, slotAssignments, customVoiceNames) {
        YamahaMxSysExStorage.resolveMappedAssignParts(
            state = pseudoState,
            slotAssignments = slotAssignments,
            customNames = customVoiceNames
        )
    }

    // Reset wizard step back to Step 1 if Assign targets change
    LaunchedEffect(assign1Target, assign2Target) {
        wizardStep = AssignSaveWizardStep.SELECT_SLOTS
    }

    val hasWizardFlow = hasCustomAssign &&
        mappedPlan.isNotEmpty() &&
        onPrepareAssignVoices != null &&
        onRedirectAndSyncPerformance != null

    val hasSlotCollision = mappedPlan.map { it.destinationSlotIndex }.distinct().size < mappedPlan.size

    Dialog(
        onDismissRequest = {
            if (saveState !is SaveToHardwareState.Progress) {
                onResetState()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SynthPanelSurface,
            border = BorderStroke(1.dp, SynthCardBorder),
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.88f else 0.95f)
                .heightIn(max = screenHeight * 0.92f)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(if (isLandscape) 14.dp else 20.dp)
            ) {
                // Dialog Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(YamahaGold)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "MX",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = stringResource(R.string.dialog_save_keyboard_title),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isLandscape) 17.sp else 18.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        color = if (isConnected) SynthGreen.copy(alpha = 0.15f) else SynthRed.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (isConnected) SynthGreen else SynthRed),
                        modifier = Modifier.wrapContentWidth()
                    ) {
                        Text(
                            text = if (isConnected) stringResource(R.string.connected) else stringResource(R.string.disconnected),
                            color = if (isConnected) SynthGreen else SynthRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .wrapContentWidth()
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Progress / Success / Error Views
                if (saveState is SaveToHardwareState.Progress) {
                    ProgressView(progress = saveState)
                } else if (saveState is SaveToHardwareState.Success) {
                    SuccessView(
                        success = saveState,
                        onDismiss = {
                            onResetState()
                            onDismiss()
                        }
                    )
                } else if (saveState is SaveToHardwareState.Error) {
                    ErrorView(
                        error = saveState,
                        onRetry = onResetState,
                        onDismiss = {
                            onResetState()
                            onDismiss()
                        }
                    )
                } else {
                    // Disconnected Warning
                    if (!isConnected) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SynthRed.copy(alpha = 0.15f)),
                            border = BorderStroke(1.dp, SynthRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = SynthRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.save_keyboard_not_connected_alert),
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // 3-Step Visual Indicator when Assign 1/2 -> Part Volume Wizard is active
                    if (hasWizardFlow) {
                        AssignWizardStepper(
                            currentStep = if (wizardStep == AssignSaveWizardStep.SELECT_SLOTS) 1 else 2
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (hasWizardFlow && wizardStep == AssignSaveWizardStep.STORE_VOICES_ON_MX) {
                        // STEP 2: Guide physical Voice [STORE] into U001..U128, then auto-redirect & sync Performance
                        AssignVoiceStoreStep2Content(
                            mappedPlan = mappedPlan,
                            isConnected = isConnected,
                            onBack = { wizardStep = AssignSaveWizardStep.SELECT_SLOTS },
                            onResendVoices = {
                                onPrepareAssignVoices?.invoke(mappedPlan) {
                                    wizardStep = AssignSaveWizardStep.STORE_VOICES_ON_MX
                                }
                            },
                            onRedirectAndSync = {
                                onRedirectAndSyncPerformance?.invoke(sanitizedName, mappedPlan)
                            }
                        )
                    } else {
                        // STEP 1 (or classic 1-step Performance sync when Assign 1/2 are Voice Default)
                        Text(
                            text = stringResource(R.string.save_keyboard_name_label),
                            color = Color.LightGray,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = rawName,
                            onValueChange = { input ->
                                if (input.length <= 20) {
                                    rawName = input
                                }
                            },
                            placeholder = { Text("Nome da Performance", color = Color.Gray) },
                            singleLine = true,
                            trailingIcon = {
                                Text(
                                    text = "${sanitizedName.trim().length}/${YamahaMxSysExStorage.MAX_NAME_LENGTH}",
                                    color = if (sanitizedName.trim().length == YamahaMxSysExStorage.MAX_NAME_LENGTH) YamahaGold else SynthMutedGray,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = YamahaCyan,
                                unfocusedBorderColor = Color.DarkGray,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        LcdDisplayPreview(sanitizedName = sanitizedName)

                        if (onConfigureAssignKnobs != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val as1Label = assign1Target.partNumber?.let {
                                stringResource(R.string.assign_short_part_format, it)
                            } ?: stringResource(R.string.assign_short_default)
                            val as2Label = assign2Target.partNumber?.let {
                                stringResource(R.string.assign_short_part_format, it)
                            } ?: stringResource(R.string.assign_short_default)
                            val fc1Label = expressionPedalTarget.partNumber?.let {
                                stringResource(R.string.expression_short_part_format, it)
                            } ?: stringResource(R.string.assign_short_default)

                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF141B2B)),
                                border = BorderStroke(
                                    1.dp,
                                    if (hasCustomAssign || hasCustomExpression) YamahaGold.copy(alpha = 0.6f) else SynthCardBorder
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.save_keyboard_assign_summary_label),
                                                color = SynthMutedGray,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "AS1: $as1Label  •  AS2: $as2Label  •  FC1: $fc1Label",
                                                color = if (hasCustomAssign || hasCustomExpression) YamahaGold else Color.White,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = onConfigureAssignKnobs,
                                            border = BorderStroke(1.dp, YamahaCyan.copy(alpha = 0.6f)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = YamahaCyan),
                                            shape = RoundedCornerShape(6.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Tune,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.btn_assign_knobs_short),
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    if (hasCustomAssign && !hasWizardFlow) {
                                        Text(
                                            text = stringResource(R.string.save_keyboard_assign_voice_store_hint),
                                            color = SynthMutedGray,
                                            fontSize = 10.sp,
                                            lineHeight = 13.5.sp
                                        )
                                    }
                                }
                            }
                        }

                        if (hasWizardFlow) {
                            Spacer(modifier = Modifier.height(12.dp))
                            AssignUserVoiceSlotConfigSection(
                                mappedPlan = mappedPlan,
                                userVoices = userVoices,
                                hasSlotCollision = hasSlotCollision,
                                onSlotChanged = { partIdx, newSlot ->
                                    slotAssignments = slotAssignments + (partIdx to newSlot.coerceIn(0, 127))
                                },
                                onOpenSlotPicker = { partIdx ->
                                    activeSlotPickerPartIndex = partIdx
                                },
                                onVoiceNameChanged = { partIdx, newName ->
                                    customVoiceNames = customVoiceNames + (partIdx to newName)
                                }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Step 1 Wizard Action Buttons
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onPrepareAssignVoices?.invoke(mappedPlan) {
                                            wizardStep = AssignSaveWizardStep.STORE_VOICES_ON_MX
                                        }
                                    },
                                    enabled = isConnected && !hasSlotCollision,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = YamahaGold,
                                        contentColor = Color.Black,
                                        disabledContainerColor = Color.DarkGray,
                                        disabledContentColor = Color.Gray
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.save_keyboard_wizard_btn_send_voices),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = onDismiss,
                                        colors = ButtonDefaults.textButtonColors(contentColor = Color.Gray)
                                    ) {
                                        Text(stringResource(R.string.save_keyboard_btn_close), fontSize = 12.sp)
                                    }

                                    OutlinedButton(
                                        onClick = { showSkipUserVoiceWarning = true },
                                        enabled = isConnected,
                                        border = BorderStroke(1.dp, YamahaCyan.copy(alpha = 0.55f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = YamahaCyan),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.save_keyboard_wizard_btn_skip_perf_only),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(14.dp))

                            // Classic Hardware Instruction Steps
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF131D2D)),
                                border = BorderStroke(1.dp, YamahaCyan.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.save_keyboard_instructions_title),
                                        color = YamahaCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF090E17))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.save_keyboard_step_send),
                                            color = Color.White,
                                            fontSize = 11.5.sp
                                        )
                                        Text(
                                            text = stringResource(R.string.save_keyboard_step_store),
                                            color = YamahaGold,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = stringResource(R.string.save_keyboard_step_dial_enter),
                                            color = SynthGreen,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Multi-Layer & Standalone Notice
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF141926)),
                                border = BorderStroke(1.dp, SynthCardBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        tint = YamahaCyan,
                                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.save_keyboard_parts_notice),
                                        color = SynthMutedGray,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Gray)
                                ) {
                                    Text(stringResource(R.string.save_keyboard_btn_close), fontSize = 13.sp)
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Button(
                                    onClick = { onSyncEditBuffer(sanitizedName) },
                                    enabled = isConnected,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = YamahaCyan,
                                        contentColor = Color.Black,
                                        disabledContainerColor = Color.DarkGray,
                                        disabledContentColor = Color.Gray
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.save_keyboard_btn_sync_buffer),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Explicit warning when skipping User Voice store while Assign 1/2 are mapped to Part Volume
    if (showSkipUserVoiceWarning) {
        AlertDialog(
            onDismissRequest = { showSkipUserVoiceWarning = false },
            containerColor = SynthPanelSurface,
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = YamahaGold,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.save_keyboard_skip_voice_warning_title),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.save_keyboard_skip_voice_warning_message),
                    color = SynthLightText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            dismissButton = {
                TextButton(onClick = { showSkipUserVoiceWarning = false }) {
                    Text(
                        text = stringResource(R.string.save_keyboard_wizard_btn_back),
                        color = Color.LightGray,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSkipUserVoiceWarning = false
                        onSyncEditBuffer(sanitizedName)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = YamahaCyan,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.save_keyboard_skip_voice_warning_confirm),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            }
        )
    }

    // 128-Slot User Voice Picker Dialog (U001..U128 -> MSB 63, LSB 8, PC 0..127)
    activeSlotPickerPartIndex?.let { pickerPartIdx ->
        val currentItem = mappedPlan.firstOrNull { it.partIndex == pickerPartIdx }
        val otherUsedSlots = mappedPlan
            .filter { it.partIndex != pickerPartIdx }
            .map { it.destinationSlotIndex }
            .toSet()
        UserVoiceSlotPickerDialog(
            selectedSlot = currentItem?.destinationSlotIndex ?: 0,
            usedByOtherParts = otherUsedSlots,
            userVoices = userVoices,
            onSelect = { chosenSlot ->
                slotAssignments = slotAssignments + (pickerPartIdx to chosenSlot)
                activeSlotPickerPartIndex = null
            },
            onDismiss = { activeSlotPickerPartIndex = null }
        )
    }
}

@Composable
private fun AssignWizardStepper(currentStep: Int) {
    val steps = listOf(
        1 to stringResource(R.string.save_keyboard_wizard_step1_short),
        2 to stringResource(R.string.save_keyboard_wizard_step2_short),
        3 to stringResource(R.string.save_keyboard_wizard_step3_short)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        steps.forEach { (stepNum, label) ->
            val isActive = stepNum == currentStep
            val isDone = stepNum < currentStep
            val bgColor = when {
                isActive -> YamahaGold.copy(alpha = 0.22f)
                isDone -> SynthGreen.copy(alpha = 0.16f)
                else -> Color(0xFF101622)
            }
            val borderColor = when {
                isActive -> YamahaGold
                isDone -> SynthGreen
                else -> SynthCardBorder
            }
            val textColor = when {
                isActive -> YamahaGold
                isDone -> SynthGreen
                else -> SynthMutedGray
            }
            Surface(
                color = bgColor,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 10.sp,
                    fontWeight = if (isActive || isDone) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun AssignUserVoiceSlotConfigSection(
    mappedPlan: List<AssignUserVoicePlanItem>,
    userVoices: List<YamahaVoice>,
    hasSlotCollision: Boolean,
    onSlotChanged: (partIndex: Int, newSlot: Int) -> Unit,
    onOpenSlotPicker: (partIndex: Int) -> Unit,
    onVoiceNameChanged: (partIndex: Int, newName: String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF131D2D)),
        border = BorderStroke(1.dp, YamahaGold.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.save_keyboard_wizard_title),
                color = YamahaGold,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
            )
            Text(
                text = stringResource(R.string.save_keyboard_wizard_explain),
                color = SynthMutedGray,
                fontSize = 10.5.sp,
                lineHeight = 14.sp
            )

            mappedPlan.forEach { item ->
                val existingSlotVoiceName = userVoices
                    .firstOrNull { it.programChange == item.destinationSlotIndex }
                    ?.name
                    ?.takeIf { it.isNotBlank() }

                Surface(
                    color = Color(0xFF0A101B),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SynthCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "P${item.partNumber} • ${item.sourceVoice.name}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = YamahaGold.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(0.8.dp, YamahaGold)
                            ) {
                                Text(
                                    text = item.knobsLabel,
                                    color = YamahaGold,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.save_keyboard_wizard_slot_label),
                            color = SynthMutedGray,
                            fontSize = 10.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { onSlotChanged(item.partIndex, (item.destinationSlotIndex - 1).coerceAtLeast(0)) },
                                enabled = item.destinationSlotIndex > 0,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color(0xFF1C263B),
                                    contentColor = YamahaCyan
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                            }

                            Surface(
                                color = Color(0xFF121C2E),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, YamahaCyan.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenSlotPicker(item.partIndex) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = buildString {
                                            append(item.slotLabel)
                                            if (existingSlotVoiceName != null) {
                                                append(" • ")
                                                append(existingSlotVoiceName)
                                            }
                                        },
                                        color = YamahaCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "MSB ${YamahaSysExEncoder.USER_VOICE_BANK_MSB} • LSB ${YamahaSysExEncoder.USER_VOICE_BANK_LSB} • PC ${item.destinationSlotIndex}",
                                        color = SynthMutedGray,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    onSlotChanged(
                                        item.partIndex,
                                        (item.destinationSlotIndex + 1).coerceAtMost(YamahaSysExEncoder.MAX_USER_VOICE_SLOTS - 1)
                                    )
                                },
                                enabled = item.destinationSlotIndex < YamahaSysExEncoder.MAX_USER_VOICE_SLOTS - 1,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color(0xFF1C263B),
                                    contentColor = YamahaCyan
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }

                        // Editable 10-char ASCII User Voice name
                        OutlinedTextField(
                            value = item.targetVoiceName,
                            onValueChange = { input ->
                                if (input.length <= 16) {
                                    onVoiceNameChanged(item.partIndex, input)
                                }
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.save_keyboard_wizard_voice_name_label),
                                    fontSize = 10.sp
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(6.dp),
                            textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = YamahaGold,
                                unfocusedBorderColor = Color.DarkGray,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = YamahaGold,
                                unfocusedLabelColor = SynthMutedGray
                            )
                        )
                    }
                }
            }

            if (hasSlotCollision) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = SynthRed,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.save_keyboard_wizard_slot_collision),
                        color = SynthRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignVoiceStoreStep2Content(
    mappedPlan: List<AssignUserVoicePlanItem>,
    isConnected: Boolean,
    onBack: () -> Unit,
    onResendVoices: () -> Unit,
    onRedirectAndSync: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1D1B)),
            border = BorderStroke(1.dp, SynthGreen.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SynthGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.save_keyboard_wizard_step2_title),
                        color = SynthGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Text(
                    text = stringResource(R.string.save_keyboard_wizard_step2_subtitle),
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                mappedPlan.forEach { item ->
                    Surface(
                        color = Color(0xFF090E17),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, YamahaGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(
                                R.string.save_keyboard_wizard_step2_item_instruction,
                                item.partNumber,
                                item.targetVoiceName,
                                item.slotLabel,
                                item.destinationSlotIndex
                            ),
                            color = YamahaGold,
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.save_keyboard_wizard_auto_redirect_note),
            color = SynthMutedGray,
            fontSize = 10.5.sp,
            lineHeight = 14.sp
        )

        Button(
            onClick = onRedirectAndSync,
            enabled = isConnected,
            colors = ButtonDefaults.buttonColors(
                containerColor = YamahaCyan,
                contentColor = Color.Black,
                disabledContainerColor = Color.DarkGray,
                disabledContentColor = Color.Gray
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Send,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.save_keyboard_wizard_btn_redirect_and_sync),
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBack,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.LightGray)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.save_keyboard_wizard_btn_back), fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = onResendVoices,
                enabled = isConnected,
                border = BorderStroke(1.dp, YamahaGold.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = YamahaGold),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.save_keyboard_wizard_btn_resend_voices),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun UserVoiceSlotPickerDialog(
    selectedSlot: Int,
    usedByOtherParts: Set<Int>,
    userVoices: List<YamahaVoice>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val nameBySlot = remember(userVoices) {
        userVoices.associate { it.programChange to it.name }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SynthPanelSurface,
        title = {
            Text(
                text = stringResource(R.string.save_keyboard_wizard_slot_picker_title),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items((0 until YamahaSysExEncoder.MAX_USER_VOICE_SLOTS).toList()) { slotIdx ->
                    val slotCode = "U${(slotIdx + 1).toString().padStart(3, '0')}"
                    val voiceName = nameBySlot[slotIdx] ?: "User Voice ${slotIdx + 1}"
                    val isSelected = slotIdx == selectedSlot
                    val isBlocked = slotIdx in usedByOtherParts
                    Surface(
                        color = when {
                            isSelected -> YamahaCyan.copy(alpha = 0.2f)
                            isBlocked -> Color(0xFF1A1418)
                            else -> Color(0xFF101622)
                        },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.2.dp else 0.6.dp,
                            color = when {
                                isSelected -> YamahaCyan
                                isBlocked -> SynthRed.copy(alpha = 0.5f)
                                else -> SynthCardBorder
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isBlocked) { onSelect(slotIdx) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$slotCode • $voiceName",
                                    color = if (isBlocked) SynthMutedGray else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "MSB 63 • LSB 8 • PC $slotIdx",
                                    color = SynthMutedGray,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = YamahaCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.save_keyboard_btn_close), color = YamahaCyan)
            }
        }
    )
}

@Composable
private fun LcdDisplayPreview(sanitizedName: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF071114))
            .border(1.dp, Color(0xFF13353A), RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.save_keyboard_lcd_preview),
                color = Color(0xFF388B98),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = "160x64 DOTS",
                color = Color(0xFF265F68),
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "[ ",
                color = Color(0xFF4EE2EC),
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sanitizedName,
                color = Color(0xFF4EE2EC),
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(
                text = " ]",
                color = Color(0xFF4EE2EC),
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ProgressView(progress: SaveToHardwareState.Progress) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CircularProgressIndicator(
            color = YamahaCyan,
            strokeWidth = 3.dp,
            modifier = Modifier.size(44.dp)
        )

        Text(
            text = "${progress.percentage}%",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 22.sp
        )

        LinearProgressIndicator(
            progress = { progress.percentage / 100f },
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = YamahaCyan,
            trackColor = Color(0xFF1E2638)
        )

        Text(
            text = progress.currentStep,
            color = Color.LightGray,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun SuccessView(
    success: SaveToHardwareState.Success,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = SynthGreen,
            modifier = Modifier.size(52.dp)
        )

        Text(
            text = success.message,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1A24)),
            border = BorderStroke(1.dp, YamahaCyan.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Passo Final no Teclado:",
                    color = YamahaCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    text = "1. Pressione o botão físico [STORE] no painel do MX.\n2. Escolha o número User (001 a 128) no dial.\n3. Pressione [ENTER] para gravar permanentemente na memória.",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = SynthGreen, contentColor = Color.Black),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(0.6f)
        ) {
            Text(stringResource(R.string.save_keyboard_btn_close), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ErrorView(
    error: SaveToHardwareState.Error,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            tint = SynthRed,
            modifier = Modifier.size(52.dp)
        )

        Text(
            text = "Falha ao Enviar para o Teclado",
            color = SynthRed,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )

        Text(
            text = error.message,
            color = Color.White,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Gray)
            ) {
                Text(stringResource(R.string.save_keyboard_btn_close))
            }

            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = YamahaCyan, contentColor = Color.Black),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Tentar Novamente", fontWeight = FontWeight.Bold)
            }
        }
    }
}
