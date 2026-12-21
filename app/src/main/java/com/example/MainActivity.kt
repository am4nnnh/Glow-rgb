package com.example

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ble.MrLightBleManager
import com.example.ui.AppDestination
import com.example.ui.GlowStudioViewModel
import com.example.ui.components.GlowStudioTopBar
import com.example.ui.components.hsvToComposeColor
import com.example.ui.screens.CanvasScreen
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.DeviceScreen
import com.example.ui.screens.EffectsScreen
import com.example.ui.theme.GlowStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            GlowStudioTheme {
                GlowStudioApp()
            }
        }
    }
}

private data class NavItemSpec(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavItemSpec(
        AppDestination.CONTROL,
        R.string.tab_control,
        Icons.Filled.Tune,
        Icons.Outlined.Tune,
        "nav_control"
    ),
    NavItemSpec(
        AppDestination.EFFECTS,
        R.string.tab_effects,
        Icons.Filled.AutoAwesome,
        Icons.Outlined.AutoAwesome,
        "nav_effects"
    ),
    NavItemSpec(
        AppDestination.CANVAS,
        R.string.tab_canvas,
        Icons.Filled.GridView,
        Icons.Outlined.GridView,
        "nav_canvas"
    ),
    NavItemSpec(
        AppDestination.DEVICE,
        R.string.tab_device,
        Icons.Filled.Bluetooth,
        Icons.Outlined.Bluetooth,
        "nav_device"
    )
)

@Composable
fun GlowStudioApp(
    viewModel: GlowStudioViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val discoveredDevices by viewModel.discoveredDevices.collectAsStateWithLifecycle()
    val queuedCount by viewModel.queuedCount.collectAsStateWithLifecycle()
    val isBluetoothEnabled by viewModel.isBluetoothEnabled.collectAsStateWithLifecycle()
    val hasPermissions by viewModel.hasPermissions.collectAsStateWithLifecycle()
    val colorPresets by viewModel.colorPresets.collectAsStateWithLifecycle()
    val shapePresets by viewModel.shapePresets.collectAsStateWithLifecycle()
    val deviceSettings by viewModel.deviceSettings.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep permission & Bluetooth adapter state fresh when returning from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshEnvironment()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.refreshEnvironment()
        if (results.values.all { it }) {
            viewModel.startScan()
        }
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshEnvironment()
    }

    val requestScanWithPermissions: () -> Unit = {
        viewModel.refreshEnvironment()
        if (!hasPermissions) {
            permissionLauncher.launch(MrLightBleManager.requiredPermissions())
        } else {
            viewModel.startScan()
        }
    }

    val requestEnableBluetooth: () -> Unit = {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
        enableBluetoothLauncher.launch(intent)
    }

    // Back from secondary tabs returns to Control tab
    BackHandler(enabled = uiState.currentTab != AppDestination.CONTROL) {
        viewModel.selectTab(AppDestination.CONTROL)
    }

    val activeAccent = hsvToComposeColor(uiState.hue, uiState.saturation, 1000)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = uiState.currentTab == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    ) {
                        Spacer(Modifier.height(16.dp))
                        NAV_ITEMS.forEach { item ->
                            val selected = uiState.currentTab == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    GlowStudioTopBar(
                        connectionState = connectionState,
                        statusMessage = statusMessage,
                        isPoweredOn = uiState.isPoweredOn,
                        accentColor = if (uiState.isPoweredOn) activeAccent else Color.Gray,
                        onStatusClick = { viewModel.selectTab(AppDestination.DEVICE) },
                        onPowerToggle = { viewModel.togglePower() }
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        when (uiState.currentTab) {
                            AppDestination.CONTROL -> ControlScreen(
                                state = uiState,
                                colorPresets = colorPresets,
                                onPowerSet = viewModel::setPower,
                                onColorChange = viewModel::updateColor,
                                onHueChange = viewModel::updateHue,
                                onSaturationChange = viewModel::updateSaturation,
                                onBrightnessChange = viewModel::updateBrightness,
                                onOpenSaveColorDialog = viewModel::openSaveColorDialog,
                                onSaveColorPreset = viewModel::saveCurrentColorPreset,
                                onApplyColorPreset = viewModel::applyColorPreset,
                                onDeleteColorPreset = viewModel::deleteColorPreset
                            )
                            AppDestination.EFFECTS -> EffectsScreen(
                                state = uiState,
                                onModeChange = viewModel::updateHardwareMode,
                                onSpeedChange = viewModel::updateHardwareSpeed,
                                onDirectionChange = viewModel::setDirection,
                                onAnimationSelect = viewModel::selectAnimation
                            )
                            AppDestination.CANVAS -> CanvasScreen(
                                state = uiState,
                                shapePresets = shapePresets,
                                onAddPoint = viewModel::addShapePoint,
                                onLoadStar = viewModel::loadStarTemplate,
                                onLoadSquare = viewModel::loadSquareTemplate,
                                onUndoPoint = viewModel::undoShapePoint,
                                onClearPoints = viewModel::clearShapePoints,
                                onApplyLedCount = viewModel::applyLedCount,
                                onApplyStrandLines = viewModel::applyStrandLines,
                                onSelectAnimation = viewModel::selectAnimation,
                                onOpenSaveShapeDialog = viewModel::openSaveShapeDialog,
                                onSaveShapePreset = viewModel::saveCurrentShapePreset,
                                onApplyShapePreset = viewModel::applyShapePreset,
                                onDeleteShapePreset = viewModel::deleteShapePreset
                            )
                            AppDestination.DEVICE -> DeviceScreen(
                                connectionState = connectionState,
                                statusMessage = statusMessage,
                                discoveredDevices = discoveredDevices,
                                deviceSettings = deviceSettings,
                                hasPermissions = hasPermissions,
                                isBluetoothEnabled = isBluetoothEnabled,
                                queuedCount = queuedCount,
                                onRequestPermissions = {
                                    permissionLauncher.launch(MrLightBleManager.requiredPermissions())
                                },
                                onRequestEnableBluetooth = requestEnableBluetooth,
                                onStartScan = requestScanWithPermissions,
                                onStopScan = viewModel::stopScan,
                                onConnectDevice = viewModel::connectDevice,
                                onReconnectLast = viewModel::reconnectLastDevice,
                                onDisconnect = viewModel::disconnectDevice,
                                onForgetLast = viewModel::forgetLastDevice,
                                onAutoReconnectChange = viewModel::setAutoReconnect
                            )
                        }
                    }
                }
            }
        }
    }
}
