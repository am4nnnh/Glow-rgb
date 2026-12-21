package com.example.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BleDeviceItem(
    val address: String,
    val name: String,
    val isVerifiedMrLight: Boolean,
    val rssi: Int,
    internal val rawDevice: BluetoothDevice? = null
)

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Scanning : ConnectionState
    data class Connecting(val deviceName: String) : ConnectionState
    data class Connected(val device: BleDeviceItem) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

@SuppressLint("MissingPermission")
class MrLightBleManager(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private var gatt: BluetoothGatt? = null
    private var characteristic: BluetoothGattCharacteristic? = null
    private var activeScanCallback: ScanCallback? = null
    private val scanResultsMap = LinkedHashMap<String, BleDeviceItem>()
    private val writeQueue = ArrayDeque<ByteArray>()
    private var isWriteBusy = false
    private var scanStopRunnable: Runnable? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _statusMessage = MutableStateFlow("Not connected")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BleDeviceItem>>(emptyList())
    val discoveredDevices: StateFlow<List<BleDeviceItem>> = _discoveredDevices.asStateFlow()

    private val _queuedCount = MutableStateFlow(0)
    val queuedCount: StateFlow<Int> = _queuedCount.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(checkBluetoothEnabled())
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _hasPermissions = MutableStateFlow(hasRequiredPermissions(context))
    val hasPermissions: StateFlow<Boolean> = _hasPermissions.asStateFlow()

    var onDeviceConnected: ((BleDeviceItem) -> Unit)? = null

    fun refreshEnvironmentState() {
        _hasPermissions.value = hasRequiredPermissions(context)
        _isBluetoothEnabled.value = checkBluetoothEnabled()
    }

    private fun checkBluetoothEnabled(): Boolean {
        return try {
            bluetoothAdapter?.isEnabled == true
        } catch (_: SecurityException) {
            false
        }
    }

    fun startScan(timeoutMs: Long = 6000L) {
        refreshEnvironmentState()
        if (!hasRequiredPermissions(context)) {
            _statusMessage.value = "Bluetooth permission needed"
            _connectionState.value = ConnectionState.Error("Bluetooth permission needed")
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _statusMessage.value = "Turn Bluetooth on"
            _connectionState.value = ConnectionState.Error("Turn Bluetooth on")
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _statusMessage.value = "BLE scanner unavailable"
            _connectionState.value = ConnectionState.Error("BLE scanner unavailable")
            return
        }

        stopScan()
        scanResultsMap.clear()
        _discoveredDevices.value = emptyList()
        _statusMessage.value = "Scanning…"
        _connectionState.value = ConnectionState.Scanning

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val isHit = MrLightProtocol.matchesSignature(result.scanRecord?.bytes)
                val deviceName = try {
                    device.name
                } catch (_: SecurityException) {
                    null
                }
                if (deviceName != null || isHit) {
                    val item = BleDeviceItem(
                        address = device.address,
                        name = deviceName ?: "MR Light Device",
                        isVerifiedMrLight = isHit,
                        rssi = result.rssi,
                        rawDevice = device
                    )
                    scanResultsMap[device.address] = item
                    mainHandler.post {
                        _discoveredDevices.value = scanResultsMap.values
                            .sortedWith(
                                compareByDescending<BleDeviceItem> { it.isVerifiedMrLight }
                                    .thenByDescending { it.rssi }
                            )
                    }
                }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.post {
                    activeScanCallback = null
                    _statusMessage.value = "Scan failed (code $errorCode)"
                    if (_connectionState.value is ConnectionState.Scanning) {
                        _connectionState.value = ConnectionState.Error("Scan failed (code $errorCode)")
                    }
                }
            }
        }

        activeScanCallback = callback
        try {
            scanner.startScan(callback)
        } catch (e: SecurityException) {
            activeScanCallback = null
            _statusMessage.value = "Bluetooth permission denied"
            _connectionState.value = ConnectionState.Error("Bluetooth permission denied")
            return
        }

        val stopper = Runnable {
            stopScan()
            if (_connectionState.value is ConnectionState.Scanning) {
                val count = _discoveredDevices.value.size
                _statusMessage.value = if (count == 0) "No devices found" else "Found $count light(s)"
                _connectionState.value = ConnectionState.Disconnected
            }
        }
        scanStopRunnable = stopper
        mainHandler.postDelayed(stopper, timeoutMs)
    }

    fun stopScan() {
        scanStopRunnable?.let { mainHandler.removeCallbacks(it) }
        scanStopRunnable = null
        val callback = activeScanCallback ?: return
        activeScanCallback = null
        try {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(callback)
        } catch (_: SecurityException) {
            // Permission revoked mid-scan
        } catch (_: IllegalStateException) {
            // Bluetooth turned off mid-scan
        }
    }

    fun connect(item: BleDeviceItem) {
        val device = item.rawDevice ?: try {
            bluetoothAdapter?.getRemoteDevice(item.address)
        } catch (_: IllegalArgumentException) {
            null
        } ?: run {
            _statusMessage.value = "Device unavailable"
            _connectionState.value = ConnectionState.Error("Device unavailable")
            return
        }
        connectInternal(device, item.name, item.isVerifiedMrLight)
    }

    fun connectByAddress(address: String, fallbackName: String?) {
        refreshEnvironmentState()
        if (!hasRequiredPermissions(context) || !checkBluetoothEnabled()) return
        val device = try {
            bluetoothAdapter?.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            null
        } ?: return
        val name = try {
            device.name ?: fallbackName ?: address
        } catch (_: SecurityException) {
            fallbackName ?: address
        }
        connectInternal(device, name, isVerified = true)
    }

    private fun connectInternal(device: BluetoothDevice, displayName: String, isVerified: Boolean) {
        stopScan()
        closeGattOnly()
        _connectionState.value = ConnectionState.Connecting(displayName)
        _statusMessage.value = "Connecting to $displayName…"

        try {
            gatt = device.connectGatt(
                context,
                false,
                object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(
                        g: BluetoothGatt,
                        status: Int,
                        newState: Int
                    ) {
                        if (newState == BluetoothProfile.STATE_CONNECTED) {
                            try {
                                g.discoverServices()
                            } catch (_: SecurityException) {
                                mainHandler.post {
                                    _statusMessage.value = "Permission error discovering services"
                                    _connectionState.value = ConnectionState.Error("Permission error")
                                }
                            }
                        } else {
                            characteristic = null
                            isWriteBusy = false
                            writeQueue.clear()
                            mainHandler.post {
                                _queuedCount.value = 0
                                _statusMessage.value = "Disconnected"
                                _connectionState.value = ConnectionState.Disconnected
                            }
                        }
                    }

                    override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                        val foundChar = g.getService(MrLightProtocol.SERVICE_UUID)
                            ?.getCharacteristic(MrLightProtocol.CHARACTERISTIC_UUID)
                        characteristic = foundChar
                        mainHandler.post {
                            if (foundChar != null) {
                                val resolvedName = try {
                                    device.name ?: displayName
                                } catch (_: SecurityException) {
                                    displayName
                                }
                                val connectedItem = BleDeviceItem(
                                    address = device.address,
                                    name = resolvedName,
                                    isVerifiedMrLight = isVerified,
                                    rssi = 0,
                                    rawDevice = device
                                )
                                _statusMessage.value = "Connected: $resolvedName"
                                _connectionState.value = ConnectionState.Connected(connectedItem)
                                onDeviceConnected?.invoke(connectedItem)
                            } else {
                                _statusMessage.value = "Light service not found"
                                _connectionState.value = ConnectionState.Error("Light service not found")
                            }
                        }
                    }

                    override fun onCharacteristicWrite(
                        g: BluetoothGatt,
                        c: BluetoothGattCharacteristic,
                        status: Int
                    ) {
                        mainHandler.post {
                            isWriteBusy = false
                            pumpQueue()
                        }
                    }
                },
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (_: SecurityException) {
            _statusMessage.value = "Bluetooth permission denied"
            _connectionState.value = ConnectionState.Error("Bluetooth permission denied")
        }
    }

    fun disconnect() {
        stopScan()
        closeGattOnly()
        writeQueue.clear()
        isWriteBusy = false
        _queuedCount.value = 0
        _statusMessage.value = "Disconnected"
        _connectionState.value = ConnectionState.Disconnected
    }

    private fun closeGattOnly() {
        characteristic = null
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: SecurityException) {
            // Safe cleanup
        }
        gatt = null
    }

    fun send(frame: ByteArray) {
        if (characteristic == null || gatt == null) return
        writeQueue.addLast(frame)
        _queuedCount.value = writeQueue.size
        pumpQueue()
    }

    fun sendLatest(frame: ByteArray) {
        if (characteristic == null || gatt == null) return
        if (writeQueue.size < 2) {
            send(frame)
        }
    }

    private fun pumpQueue() {
        val c = characteristic ?: return
        val g = gatt ?: return
        if (isWriteBusy) return
        val payload = writeQueue.removeFirstOrNull()
        _queuedCount.value = writeQueue.size
        if (payload == null) return

        isWriteBusy = true
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeCharacteristic(
                    c,
                    payload,
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                )
            } else {
                @Suppress("DEPRECATION")
                run {
                    c.value = payload
                    g.writeCharacteristic(c)
                }
            }
        } catch (_: SecurityException) {
            isWriteBusy = false
            return
        }

        mainHandler.postDelayed({
            if (isWriteBusy) {
                isWriteBusy = false
                pumpQueue()
            }
        }, 300L)
    }

    fun release() {
        stopScan()
        closeGattOnly()
        mainHandler.removeCallbacksAndMessages(null)
    }

    companion object {
        fun requiredPermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            }
        }

        fun hasRequiredPermissions(context: Context): Boolean {
            return requiredPermissions().all { permission ->
                ContextCompat.checkSelfPermission(context, permission) ==
                    PackageManager.PERMISSION_GRANTED
            }
        }
    }
}
