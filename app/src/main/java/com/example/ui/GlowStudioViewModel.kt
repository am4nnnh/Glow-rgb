package com.example.ui

import android.app.Application
import android.graphics.Color as AndroidColor
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ble.BleDeviceItem
import com.example.ble.ConnectionState
import com.example.ble.LedAnimation
import com.example.ble.MrLightBleManager
import com.example.ble.MrLightProtocol
import com.example.ble.computeLedEffect
import com.example.data.ColorPresetEntity
import com.example.data.DevicePreferences
import com.example.data.DeviceSettings
import com.example.data.GlowStudioDatabase
import com.example.data.GlowStudioRepository
import com.example.data.NormalizedPoint
import com.example.data.ShapeGeometryCodec
import com.example.data.ShapePresetEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    CONTROL("Control"),
    EFFECTS("Effects"),
    CANVAS("Canvas"),
    DEVICE("Device")
}

data class GlowUiState(
    val currentTab: AppDestination = AppDestination.CONTROL,
    val isPoweredOn: Boolean = true,
    val hue: Int = 188,
    val saturation: Int = 900,
    val brightness: Int = 1000,
    val hardwareMode: Int = 0,
    val hardwareSpeed: Int = 50,
    val directionReversed: Boolean = false,
    val ledCount: Int = 60,
    val strandLines: Int = 1,
    val activeAnimation: LedAnimation = LedAnimation.OFF,
    val shapePoints: List<NormalizedPoint> = ShapeGeometryCodec.starPoints(),
    val previewColors: List<Int> = emptyList(),
    val showSaveColorDialog: Boolean = false,
    val showSaveShapeDialog: Boolean = false
)

class GlowStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val bleManager = MrLightBleManager(application.applicationContext)
    private val repository: GlowStudioRepository

    private val _uiState = MutableStateFlow(GlowUiState())
    val uiState: StateFlow<GlowUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val connectionState: StateFlow<ConnectionState> = bleManager.connectionState
    val statusMessage: StateFlow<String> = bleManager.statusMessage
    val discoveredDevices: StateFlow<List<BleDeviceItem>> = bleManager.discoveredDevices
    val queuedCount: StateFlow<Int> = bleManager.queuedCount
    val isBluetoothEnabled: StateFlow<Boolean> = bleManager.isBluetoothEnabled
    val hasPermissions: StateFlow<Boolean> = bleManager.hasPermissions

    val colorPresets: StateFlow<List<ColorPresetEntity>>
    val shapePresets: StateFlow<List<ShapePresetEntity>>
    val deviceSettings: StateFlow<DeviceSettings>

    private var animationJob: Job? = null
    private var animationTime = 0f
    private var lastSentHue = -1
    private var lastSentBrightness = -1
    private var didAttemptAutoReconnect = false

    init {
        val db = GlowStudioDatabase.getInstance(application.applicationContext)
        val prefs = DevicePreferences(application.applicationContext)
        repository = GlowStudioRepository(db.colorPresetDao(), db.shapePresetDao(), prefs)

        colorPresets = repository.colorPresets.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        shapePresets = repository.shapePresets.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        deviceSettings = repository.deviceSettings.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), DeviceSettings()
        )

        bleManager.onDeviceConnected = { device ->
            viewModelScope.launch {
                repository.saveLastDevice(device.address, device.name)
            }
        }

        // Load saved geometry settings and trigger optional one-shot auto-reconnect
        viewModelScope.launch {
            val saved = repository.deviceSettings.first()
            _uiState.update {
                it.copy(
                    ledCount = saved.ledCount,
                    strandLines = saved.strandLines
                )
            }
            if (saved.autoReconnect && !saved.lastDeviceAddress.isNullOrBlank() && !didAttemptAutoReconnect) {
                didAttemptAutoReconnect = true
                bleManager.refreshEnvironmentState()
                if (bleManager.hasPermissions.value && bleManager.isBluetoothEnabled.value) {
                    bleManager.connectByAddress(saved.lastDeviceAddress, saved.lastDeviceName)
                }
            }
        }
    }

    fun selectTab(destination: AppDestination) {
        _uiState.update { it.copy(currentTab = destination) }
    }

    fun refreshEnvironment() {
        bleManager.refreshEnvironmentState()
    }

    fun togglePower() {
        val next = !_uiState.value.isPoweredOn
        setPower(next)
    }

    fun setPower(on: Boolean) {
        _uiState.update { it.copy(isPoweredOn = on) }
        bleManager.send(MrLightProtocol.power(on))
    }

    fun updateColor(hue: Int, saturation: Int, commitFinal: Boolean = false) {
        val h = hue.coerceIn(0, 360)
        val s = saturation.coerceIn(0, 1000)
        _uiState.update {
            it.copy(
                hue = h,
                saturation = s,
                isPoweredOn = true
            )
        }
        val frame = MrLightProtocol.color(h, s)
        if (commitFinal) bleManager.send(frame) else bleManager.sendLatest(frame)
    }

    fun updateHue(hue: Int, commitFinal: Boolean = false) {
        updateColor(hue, _uiState.value.saturation, commitFinal)
    }

    fun updateSaturation(saturation: Int, commitFinal: Boolean = false) {
        updateColor(_uiState.value.hue, saturation, commitFinal)
    }

    fun updateBrightness(brightness: Int, commitFinal: Boolean = false) {
        val b = brightness.coerceIn(MrLightProtocol.MIN_BRIGHTNESS, MrLightProtocol.MAX_BRIGHTNESS)
        _uiState.update { it.copy(brightness = b) }
        val frame = MrLightProtocol.brightness(b)
        if (commitFinal) bleManager.send(frame) else bleManager.sendLatest(frame)
    }

    fun updateHardwareMode(mode: Int) {
        val m = mode.coerceIn(MrLightProtocol.MIN_MODE, MrLightProtocol.MAX_MODE)
        _uiState.update { it.copy(hardwareMode = m) }
        bleManager.send(MrLightProtocol.mode(m))
    }

    fun updateHardwareSpeed(speed: Int) {
        val s = speed.coerceIn(MrLightProtocol.MIN_SPEED, MrLightProtocol.MAX_SPEED)
        _uiState.update { it.copy(hardwareSpeed = s) }
        bleManager.send(MrLightProtocol.speed(s))
    }

    fun setDirection(reversed: Boolean) {
        _uiState.update { it.copy(directionReversed = reversed) }
        bleManager.send(MrLightProtocol.direction(reversed))
    }

    fun applyLedCount(count: Int) {
        val clamped = count.coerceIn(MrLightProtocol.MIN_POINTS, MrLightProtocol.MAX_POINTS)
        _uiState.update { it.copy(ledCount = clamped) }
        bleManager.send(MrLightProtocol.points(clamped))
        viewModelScope.launch {
            repository.saveLedCount(clamped)
            _events.emit("LED count set to $clamped")
        }
    }

    fun applyStrandLines(lines: Int) {
        val clamped = lines.coerceIn(MrLightProtocol.MIN_LINES, MrLightProtocol.MAX_LINES)
        _uiState.update { it.copy(strandLines = clamped) }
        bleManager.send(MrLightProtocol.lines(clamped))
        viewModelScope.launch {
            repository.saveStrandLines(clamped)
            _events.emit("Strand lines set to $clamped")
        }
    }

    fun selectAnimation(animation: LedAnimation) {
        _uiState.update {
            it.copy(
                activeAnimation = animation,
                previewColors = if (animation == LedAnimation.OFF) emptyList() else it.previewColors
            )
        }
        lastSentHue = -1
        lastSentBrightness = -1
        animationTime = 0f

        animationJob?.cancel()
        if (animation == LedAnimation.OFF) {
            animationJob = null
            return
        }

        animationJob = viewModelScope.launch {
            while (isActive) {
                tickAnimationFrame()
                delay(80L)
            }
        }
    }

    private fun tickAnimationFrame() {
        val state = _uiState.value
        val anim = state.activeAnimation
        if (anim == LedAnimation.OFF) return

        animationTime += 0.08f
        val count = state.ledCount
        val baseHue = state.hue.toFloat()
        val colors = List(count) { idx ->
            val hsv = computeLedEffect(anim, idx, count, animationTime, baseHue)
            AndroidColor.HSVToColor(hsv)
        }
        _uiState.update { it.copy(previewColors = colors) }

        // Mirror LED #1 to the whole strip, matching original MR Light prototype behavior
        val lead = computeLedEffect(anim, 0, count, animationTime, baseHue)
        val hh = lead[0].toInt()
        val ss = (lead[1] * 1000f).toInt()
        val vv = (lead[2] * state.brightness).toInt()
            .coerceIn(MrLightProtocol.MIN_BRIGHTNESS, MrLightProtocol.MAX_BRIGHTNESS)
        if (hh != lastSentHue) {
            bleManager.sendLatest(MrLightProtocol.color(hh, ss))
            lastSentHue = hh
        }
        if (vv != lastSentBrightness) {
            bleManager.sendLatest(MrLightProtocol.brightness(vv))
            lastSentBrightness = vv
        }
    }

    // Shape Canvas editing
    fun addShapePoint(x: Float, y: Float) {
        val pt = NormalizedPoint(x.coerceIn(0.04f, 0.96f), y.coerceIn(0.04f, 0.96f))
        _uiState.update { it.copy(shapePoints = it.shapePoints + pt) }
    }

    fun loadStarTemplate() {
        _uiState.update { it.copy(shapePoints = ShapeGeometryCodec.starPoints()) }
    }

    fun loadSquareTemplate() {
        _uiState.update { it.copy(shapePoints = ShapeGeometryCodec.squarePoints()) }
    }

    fun undoShapePoint() {
        _uiState.update { state ->
            if (state.shapePoints.isEmpty()) state
            else state.copy(shapePoints = state.shapePoints.dropLast(1))
        }
    }

    fun clearShapePoints() {
        _uiState.update { it.copy(shapePoints = emptyList()) }
    }

    // Presets
    fun openSaveColorDialog(open: Boolean) {
        _uiState.update { it.copy(showSaveColorDialog = open) }
    }

    fun openSaveShapeDialog(open: Boolean) {
        _uiState.update { it.copy(showSaveShapeDialog = open) }
    }

    fun saveCurrentColorPreset(name: String) {
        val state = _uiState.value
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.saveColorPreset(trimmed, state.hue, state.saturation, state.brightness)
            _uiState.update { it.copy(showSaveColorDialog = false) }
            _events.emit("Saved color \"$trimmed\"")
        }
    }

    fun applyColorPreset(preset: ColorPresetEntity) {
        _uiState.update {
            it.copy(
                hue = preset.hue,
                saturation = preset.saturation,
                brightness = preset.brightness,
                isPoweredOn = true
            )
        }
        bleManager.send(MrLightProtocol.color(preset.hue, preset.saturation))
        bleManager.send(MrLightProtocol.brightness(preset.brightness))
        viewModelScope.launch {
            _events.emit("Applied ${preset.name}")
        }
    }

    fun deleteColorPreset(preset: ColorPresetEntity) {
        viewModelScope.launch {
            repository.deleteColorPreset(preset.id)
            _events.emit("Removed ${preset.name}")
        }
    }

    fun saveCurrentShapePreset(name: String) {
        val state = _uiState.value
        val trimmed = name.trim()
        if (trimmed.isEmpty() || state.shapePoints.size < 2) return
        viewModelScope.launch {
            repository.saveShapePreset(trimmed, state.shapePoints, state.ledCount)
            _uiState.update { it.copy(showSaveShapeDialog = false) }
            _events.emit("Saved shape \"$trimmed\"")
        }
    }

    fun applyShapePreset(preset: ShapePresetEntity) {
        val pts = ShapeGeometryCodec.decodePoints(preset.pointsJson)
        if (pts.isEmpty()) return
        _uiState.update {
            it.copy(
                shapePoints = pts,
                ledCount = preset.ledCount.coerceIn(MrLightProtocol.MIN_POINTS, MrLightProtocol.MAX_POINTS)
            )
        }
        bleManager.send(MrLightProtocol.points(preset.ledCount))
        viewModelScope.launch {
            repository.saveLedCount(preset.ledCount)
            _events.emit("Loaded ${preset.name} (${preset.ledCount} LEDs)")
        }
    }

    fun deleteShapePreset(preset: ShapePresetEntity) {
        viewModelScope.launch {
            repository.deleteShapePreset(preset.id)
            _events.emit("Removed ${preset.name}")
        }
    }

    // BLE actions
    fun startScan() {
        bleManager.startScan()
    }

    fun stopScan() {
        bleManager.stopScan()
    }

    fun connectDevice(device: BleDeviceItem) {
        bleManager.connect(device)
    }

    fun reconnectLastDevice() {
        val settings = deviceSettings.value
        val addr = settings.lastDeviceAddress ?: return
        bleManager.connectByAddress(addr, settings.lastDeviceName)
    }

    fun disconnectDevice() {
        bleManager.disconnect()
        viewModelScope.launch {
            _events.emit("Disconnected")
        }
    }

    fun forgetLastDevice() {
        viewModelScope.launch {
            repository.clearLastDevice()
            _events.emit("Forgot saved light")
        }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoReconnect(enabled)
        }
    }

    override fun onCleared() {
        animationJob?.cancel()
        bleManager.release()
        super.onCleared()
    }
}
