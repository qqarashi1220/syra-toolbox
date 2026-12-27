package com.syra.catcursor

import android.Manifest
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.sqrt

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var playground: CatPlaygroundView
    private lateinit var btnFloating: Button
    private lateinit var btnWallpaper: Button
    private lateinit var coatContainer: LinearLayout
    private lateinit var sizeContainer: LinearLayout
    private lateinit var swSound: SwitchCompat
    private lateinit var swShake: SwitchCompat
    private lateinit var swRoam: SwitchCompat
    private lateinit var swTouchThrough: SwitchCompat
    private lateinit var swAutoNap: SwitchCompat
    private lateinit var btnBones: Button

    private lateinit var audio: CatAudio
    private var config = CatConfig()
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var shakeCount = 0
    private var lastSpikeMs = 0L
    private var lastDizzyMs = 0L

    private val sizePresets = listOf(
        0.80f to "小",
        1.00f to "标准",
        1.25f to "大",
        1.60f to "超大",
        2.05f to "特大"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        audio = CatAudio(this)
        config = CatPrefs.load(this)

        playground = findViewById(R.id.cat_playground)
        btnFloating = findViewById(R.id.btn_toggle_floating)
        btnWallpaper = findViewById(R.id.btn_set_wallpaper)
        coatContainer = findViewById(R.id.coat_container)
        sizeContainer = findViewById(R.id.size_container)
        swSound = findViewById(R.id.sw_sound)
        swShake = findViewById(R.id.sw_shake)
        swRoam = findViewById(R.id.sw_roam)
        swTouchThrough = findViewById(R.id.sw_touch_through)
        swAutoNap = findViewById(R.id.sw_auto_nap)
        btnBones = findViewById(R.id.btn_act_bones)

        playground.config = config
        playground.onSound = { ev -> audio.play(ev, config.soundEnabled) }

        setupActionButtons()
        buildCoatButtons()
        buildSizeButtons()
        setupSwitches()

        btnFloating.setOnClickListener { toggleFloatingPet() }
        btnWallpaper.setOnClickListener { openLiveWallpaperPicker() }

        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        requestNotificationPermissionIfNeeded()
        refreshFloatingButtonState()
    }

    override fun onResume() {
        super.onResume()
        refreshFloatingButtonState()
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }

    override fun onDestroy() {
        audio.release()
        super.onDestroy()
    }

    private fun setupActionButtons() {
        findViewById<Button>(R.id.btn_act_swat).setOnClickListener {
            playground.cat.onTap(playground.cat.x + 48f, playground.cat.y + 18f, 0)
        }
        findViewById<Button>(R.id.btn_act_purr).setOnClickListener {
            playground.cat.triggerPurrTurn(true)
        }
        findViewById<Button>(R.id.btn_act_roll).setOnClickListener {
            playground.cat.triggerScrollRoll(22f)
        }
        findViewById<Button>(R.id.btn_act_dizzy).setOnClickListener {
            playground.cat.triggerDizzyDemo()
        }
        findViewById<Button>(R.id.btn_act_nap).setOnClickListener {
            playground.cat.triggerNap()
        }
        findViewById<Button>(R.id.btn_act_meow).setOnClickListener {
            playground.cat.triggerMeow()
        }
        btnBones.setOnClickListener {
            config.showBones = !config.showBones
            saveAndSync()
            updateBonesButtonStyle()
        }
        updateBonesButtonStyle()
    }

    private fun updateBonesButtonStyle() {
        btnBones.text = if (config.showBones) "🦴 骨骼:开" else "🦴 3D骨骼"
        val bg = GradientDrawable().apply {
            cornerRadius = 999f
            setColor(if (config.showBones) Color.rgb(43, 232, 242) else Color.rgb(22, 32, 54))
            setStroke(3, Color.rgb(43, 232, 242))
        }
        btnBones.background = bg
        btnBones.setTextColor(if (config.showBones) Color.rgb(8, 14, 26) else Color.rgb(43, 232, 242))
    }

    private fun buildCoatButtons() {
        coatContainer.removeAllViews()
        val dp = resources.displayMetrics.density
        for (pal in CatPalette.all()) {
            val active = (pal.id == config.coat)
            val tv = TextView(this).apply {
                text = pal.shortLabel
                textSize = 13f
                paint.isFakeBoldText = true
                gravity = Gravity.CENTER
                setPadding((14 * dp).toInt(), (9 * dp).toInt(), (14 * dp).toInt(), (9 * dp).toInt())
                setTextColor(if (active) Color.rgb(14, 20, 32) else Color.rgb(226, 234, 248))
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(if (active) Color.rgb(255, 225, 77) else Color.rgb(22, 32, 54))
                    setStroke((1.5f * dp).toInt(), if (active) Color.rgb(255, 225, 77) else Color.argb(90, 43, 232, 242))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = (8 * dp).toInt() }
                setOnClickListener {
                    config.coat = pal.id
                    saveAndSync()
                    playground.cat.triggerCoatSwitchReaction()
                    buildCoatButtons()
                }
            }
            coatContainer.addView(tv)
        }
    }

    private fun buildSizeButtons() {
        sizeContainer.removeAllViews()
        val dp = resources.displayMetrics.density
        for ((sc, label) in sizePresets) {
            val active = abs(config.scale - sc) < 0.12f
            val tv = TextView(this).apply {
                text = label
                textSize = 13f
                paint.isFakeBoldText = true
                gravity = Gravity.CENTER
                setPadding((10 * dp).toInt(), (9 * dp).toInt(), (10 * dp).toInt(), (9 * dp).toInt())
                setTextColor(if (active) Color.rgb(10, 16, 28) else Color.rgb(214, 224, 240))
                background = GradientDrawable().apply {
                    cornerRadius = 14f * dp
                    setColor(if (active) Color.rgb(43, 232, 242) else Color.rgb(22, 32, 54))
                    setStroke((1.5f * dp).toInt(), if (active) Color.rgb(43, 232, 242) else Color.argb(60, 255, 255, 255))
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = (6 * dp).toInt()
                }
                setOnClickListener {
                    config.scale = sc
                    saveAndSync()
                    buildSizeButtons()
                }
            }
            sizeContainer.addView(tv)
        }
    }

    private fun setupSwitches() {
        swSound.isChecked = config.soundEnabled
        swShake.isChecked = config.shakeDizzy
        swRoam.isChecked = config.autoRoam
        swTouchThrough.isChecked = config.touchThrough
        swAutoNap.isChecked = config.autoNap

        swSound.setOnCheckedChangeListener { _, v -> config.soundEnabled = v; saveAndSync() }
        swShake.setOnCheckedChangeListener { _, v -> config.shakeDizzy = v; saveAndSync() }
        swRoam.setOnCheckedChangeListener { _, v -> config.autoRoam = v; saveAndSync() }
        swTouchThrough.setOnCheckedChangeListener { _, v ->
            config.touchThrough = v
            saveAndSync()
            if (v) Toast.makeText(this, "已开启完全穿透：小猫不挡任何游戏/打字点击", Toast.LENGTH_SHORT).show()
        }
        swAutoNap.setOnCheckedChangeListener { _, v -> config.autoNap = v; saveAndSync() }
    }

    private fun saveAndSync() {
        CatPrefs.save(this, config)
        playground.config = config.copy()
    }

    private fun toggleFloatingPet() {
        if (FloatingCatService.isRunning) {
            stopService(Intent(this, FloatingCatService::class.java))
            btnFloating.postDelayed({ refreshFloatingButtonState() }, 200L)
            Toast.makeText(this, "已关闭桌面悬浮胖猫", Toast.LENGTH_SHORT).show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "请开启「显示在其他应用上层」悬浮窗权限，返回即可召唤 3D 胖猫 🐾", Toast.LENGTH_LONG).show()
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
            return
        }

        val svcIntent = Intent(this, FloatingCatService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(svcIntent)
        } else {
            startService(svcIntent)
        }
        btnFloating.postDelayed({ refreshFloatingButtonState() }, 250L)
        Toast.makeText(this, "🐾 3D 胖猫已召唤到桌面！现在切回主页或微信都能看到它", Toast.LENGTH_LONG).show()
    }

    private fun refreshFloatingButtonState() {
        if (FloatingCatService.isRunning) {
            btnFloating.text = "⏸ 关闭全局桌面悬浮胖猫（运行中）"
            btnFloating.setBackgroundResource(R.drawable.bg_btn_stop)
            btnFloating.setTextColor(Color.WHITE)
        } else {
            btnFloating.text = "🐾 开启全局桌面悬浮胖猫"
            btnFloating.setBackgroundResource(R.drawable.bg_btn_gold)
            btnFloating.setTextColor(Color.rgb(16, 22, 34))
        }
    }

    private fun openLiveWallpaperPicker() {
        try {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(this@MainActivity, CatWallpaperService::class.java)
                )
            }
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                Toast.makeText(this, "当前系统不支持直接跳转动态壁纸选择器", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!config.shakeDizzy) return
        val ax = event.values[0]; val ay = event.values[1]; val az = event.values[2]
        val linearG = abs(sqrt(ax * ax + ay * ay + az * az) - SensorManager.GRAVITY_EARTH)
        if (linearG > 11.5f) {
            val now = SystemClock.uptimeMillis()
            if (now - lastDizzyMs < 3500L) return
            if (now - lastSpikeMs < 650L) shakeCount++ else shakeCount = 1
            lastSpikeMs = now
            if (shakeCount >= 2) {
                shakeCount = 0
                lastDizzyMs = now
                playground.cat.triggerDizzyDemo()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
