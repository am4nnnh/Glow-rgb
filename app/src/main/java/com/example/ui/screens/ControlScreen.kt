package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ble.MrLightProtocol
import com.example.data.ColorPresetEntity
import com.example.ui.GlowUiState
import com.example.ui.components.GlowCard
import com.example.ui.components.GlowSliderRow
import com.example.ui.components.InteractiveColorWheel
import com.example.ui.components.SavePresetDialog
import com.example.ui.components.composeColorToHex
import com.example.ui.components.hsvToComposeColor
import com.example.ui.theme.MonoReadoutStyle

@Composable
fun ControlScreen(
    state: GlowUiState,
    colorPresets: List<ColorPresetEntity>,
    onPowerSet: (Boolean) -> Unit,
    onColorChange: (Int, Int, Boolean) -> Unit,
    onHueChange: (Int, Boolean) -> Unit,
    onSaturationChange: (Int, Boolean) -> Unit,
    onBrightnessChange: (Int, Boolean) -> Unit,
    onOpenSaveColorDialog: (Boolean) -> Unit,
    onSaveColorPreset: (String) -> Unit,
    onApplyColorPreset: (ColorPresetEntity) -> Unit,
    onDeleteColorPreset: (ColorPresetEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = hsvToComposeColor(state.hue, state.saturation, 1000)
    val hexCode = composeColorToHex(hsvToComposeColor(state.hue, state.saturation, state.brightness))
    val brightnessPct = ((state.brightness / 1000f) * 100f).toInt()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Output & Quick Power Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (state.isPoweredOn) activeColor.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outline
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    activeColor.copy(alpha = if (state.isPoweredOn) 0.16f else 0.03f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.isPoweredOn) activeColor
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (state.isPoweredOn) hexCode else "Lights Off",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "H ${state.hue}°  ·  S ${state.saturation / 10}%  ·  B $brightnessPct%",
                                        style = MonoReadoutStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onPowerSet(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.isPoweredOn) activeColor
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = if (state.isPoweredOn) Color(0xFF0A0B0F)
                                    else MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("control_power_on")
                            ) {
                                Icon(
                                    Icons.Filled.LightMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.power_on))
                            }
                            OutlinedButton(
                                onClick = { onPowerSet(false) },
                                border = BorderStroke(
                                    1.dp,
                                    if (!state.isPoweredOn) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("control_power_off")
                            ) {
                                Icon(
                                    Icons.Filled.PowerOff,
                                    contentDescription = null,
                                    tint = if (!state.isPoweredOn) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(R.string.power_off),
                                    color = if (!state.isPoweredOn) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Color Wheel Card
            GlowCard {
                Text(
                    text = "Color Wheel",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Drag anywhere to tune hue and saturation live",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    InteractiveColorWheel(
                        hue = state.hue,
                        saturation = state.saturation,
                        brightness = state.brightness,
                        isPoweredOn = state.isPoweredOn,
                        onColorChanged = onColorChange,
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .widthIn(max = 270.dp)
                    )
                }
            }

            // Precision HSB Sliders Card
            GlowCard {
                Text(
                    text = "Precision Sliders",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                GlowSliderRow(
                    label = "Hue",
                    valueText = "${state.hue}°",
                    value = state.hue.toFloat(),
                    valueRange = 0f..360f,
                    activeColor = hsvToComposeColor(state.hue, 1000, 1000),
                    onValueChange = { onHueChange(it.toInt(), false) },
                    onValueChangeFinished = { onHueChange(state.hue, true) },
                    testTag = "slider_hue"
                )
                Spacer(Modifier.height(4.dp))
                GlowSliderRow(
                    label = "Saturation",
                    valueText = "${state.saturation}",
                    value = state.saturation.toFloat(),
                    valueRange = 0f..1000f,
                    activeColor = activeColor,
                    onValueChange = { onSaturationChange(it.toInt(), false) },
                    onValueChangeFinished = { onSaturationChange(state.saturation, true) },
                    testTag = "slider_saturation"
                )
                Spacer(Modifier.height(4.dp))
                GlowSliderRow(
                    label = "Brightness",
                    valueText = "${state.brightness}",
                    value = state.brightness.toFloat(),
                    valueRange = MrLightProtocol.MIN_BRIGHTNESS.toFloat()..MrLightProtocol.MAX_BRIGHTNESS.toFloat(),
                    activeColor = MaterialTheme.colorScheme.primary,
                    onValueChange = { onBrightnessChange(it.toInt(), false) },
                    onValueChangeFinished = { onBrightnessChange(state.brightness, true) },
                    testTag = "slider_brightness"
                )
            }

            // Saved Color Presets
            GlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved Colors",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .testTag("save_color_preset_button")
                            .clickable { onOpenSaveColorDialog(true) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (colorPresets.isEmpty()) {
                    Text(
                        text = "No saved colors yet. Tap Save to bookmark this color.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(colorPresets, key = { it.id }) { preset ->
                            val swatch = hsvToComposeColor(preset.hue, preset.saturation, preset.brightness)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, swatch.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .testTag("color_preset_${preset.id}")
                                    .clickable { onApplyColorPreset(preset) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(swatch)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = { onDeleteColorPreset(preset) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.cd_delete_preset),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (state.showSaveColorDialog) {
        SavePresetDialog(
            title = "Save Color Preset",
            placeholder = "e.g., Cozy Cinema",
            onDismiss = { onOpenSaveColorDialog(false) },
            onConfirm = onSaveColorPreset
        )
    }
}
