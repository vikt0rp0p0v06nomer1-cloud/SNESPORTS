package com.rocknrollracing.mobile

import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import android.util.Log
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import java.io.File
import java.util.zip.ZipFile

class EmulatorActivity : AppCompatActivity() {
    private lateinit var retroView: GLRetroView
    private val touchViews = mutableListOf<TouchControlsView>()
    private var lan: LanNetplay? = null
    private var bluetooth: BluetoothNetplay? = null
    private var localPort = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        val uri = intent.data ?: intent.getStringExtra("rom_uri")?.let(Uri::parse)
        if (uri == null) {
            Toast.makeText(this, "Сначала выбери ROM", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val romFile = try {
            copyRomToPrivateStorage(uri)
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось открыть ROM: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val saveDir = File(filesDir, "saves").apply { mkdirs() }
        // LibretroDroid uses dlopen(). Android may keep JNI libraries inside
        // the APK instead of extracting them, so resolve/extract the ABI copy.
        val coreFile = try {
            resolveSnes9xCore()
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось подготовить ядро Snes9x: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val data = GLRetroViewData(this).apply {
            coreFilePath = coreFile.absolutePath
            gameFilePath = romFile.absolutePath
            systemDirectory = filesDir.absolutePath
            savesDirectory = saveDir.absolutePath
            // Use the safest built-in shader for first launch on mobile GPUs.
            shader = ShaderConfig.Default
            rumbleEventsEnabled = true
            preferLowLatencyAudio = true
            skipDuplicateFrames = true
        }
        try {
            retroView = GLRetroView(this, data).apply {
                setResizeMode(com.swordfish.libretrodroid.AspectRatioGLSurfaceView.RESIZE_MODE_FILL)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось запустить эмулятор: ${e.javaClass.simpleName}: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val root = FrameLayout(this)
        root.addView(retroView, FrameLayout.LayoutParams(-1, -1))
        val role = intent.getStringExtra("net_role")
        if (role == "client" || role == "bt_client") localPort = 1

        if (role == "host" || role == "client") {
            lan = LanNetplay(role == "host", intent.getStringExtra("host_ip"), ::applyRemoteInput) {
                Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
            }.also { it.start() }
        }
        if (role == "bt_host" || role == "bt_client") {
            bluetooth = BluetoothNetplay(role == "bt_host", intent.getStringExtra("bt_address"), ::applyRemoteInput) {
                Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
            }.also { it.start() }
        }

        val localTwoPlayer = getSharedPreferences("rnr", MODE_PRIVATE).getInt("players", 1) == 2
        val networkGame = role == "host" || role == "client" || role == "bt_host" || role == "bt_client"
        if (networkGame || localTwoPlayer) {
            val half = resources.displayMetrics.widthPixels / 2
            val left = TouchControlsView(this, 0, ::sendRetroButton)
            val right = TouchControlsView(this, 1, ::sendRetroButton)
            root.addView(left, FrameLayout.LayoutParams(half, -1, Gravity.START))
            root.addView(right, FrameLayout.LayoutParams(half, -1, Gravity.END))
            touchViews.add(left)
            touchViews.add(right)
        } else {
            val controls = TouchControlsView(this, 0, ::sendRetroButton)
            root.addView(controls, FrameLayout.LayoutParams(-1, -1))
            touchViews.add(controls)
        }
        setContentView(root)
        // Attach the GL surface before initializing the native frontend.
        lifecycle.addObserver(retroView)
        lifecycleScope.launch {
            retroView.getGLRetroErrors().collect { code ->
                val message = when (code) {
                    GLRetroView.ERROR_LOAD_LIBRARY -> "Не удалось загрузить ядро Snes9x. Проверь ABI и файл ядра."
                    GLRetroView.ERROR_LOAD_GAME -> "Ядро запустилось, но не смогло загрузить ROM. Проверь файл ROM."
                    GLRetroView.ERROR_GL_NOT_COMPATIBLE -> "Видеодрайвер не поддерживает нужный режим OpenGL ES."
                    GLRetroView.ERROR_SERIALIZATION -> "Ошибка подсистемы сохранений."
                    GLRetroView.ERROR_CHEAT -> "Ошибка подсистемы читов."
                    else -> "Ошибка эмулятора (код $code)."
                }
                Log.e("RNR-Emulator", message)
                Toast.makeText(this@EmulatorActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }


    private fun resolveSnes9xCore(): File {
        val fileName = "libsnes9x_libretro_android.so"
        val installed = File(applicationInfo.nativeLibraryDir, fileName)
        if (installed.isFile && installed.canRead() && installed.length() > 0L) return installed

        val coreDir = File(filesDir, "cores").apply { mkdirs() }
        val target = File(coreDir, fileName)
        val apk = File(applicationInfo.sourceDir)
        ZipFile(apk).use { zip ->
            val entry = Build.SUPPORTED_ABIS.asSequence()
                .map { "lib/$it/$fileName" }
                .mapNotNull { path -> zip.getEntry(path) }
                .firstOrNull()
                ?: throw IllegalStateException("В APK отсутствует $fileName для ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
            zip.getInputStream(entry).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
        check(target.isFile && target.length() > 0L) { "Файл ядра пустой или не скопирован" }
        target.setReadable(true, true)
        return target
    }

    private fun sendRetroButton(port: Int, retroId: Int, pressed: Boolean) {
        if (bluetooth != null) {
            if (port != localPort) return
            bluetooth?.send(retroId, pressed)
            applyRemoteInput(localPort, retroId, pressed)
        } else if (lan != null) {
            if (port != localPort) return
            lan?.send(retroId, pressed)
            applyRemoteInput(localPort, retroId, pressed)
        } else {
            applyRemoteInput(port, retroId, pressed)
        }
    }

    private fun applyRemoteInput(port: Int, retroId: Int, pressed: Boolean) {
        val key = when (retroId) {
            0 -> KeyEvent.KEYCODE_BUTTON_A
            8 -> KeyEvent.KEYCODE_BUTTON_B
            9 -> KeyEvent.KEYCODE_BUTTON_Y
            3 -> KeyEvent.KEYCODE_BUTTON_START
            4 -> KeyEvent.KEYCODE_DPAD_UP
            5 -> KeyEvent.KEYCODE_DPAD_DOWN
            6 -> KeyEvent.KEYCODE_DPAD_LEFT
            7 -> KeyEvent.KEYCODE_DPAD_RIGHT
            10 -> KeyEvent.KEYCODE_BUTTON_L1
            11 -> KeyEvent.KEYCODE_BUTTON_R1
            else -> return
        }
        retroView.sendKeyEvent(if (pressed) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, key, port)
    }

    private fun copyRomToPrivateStorage(uri: Uri): File {
        val dir = File(filesDir, "roms").apply { mkdirs() }
        val name = (uri.lastPathSegment ?: "game.sfc").substringAfterLast('/').substringAfterLast(':')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(
            dir,
            if (name.endsWith(".sfc", true) || name.endsWith(".smc", true)) name else "rock-n-roll-racing.sfc"
        )
        contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Файл недоступен" }
            target.outputStream().use { output -> input.copyTo(output) }
        }
        require(target.length() > 0L) { "ROM пустой" }
        return target
    }

    override fun onPause() {
        touchViews.forEach { it.releaseAll() }
        lan?.close()
        lan = null
        bluetooth?.close()
        bluetooth = null
        super.onPause()
    }

    @Deprecated("Use the in-game pause menu")
    override fun onBackPressed() {
        AlertDialog.Builder(this).setTitle("Пауза")
            .setItems(arrayOf("Продолжить", "Выйти в меню")) { _, which ->
                if (which == 1) finish()
            }.show()
    }
}
