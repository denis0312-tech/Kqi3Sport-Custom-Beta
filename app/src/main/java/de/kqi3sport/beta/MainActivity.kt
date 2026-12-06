
package de.kqi3sport.beta

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private lateinit var scanButton: TextView

    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var gatt: BluetoothGatt? = null
    private var scanning = false

    private val foundDevices =
        linkedMapOf<String, BluetoothDevice>()

    private val backgroundColor = Color.rgb(10, 15, 27)
    private val cardColor = Color.rgb(23, 32, 49)
    private val blue = Color.rgb(65, 145, 255)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 169, 190)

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
                    status.text = "VERBUNDEN · DIENSTE WERDEN GESUCHT"
                    bluetoothGatt.discoverServices()

                } else if (newState ==
                    BluetoothProfile.STATE_DISCONNECTED
                ) {
                    status.text = "NICHT VERBUNDEN"
                    gatt = null

                } else if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                    status.text = "VERBINDUNGSFEHLER: $statusCode"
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
                    addInfo("Dienste konnten nicht gelesen werden.")
                    return@runOnUiThread
                }

                status.text =
                    "VERBUNDEN · ${bluetoothGatt.services.size} DIENSTE"

                for (service in bluetoothGatt.services) {
                    addInfo(
                        "BLUETOOTH-DIENST\n${service.uuid}\n" +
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

                        addInfo(
                            "MERKMAL\n${characteristic.uuid}\n" +
                            properties.joinToString(" · ")
                        )
                    }
                }

                if (bluetoothGatt.services.isEmpty()) {
                    addInfo("Keine Dienste gefunden.")
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(30))
            setBackgroundColor(backgroundColor)
        }

        // Kopfbereich
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        brand.addView(label("KQi", 30, white, true))
        brand.addView(label("RIDE CONTROL", 10, muted, true))

        header.addView(
            brand,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val beta = label("BETA", 11, blue, true).apply {
            setPadding(dp(13), dp(7), dp(13), dp(7))
            background = rounded(
                Color.rgb(25, 55, 100), 30
            )
        }

        header.addView(beta)
        root.addView(header)

        addSpace(root, 25)

        root.addView(label("DEIN ROLLER.", 23, white, true))
        root.addView(label("Deine Verbindung. Deine Übersicht.", 13, muted))

        addSpace(root, 22)

        // Verbindungsstatus
        val connectionCard = card()

        connectionCard.addView(
            label("ROLLER-STATUS", 11, muted, true)
        )

        addSpace(connectionCard, 13)

        status = label("NICHT VERBUNDEN", 17, Color.rgb(255, 190, 80), true)
        connectionCard.addView(status)

        addSpace(connectionCard, 8)

        connectionCard.addView(
            label(
                "Verbinde deinen NIU KQi3 Sport, um seine Bluetooth-Daten zu untersuchen.",
                13, muted
            )
        )

        root.addView(connectionCard)

        addSpace(root, 20)

        // Bluetooth-Bereich
        root.addView(label("BLUETOOTH", 18, white, true))
        root.addView(label("Geräte in deiner Nähe finden", 12, muted))

        addSpace(root, 12)

        scanButton = label("BLUETOOTH-GERÄTE SUCHEN", 14, white, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(17), dp(15), dp(17))
            background = rounded(blue, 14)
            setOnClickListener { startScan() }
        }

        root.addView(scanButton)

        addSpace(root, 22)

        root.addView(label("GEFUNDENE GERÄTE", 13, muted, true))
        addSpace(root, 10)

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(list)

        addSpace(root, 25)

        val footer = label(
            "KQi CUSTOM  ·  VERSION 0.3 BETA",
            10, muted, true
        )
        footer.gravity = Gravity.CENTER
        root.addView(footer)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun label(
        value: String,
        size: Int,
        color: Int,
        bold: Boolean = false
    ) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(17), dp(17), dp(17))
            background = rounded(cardColor, 18)
        }
    }

    private fun rounded(color: Int, radius: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun addSpace(parent: LinearLayout, height: Int) {
        parent.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                1, dp(height)
            )
        })
    }

    private fun addInfo(value: String) {
        val box = card()
        box.addView(label(value, 13, white))
        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(9)
        list.addView(box, params)
    }

    private fun hasPermissions(): Boolean {
        return Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
    }

    private fun startScan() {
        if (Build.VERSION.SDK_INT < 31) {
            status.text = "ANDROID 12 ODER NEUER BENÖTIGT"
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
                status.text = "BITTE BLUETOOTH EINSCHALTEN"
                return
            }

            scanner = adapter.bluetoothLeScanner
            if (scanner == null) {
                status.text = "BLUETOOTH-SUCHE NICHT VERFÜGBAR"
                return
            }

            foundDevices.clear()
            list.removeAllViews()

            scanCallback = object : ScanCallback() {
                override fun onScanResult(
                    callbackType: Int,
                    result: ScanResult
                ) {
                    try {
                        foundDevices[result.device.address] = result.device
                        runOnUiThread { showDevices() }
                    } catch (_: SecurityException) {
                        runOnUiThread {
                            status.text = "BERECHTIGUNG FEHLT"
                        }
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    runOnUiThread {
                        status.text = "SUCHFEHLER: $errorCode"
                    }
                }
            }

            scanner?.startScan(scanCallback)
            scanning = true
            status.text = "SUCHE NACH GERÄTEN ..."
            scanButton.text = "SUCHE LÄUFT ..."

            scanButton.postDelayed({
                if (scanning) stopScan()
            }, 12000)

        } catch (e: Exception) {
            status.text = "FEHLER: ${e.message}"
        }
    }

    private fun showDevices() {
        list.removeAllViews()

        for ((_, device) in foundDevices) {
            val name = try {
                device.name ?: "Unbekanntes Gerät"
            } catch (_: SecurityException) {
                "Bluetooth-Gerät"
            }

            val box = card()
            box.addView(label(name, 16, white, true))

            addSpace(box, 5)
            box.addView(label(device.address, 11, muted))

            addSpace(box, 10)

            val connect = label(
                "MIT DIESEM GERÄT VERBINDEN", 12, blue, true
            ).apply {
                setPadding(0, dp(8), 0, dp(8))
                setOnClickListener { connectDevice(device) }
            }

            box.addView(connect)

            val params = LinearLayout.LayoutParams(-1, -2)
            params.bottomMargin = dp(10)
            list.addView(box, params)
        }
    }

    private fun connectDevice(device: BluetoothDevice) {
        if (!hasPermissions()) {
            status.text = "BLUETOOTH-BERECHTIGUNG FEHLT"
            return
        }

        stopScan()

        try {
            gatt?.close()
            gatt = null

            status.text = "VERBINDUNG WIRD AUFGEBAUT ..."

            gatt = device.connectGatt(
                this,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (e: Exception) {
            status.text = "VERBINDUNGSFEHLER: ${e.message}"
        }
    }

    private fun stopScan() {
        try {
            scanCallback?.let { scanner?.stopScan(it) }
        } catch (_: SecurityException) {
        }

        scanning = false
        scanButton.text = "BLUETOOTH-GERÄTE SUCHEN"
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
            status.text = "BLUETOOTH-ZUGRIFF NICHT ERLAUBT"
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

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
