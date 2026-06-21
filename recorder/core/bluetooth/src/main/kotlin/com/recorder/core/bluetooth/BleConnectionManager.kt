package com.recorder.core.bluetooth

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import androidx.annotation.RequiresApi
import com.recorder.core.bluetooth.BuildConfig
import com.recorder.core.model.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BleConnectionManager @Inject constructor(
    private val context: Application
) {
    companion object {
        private const val TAG = "BleConnectionManager"
        private const val RATE_LIMIT_MS = 500L
        private const val AUTH_TOKEN_BYTES = 16
        private const val MAX_GATT_RETRIES = 3
        private const val GATT_RETRY_DELAY_MS = 1000L

        val SERVICE_UUID: UUID = UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66")
        val COMMAND_CHAR_UUID: UUID = UUID.fromString("fa87c0d1-afac-11de-8a39-0800200c9a66")
        val STATUS_CHAR_UUID: UUID = UUID.fromString("fa87c0d2-afac-11de-8a39-0800200c9a66")
        val AUTH_CHAR_UUID: UUID = UUID.fromString("fa87c0d3-afac-11de-8a39-0800200c9a66")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _commands = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val commands: SharedFlow<String> = _commands.asSharedFlow()

    private var gattServer: BluetoothGattServer? = null
    private var advertiser: BluetoothLeAdvertiser? = null
    private var connectedDevice: BluetoothDevice? = null

    private var statusCharacteristic: BluetoothGattCharacteristic? = null
    private var authCharacteristic: BluetoothGattCharacteristic? = null

    private var isAuthenticated = false
    private var sessionToken: ByteArray = ByteArray(0)
    private var lastCommandTimeMs = 0L
    private var roomCode: String? = null
    private var gattRetryCount = 0

    private val manufacturer: String get() = android.os.Build.MANUFACTURER.lowercase()
    private val isSonyDevice: Boolean get() = manufacturer.contains("sony")
    private val isSamsungDevice: Boolean get() = manufacturer.contains("samsung")

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    fun isBleSupported(): Boolean {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            Log.w(TAG, "Bluetooth adapter is null (no Bluetooth on device)")
            return false
        }
        if (!adapter.isEnabled) {
            Log.w(TAG, "Bluetooth is disabled")
            return false
        }
        if (!adapter.isMultipleAdvertisementSupported) {
            Log.w(TAG, "BLE advertising not supported on this device")
            return false
        }
        return true
    }

    fun getBleCapabilities(): String {
        val adapter = bluetoothAdapter
        return buildString {
            append("BLE capabilities: ")
            append("adapter=${adapter != null}, ")
            append("enabled=${adapter?.isEnabled}, ")
            append("advertising=${adapter?.isMultipleAdvertisementSupported}, ")
            append("manufacturer=$manufacturer")
        }
    }

    private fun generateSessionToken(): ByteArray {
        val token = ByteArray(AUTH_TOKEN_BYTES)
        SecureRandom().nextBytes(token)
        return token
    }

    private val bondReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action == BluetoothDevice.ACTION_BOND_STATE_CHANGED) {
                val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
                val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                if (device == connectedDevice && bondState == BluetoothDevice.BOND_BONDED) {
                    isAuthenticated = false
                    sessionToken = generateSessionToken()
                    if (BuildConfig.DEBUG) Log.d(TAG, "Device bonded, sending session token")
                    authCharacteristic?.value = sessionToken
                    gattServer?.notifyCharacteristicChanged(device, authCharacteristic!!, false)
                }
            }
        }
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Advertising started successfully")
        }

        override fun onStartFailure(errorCode: Int) {
            Log.e(TAG, "Advertising failed to start: error $errorCode")
            if (isSonyDevice && errorCode == ADVERTISE_FAILED_DATA_TOO_LARGE) {
                Log.w(TAG, "Sony device: advertising data too large, falling back to manual connection mode")
                scope.launch {
                    _connectionState.value = ConnectionState.CONNECTED
                }
                return
            }
            scope.launch { _connectionState.value = ConnectionState.DISCONNECTED }
        }
    }

    private val gattServerCallback = object : BluetoothGattServerCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    if (device.bondState == BluetoothDevice.BOND_BONDED) {
                        connectedDevice = device
                        isAuthenticated = false
                        sessionToken = generateSessionToken()
                        scope.launch { _connectionState.value = ConnectionState.CONNECTED }
                        if (BuildConfig.DEBUG) Log.d(TAG, "Bonded device connected")
                        authCharacteristic?.value = sessionToken
                        gattServer?.notifyCharacteristicChanged(device, authCharacteristic!!, false)
                    } else {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Unbonded device, initiating bonding")
                        device.createBond()
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectedDevice = null
                    isAuthenticated = false
                    sessionToken = ByteArray(0)
                    scope.launch { _connectionState.value = ConnectionState.DISCONNECTED }
                }
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            if (characteristic.uuid == AUTH_CHAR_UUID && value != null) {
                if (value.contentEquals(sessionToken)) {
                    isAuthenticated = true
                    if (BuildConfig.DEBUG) Log.d(TAG, "Device authenticated")
                } else {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Authentication failed: token mismatch")
                }
                if (responseNeeded) {
                    gattServer?.sendResponse(
                        device, requestId, BluetoothGatt.GATT_SUCCESS, offset, null
                    )
                }
                return
            }

            if (characteristic.uuid == COMMAND_CHAR_UUID && value != null) {
                if (!isAuthenticated) {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Command rejected: not authenticated")
                    if (responseNeeded) {
                        gattServer?.sendResponse(
                            device, requestId, BluetoothGatt.GATT_FAILURE, offset, null
                        )
                    }
                    return
                }

                val now = System.currentTimeMillis()
                if (now - lastCommandTimeMs < RATE_LIMIT_MS) {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Command rejected: rate limited")
                    if (responseNeeded) {
                        gattServer?.sendResponse(
                            device, requestId, BluetoothGatt.GATT_FAILURE, offset, null
                        )
                    }
                    return
                }
                lastCommandTimeMs = now

                val command = String(value, Charsets.UTF_8)
                if (BuildConfig.DEBUG) Log.d(TAG, "Received authenticated command")
                scope.launch { _commands.emit(command) }
            }
            if (responseNeeded) {
                gattServer?.sendResponse(
                    device,
                    requestId,
                    BluetoothGatt.GATT_SUCCESS,
                    offset,
                    value
                )
            }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            descriptor: android.bluetooth.BluetoothGattDescriptor,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            if (responseNeeded) {
                gattServer?.sendResponse(
                    device,
                    requestId,
                    BluetoothGatt.GATT_SUCCESS,
                    offset,
                    null
                )
            }
        }

        override fun onNotificationSent(device: BluetoothDevice, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.w(TAG, "Notification send failed: status=$status")
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startServer(roomCode: String? = null) {
        this.roomCode = roomCode
        if (!hasBluetoothPermissions()) {
            Log.e(TAG, "Missing Bluetooth permissions")
            return
        }

        if (!isBleSupported()) {
            Log.e(TAG, "BLE not supported: ${getBleCapabilities()}")
            _connectionState.value = ConnectionState.DISCONNECTED
            return
        }

        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            Log.e(TAG, "Bluetooth adapter not available or disabled")
            return
        }

        Log.i(TAG, getBleCapabilities())

        _connectionState.value = ConnectionState.CONNECTING

        context.registerReceiver(bondReceiver, IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED))

        openGattServerWithRetry(adapter)
    }

    @SuppressLint("MissingPermission")
    private fun openGattServerWithRetry(adapter: BluetoothAdapter) {
        gattServer = bluetoothManager?.openGattServer(context, gattServerCallback)
        if (gattServer == null) {
            gattRetryCount++
            if (gattRetryCount < MAX_GATT_RETRIES && isSamsungDevice) {
                Log.w(TAG, "GATT server open failed (attempt $gattRetryCount), retrying...")
                scope.launch {
                    kotlinx.coroutines.delay(GATT_RETRY_DELAY_MS)
                    openGattServerWithRetry(adapter)
                }
                return
            }
            Log.e(TAG, "Failed to open GATT server after $gattRetryCount attempts")
            _connectionState.value = ConnectionState.DISCONNECTED
            return
        }
        gattRetryCount = 0

        val service = BluetoothGattService(
            SERVICE_UUID,
            BluetoothGattService.SERVICE_TYPE_PRIMARY
        )

        val commandChar = BluetoothGattCharacteristic(
            COMMAND_CHAR_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE
        )

        statusCharacteristic = BluetoothGattCharacteristic(
            STATUS_CHAR_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ
        )

        authCharacteristic = BluetoothGattCharacteristic(
            AUTH_CHAR_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_WRITE,
            BluetoothGattCharacteristic.PERMISSION_READ or BluetoothGattCharacteristic.PERMISSION_WRITE
        )

        service.addCharacteristic(commandChar)
        service.addCharacteristic(statusCharacteristic!!)
        service.addCharacteristic(authCharacteristic!!)

        if (gattServer?.addService(service) != true) {
            Log.e(TAG, "Failed to add GATT service")
            stopServer()
            return
        }

        if (isSonyDevice) {
            Log.i(TAG, "Sony device: BLE advertising may not work, will degrade gracefully")
        }
        startAdvertising(adapter)
    }

    @SuppressLint("MissingPermission")
    private fun startAdvertising(adapter: BluetoothAdapter) {
        advertiser = adapter.bluetoothLeAdvertiser
        if (advertiser == null) {
            Log.e(TAG, "BLE advertiser not available")
            stopServer()
            return
        }

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()

        val dataBuilder = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .addServiceUuid(ParcelUuid(SERVICE_UUID))

        roomCode?.let { code ->
            val serviceData = code.toByteArray(Charsets.UTF_8)
            dataBuilder.addServiceData(ParcelUuid(SERVICE_UUID), serviceData)
        }

        advertiser?.startAdvertising(settings, dataBuilder.build(), advertiseCallback)
    }

    @SuppressLint("MissingPermission")
    fun stopServer() {
        try {
            context.unregisterReceiver(bondReceiver)
        } catch (_: IllegalArgumentException) {}

        advertiser?.stopAdvertising(advertiseCallback)
        advertiser = null

        connectedDevice = null
        isAuthenticated = false
        sessionToken = ByteArray(0)

        gattServer?.close()
        gattServer = null

        statusCharacteristic = null
        authCharacteristic = null

        _connectionState.value = ConnectionState.DISCONNECTED
    }

    @SuppressLint("MissingPermission")
    fun sendStatus(status: String) {
        val device = connectedDevice ?: return
        val char = statusCharacteristic ?: return
        if (!hasBluetoothPermissions()) return

        char.value = status.toByteArray(Charsets.UTF_8)
        gattServer?.notifyCharacteristicChanged(device, char, false)
    }

    @SuppressLint("MissingPermission")
    fun sendResponse(response: String) {
        val device = connectedDevice ?: return
        val char = statusCharacteristic ?: return
        if (!hasBluetoothPermissions()) return

        char.value = response.toByteArray(Charsets.UTF_8)
        gattServer?.notifyCharacteristicChanged(device, char, false)
    }

    private var commandProcessor: CommandProcessor? = null

    fun setCommandCallback(callback: CommandCallback) {
        commandProcessor = CommandProcessor(callback)
        scope.launch {
            _commands.collect { raw ->
                val response = commandProcessor?.processCommand(raw) ?: return@collect
                sendResponse(response)
            }
        }
    }

    private fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasBluetoothPermissionsApi31()
        } else {
            true
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun hasBluetoothPermissionsApi31(): Boolean {
        val connect = context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
        val advertise = context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE)
        return connect == android.content.pm.PackageManager.PERMISSION_GRANTED &&
                advertise == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
}
