
package de.kqi3sport.beta

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.UUID

class MainActivity : Activity() {

    private val serviceUUID =
        UUID.fromString("8ec94e30-f315-4f60-9fb8-838830daea50")
    private val receiveUUID =
        UUID.fromString("8ec94e31-f315-4f60-9fb8-838830daea50")
    private val sendUUID =
        UUID.fromString("8ec94e32-f315-4f60-9fb8-838830daea50")
    private val cccdUUID =
        UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private val devices = linkedMapOf<String, BluetoothDevice>()
    private val rssiValues = linkedMapOf<String, Int>()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var deviceList: LinearLayout
    private lateinit var dataView: TextView
    private lateinit var scanButton: Button
    private lateinit var scanInfo: TextView

    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var scanning = false
    private var scanResultCount = 0

    private val blue = Color.rgb(65, 145, 255)
    private val backgroundColor = Color.rgb(10, 15, 27)
    private val cardColor = Color.rgb(22, 30, 47)
    private val white = Color.WHITE
    private val muted = Color.rgb(145, 158, 180)

    private val scanTimeout = Runnable {
        if (scanning) {
            stopScan()
            status.text = if (devices.isEmpty()) {
                "SCAN BEENDET – KEINE GERÄTE"
            } else {
                "SCAN BEENDET – ${devices.size} GERÄTE"
            }
            scanInfo.text =
                "Empfangene Scan-Ergebnisse: $scanResultCount"
            showDevices()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        updateBluetoothStatus()
    }

    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(24))
            setBackgroundColor(backgroundColor)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        val logo = TextView(this).apply {
            text = "KQi"
            textSize = 38f
            setTextColor(white)
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(logo)

        val subtitle = TextView(this).apply {
            text = "RIDE CONTROL  •  KQi3 SPORT"
            textSize = 11f
            letterSpacing = 0.15f
            setTextColor(muted)
        }
        root.addView(subtitle)

        addSpace(25)

        val card = card()
        card.addView(label("ROLLER-STATUS"))

        status = TextView(this).apply {
            text = "NICHT VERBUNDEN"
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
        }
        card.addView(status)
        root.addView(card)

        addSpace(16)

        scanButton = Button(this).apply {
            text = "BLUETOOTH SUCHEN"
            textSize = 14f
            setTextColor(white)
            background = rounded(blue, 14)
            setOnClickListener {
                if (scanning) {
                    stopScan()
                    status.text = "SUCHE ABGEBROCHEN"
                } else {
                    requestPermissionsAndScan()
                }
            }
        }
        root.addView(scanButton)

        addSpace(12)

        scanInfo = TextView(this).apply {
            text = "Warte auf Bluetooth-Suche"
            textSize = 12f
            setTextColor(muted)
        }
        root.addView(scanInfo)

        addSpace(25)
        root.addView(label("GEFUNDENE GERÄTE"))

        deviceList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(deviceList)

        addSpace(22)
        root.addView(label("BLUETOOTH-DATENKANÄLE"))

        addInfo("NIU-Service", "8ec94e30")
        addInfo("Empfangskanal", "8ec94e31")
        addInfo("Sendekanal", "8ec94e32")

        addSpace(22)
        root.addView(label("EMPFANGENE DATEN"))

        val dataCard = card()
        dataView = TextView(this).apply {
            text = "Noch keine Daten empfangen"
            textSize = 13f
            setTextColor(white)
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }
        dataCard.addView(dataView)
        root.addView(dataCard)

        addSpace(20)

        val footer = TextView(this).apply {
            text = "KQi CUSTOM  •  VERSION 0.6 BETA"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(muted)
        }
        root.addView(footer)

        setContentView(scroll)
    }

    private fun updateBluetoothStatus() {
        try {
            val manager =
                getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
            val adapter = manager.adapter

            status.text = when {
                adapter == null -> "BLUETOOTH-ADAPTER FEHLT"
                !adapter.isEnabled -> "BLUETOOTH IST AUS"
                else -> "BEREIT – NICHT VERBUNDEN"
            }
        } catch (e: Exception) {
            status.text = "BLUETOOTH-STATUSFEHLER"
        }
    }

    private fun requestPermissionsAndScan() {
        val permissions = if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        val missing = permissions.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 100)
        } else {
            startScan()
        }
    }

    private fun startScan() {
        try {
            val manager =
                getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
            val adapter = manager.adapter

            if (adapter == null) {
                status.text = "FEHLER: BLUETOOTH-ADAPTER FEHLT"
                return
            }

            if (!adapter.isEnabled) {
                status.text = "BLUETOOTH IST AUS"
                return
            }

            scanner = adapter.bluetoothLeScanner

            if (scanner == null) {
                status.text = "BLE-SCANNER NICHT VERFÜGBAR"
                return
            }

            devices.clear()
            rssiValues.clear()
            scanResultCount = 0
            deviceList.removeAllViews()

            scanInfo.text = "Prüfe Bluetooth-Suche ..."
            status.text = "SCAN WIRD GESTARTET ..."
            scanButton.text = "SUCHE LÄUFT ..."

            scanCallback = object : ScanCallback() {

                override fun onScanResult(
                    callbackType: Int,
                    result: ScanResult
                ) {
                    try {
                        val address = result.device.address

                        devices[address] = result.device
                        rssiValues[address] = result.rssi
                        scanResultCount++

                        runOnUiThread {
                            showDevices()
                            status.text =
                                "SCAN AKTIV – ${devices.size} GERÄTE"
                            scanInfo.text =
                                "Empfangene Ergebnisse: $scanResultCount"
                        }
                    } catch (e: SecurityException) {
                        runOnUiThread {
                            status.text =
                                "BLUETOOTH-BERECHTIGUNG FEHLT"
                        }
                    }
                }

                override fun onBatchScanResults(
                    results: MutableList<ScanResult>
                ) {
                    for (result in results) {
                        onScanResult(
                            ScanSettings.CALLBACK_TYPE_ALL_MATCHES,
                            result
                        )
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    runOnUiThread {
                        scanning = false
                        handler.removeCallbacks(scanTimeout)
                        scanButton.text = "ERNEUT SUCHEN"

                        status.text = "SCAN-FEHLER: CODE $errorCode"
                        scanInfo.text = scanErrorDescription(errorCode)
                    }
                }
            }

            // Einfacher BLE-Scan ohne Filter und Sonderoptionen.
            // Damit werden auch Geräte ohne Namen berücksichtigt.
            scanner!!.startScan(scanCallback)

            scanning = true
            status.text = "SCAN LÄUFT"
            scanInfo.text = "Suche 20 Sekunden lang nach BLE-Geräten ..."

            handler.removeCallbacks(scanTimeout)
            handler.postDelayed(scanTimeout, 20000)

        } catch (e: SecurityException) {
            scanning = false
            scanButton.text = "ERNEUT SUCHEN"
            status.text = "BERECHTIGUNGSFEHLER"
            scanInfo.text = e.message ?: "Bluetooth-Berechtigung fehlt"
        } catch (e: Exception) {
            scanning = false
            scanButton.text = "ERNEUT SUCHEN"
            status.text = "SCAN-FEHLER"
            scanInfo.text =
                "${e.javaClass.simpleName}: ${e.message}"
        }
    }

    private fun scanErrorDescription(code: Int): String {
        return when (code) {
            1 -> "SCAN ALREADY STARTED"
            2 -> "SCANNING TOO FREQUENTLY"
            3 -> "BLUETOOTH INTERNAL ERROR"
            4 -> "BLUETOOTH FEATURE UNSUPPORTED"
            5 -> "BLUETOOTH OUT OF HARDWARE RESOURCES"
            else -> "Unbekannter Bluetooth-Fehler"
        }
    }

    private fun stopScan() {
        handler.removeCallbacks(scanTimeout)

        try {
            scanCallback?.let {
                scanner?.stopScan(it)
            }
        } catch (_: SecurityException) {
            status.text = "BERECHTIGUNG ZUM STOPPEN FEHLT"
        } catch (_: Exception) {
        }

        scanning = false
        scanButton.text = "ERNEUT SUCHEN"
    }

    private fun showDevices() {
        deviceList.removeAllViews()

        if (devices.isEmpty()) {
            deviceList.addView(label("Noch keine Geräte gefunden"))
            return
        }

        devices.forEach { (address, device) ->

            val name = try {
                device.name ?: "Unbekanntes BLE-Gerät"
            } catch (_: SecurityException) {
                "Bluetooth-Gerät"
            }

            val rssi = rssiValues[address] ?: 0

            val item = Button(this).apply {
                text = "$name\n$address\nSignalstärke: $rssi dBm"
                textSize = 12f
                setTextColor(white)
                background = rounded(cardColor, 12)

                setOnClickListener {
                    connectDevice(device)
                }
            }

            val params = LinearLayout.LayoutParams(-1, -2)
            params.bottomMargin = dp(8)
            deviceList.addView(item, params)
        }
    }

    private fun connectDevice(device: BluetoothDevice) {
        stopScan()

        try {
            status.text = "VERBINDE MIT GERÄT ..."
            dataView.text = "Warte auf Bluetooth-Daten ..."

            bluetoothGatt?.close()
            bluetoothGatt = null

            bluetoothGatt = device.connectGatt(
                this,
                false,
                object : BluetoothGattCallback() {

                    override fun onConnectionStateChange(
                        gatt: BluetoothGatt,
                        statusCode: Int,
                        newState: Int
                    ) {
                        runOnUiThread {
                            if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                                status.text =
                                    "VERBINDUNGSFEHLER: $statusCode"
                                return@runOnUiThread
                            }

                            if (newState ==
                                BluetoothProfile.STATE_CONNECTED
                            ) {
                                status.text = "VERBUNDEN – SUCHE DIENSTE"

                                try {
                                    gatt.discoverServices()
                                } catch (e: SecurityException) {
                                    status.text = "BERECHTIGUNG FEHLT"
                                }
                            } else if (newState ==
                                BluetoothProfile.STATE_DISCONNECTED
                            ) {
                                status.text = "VERBINDUNG GETRENNT"
                            }
                        }
                    }

                    override fun onServicesDiscovered(
                        gatt: BluetoothGatt,
                        statusCode: Int
                    ) {
                        if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                            runOnUiThread {
                                status.text = "DIENSTE NICHT LESBAR"
                            }
                            return
                        }

                        val service = gatt.getService(serviceUUID)

                        if (service == null) {
                            runOnUiThread {
                                status.text = "NIU-SERVICE NICHT GEFUNDEN"
                            }
                            return
                        }

                        val receive =
                            service.getCharacteristic(receiveUUID)
                        val send =
                            service.getCharacteristic(sendUUID)

                        runOnUiThread {
                            status.text = "NIU-SERVICE GEFUNDEN"
                            dataView.text =
                                "Empfangskanal: ${if (receive != null) "Gefunden" else "Nicht gefunden"}" +
                                "\nSendekanal: ${if (send != null) "Gefunden" else "Nicht gefunden"}"
                        }

                        if (receive != null) {
                            enableNotifications(gatt, receive)
                        } else {
                            runOnUiThread {
                                status.text = "EMPFANGSKANAL FEHLT"
                            }
                        }
                    }

                    override fun onDescriptorWrite(
                        gatt: BluetoothGatt,
                        descriptor: BluetoothGattDescriptor,
                        statusCode: Int
                    ) {
                        runOnUiThread {
                            status.text = if (
                                statusCode == BluetoothGatt.GATT_SUCCESS
                            ) {
                                "VERBUNDEN – WARTE AUF DATEN"
                            } else {
                                "NOTIFICATION-FEHLER: $statusCode"
                            }
                        }
                    }

                    override fun onCharacteristicChanged(
                        gatt: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic
                    ) {
                        val bytes = characteristic.value ?: return
                        displayReceivedData(bytes)
                    }

                    override fun onCharacteristicChanged(
                        gatt: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        value: ByteArray
                    ) {
                        displayReceivedData(value)
                    }
                },
                BluetoothDevice.TRANSPORT_LE
            )

        } catch (e: Exception) {
            status.text = "VERBINDUNGSFEHLER: ${e.message}"
        }
    }

    private fun enableNotifications(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic
    ) {
        try {
            val enabled =
                gatt.setCharacteristicNotification(characteristic, true)

            if (!enabled) {
                status.text = "NOTIFICATIONS NICHT AKTIVIERBAR"
                return
            }

            val descriptor = characteristic.getDescriptor(cccdUUID)

            if (descriptor == null) {
                status.text = "NOTIFICATION-DESCRIPTOR FEHLT"
                return
            }

            descriptor.value =
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE

            val started = gatt.writeDescriptor(descriptor)

            status.text = if (started) {
                "NOTIFICATIONS WERDEN AKTIVIERT"
            } else {
                "NOTIFICATION-START FEHLGESCHLAGEN"
            }

        } catch (e: Exception) {
            status.text = "NOTIFICATION-FEHLER: ${e.message}"
        }
    }

    private fun displayReceivedData(bytes: ByteArray) {
        val hex = bytes.joinToString(" ") {
            "%02X".format(it.toInt() and 0xFF)
        }

        runOnUiThread {
            dataView.text =
                "Empfangene Bytes:\n$hex\n\nAnzahl: ${bytes.size}"
            status.text = "DATEN VOM ROLLER EMPFANGEN"
        }
    }

    private fun addInfo(title: String, value: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(cardColor, 12)
        }

        val left = TextView(this).apply {
            text = title
            setTextColor(muted)
            textSize = 13f
        }

        val right = TextView(this).apply {
            text = value
            setTextColor(white)
            textSize = 12f
        }

        row.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(right)

        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(7)
        root.addView(row, params)
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(17), dp(17), dp(17))
            background = rounded(cardColor, 16)
        }
    }

    private fun label(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 11f
            letterSpacing = 0.12f
            setTextColor(muted)
            setPadding(0, dp(5), 0, dp(9))
        }
    }

    private fun addSpace(height: Int) {
        root.addView(
            View(this),
            LinearLayout.LayoutParams(1, dp(height))
        )
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == 100) {
            if (grantResults.isNotEmpty() &&
                grantResults.all {
                    it == PackageManager.PERMISSION_GRANTED
                }
            ) {
                startScan()
            } else {
                status.text = "BLUETOOTH-BERECHTIGUNG ABGELEHNT"
                scanInfo.text = "Bitte Bluetooth-Berechtigung erlauben."
            }
        }
    }

    override fun onDestroy() {
        stopScan()

        try {
            bluetoothGatt?.disconnect()
            bluetoothGatt?.close()
        } catch (_: Exception) {
        }

        bluetoothGatt = null
        super.onDestroy()
    }
}
