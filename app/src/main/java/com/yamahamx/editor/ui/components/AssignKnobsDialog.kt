package com.yamahamx.editor.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamahamx.editor.R
import com.yamahamx.editor.data.model.AssignKnobTarget
import com.yamahamx.editor.data.model.MultiPartState
import com.yamahamx.editor.ui.theme.*

/**
 * Quick modal dialog to isolate the physical Yamaha MX61 **Expression Pedal (FC1 / CC 11)**
 * (`37 pp 20` bits 5 & 0) and map physical Knobs **ASSIGN 1 (CC 16)** and **ASSIGN 2 (CC 17)**
 * to individual Layer Part volumes (Parts 1–4) or restore defaults.
 */
@Composable
fun AssignKnobsDialog(
    assign1Target: AssignKnobTarget,
    assign2Target: AssignKnobTarget,
    parts: List<MultiPartState>,
    onAssign1Selected: (AssignKnobTarget) -> Unit,
    onAssign2Selected: (AssignKnobTarget) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit,
    expressionPedalTarget: AssignKnobTarget = AssignKnobTarget.VOICE_DEFAULT,
    onExpressionPedalSelected: (AssignKnobTarget) -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenWidthDp > configuration.screenHeightDp
    val screenHeight = configuration.screenHeightDp.dp

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SynthPanelSurface,
            border = BorderStroke(1.dp, SynthCardBorder),
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.94f else 0.94f)
                .heightIn(max = screenHeight * 0.90f)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(if (isLandscape) 14.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(YamahaGold)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.dialog_assign_knobs_title),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isLandscape) 16.sp else 17.sp
                            )
                            Text(
                                text = stringResource(R.string.dialog_assign_knobs_subtitle),
                                color = SynthMutedGray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Expression Pedal (FC1) & Knobs Assign 1/2 selectors (3 columns in landscape, stacked in portrait)
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssignKnobSection(
                            title = stringResource(R.string.expression_pedal_label),
                            accentColor = SynthGreen,
                            selectedTarget = expressionPedalTarget,
                            parts = parts,
                            defaultLabel = stringResource(R.string.expression_target_default),
                            partLabelFormatRes = R.string.expression_target_part_format,
                            onSelect = onExpressionPedalSelected,
                            modifier = Modifier.weight(1f)
                        )
                        AssignKnobSection(
                            title = stringResource(R.string.assign_knob_1_label),
                            accentColor = YamahaCyan,
                            selectedTarget = assign1Target,
                            parts = parts,
                            defaultLabel = stringResource(R.string.assign_target_voice_default),
                            partLabelFormatRes = R.string.assign_target_part_volume_format,
                            onSelect = onAssign1Selected,
                            modifier = Modifier.weight(1f)
                        )
                        AssignKnobSection(
                            title = stringResource(R.string.assign_knob_2_label),
                            accentColor = YamahaGold,
                            selectedTarget = assign2Target,
                            parts = parts,
                            defaultLabel = stringResource(R.string.assign_target_voice_default),
                            partLabelFormatRes = R.string.assign_target_part_volume_format,
                            onSelect = onAssign2Selected,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    AssignKnobSection(
                        title = stringResource(R.string.expression_pedal_label),
                        accentColor = SynthGreen,
                        selectedTarget = expressionPedalTarget,
                        parts = parts,
                        defaultLabel = stringResource(R.string.expression_target_default),
                        partLabelFormatRes = R.string.expression_target_part_format,
                        onSelect = onExpressionPedalSelected,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AssignKnobSection(
                        title = stringResource(R.string.assign_knob_1_label),
                        accentColor = YamahaCyan,
                        selectedTarget = assign1Target,
                        parts = parts,
                        defaultLabel = stringResource(R.string.assign_target_voice_default),
                        partLabelFormatRes = R.string.assign_target_part_volume_format,
                        onSelect = onAssign1Selected,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AssignKnobSection(
                        title = stringResource(R.string.assign_knob_2_label),
                        accentColor = YamahaGold,
                        selectedTarget = assign2Target,
                        parts = parts,
                        defaultLabel = stringResource(R.string.assign_target_voice_default),
                        partLabelFormatRes = R.string.assign_target_part_volume_format,
                        onSelect = onAssign2Selected,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Hardware info notice
                Surface(
                    color = Color(0xFF131D2D),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, YamahaCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.dialog_assign_knobs_hint),
                        color = SynthMutedGray,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Footer buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onResetDefault,
                        border = BorderStroke(1.dp, SynthCardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SynthLightText),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.btn_assign_knobs_reset),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = YamahaCyan,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.btn_close),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssignKnobSection(
    title: String,
    accentColor: Color,
    selectedTarget: AssignKnobTarget,
    parts: List<MultiPartState>,
    defaultLabel: String,
    partLabelFormatRes: Int,
    onSelect: (AssignKnobTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SynthCardBackground,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SynthCardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = accentColor,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                letterSpacing = 0.5.sp
            )

            AssignKnobTarget.entries.forEach { option ->
                val isSelected = option == selectedTarget
                val label = when (option) {
                    AssignKnobTarget.VOICE_DEFAULT -> defaultLabel
                    AssignKnobTarget.PART_1_VOLUME -> formatPartOptionLabel(partLabelFormatRes, 1, parts.getOrNull(0))
                    AssignKnobTarget.PART_2_VOLUME -> formatPartOptionLabel(partLabelFormatRes, 2, parts.getOrNull(1))
                    AssignKnobTarget.PART_3_VOLUME -> formatPartOptionLabel(partLabelFormatRes, 3, parts.getOrNull(2))
                    AssignKnobTarget.PART_4_VOLUME -> formatPartOptionLabel(partLabelFormatRes, 4, parts.getOrNull(3))
                }

                Surface(
                    color = if (isSelected) accentColor.copy(alpha = 0.18f) else Color(0xFF101622),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.2.dp else 0.7.dp,
                        color = if (isSelected) accentColor else SynthCardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(option) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else SynthLightText,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatPartOptionLabel(formatRes: Int, partNumber: Int, part: MultiPartState?): String {
    val base = stringResource(formatRes, partNumber)
    val voiceName = part?.voice?.name?.takeIf { it.isNotBlank() }
    return if (voiceName != null) "$base • $voiceName" else base
}
