package com.heartguard.app

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var deviceList: TextView
    private var scanning = false
    private val found = linkedMapOf<String, String>()

    private val scannerCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val name = try {
                result.device.name ?: "دستگاه بی‌نام"
            } catch (_: SecurityException) { "دستگاه بلوتوث" }
            val address = result.device.address ?: "آدرس نامشخص"
            found[address] = "$name  •  $address  •  RSSI ${result.rssi}"
            runOnUiThread { deviceList.text = found.values.joinToString("\n") }
        }
        override fun onScanFailed(errorCode: Int) {
            runOnUiThread {
                status.text = "اسکن ناموفق بود (کد $errorCode)"
                scanning = false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 44, 36, 36)
            setBackgroundColor(0xFF101010.toInt())
        }
        fun label(text: String, size: Float, color: Int = 0xFFFFFFFF.toInt()) =
            TextView(this).apply { this.text = text; textSize = size; setTextColor(color); setPadding(0, 12, 0, 12) }

        root.addView(label("HEART GUARD", 28f, 0xFFE53935.toInt()))
        root.addView(label("نمونه اولیه • پایش کمکی، نه ابزار پزشکی", 14f, 0xFFBBBBBB.toInt()))
        status = label("وضعیت: هنوز به ساعت متصل نشده", 17f)
        root.addView(status)
        val scan = Button(this).apply {
            text = "جست‌وجوی ساعت‌های بلوتوثی"
            setOnClickListener { requestAndScan() }
        }
        root.addView(scan)
        root.addView(label("دستگاه‌های پیدا شده:", 17f))
        deviceList = label("هنوز دستگاهی پیدا نشده است.", 14f, 0xFFDDDDDD.toInt())
        root.addView(deviceList)
        root.addView(label(
            "محدودیت مهم: پیدا شدن ساعت به معنی دریافت ضربان قلب نیست. " +
            "پروتکل داده‌های Haylou LS02 هنوز باید مهندسی معکوس و آزمایش شود. " +
            "این نسخه سکته را تشخیص نمی‌دهد و هشدار پزشکی قابل اتکا صادر نمی‌کند.",
            14f, 0xFFFFCC80.toInt()
        ))
        val sms = Button(this).apply {
            text = "آزمایش پیام به والدین (با تأیید خودم)"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("smsto:")
                    putExtra("sms_body", "پیام آزمایشی HEART GUARD. این پیام هشدار پزشکی نیست.")
                }
                try { startActivity(intent) }
                catch (_: Exception) { Toast.makeText(this@MainActivity, "برنامه پیامک در دسترس نیست", Toast.LENGTH_LONG).show() }
            }
        }
        root.addView(sms)
        setContentView(root)
    }

    private fun requestAndScan() {
        val permissions = if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 100)
            return
        }
        startScan()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            startScan()
        } else {
            status.text = "برای اسکن بلوتوث، مجوزهای لازم داده نشد."
        }
    }

    private fun startScan() {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = manager.adapter
        if (adapter == null || !adapter.isEnabled) {
            status.text = "بلوتوث گوشی خاموش است."
            return
        }
        try {
            val scanner = adapter.bluetoothLeScanner
            if (scanner == null) {
                status.text = "اسکنر BLE در دسترس نیست."
                return
            }
            found.clear()
            deviceList.text = "در حال جست‌وجو..."
            status.text = "در حال جست‌وجوی دستگاه‌های BLE برای ۱۲ ثانیه..."
            scanning = true
            scanner.startScan(scannerCallback)
            window.decorView.postDelayed({
                try { if (scanning) scanner.stopScan(scannerCallback) } catch (_: SecurityException) {}
                scanning = false
                status.text = "پایان جست‌وجو. دستگاه پیدا شده: ${found.size}"
                if (found.isEmpty()) deviceList.text = "دستگاهی پیدا نشد. ساعت را نزدیک گوشی و بلوتوث را روشن کن."
            }, 12000)
        } catch (_: SecurityException) {
            status.text = "مجوز بلوتوث کافی نیست."
        }
    }
}
