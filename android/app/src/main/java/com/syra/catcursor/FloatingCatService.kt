package com.syra.catcursor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * GLOBAL FLOATING 3D CHUBBY CAT DESKTOP PET SERVICE.
 * - Renders our exact 3D SDF chubby cat over Home Screen, WeChat, Douyin, etc.
 * - Window tightly wraps ONLY the cat -> zero blocking of outside screen taps!
 * - Supports Tap-to-Swat, Double-Tap-to-Roll, Rub-to-Purr, Drag-Anywhere,
 *   Autonomous Roaming, Accelerometer Shake-to-Dizzy (摇一摇四脚朝天晕倒!),
 *   and optional Full Click-Through Pass-Through mode!
 */
class FloatingCatService : Service(), SensorEventListener {

    companion object {
        const val ACTION_STOP = "com.syra.catcursor.ACTION_STOP_FLOATING"
        const val ACTION_DIZZY = "com.syra.catcursor.ACTION_TRIGGER_DIZZY"
        private const val CHANNEL_ID = "syra_floating_cat_ch"
        private const val NOTIF_ID = 3011

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private lateinit var wm: WindowManager
    private lateinit var overlayView: FloatingCatView
    private lateinit var layoutParams: WindowManager.LayoutParams
    private lateinit var audio: CatAudio
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private var config = CatConfig()
    private val cat = CatState(0f, 0f)
    private val renderer = SdfCatRenderer(132)
    private val handler = Handler(Looper.getMainLooper())
    private var lastFrameMs = 0L

    // Screen bounds & autonomous roam state
    private var screenW = 1080
    private var screenH = 2340
    private var winSizePx = 360
    private var winX = 400f
    private var winY = 900f
    private var roamActive = false
    private var roamGoalX = 400f
    private var roamGoalY = 900f
    private var nextRoamIn = 7.5f

    // Shake-to-dizzy detector
    private var shakeCount = 0
    private var lastShakeSpikeMs = 0L
    private var lastDizzyTriggerMs = 0L

    private var isDragging = false

    private val configReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            reloadConfig()
        }
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.010f, 0.045f)
            lastFrameMs = now

            var extSpeed = 0f
            if (!isDragging && cat.dizzyTimer <= 0f && cat.state != CatBehaviorState.SWAT &&
                cat.state != CatBehaviorState.PURR_TURN && cat.state != CatBehaviorState.SCROLL_ROLL &&
                cat.state != CatBehaviorState.STRETCH
            ) {
                if (config.autoRoam) {
                    if (roamActive) {
                        val dx = roamGoalX - winX
                        val dy = roamGoalY - winY
                        val dist = sqrt(dx * dx + dy * dy)
                        if (dist < 14f) {
                            roamActive = false
                            nextRoamIn = 7.0f + Random.nextFloat() * 9.0f
                            extSpeed = 0f
                        } else {
                            val moveSpd = (145f * resources.displayMetrics.density / 2.6f).coerceIn(110f, 240f)
                            val step = min(dist, moveSpd * dt)
                            winX += (dx / dist) * step
                            winY += (dy / dist) * step
                            cat.targetYaw = atan2(dy, dx)
                            extSpeed = moveSpd
                            applyWindowPosition()
                        }
                    } else {
                        nextRoamIn -= dt
                        if (nextRoamIn <= 0f) {
                            pickNextRoamGoal()
                        }
                    }
                } else {
                    roamActive = false
                }
            }

            if (isDragging) {
                extSpeed = 120f
            }

            val lookTargetX = if (roamActive) (roamGoalX - winX) else 42f
            val lookTargetY = if (roamActive) (roamGoalY - winY) else 18f
            cat.update(dt, lookTargetX, lookTargetY, config, 40f, externalSpeed = extSpeed)
            overlayView.invalidate()

            val delayMs = if (cat.state == CatBehaviorState.NAP && cat.particles.isEmpty()) 33L else 22L
            handler.postDelayed(this, delayMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        audio = CatAudio(this)
        config = CatPrefs.load(this)
        cat.onSoundEvent = { ev -> audio.play(ev, config.soundEnabled) }

        val dm = resources.displayMetrics
        screenW = dm.widthPixels
        screenH = dm.heightPixels
        winSizePx = computeWinSizePx()
        winX = (screenW - winSizePx - (14f * dm.density)).coerceAtLeast(0f)
        winY = (screenH * 0.56f).coerceIn(80f, (screenH - winSizePx - 120f).coerceAtLeast(80f))

        startForegroundSafely()
        createOverlayWindow()

        val filter = IntentFilter(CatPrefs.ACTION_CONFIG_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(configReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(configReceiver, filter)
        }

        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }

        lastFrameMs = SystemClock.uptimeMillis()
        handler.post(tickRunnable)
        cat.triggerMeow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_DIZZY -> {
                roamActive = false
                cat.triggerDizzyDemo()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        sensorManager?.unregisterListener(this)
        try { unregisterReceiver(configReceiver) } catch (_: Exception) {}
        try { wm.removeView(overlayView) } catch (_: Exception) {}
        audio.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun computeWinSizePx(): Int {
        val dm = resources.displayMetrics
        val baseDp = 128f * config.scale.coerceIn(0.75f, 2.25f)
        return (baseDp * dm.density).toInt().coerceIn((96f * dm.density).toInt(), (min(screenW, screenH) * 0.62f).toInt())
    }

    private fun createOverlayWindow() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            winSizePx,
            winSizePx,
            type,
            buildWindowFlags(),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = winX.toInt()
            y = winY.toInt()
        }

        overlayView = FloatingCatView(this)
        wm.addView(overlayView, layoutParams)
    }

    private fun buildWindowFlags(): Int {
        var f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (config.touchThrough) {
            f = f or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return f
    }

    private fun reloadConfig() {
        val prevCoat = config.coat
        config = CatPrefs.load(this)
        winSizePx = computeWinSizePx()
        layoutParams.width = winSizePx
        layoutParams.height = winSizePx
        layoutParams.flags = buildWindowFlags()
        winX = winX.coerceIn(0f, (screenW - winSizePx).toFloat().coerceAtLeast(0f))
        winY = winY.coerceIn(40f, (screenH - winSizePx - 40f).coerceAtLeast(40f))
        layoutParams.x = winX.toInt()
        layoutParams.y = winY.toInt()
        try { wm.updateViewLayout(overlayView, layoutParams) } catch (_: Exception) {}
        if (prevCoat != config.coat) {
            cat.triggerCoatSwitchReaction()
        }
    }

    private fun applyWindowPosition() {
        winX = winX.coerceIn(0f, (screenW - winSizePx).toFloat().coerceAtLeast(0f))
        winY = winY.coerceIn(40f, (screenH - winSizePx - 40f).coerceAtLeast(40f))
        layoutParams.x = winX.toInt()
        layoutParams.y = winY.toInt()
        try { wm.updateViewLayout(overlayView, layoutParams) } catch (_: Exception) {}
    }

    private fun pickNextRoamGoal() {
        val dm = resources.displayMetrics
        val pad = 10f * dm.density
        val maxX = (screenW - winSizePx - pad).coerceAtLeast(pad)
        val minY = 90f * dm.density
        val maxY = (screenH - winSizePx - 90f * dm.density).coerceAtLeast(minY)
        // Prefer strolling along left/right edges or bottom dock so center reading stays clear!
        when (Random.nextInt(3)) {
            0 -> {
                roamGoalX = if (winX < screenW * 0.45f) maxX else pad
                roamGoalY = (winY + (Random.nextFloat() * 240f - 120f) * dm.density).coerceIn(minY, maxY)
            }
            1 -> {
                roamGoalX = winX.coerceIn(pad, maxX)
                roamGoalY = minY + Random.nextFloat() * (maxY - minY)
            }
            else -> {
                roamGoalX = pad + Random.nextFloat() * (maxX - pad)
                roamGoalY = maxY
            }
        }
        roamActive = true
    }

    // === Accelerometer Shake-to-Dizzy (摇一摇手机让悬浮胖猫四脚朝天晕倒!) ===
    override fun onSensorChanged(event: SensorEvent) {
        if (!config.shakeDizzy || !isRunning) return
        val ax = event.values[0]; val ay = event.values[1]; val az = event.values[2]
        val linearG = abs(sqrt(ax * ax + ay * ay + az * az) - SensorManager.GRAVITY_EARTH)
        if (linearG > 11.5f) {
            val now = SystemClock.uptimeMillis()
            if (now - lastDizzyTriggerMs < 3600L) return
            if (now - lastShakeSpikeMs < 650L) {
                shakeCount++
            } else {
                shakeCount = 1
            }
            lastShakeSpikeMs = now
            if (shakeCount >= 2) {
                shakeCount = 0
                lastDizzyTriggerMs = now
                roamActive = false
                handler.post { cat.triggerDizzyDemo() }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun startForegroundSafely() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "3D 胖猫桌面悬浮宠", NotificationManager.IMPORTANCE_LOW).apply {
                description = "保持 3D 胖猫在桌面与 App 上层流畅运行"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }

        val openPi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopPi = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingCatService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val dizzyPi = PendingIntent.getService(
            this, 2,
            Intent(this, FloatingCatService::class.java).setAction(ACTION_DIZZY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("🐾 3D 胖猫正在桌面陪你")
            .setContentText("点击打开设置 / 换毛色；摇一摇手机让小猫四脚朝天晕倒")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "💫 摇晕它", dizzyPi)
            .addAction(0, "隐藏退出", stopPi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private inner class FloatingCatView(context: Context) : View(context) {
        private var startRawX = 0f
        private var startRawY = 0f
        private var startWinX = 0f
        private var startWinY = 0f
        private var downTime = 0L
        private var lastTapTime = 0L
        private var lastMoveX = 0f
        private var dirFlips = 0
        private var lastDir = 0

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (config.touchThrough) return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startWinX = winX
                    startWinY = winY
                    lastMoveX = event.rawX
                    downTime = SystemClock.uptimeMillis()
                    dirFlips = 0
                    lastDir = 0
                    roamActive = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY
                    val moveDist = sqrt(dx * dx + dy * dy)
                    val stepX = event.rawX - lastMoveX
                    if (abs(stepX) > 10f) {
                        val d = if (stepX > 0f) 1 else -1
                        if (lastDir != 0 && d != lastDir) dirFlips++
                        lastDir = d
                        lastMoveX = event.rawX
                    }

                    // Gentle left-right pet wiggle -> Purr & Turn with gold hearts!
                    if (!isDragging && dirFlips >= 3 && moveDist < 70f * resources.displayMetrics.density) {
                        dirFlips = 0
                        cat.triggerPurrTurn(true)
                        return true
                    }

                    if (moveDist > 12f * resources.displayMetrics.density) {
                        if (!isDragging) {
                            isDragging = true
                            cat.state = CatBehaviorState.DRAG
                            cat.stateTimer = 0f
                            cat.dragEffort = 0.85f
                        }
                        val prevX = winX; val prevY = winY
                        winX = startWinX + dx
                        winY = startWinY + dy
                        val vx = winX - prevX; val vy = winY - prevY
                        if (vx * vx + vy * vy > 4f) {
                            cat.targetYaw = atan2(vy, vx)
                        }
                        applyWindowPosition()
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val elapsed = SystemClock.uptimeMillis() - downTime
                    val totalDx = event.rawX - startRawX
                    val totalDy = event.rawY - startRawY
                    val totalDist = sqrt(totalDx * totalDx + totalDy * totalDy)

                    if (isDragging) {
                        isDragging = false
                        cat.state = CatBehaviorState.SIT
                        cat.stateTimer = 0f
                        cat.idleTimer = 0f
                        nextRoamIn = 9.0f + Random.nextFloat() * 7.0f
                    } else if (elapsed < 280L && totalDist < 24f * resources.displayMetrics.density) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastTapTime < 320L) {
                            lastTapTime = 0L
                            cat.triggerScrollRoll(22f)
                        } else {
                            lastTapTime = now
                            cat.onTap(28f, 16f)
                        }
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val sz = min(width, height).toFloat()
            if (sz <= 0f) return
            val pal = CatPalette.get(config.coat)
            renderer.drawToCanvas(
                canvas = canvas,
                drawCx = width * 0.50f,
                drawCy = height * 0.65f,
                visualSizePx = sz * 0.94f,
                cat = cat,
                pal = pal,
                showBones = config.showBones
            )
        }
    }
}
