
package de.kqi3sport.beta

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import android.view.Gravity

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var resultsList: LinearLayout
    private lateinit var scanButton: Button

    private var scanner: BluetoothLeScanner? = null
    private var callback: ScanCallback? = null
    private var scanning = false

    private val devices = linkedMapOf<String, String>()
    private val handler = Handler(Looper.getMainLooper())

    private val stopRunnable = Runnable {
        stopScan("Suche beendet.")
    }

    private val blue = Color.rgb(52, 140, 255)
    private val dark = Color.rgb(12, 17, 27)
    private val panel = Color.rgb(27, 36, 51)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = dark
        window.navigationBarColor = dark

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 30, 22, 25)
            setBackgroundColor(dark)
        }

        root.addView(text("NIU", 18, blue))
        root.addView(text("KQi3 SPORT", 28, Color.WHITE))
        root.addView(text("BLUETOOTH CONTROL", 12, Color.LTGRAY))

        root.addView(space(25))

        statusText = text("Nicht verbunden", 16, Color.YELLOW)
        root.addView(statusText)

        root.addView(space(15))

        scanButton = Button(this).apply {
            text = "Bluetooth-Geräte suchen"
            isAllCaps = false
            setOnClickListener {
                startScan()
            }
        }

        root.addView(scanButton)

        root.addView(space(25))
        root.addView(text("GEFUNDENE GERÄTE", 14, Color.WHITE))

        root.addView(space(10))

        resultsList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(resultsList)

        root.addView(space(20))
        root.addView(
            text(
                "Hinweis: Der Roller muss eingeschaltet und in Reichweite sein.",
                12,
                Color.LTGRAY
            )
        )

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun text(
        value: String,
        size: Int,
        color: Int
    ) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        setPadding(0, 7, 0, 7)
    }

    private fun space(height: Int) =
        TextView(this).apply {
            this.height = height
        }

    private fun hasBluetoothPermissions(): Boolean {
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
            statusText.text =
                "Diese Beta ist zunächst für Android 12+ eingerichtet."
            return
        }

        if (!hasBluetoothPermissions()) {
            requestPermissions(
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                ),
                100
            )
            return
        }

        try {
            val manager =
                getSystemService(BLUETOOTH_SERVICE) as BluetoothManager

            val adapter = manager.adapter

            if (adapter == null || !adapter.isEnabled) {
                statusText.text =
                    "Bitte Bluetooth am Handy einschalten."
                return
            }

            scanner = adapter.bluetoothLeScanner

            if (scanner == null) {
                statusText.text =
                    "Bluetooth-Suche nicht verfügbar."
                return
            }

            devices.clear()
            resultsList.removeAllViews()

            statusText.text = "Suche läuft ..."

            callback = object : ScanCallback() {

                override fun onScanResult(
                    callbackType: Int,
                    result: ScanResult
                ) {
                    runOnUiThread {
                        try {
                            val device = result.device
                            val address = device.address

                            val name =
                                device.name
                                    ?: result.scanRecord?.deviceName
                                    ?: "Unbekanntes BLE-Gerät"

                            devices[address] =
                                "$name\n$address\nSignal: ${result.rssi} dBm"

                            showDevices()

                        } catch (e: SecurityException) {
                            statusText.text =
                                "Bluetooth-Berechtigung fehlt."
                        }
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    runOnUiThread {
                        statusText.text =
                            "Bluetooth-Suche fehlgeschlagen: $errorCode"
                        scanning = false
                    }
                }
            }

            scanner?.startScan(callback)
            scanning = true

            scanButton.text = "Suche läuft ..."
            handler.removeCallbacks(stopRunnable)
            handler.postDelayed(stopRunnable, 12000)

        } catch (e: SecurityException) {
            statusText.text =
                "Bluetooth-Berechtigung fehlt."
        } catch (e: Exception) {
            statusText.text =
                "Fehler: ${e.message ?: "Unbekannt"}"
        }
    }

    private fun showDevices() {
        resultsList.removeAllViews()

        for ((_, info) in devices) {
            val item = TextView(this).apply {
                text = info
                textSize = 14f
                setTextColor(Color.WHITE)
                setPadding(15, 15, 15, 15)
                setBackgroundColor(panel)
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = 10

            resultsList.addView(item, params)
        }
    }

    private fun stopScan(message: String) {
        try {
            callback?.let {
                scanner?.stopScan(it)
            }
        } catch (_: SecurityException) {
        }

        scanning = false
        statusText.text = message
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

        if (requestCode == 100) {
            if (grantResults.isNotEmpty() &&
                grantResults.all {
                    it == PackageManager.PERMISSION_GRANTED
                }
            ) {
                startScan()
            } else {
                statusText.text =
                    "Bluetooth-Zugriff wurde nicht erlaubt."
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(stopRunnable)
        if (scanning) {
            stopScan("App geschlossen.")
        }
        super.onDestroy()
    }
}
