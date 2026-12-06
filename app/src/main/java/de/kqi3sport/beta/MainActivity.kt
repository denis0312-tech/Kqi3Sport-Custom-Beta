
package de.kqi3sport.beta

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.widget.*

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private lateinit var scanButton: Button

    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var gatt: BluetoothGatt? = null

    private val foundDevices =
        linkedMapOf<String, BluetoothDevice>()

    private val dark = Color.rgb(12, 17, 27)
    private val panel = Color.rgb(27, 36, 51)
    private val blue = Color.rgb(52, 140, 255)

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(
            bluetoothGatt: BluetoothGatt,
            statusCode: Int,
            newState: Int
        ) {
            runOnUiThread {
                if (statusCode == BluetoothGatt.GATT_SUCCESS &&
                    newState == BluetoothProfile.STATE_CONNECTED
                ) {
                    status.text = "Verbunden! Dienste werden gesucht ..."
                    try {
                        bluetoothGatt.discoverServices()
                    } catch (_: SecurityException) {
                        status.text = "Bluetooth-Berechtigung fehlt."
                    }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    status.text = "Verbindung getrennt."
                    gatt = null
                } else if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                    status.text = "Verbindungsfehler: $statusCode"
                }
            }
        }

        override fun onServicesDiscovered(
            bluetoothGatt: BluetoothGatt,
            statusCode: Int
        ) {
            runOnUiThread {
                list.removeAllViews()

                if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                    status.text = "Dienste konnten nicht gelesen werden."
                    return@runOnUiThread
                }

                status.text =
                    "Verbunden – ${bluetoothGatt.services.size} Dienste gefunden."

                for (service in bluetoothGatt.services) {
                    addItem(
                        "DIENST\n${service.uuid}\n" +
                        "${service.characteristics.size} Merkmale"
                    )

                    for (characteristic in service.characteristics) {
                        val p = characteristic.properties
                        val properties = mutableListOf<String>()

                        if (p and BluetoothGattCharacteristic.PROPERTY_READ != 0)
                            properties.add("LESEN")

                        if (p and BluetoothGattCharacteristic.PROPERTY_WRITE != 0)
                            properties.add("SCHREIBEN")

                        if (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0)
                            properties.add("SCHREIBEN OHNE ANTWORT")

                        if (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0)
                            properties.add("BENACHRICHTIGUNGEN")

                        if (p and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0)
                            properties.add("INDICATE")

                        val details = if (properties.isEmpty()) {
                            "Keine unterstützten Eigenschaften erkannt"
                        } else {
                            properties.joinToString(" · ")
                        }

                        addItem(
                            "MERKMAL\n${characteristic.uuid}\n$details"
                        )
                    }
                }

                if (bluetoothGatt.services.isEmpty()) {
                    addItem("Keine Bluetooth-Dienste gefunden.")
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = dark
        window.navigationBarColor = dark

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 25, 22, 25)
            setBackgroundColor(dark)
        }

        root.addView(label("NIU", 18, blue))
        root.addView(label("KQi3 SPORT", 28, Color.WHITE))
        root.addView(label("CUSTOM BLUETOOTH BETA", 12, Color.LTGRAY))

        addSpace(root, 22)

        status = label("Nicht verbunden", 16, Color.YELLOW)
        root.addView(status)

        addSpace(root, 12)

        scanButton = Button(this).apply {
            text = "Bluetooth-Geräte suchen"
            isAllCaps = false
            setOnClickListener { startScan() }
        }
        root.addView(scanButton)

        addSpace(root, 20)
        root.addView(label("GERÄTE UND BLUETOOTH-DIENSTE", 14, Color.WHITE))
        addSpace(root, 8)

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(list)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun label(
        value: String,
        size: Int,
        color: Int
    ) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        setPadding(0, 6, 0, 6)
    }

    private fun addSpace(parent: LinearLayout, height: Int) {
        parent.addView(TextView(this).apply {
            this.height = height
        })
    }

    private fun addItem(value: String) {
        val item = TextView(this).apply {
            text = value
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(14, 14, 14, 14)
            setBackgroundColor(panel)
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = 9
        list.addView(item, params)
    }

    private fun hasPermissions(): Boolean {
        return Build.VERSION.SDK_INT < 31 ||
            (
                checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
                    == PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                    == PackageManager.PERMISSION_GRANTED
            )
    }

    private fun startScan() {
        if (Build.VERSION.SDK_INT < 31) {
            status.text = "Android 12 oder neuer benötigt."
            return
        }

        if (!hasPermissions()) {
            requestPermissions(
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                ), 100
            )
            return
        }

        try {
            val manager =
                getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
            val adapter = manager.adapter

            if (!adapter.isEnabled) {
                status.text = "Bitte Bluetooth einschalten."
                return
            }

            scanner = adapter.bluetoothLeScanner
            foundDevices.clear()
            list.removeAllViews()

            scanCallback = object : ScanCallback() {
                override fun onScanResult(
                    callbackType: Int,
                    result: ScanResult
                ) {
                    try {
                        val device = result.device
                        foundDevices[device.address] = device

                        runOnUiThread { showDevices() }
                    } catch (_: SecurityException) {
                        runOnUiThread {
                            status.text = "Bluetooth-Berechtigung fehlt."
                        }
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    runOnUiThread {
                        status.text = "Suche fehlgeschlagen: $errorCode"
                    }
                }
            }

            scanner?.startScan(scanCallback)
            status.text = "Suche läuft ..."
            scanButton.text = "Suche läuft ..."

            scanButton.postDelayed({ stopScan() }, 12000)

        } catch (e: Exception) {
            status.text = "Fehler: ${e.message}"
        }
    }

    private fun showDevices() {
        list.removeAllViews()

        for ((address, device) in foundDevices) {
            val name = try {
                device.name ?: "Unbekanntes Gerät"
            } catch (_: SecurityException) {
                "Bluetooth-Gerät"
            }

            addItem("$name\n$address")

            val button = Button(this).apply {
                text = "Mit diesem Gerät verbinden"
                isAllCaps = false
                setOnClickListener { connectDevice(device) }
            }
            list.addView(button)
        }
    }

    private fun connectDevice(device: BluetoothDevice) {
        if (!hasPermissions()) {
            status.text = "Bluetooth-Berechtigung fehlt."
            return
        }

        stopScan()

        try {
            gatt?.disconnect()
            gatt?.close()
            gatt = null

            status.text = "Verbindung wird aufgebaut ..."

            gatt = device.connectGatt(
                this,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (e: Exception) {
            status.text = "Verbindungsfehler: ${e.message}"
        }
    }

    private fun stopScan() {
        try {
            scanCallback?.let { scanner?.stopScan(it) }
        } catch (_: SecurityException) {
        }

        scanButton.text = "Bluetooth-Geräte suchen"
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults.all {
                it == PackageManager.PERMISSION_GRANTED
            }
        ) {
            startScan()
        } else if (requestCode == 100) {
            status.text = "Bluetooth-Zugriff nicht erlaubt."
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
