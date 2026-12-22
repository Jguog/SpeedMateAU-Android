package au.speedmate.replica.engine

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import au.speedmate.replica.model.BleDeviceItem

class BleCompanionManager(private val context: Context) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter
    private var scanCallback: ScanCallback? = null

    val isBluetoothAvailable: Boolean get() = adapter != null
    val isBluetoothEnabled: Boolean get() = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun startScan(onDeviceFound: (BleDeviceItem) -> Unit, onError: (String) -> Unit) {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || !isBluetoothEnabled) {
            onError("Enable Bluetooth to scan for SpeedMate hardware.")
            return
        }
        stopScan()
        scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val name = runCatching { device.name }.getOrNull() ?: "BLE Device"
                if (name.contains("SpeedMate", ignoreCase = true) || result.rssi > -75) {
                    onDeviceFound(BleDeviceItem(name = name, address = device.address, rssi = result.rssi))
                }
            }
            override fun onScanFailed(errorCode: Int) {
                onError("BLE scan failed (code $errorCode).")
            }
        }
        runCatching { scanner.startScan(scanCallback) }.onFailure {
            onError("Bluetooth scan permission required.")
        }
    }

    @SuppressLint("MissingPermission")
    fun bondedCars(): List<BleDeviceItem> = runCatching {
        val devices = adapter?.bondedDevices ?: return@runCatching emptyList()
        devices.map { device ->
            BleDeviceItem(
                name = device.name ?: "Paired device",
                address = device.address,
                rssi = 0
            )
        }.sortedBy { it.name }
    }.getOrDefault(emptyList())

    @SuppressLint("MissingPermission")
    fun connectedWakeName(addresses: Set<String>): String? {
        if (addresses.isEmpty()) return null
        val manager = bluetoothManager ?: return null
        val profiles = intArrayOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP, BluetoothProfile.GATT)
        for (profile in profiles) {
            val hit = runCatching { manager.getConnectedDevices(profile) }.getOrDefault(emptyList())
                .firstOrNull { it.address in addresses }
            if (hit != null) return hit.name ?: hit.address
        }
        return null
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val cb = scanCallback ?: return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) }
        scanCallback = null
    }
}
