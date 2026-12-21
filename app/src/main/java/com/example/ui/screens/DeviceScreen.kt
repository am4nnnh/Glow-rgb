package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ble.BleDeviceItem
import com.example.ble.ConnectionState
import com.example.ble.MrLightProtocol
import com.example.data.DeviceSettings
import com.example.ui.components.GlowCard
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.MonoReadoutStyle
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusEmerald

@Composable
fun DeviceScreen(
    connectionState: ConnectionState,
    statusMessage: String,
    discoveredDevices: List<BleDeviceItem>,
    deviceSettings: DeviceSettings,
    hasPermissions: Boolean,
    isBluetoothEnabled: Boolean,
    queuedCount: Int,
    onRequestPermissions: () -> Unit,
    onRequestEnableBluetooth: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (BleDeviceItem) -> Unit,
    onReconnectLast: () -> Unit,
    onDisconnect: () -> Unit,
    onForgetLast: () -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isScanning = connectionState is ConnectionState.Scanning
    val connectedDevice = (connectionState as? ConnectionState.Connected)?.device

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
            // Permission / Bluetooth recovery banners
            if (!hasPermissions) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = AmberContainer,
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Security,
                            contentDescription = null,
                            tint = StatusAmber,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bluetooth Permission Required",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusAmber
                            )
                            Text(
                                text = "Grant nearby device access to discover and pair MR Light strips.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onRequestPermissions,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusAmber,
                                contentColor = Color(0xFF0A0B0F)
                            ),
                            modifier = Modifier.testTag("grant_bt_permission_button")
                        ) {
                            Text("Allow")
                        }
                    }
                }
            } else if (!isBluetoothEnabled) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = CoralContainer,
                    border = BorderStroke(1.dp, StatusCoral.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.BluetoothDisabled,
                            contentDescription = null,
                            tint = StatusCoral,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bluetooth is Turned Off",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusCoral
                            )
                            Text(
                                text = "Enable Bluetooth to scan and control your LED strip.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onRequestEnableBluetooth,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusCoral,
                                contentColor = Color(0xFF0A0B0F)
                            ),
                            modifier = Modifier.testTag("enable_bt_button")
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }

            // Active Connection Card
            GlowCard(
                borderColor = when (connectionState) {
                    is ConnectionState.Connected -> StatusEmerald.copy(alpha = 0.55f)
                    is ConnectionState.Error -> StatusCoral.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outline
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val badgeBg = when (connectionState) {
                        is ConnectionState.Connected -> EmeraldContainer
                        is ConnectionState.Scanning, is ConnectionState.Connecting -> AmberContainer
                        is ConnectionState.Error -> CoralContainer
                        ConnectionState.Disconnected -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val badgeTint = when (connectionState) {
                        is ConnectionState.Connected -> StatusEmerald
                        is ConnectionState.Scanning, is ConnectionState.Connecting -> StatusAmber
                        is ConnectionState.Error -> StatusCoral
                        ConnectionState.Disconnected -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (connectionState) {
                                is ConnectionState.Connected -> Icons.Filled.BluetoothConnected
                                is ConnectionState.Scanning, is ConnectionState.Connecting -> Icons.Filled.BluetoothSearching
                                else -> Icons.Filled.Bluetooth
                            },
                            contentDescription = null,
                            tint = badgeTint,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = connectedDevice?.name ?: statusMessage,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = connectedDevice?.address
                                ?: if (deviceSettings.lastDeviceAddress != null) "Last: ${deviceSettings.lastDeviceName ?: deviceSettings.lastDeviceAddress}"
                                else "No active light connected",
                            style = MonoReadoutStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (connectedDevice != null) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        border = BorderStroke(1.dp, StatusCoral.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("disconnect_button")
                    ) {
                        Icon(
                            Icons.Filled.LinkOff,
                            contentDescription = null,
                            tint = StatusCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_disconnect), color = StatusCoral)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { if (isScanning) onStopScan() else onStartScan() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scan_devices_button")
                        ) {
                            Icon(
                                Icons.Filled.BluetoothSearching,
                                contentDescription = stringResource(R.string.cd_scan_devices),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isScanning) "Stop Scan" else stringResource(R.string.action_scan))
                        }

                        if (!deviceSettings.lastDeviceAddress.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onReconnectLast,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("reconnect_last_button")
                            ) {
                                Icon(
                                    Icons.Filled.Refresh,
                                    contentDescription = "Reconnect last light",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (isScanning) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }

            // Auto-Reconnect Preferences Card
            GlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Reconnect Last Light",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Automatically reconnect on launch when Bluetooth is active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = deviceSettings.autoReconnect,
                        onCheckedChange = onAutoReconnectChange,
                        modifier = Modifier.testTag("auto_reconnect_switch")
                    )
                }

                if (!deviceSettings.lastDeviceAddress.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = deviceSettings.lastDeviceName ?: "Saved MR Light",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = deviceSettings.lastDeviceAddress,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onForgetLast,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("forget_last_device_button")
                            ) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Forget saved light",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Nearby Discovered Lights
            GlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nearby Lights",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${discoveredDevices.size} found",
                        style = MonoReadoutStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "★ indicates verified MR Light advertisement signature (0x22 0x20)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                if (discoveredDevices.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.BluetoothSearching,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (isScanning) "Listening for nearby MR Light controllers…"
                            else "No devices scanned yet. Tap Scan Nearby Lights above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discoveredDevices.forEach { device ->
                            val isActive = connectedDevice?.address == device.address
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isActive) EmeraldContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isActive -> StatusEmerald
                                        device.isVerifiedMrLight -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ble_device_${device.address}")
                                    .clickable { onConnectDevice(device) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (device.isVerifiedMrLight) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (device.isVerifiedMrLight) Icons.Filled.Star else Icons.Filled.Bluetooth,
                                            contentDescription = if (device.isVerifiedMrLight) {
                                                stringResource(R.string.cd_verified_light)
                                            } else null,
                                            tint = if (device.isVerifiedMrLight) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = device.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (device.isVerifiedMrLight) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = "MR",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = device.address,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.SignalCellularAlt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = "${device.rssi}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact Protocol Diagnostics Card
            GlowCard {
                Text(
                    text = "Protocol Diagnostics",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                DiagnosticRow("Service UUID", MrLightProtocol.SERVICE_UUID.toString().substring(0, 8).uppercase())
                DiagnosticRow("Write Char", MrLightProtocol.CHARACTERISTIC_UUID.toString().substring(0, 8).uppercase())
                DiagnosticRow("Frame Format", "BC cmd len ... 55")
                DiagnosticRow("Queued Frames", "$queuedCount")
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
