package com.syra.catcursor

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import kotlin.math.min
import kotlin.math.sqrt

/**
 * BONUS NATIVE LIVE WALLPAPER SERVICE!
 * Zero overlay permission required — users can set our 3D Chubby Cat
 * directly as their Android Home/Lock Live Wallpaper!
 */
class CatWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = CatWallpaperEngine()

    private inner class CatWallpaperEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val cat = CatState(540f, 1100f)
        private val renderer = SdfCatRenderer(144)
        private var config = CatConfig()
        private var visible = false
        private var surfaceW = 1080
        private var surfaceH = 2340
        private var targetX = 620f
        private var targetY = 1180f
        private var lastFrameMs = SystemClock.uptimeMillis()
        private var lastTapMs = 0L

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(24, 255, 255, 255) }

        private val drawRunner = object : Runnable {
            override fun run() {
                if (!visible) return
                val now = SystemClock.uptimeMillis()
                val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.010f, 0.045f)
                lastFrameMs = now
                val followDist = config.getFollowDistance(resources.displayMetrics.density)
                cat.update(dt, targetX, targetY, config, followDist)
                val pad = 80f * resources.displayMetrics.density
                cat.x = cat.x.coerceIn(pad, (surfaceW - pad).coerceAtLeast(pad))
                cat.y = cat.y.coerceIn(pad * 1.4f, (surfaceH - pad).coerceAtLeast(pad * 1.4f))
                drawFrame()
                handler.postDelayed(this, 24L)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            config = CatPrefs.load(applicationContext)
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            if (isVisible) {
                config = CatPrefs.load(applicationContext)
                lastFrameMs = SystemClock.uptimeMillis()
                handler.post(drawRunner)
            } else {
                handler.removeCallbacks(drawRunner)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder?, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceW = width.coerceAtLeast(1)
            surfaceH = height.coerceAtLeast(1)
            cat.x = surfaceW * 0.50f
            cat.y = surfaceH * 0.54f
            targetX = surfaceW * 0.56f
            targetY = surfaceH * 0.58f
            bgPaint.shader = LinearGradient(
                0f, 0f, 0f, surfaceH.toFloat(),
                intArrayOf(Color.rgb(12, 18, 34), Color.rgb(19, 28, 48), Color.rgb(10, 14, 26)),
                null, Shader.TileMode.CLAMP
            )
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
            visible = false
            handler.removeCallbacks(drawRunner)
            super.onSurfaceDestroyed(holder)
        }

        override fun onTouchEvent(event: MotionEvent) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    targetX = event.x
                    targetY = event.y
                    val d = sqrt((event.x - cat.x) * (event.x - cat.x) + (event.y - cat.y) * (event.y - cat.y))
                    val now = SystemClock.uptimeMillis()
                    if (now - lastTapMs < 320L) {
                        lastTapMs = 0L
                        cat.triggerScrollRoll(20f)
                    } else if (d < 130f * resources.displayMetrics.density) {
                        lastTapMs = now
                        cat.onTap(event.x, event.y)
                    } else {
                        lastTapMs = now
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    targetX = event.x
                    targetY = event.y
                }
            }
            super.onTouchEvent(event)
        }

        private fun drawFrame() {
            val holder = surfaceHolder ?: return
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    canvas.drawRect(0f, 0f, surfaceW.toFloat(), surfaceH.toFloat(), bgPaint)
                    val step = 30f * resources.displayMetrics.density
                    var gx = step
                    while (gx < surfaceW) {
                        var gy = step
                        while (gy < surfaceH) {
                            canvas.drawCircle(gx, gy, 1.4f * resources.displayMetrics.density, dotPaint)
                            gy += step
                        }
                        gx += step
                    }
                    val visualSize = min(surfaceW, surfaceH) * 0.34f * (config.scale / 1.15f)
                    renderer.drawToCanvas(
                        canvas = canvas,
                        drawCx = cat.x,
                        drawCy = cat.y,
                        visualSizePx = visualSize,
                        cat = cat,
                        pal = CatPalette.get(config.coat),
                        showBones = config.showBones,
                        dotScreenX = targetX,
                        dotScreenY = targetY
                    )
                }
            } catch (_: Exception) {
            } finally {
                if (canvas != null) {
                    try { holder.unlockCanvasAndPost(canvas) } catch (_: Exception) {}
                }
            }
        }
    }
}
