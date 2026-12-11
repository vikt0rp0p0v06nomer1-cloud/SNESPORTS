package com.rocknrollracing.mobile

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog

class MainActivity : Activity() {
    private val pickRom = 101
    private val requestBt = 202
    private var romUri: Uri? = null
    private var players = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        val prefs = getSharedPreferences("rnr", MODE_PRIVATE)
        romUri = prefs.getString("rom_uri", null)?.let(Uri::parse)
        players = prefs.getInt("players", 1)
        showLauncher()
    }

    private fun showLauncher() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 16, 28, 16)
            setBackgroundColor(0xff101719.toInt())
        }
        val title = TextView(this).apply {
            text = "ROCK ’N ROLL RACING"
            textSize = 28f
            setTextColor(0xffffc247.toInt())
            gravity = Gravity.CENTER
        }
        val status = TextView(this).apply {
            text = if (romUri == null) "SNES ROM NOT SELECTED" else "ROM READY"
            textSize = 14f
            setTextColor(0xffb8c8c5.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 12)
        }
        fun action(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { onClick() }
        }
        root.addView(title)
        root.addView(status)
        root.addView(action("ВЫБРАТЬ ROM") { chooseRom() })
        root.addView(action(if (players == 1) "ЛОКАЛЬНО: 1 ИГРОК" else "ЛОКАЛЬНО: 2 ИГРОКА") {
            players = if (players == 1) 2 else 1
            getSharedPreferences("rnr", MODE_PRIVATE).edit().putInt("players", players).apply()
            showLauncher()
        })
        root.addView(action("ИГРА ПО WI-FI") { showWifiOptions() })
        root.addView(action("ИГРА ПО BLUETOOTH") { showBluetoothOptions() })
        root.addView(action("НАСТРОИТЬ УПРАВЛЕНИЕ") {
            startActivity(Intent(this, ControlsEditorActivity::class.java))
        })
        root.addView(action("ИГРАТЬ") { launchGame(null, null) })
        setContentView(root)
    }

    private fun showWifiOptions() {
        AlertDialog.Builder(this).setTitle("Игра по Wi-Fi")
            .setItems(arrayOf("Создать матч", "Подключиться по IP")) { _, which ->
                if (which == 0) {
                    val ip = localWifiIp()
                    AlertDialog.Builder(this).setTitle("Создание Wi-Fi матча")
                        .setMessage("Сообщи сопернику IP-адрес: $ip\nОба устройства должны быть в одной Wi-Fi сети и использовать одинаковый ROM.")
                        .setPositiveButton("Запустить") { _, _ -> launchGame("host", null) }
                        .setNegativeButton("Отмена", null).show()
                } else askHostAddress()
            }.setNegativeButton("Отмена", null).show()
    }

    @Suppress("DEPRECATION")
    private fun localWifiIp(): String {
        val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val raw = wifi.connectionInfo.ipAddress
        return if (raw == 0) "IP не определён" else
            listOf(raw and 255, raw shr 8 and 255, raw shr 16 and 255, raw shr 24 and 255).joinToString(".")
    }

    private fun askHostAddress() {
        val input = EditText(this).apply {
            hint = "IP ведущего, например 192.168.1.10"
            setSingleLine(true)
        }
        AlertDialog.Builder(this).setTitle("Подключиться к матчу").setView(input)
            .setPositiveButton("Подключить") { _, _ ->
                val ip = input.text.toString().trim()
                if (ip.isBlank()) Toast.makeText(this, "Введи IP ведущего", Toast.LENGTH_SHORT).show()
                else launchGame("client", ip)
            }.setNegativeButton("Отмена", null).show()
    }

    private fun showBluetoothOptions() {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null) {
            Toast.makeText(this, "На устройстве нет Bluetooth", Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), requestBt)
            return
        }
        AlertDialog.Builder(this).setTitle("Игра по Bluetooth")
            .setItems(arrayOf("Создать матч", "Подключиться к сопряжённому устройству")) { _, which ->
                if (which == 0) {
                    val name = try { adapter.name ?: "Android" } catch (_: SecurityException) { "Android" }
                    AlertDialog.Builder(this).setTitle("Bluetooth-сервер")
                        .setMessage("Устройство: $name\nСначала сопряги телефоны в системных настройках Bluetooth.")
                        .setPositiveButton("Запустить") { _, _ -> launchGame("bt_host", null) }
                        .setNegativeButton("Отмена", null).show()
                } else {
                    val paired = try { adapter.bondedDevices.toList() } catch (_: SecurityException) { emptyList() }
                    if (paired.isEmpty()) {
                        Toast.makeText(this, "Сначала сопряги второй телефон в настройках Bluetooth", Toast.LENGTH_LONG).show()
                    } else {
                        val labels = paired.map { "${it.name ?: "Устройство"} • ${it.address}" }.toTypedArray()
                        AlertDialog.Builder(this).setTitle("Выбери сопряжённое устройство")
                            .setItems(labels) { _, index -> launchGame("bt_client", paired[index].address) }
                            .setNegativeButton("Отмена", null).show()
                    }
                }
            }.setNegativeButton("Отмена", null).show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestBt) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) showBluetoothOptions()
            else Toast.makeText(this, "Для Bluetooth нужен доступ к подключённым устройствам", Toast.LENGTH_LONG).show()
        }
    }

    private fun launchGame(role: String?, address: String?) {
        val uri = romUri
        if (uri == null) {
            Toast.makeText(this, "Сначала выбери свой ROM Rock ’N Roll Racing", Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(this, EmulatorActivity::class.java).putExtra("rom_uri", uri.toString())
        if (role != null) intent.putExtra("net_role", role)
        if (address != null) {
            if (role == "bt_client") intent.putExtra("bt_address", address)
            else intent.putExtra("host_ip", address)
        }
        startActivity(intent)
    }

    private fun chooseRom() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/octet-stream", "application/x-snes-rom"))
        }
        startActivityForResult(intent, pickRom)
    }

    @Deprecated("Deprecated by Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickRom && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            romUri = uri
            getSharedPreferences("rnr", MODE_PRIVATE).edit().putString("rom_uri", uri.toString()).apply()
            showLauncher()
        }
    }
}
