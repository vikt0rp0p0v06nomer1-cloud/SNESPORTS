package com.rocknrollracing.mobile

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val pickRom = 101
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
            setPadding(28, 20, 28, 20)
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
            setPadding(0, 16, 0, 20)
        }
        fun action(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { onClick() }
        }
        root.addView(title)
        root.addView(status)
        root.addView(action("ВЫБРАТЬ ROM") { chooseRom() })
        root.addView(action(if (players == 1) "РЕЖИМ: 1 ИГРОК" else "РЕЖИМ: 2 ИГРОКА") {
            players = if (players == 1) 2 else 1
            getSharedPreferences("rnr", MODE_PRIVATE).edit().putInt("players", players).apply()
            showLauncher()
        })
        root.addView(action("НАСТРОИТЬ УПРАВЛЕНИЕ") {
            startActivity(Intent(this, ControlsEditorActivity::class.java))
        })
        root.addView(action("ИГРАТЬ") {
            val uri = romUri
            if (uri == null) {
                Toast.makeText(this, "Сначала выбери ROM Rock ’N Roll Racing", Toast.LENGTH_LONG).show()
            } else {
                startActivity(Intent(this, EmulatorActivity::class.java).putExtra("rom_uri", uri.toString()))
            }
        })
        setContentView(root)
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
