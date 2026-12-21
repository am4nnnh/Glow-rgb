package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ble.LedAnimation
import com.example.ble.MrLightProtocol
import com.example.ui.GlowUiState
import com.example.ui.components.GlowCard
import com.example.ui.components.GlowSliderRow
import com.example.ui.theme.MonoReadoutStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectsScreen(
    state: GlowUiState,
    onModeChange: (Int) -> Unit,
    onSpeedChange: (Int) -> Unit,
    onDirectionChange: (Boolean) -> Unit,
    onAnimationSelect: (LedAnimation) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickModes = listOf(0, 1, 5, 12, 24, 50, 75, 100)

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
            // Built-in Hardware Mode Card
            GlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Built-In Hardware Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Onboard MR Light controller patterns (0–100)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "#${state.hardwareMode}",
                            style = MonoReadoutStyle,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { onModeChange(state.hardwareMode - 1) },
                        enabled = state.hardwareMode > MrLightProtocol.MIN_MODE,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("mode_decrement")
                    ) {
                        Icon(
                            Icons.Filled.Remove,
                            contentDescription = stringResource(R.string.cd_decrease),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    GlowSliderRow(
                        label = "Mode index",
                        valueText = "${state.hardwareMode}",
                        value = state.hardwareMode.toFloat(),
                        valueRange = MrLightProtocol.MIN_MODE.toFloat()..MrLightProtocol.MAX_MODE.toFloat(),
                        onValueChange = { onModeChange(it.toInt()) },
                        testTag = "slider_hardware_mode",
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = { onModeChange(state.hardwareMode + 1) },
                        enabled = state.hardwareMode < MrLightProtocol.MAX_MODE,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("mode_increment")
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_increase),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickModes.forEach { presetMode ->
                        FilterChip(
                            selected = state.hardwareMode == presetMode,
                            onClick = { onModeChange(presetMode) },
                            label = {
                                Text(
                                    text = "$presetMode",
                                    style = MonoReadoutStyle
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Speed & Direction Card
            GlowCard {
                Text(
                    text = "Motion & Direction",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                GlowSliderRow(
                    label = "Built-in speed",
                    valueText = "${state.hardwareSpeed}",
                    value = state.hardwareSpeed.toFloat(),
                    valueRange = MrLightProtocol.MIN_SPEED.toFloat()..MrLightProtocol.MAX_SPEED.toFloat(),
                    activeColor = MaterialTheme.colorScheme.secondary,
                    onValueChange = { onSpeedChange(it.toInt()) },
                    testTag = "slider_speed"
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!state.directionReversed) {
                        Button(
                            onClick = { onDirectionChange(false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("direction_forward")
                        ) {
                            Text("Forward")
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = { onDirectionChange(true) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("direction_reverse")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Reverse")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onDirectionChange(false) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("direction_forward")
                        ) {
                            Text("Forward")
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Button(
                            onClick = { onDirectionChange(true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("direction_reverse")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Reverse")
                        }
                    }
                }
            }

            // Live App-Driven Animations Card
            GlowCard {
                Text(
                    text = "Live Preview Animations",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Animates the Shape Canvas and mirrors LED #1 to your strip in real time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedAnimation.entries.forEach { anim ->
                        val selected = state.activeAnimation == anim
                        val icon = when (anim) {
                            LedAnimation.OFF -> Icons.Filled.Block
                            LedAnimation.RAINBOW_WAVE -> Icons.Filled.AutoAwesome
                            LedAnimation.BREATHE -> Icons.Filled.RadioButtonChecked
                            LedAnimation.COMET_CHASE -> Icons.Filled.Bolt
                            LedAnimation.TWINKLE -> Icons.Filled.BlurOn
                        }
                        val tintBrush = when (anim) {
                            LedAnimation.RAINBOW_WAVE -> Brush.linearGradient(
                                listOf(Color(0xFFFF59B2), Color(0xFF38E8FF), Color(0xFF9D6BFF))
                            )
                            LedAnimation.BREATHE -> Brush.linearGradient(
                                listOf(Color(0xFF38E8FF), Color(0xFF1F7A9C))
                            )
                            LedAnimation.COMET_CHASE -> Brush.linearGradient(
                                listOf(Color(0xFFFBBF24), Color(0xFFFF59B2))
                            )
                            LedAnimation.TWINKLE -> Brush.linearGradient(
                                listOf(Color(0xFF9D6BFF), Color(0xFF38E8FF))
                            )
                            LedAnimation.OFF -> Brush.linearGradient(
                                listOf(Color(0xFF2B3040), Color(0xFF1E2230))
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("anim_option_${anim.name.lowercase()}")
                                .clickable { onAnimationSelect(anim) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(tintBrush),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = anim.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = anim.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
