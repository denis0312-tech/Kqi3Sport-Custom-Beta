
package de.kqi3sport.beta

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.*
import java.util.UUID

class MainActivity : Activity() {

    private val serviceUUID =
        UUID.fromString("00010203-0405-0607-0809-0a0b0c0d1915")

    private val dataUUID =
        UUID.fromString("00010203-0405-0607-0809-0a0b0c0d2b16")

    private val batteryUUID =
        UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

    private val firmwareUUID =
        UUID.fromString("00002a26-0000-1000-8000-00805f9b34fb")

    private val cccdUUID =
        UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private lateinit var status: TextView
    private lateinit var battery: TextView
    private lateinit var firmware: TextView
    private lateinit var rawData: TextView
    private lateinit var devices: LinearLayout

    private val handler = Handler(Looper.getMainLooper())
    private val foundDevices = mutableSetOf<String>()
    private val readQueue = mutableListOf<BluetoothGattCharacteristic>()

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var scanner: BluetoothLeScanner? = null
    private var gatt: BluetoothGatt? = null
    private var scanning = false

    private fun hasPermissions(): Boolean {
        val needed = if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        return needed.all {
            checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = manager.adapter

        buildScreen()

        if (!hasPermissions()) {
            val needed = if (Build.VERSION.SDK_INT >= 31) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            requestPermissions(needed, 100)
        }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF101827.toInt())
        }

        fun label(text: String, size: Float): TextView {
            return TextView(this).apply {
                this.text = text
                textSize = size
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(0, 10, 0, 10)
            }
        }

        root.addView(label("KQi", 30f))
        root.addView(label("NIU KQi3 Sport • Beta 0.7", 16f))

        status = label("Nicht verbunden", 16f)
        root.addView(status)

        val scanButton = Button(this).apply {
            text = "ROLLER SUCHEN"
            setOnClickListener { startScan() }
        }
        root.addView(scanButton)

        devices = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(devices)

        root.addView(label("AKKU", 14f))
        battery = label("-- %", 27f)
        root.addView(battery)

        root.addView(label("FIRMWARE", 14f))
        firmware = label("--", 18f)
        root.addView(firmware)

        root.addView(label("BLUETOOTH-DATEN (2B16)", 14f))
        rawData = label("Noch keine Daten", 12f)
        root.addView(rawData)

        root.addView(label("Nur Auslesen – keine Firmwareänderungen.", 12f))

        setContentView(ScrollView(this).apply {
            addView(root)
        })
    }

    private fun startScan() {
        if (!hasPermissions()) {
            status.text = "Bluetooth-Berechtigung fehlt"
            return
        }

        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            status.text = "Bitte Bluetooth einschalten"
            return
        }

        scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            status.text = "Bluetooth-Scanner nicht verfügbar"
            return
        }

        foundDevices.clear()
        devices.removeAllViews()
        status.text = "Suche nach NIU-Rollern ..."

        try {
            scanner?.startScan(scanCallback)
            scanning = true
            handler.postDelayed({
                stopScan()
                if (foundDevices.isEmpty()) {
                    status.text = "Keine Geräte gefunden"
                } else {
                    status.text = "Suche beendet"
                }
            }, 12000)
        } catch (e: SecurityException) {
            status.text = "Bluetooth-Berechtigung fehlt"
        }
    }

    private fun stopScan() {
        if (!scanning) return
        try {
            scanner?.stopScan(scanCallback)
        } catch (_: SecurityException) {
        }
        scanning = false
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(
            callbackType: Int,
            result: ScanResult
        ) {
            val device = result.device
            val address = device.address

            if (!foundDevices.add(address)) return

            runOnUiThread {
                val name = result.scanRecord?.deviceName
                    ?: try {
                        device.name
                    } catch (_: SecurityException) {
                        null
                    }
                    ?: "Unbekanntes Gerät"

                val button = Button(this@MainActivity).apply {
                    text = "$name\n$address"
                    setOnClickListener {
                        stopScan()
                        connect(device)
                    }
                }
                devices.addView(button)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            runOnUiThread {
                status.text = "Scan fehlgeschlagen: $errorCode"
            }
        }
    }

    private fun connect(device: BluetoothDevice) {
        if (!hasPermissions()) return

        status.text = "Verbinde mit NIU ..."
        try {
            gatt?.close()
            gatt = device.connectGatt(
                this,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (e: SecurityException) {
            status.text = "Bluetooth-Berechtigung fehlt"
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(
            g: BluetoothGatt,
            statusCode: Int,
            newState: Int
        ) {
            runOnUiThread {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    status.text = "Verbunden – suche Dienste ..."
                    try {
                        g.discoverServices()
                    } catch (_: SecurityException) {
                        status.text = "Keine Bluetooth-Berechtigung"
                    }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    status.text = "Verbindung getrennt"
                }
            }
        }

        override fun onServicesDiscovered(
            g: BluetoothGatt,
            statusCode: Int
        ) {
            if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                runOnUiThread {
                    status.text = "Dienste konnten nicht geladen werden"
                }
                return
            }

            val dataCharacteristic =
                g.getService(serviceUUID)?.getCharacteristic(dataUUID)

            val batteryCharacteristic =
                g.getService(batteryUUID)?.getCharacteristic(batteryUUID)

            val firmwareCharacteristic =
                g.getService(
                    UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
                )?.getCharacteristic(firmwareUUID)

            if (dataCharacteristic != null) {
                enableNotifications(g, dataCharacteristic)
            }

            synchronized(readQueue) {
                readQueue.clear()
                if (batteryCharacteristic != null) {
                    readQueue.add(batteryCharacteristic)
                }
                if (firmwareCharacteristic != null) {
                    readQueue.add(firmwareCharacteristic)
                }
            }

            runOnUiThread {
                status.text = if (dataCharacteristic != null) {
                    "Verbunden – Datenkanal gefunden"
                } else {
                    "Verbunden – Datenkanal nicht gefunden"
                }
            }

            readNext(g)
        }

        private fun enableNotifications(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            try {
                g.setCharacteristicNotification(characteristic, true)

                val descriptor = characteristic.getDescriptor(cccdUUID)
                if (descriptor != null) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        g.writeDescriptor(
                            descriptor,
                            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        descriptor.value =
                            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        g.writeDescriptor(descriptor)
                    }
                }
            } catch (_: SecurityException) {
                runOnUiThread {
                    status.text = "Notifications nicht verfügbar"
                }
            }
        }

        private fun readNext(g: BluetoothGatt) {
            synchronized(readQueue) {
                if (readQueue.isEmpty()) return
                val characteristic = readQueue.first()
                try {
                    g.readCharacteristic(characteristic)
                } catch (_: SecurityException) {
                    readQueue.clear()
                }
            }
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            statusCode: Int
        ) {
            if (statusCode == BluetoothGatt.GATT_SUCCESS) {
                showValue(characteristic, value)
            }

            synchronized(readQueue) {
                if (readQueue.isNotEmpty()) readQueue.removeAt(0)
            }
            readNext(g)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            statusCode: Int
        ) {
            if (statusCode == BluetoothGatt.GATT_SUCCESS) {
                showValue(characteristic, characteristic.value ?: byteArrayOf())
            }

            synchronized(readQueue) {
                if (readQueue.isNotEmpty()) readQueue.removeAt(0)
            }
            readNext(g)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            showValue(characteristic, value)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            showValue(
                characteristic,
                characteristic.value ?: byteArrayOf()
            )
        }
    }

    private fun showValue(
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        val hex = value.joinToString("-") {
            "%02X".format(it.toInt() and 0xFF)
        }

        runOnUiThread {
            when (characteristic.uuid) {
                dataUUID -> rawData.text = hex
                batteryUUID -> {
                    if (value.isNotEmpty()) {
                        battery.text =
                            "${value[0].toInt() and 0xFF} %"
                    }
                }
                firmwareUUID -> {
                    firmware.text = String(value, Charsets.UTF_8)
                        .trim('\u0000', ' ')
                }
            }
        }
    }

    override fun onDestroy() {
        stopScan()
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: SecurityException) {
        }
        super.onDestroy()
    }
}
