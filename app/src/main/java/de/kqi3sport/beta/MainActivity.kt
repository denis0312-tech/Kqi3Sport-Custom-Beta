
package de.kqi3sport.beta

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothManager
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

class MainActivity : Activity() {

    private val devices = linkedMapOf<String, BluetoothDevice>()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var deviceList: LinearLayout
    private lateinit var scanButton: Button

    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var scanning = false

    private val blue = Color.rgb(65, 145, 255)
    private val backgroundColor = Color.rgb(10, 15, 27)
    private val cardColor = Color.rgb(22, 30, 47)
    private val white = Color.WHITE
    private val muted = Color.rgb(145, 158, 180)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        scanner = manager.adapter?.bluetoothLeScanner

        buildInterface()
    }

    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(20))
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
            letterSpacing = 0.16f
            setTextColor(muted)
        }
        root.addView(subtitle)

        addSpace(28)

        val statusCard = card()
        statusCard.orientation = LinearLayout.VERTICAL

        statusCard.addView(label("ROLLER-STATUS"))

        status = TextView(this).apply {
            text = "NICHT VERBUNDEN"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
        }
        statusCard.addView(status)

        root.addView(statusCard)

        addSpace(18)

        scanButton = Button(this).apply {
            text = "BLUETOOTH SUCHEN"
            textSize = 14f
            setTextColor(white)
            background = rounded(blue, 14)
            setOnClickListener {
                if (scanning) stopScan() else requestPermissionsAndScan()
            }
        }

        root.addView(scanButton)

        addSpace(26)

        root.addView(label("GEFUNDENE GERÄTE"))

        deviceList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(deviceList)

        addSpace(22)

        root.addView(label("VERBINDUNGSDATEN"))

        addInfo("Bluetooth", "BLE-Suche")
        addInfo("Suchmodus", "Low Latency + Aggressive")
        addInfo("App-Version", "0.4 BETA")

        addSpace(24)

        val footer = TextView(this).apply {
            text = "KQi CUSTOM  •  BETA SOFTWARE"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(muted)
        }
        root.addView(footer)

        setContentView(scroll)
    }

    private fun requestPermissionsAndScan() {
        val permissions = if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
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
            val bluetoothManager =
                getSystemService(BLUETOOTH_SERVICE) as BluetoothManager

            val adapter = bluetoothManager.adapter

            if (adapter == null || !adapter.isEnabled) {
                status.text = "BLUETOOTH IST AUS"
                return
            }

            scanner = adapter.bluetoothLeScanner

            if (scanner == null) {
                status.text = "SCANNER NICHT VERFÜGBAR"
                return
            }

            devices.clear()
            deviceList.removeAllViews()

            status.text = "SUCHE NACH KQi3 SPORT ..."
            scanButton.text = "SUCHE LÄUFT ..."

            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
                .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
                .setNumOfMatches(ScanSettings.MATCH_NUM_MAX_ADVERTISEMENT)
                .setReportDelay(0)
                .build()

            scanCallback = object : ScanCallback() {

                override fun onScanResult(
                    callbackType: Int,
                    result: ScanResult
                ) {
                    try {
                        val device = result.device
                        devices[device.address] = device

                        runOnUiThread {
                            showDevices()
                            status.text =
                                "GERÄTE GEFUNDEN: ${devices.size}"
                        }
                    } catch (_: SecurityException) {
                        runOnUiThread {
                            status.text = "BERECHTIGUNG FEHLT"
                        }
                    }
                }

                override fun onBatchScanResults(
                    results: MutableList<ScanResult>
                ) {
                    for (result in results) {
                        try {
                            devices[result.device.address] = result.device
                        } catch (_: SecurityException) {
                        }
                    }

                    runOnUiThread {
                        showDevices()
                        status.text = "GERÄTE GEFUNDEN: ${devices.size}"
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    runOnUiThread {
                        status.text = "SUCHFEHLER: $errorCode"
                        scanning = false
                        scanButton.text = "ERNEUT SUCHEN"
                    }
                }
            }

            scanner?.startScan(
                emptyList<ScanFilter>(),
                settings,
                scanCallback
            )

            scanning = true

            handler.postDelayed({
                stopScan()
                if (devices.isEmpty()) {
                    status.text = "KEINE GERÄTE GEFUNDEN"
                }
            }, 20000)

        } catch (e: SecurityException) {
            status.text = "BLUETOOTH-BERECHTIGUNG FEHLT"
        } catch (e: Exception) {
            status.text = "FEHLER: ${e.message}"
        }
    }

    private fun stopScan() {
        try {
            scanCallback?.let { scanner?.stopScan(it) }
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

        devices.values.forEach { device ->
            val item = Button(this).apply {
                text = try {
                    val name = device.name ?: "Unbekanntes Gerät"
                    "$name\n${device.address}"
                } catch (_: SecurityException) {
                    "Bluetooth-Gerät"
                }

                textSize = 13f
                setTextColor(white)
                background = rounded(cardColor, 12)
                setOnClickListener {
                    connectDevice(device)
                }
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = dp(8)
            deviceList.addView(item, params)
        }
    }

    private fun connectDevice(device: BluetoothDevice) {
        stopScan()

        try {
            status.text = "VERBINDE ..."

            bluetoothGatt?.close()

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
                            if (newState == BluetoothProfile.STATE_CONNECTED) {
                                status.text = "VERBUNDEN – LESE DIENSTE ..."
                                try {
                                    gatt.discoverServices()
                                } catch (_: SecurityException) {
                                    status.text = "BERECHTIGUNG FEHLT"
                                }
                            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                                status.text = "VERBINDUNG GETRENNT"
                            }
                        }
                    }

                    override fun onServicesDiscovered(
                        gatt: BluetoothGatt,
                        statusCode: Int
                    ) {
                        runOnUiThread {
                            if (statusCode == BluetoothGatt.GATT_SUCCESS) {
                                status.text =
                                    "VERBUNDEN – ${gatt.services.size} DIENSTE GEFUNDEN"

                                deviceList.removeAllViews()

                                for (service in gatt.services) {
                                    val serviceText = TextView(this@MainActivity).apply {
                                        text = "SERVICE\n${service.uuid}"
                                        textSize = 12f
                                        setTextColor(blue)
                                        setPadding(0, dp(12), 0, dp(6))
                                    }
                                    deviceList.addView(serviceText)

                                    for (characteristic in service.characteristics) {
                                        val properties = characteristic.properties
                                        val types = mutableListOf<String>()

                                        if (properties and 2 != 0) types.add("READ")
                                        if (properties and 8 != 0) types.add("WRITE")
                                        if (properties and 16 != 0) types.add("NOTIFY")
                                        if (properties and 32 != 0) types.add("INDICATE")

                                        val charText = TextView(this@MainActivity).apply {
                                            text = "${characteristic.uuid}\n${types.joinToString(" • ")}"
                                            textSize = 11f
                                            setTextColor(white)
                                            setPadding(dp(8), dp(6), 0, dp(6))
                                        }

                                        deviceList.addView(charText)
                                    }
                                }
                            } else {
                                status.text = "DIENSTE KONNTEN NICHT GELESEN WERDEN"
                            }
                        }
                    }
                },
                BluetoothDevice.TRANSPORT_LE
            )

        } catch (e: SecurityException) {
            status.text = "BLUETOOTH-BERECHTIGUNG FEHLT"
        } catch (e: Exception) {
            status.text = "VERBINDUNGSFEHLER: ${e.message}"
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
            textSize = 13f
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
        root.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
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
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == 100) {
            if (grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                startScan()
            } else {
                status.text = "BLUETOOTH-BERECHTIGUNG ABGELEHNT"
            }
        }
    }

    override fun onDestroy() {
        stopScan()
        bluetoothGatt?.close()
        bluetoothGatt = null
        super.onDestroy()
    }
}
