package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ble.LedAnimation
import com.example.ble.MrLightProtocol
import com.example.data.NormalizedPoint
import com.example.data.ShapePresetEntity
import com.example.ui.GlowUiState
import com.example.ui.components.GlowCard
import com.example.ui.components.GlowSliderRow
import com.example.ui.components.SavePresetDialog
import com.example.ui.components.hsvToComposeColor
import com.example.ui.theme.MonoReadoutStyle
import kotlin.math.hypot

@Composable
fun CanvasScreen(
    state: GlowUiState,
    shapePresets: List<ShapePresetEntity>,
    onAddPoint: (Float, Float) -> Unit,
    onLoadStar: () -> Unit,
    onLoadSquare: () -> Unit,
    onUndoPoint: () -> Unit,
    onClearPoints: () -> Unit,
    onApplyLedCount: (Int) -> Unit,
    onApplyStrandLines: (Int) -> Unit,
    onSelectAnimation: (LedAnimation) -> Unit,
    onOpenSaveShapeDialog: (Boolean) -> Unit,
    onSaveShapePreset: (String) -> Unit,
    onApplyShapePreset: (ShapePresetEntity) -> Unit,
    onDeleteShapePreset: (ShapePresetEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var ledInput by remember { mutableStateOf(state.ledCount.toString()) }
    var ledInputError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.ledCount) {
        if (ledInput.toIntOrNull() != state.ledCount) {
            ledInput = state.ledCount.toString()
            ledInputError = null
        }
    }

    val activeSolidColor = hsvToComposeColor(
        state.hue,
        state.saturation,
        if (state.isPoweredOn) state.brightness.coerceAtLeast(350) else 180
    )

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
            // Shape Studio Card
            GlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Shape Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap the grid to place corners (${state.shapePoints.size} pts · ${state.ledCount} LEDs)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .testTag("save_shape_preset_button")
                            .clickable(enabled = state.shapePoints.size >= 2) {
                                onOpenSaveShapeDialog(true)
                            }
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

                ShapeBlueprintCanvas(
                    points = state.shapePoints,
                    ledCount = state.ledCount,
                    previewColors = state.previewColors,
                    fallbackLedColor = activeSolidColor,
                    onTapPoint = onAddPoint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.1f)
                        .clip(RoundedCornerShape(16.dp))
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onLoadStar,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("shape_star_button")
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_star), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onLoadSquare,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("shape_square_button")
                    ) {
                        Icon(Icons.Filled.CropSquare, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_square), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onUndoPoint,
                        enabled = state.shapePoints.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("shape_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_undo), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onClearPoints,
                        enabled = state.shapePoints.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("shape_clear_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_clear), maxLines = 1)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Quick live animation preview strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LedAnimation.entries) { anim ->
                        FilterChip(
                            selected = state.activeAnimation == anim,
                            onClick = { onSelectAnimation(anim) },
                            label = { Text(anim.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Saved Shape Presets Card
            GlowCard {
                Text(
                    text = "Saved Shapes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                if (shapePresets.isEmpty()) {
                    Text(
                        text = "Tap the grid to build an outline, then hit Save to reuse it later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(shapePresets, key = { it.id }) { preset ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .testTag("shape_preset_${preset.id}")
                                    .clickable { onApplyShapePreset(preset) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${preset.ledCount} LEDs",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteShapePreset(preset) },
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

            // Hardware Geometry Card: LED Points + Strand Lines (protocol cmd 3 & cmd 2)
            GlowCard {
                Text(
                    text = "Strip Geometry",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Configure total LED points and parallel strand lines on the controller",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = ledInput,
                        onValueChange = { text ->
                            ledInput = text.filter { it.isDigit() }.take(3)
                            val parsed = ledInput.toIntOrNull()
                            ledInputError = if (parsed == null || parsed !in MrLightProtocol.MIN_POINTS..MrLightProtocol.MAX_POINTS) {
                                "Enter ${MrLightProtocol.MIN_POINTS}–${MrLightProtocol.MAX_POINTS}"
                            } else null
                        },
                        label = { Text("LED count (8–300)") },
                        singleLine = true,
                        isError = ledInputError != null,
                        supportingText = ledInputError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("led_count_input")
                    )
                    Button(
                        onClick = {
                            val parsed = ledInput.toIntOrNull()
                            if (parsed != null && parsed in MrLightProtocol.MIN_POINTS..MrLightProtocol.MAX_POINTS) {
                                onApplyLedCount(parsed)
                                ledInputError = null
                            } else {
                                ledInputError = "Enter 8–300"
                            }
                        },
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .height(50.dp)
                            .testTag("apply_led_count_button")
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { onApplyStrandLines(state.strandLines - 1) },
                        enabled = state.strandLines > MrLightProtocol.MIN_LINES,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("lines_decrement")
                    ) {
                        Icon(
                            Icons.Filled.Remove,
                            contentDescription = stringResource(R.string.cd_decrease),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    GlowSliderRow(
                        label = "Strand lines (cmd 2)",
                        valueText = "${state.strandLines}",
                        value = state.strandLines.toFloat(),
                        valueRange = MrLightProtocol.MIN_LINES.toFloat()..MrLightProtocol.MAX_LINES.toFloat(),
                        activeColor = MaterialTheme.colorScheme.secondary,
                        onValueChange = { onApplyStrandLines(it.toInt()) },
                        testTag = "slider_strand_lines",
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onApplyStrandLines(state.strandLines + 1) },
                        enabled = state.strandLines < MrLightProtocol.MAX_LINES,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("lines_increment")
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_increase),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (state.showSaveShapeDialog) {
        SavePresetDialog(
            title = "Save Shape Preset",
            placeholder = "e.g., Window Arch",
            onDismiss = { onOpenSaveShapeDialog(false) },
            onConfirm = onSaveShapePreset
        )
    }
}

@Composable
private fun ShapeBlueprintCanvas(
    points: List<NormalizedPoint>,
    ledCount: Int,
    previewColors: List<Int>,
    fallbackLedColor: Color,
    onTapPoint: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val canvasDescription = stringResource(R.string.cd_shape_canvas)
    Box(
        modifier = modifier
            .background(Color(0xFF0B0E16))
            .semantics { contentDescription = canvasDescription }
            .testTag("shape_blueprint_canvas")
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0 && size.height > 0) {
                        onTapPoint(offset.x / size.width.toFloat(), offset.y / size.height.toFloat())
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle blueprint grid
            val gridStep = 28.dp.toPx()
            val gridColor = Color(0xFF1A2030)
            var gx = 0f
            while (gx <= w) {
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                gx += gridStep
            }
            var gy = 0f
            while (gy <= h) {
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                gy += gridStep
            }

            if (points.size >= 2) {
                // Closed dashed outline
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                for (i in points.indices) {
                    val a = points[i]
                    val b = points[(i + 1) % points.size]
                    drawLine(
                        color = Color(0xFF47516B),
                        start = Offset(a.x * w, a.y * h),
                        end = Offset(b.x * w, b.y * h),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = dash
                    )
                }

                // Distribute LEDs evenly along closed outline (exact prototype math)
                val segLengths = FloatArray(points.size) { i ->
                    val a = points[i]
                    val b = points[(i + 1) % points.size]
                    hypot((b.x - a.x) * w, (b.y - a.y) * h)
                }
                val totalLen = segLengths.sum()
                if (totalLen > 0f && ledCount > 0) {
                    var segIdx = 0
                    var accumulated = 0f
                    for (i in 0 until ledCount) {
                        val targetDist = totalLen * i / ledCount
                        while (segIdx < points.size - 1 && accumulated + segLengths[segIdx] < targetDist) {
                            accumulated += segLengths[segIdx]
                            segIdx++
                        }
                        val frac = if (segLengths[segIdx] > 0f) {
                            (targetDist - accumulated) / segLengths[segIdx]
                        } else 0f
                        val a = points[segIdx]
                        val b = points[(segIdx + 1) % points.size]
                        val px = (a.x + (b.x - a.x) * frac) * w
                        val py = (a.y + (b.y - a.y) * frac) * h
                        val ledColor = if (i < previewColors.size) Color(previewColors[i]) else fallbackLedColor

                        // Soft glow bloom + crisp LED dot
                        drawCircle(
                            color = ledColor.copy(alpha = 0.28f),
                            radius = 7.dp.toPx(),
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = ledColor,
                            radius = 3.2.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // Corner vertex handles
            points.forEach { pt ->
                drawCircle(
                    color = Color(0xCCFFFFFF),
                    radius = 4.dp.toPx(),
                    center = Offset(pt.x * w, pt.y * h)
                )
            }
        }

        if (points.isEmpty()) {
            Text(
                text = "Tap anywhere to add shape corners",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
