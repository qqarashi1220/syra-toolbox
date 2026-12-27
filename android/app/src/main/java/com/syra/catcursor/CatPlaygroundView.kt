package com.syra.catcursor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt

class CatPlaygroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    val cat = CatState(260f, 260f)
    private val renderer = SdfCatRenderer(144)
    var config = CatConfig()
        set(value) {
            field = value
            invalidate()
        }

    var onSound: ((String) -> Unit)? = null
        set(value) {
            field = value
            cat.onSoundEvent = value
        }

    private var targetX = 320f
    private var targetY = 280f
    private var initializedPos = false
    private var lastFrameMs = SystemClock.uptimeMillis()
    private var lastTapMs = 0L
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var spinAccum = 0f
    private var prevAng = 0f
    private var hasPrevAng = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 244, 240) }
    private val dotGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 20, 24, 34) }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.rgb(43, 232, 242)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(135, 30, 38, 52)
        textSize = 28f
        isFakeBoldText = true
    }
    private val cardRect = RectF()
    private var running = false

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.008f, 0.045f)
            lastFrameMs = now
            if (width > 0 && height > 0) {
                if (!initializedPos) {
                    initializedPos = true
                    cat.x = width * 0.48f
                    cat.y = height * 0.56f
                    targetX = width * 0.62f
                    targetY = height * 0.62f
                    cat.lastTargetX = targetX
                    cat.lastTargetY = targetY
                }
                val followDist = config.getFollowDistance(resources.displayMetrics.density)
                cat.update(dt, targetX, targetY, config, followDist)
                val margin = 56f * resources.displayMetrics.density
                cat.x = cat.x.coerceIn(margin, width - margin)
                cat.y = cat.y.coerceIn(margin, height - margin * 0.7f)
                spinAccum *= 0.94f
            }
            invalidate()
            postDelayed(this, 16L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        lastFrameMs = SystemClock.uptimeMillis()
        post(frameRunnable)
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(frameRunnable)
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val px = event.x.coerceIn(24f, (width - 24).toFloat())
        val py = event.y.coerceIn(24f, (height - 24).toFloat())
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downX = px; downY = py
                downTime = SystemClock.uptimeMillis()
                targetX = px; targetY = py
                hasPrevAng = false
                spinAccum = 0f
                cat.startTouchDrag(px, py)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                targetX = px; targetY = py
                val ang = atan2(py - cat.y, px - cat.x)
                if (hasPrevAng) {
                    var da = ang - prevAng
                    while (da > PI) da -= (PI * 2).toFloat()
                    while (da < -PI) da += (PI * 2).toFloat()
                    if (abs(da) < 1.8f) {
                        spinAccum += da
                        if (abs(spinAccum) > (PI * 3.2).toFloat() && cat.dizzyTimer <= 0f) {
                            spinAccum = 0f
                            cat.endTouchDrag()
                            cat.triggerDizzyDemo()
                        }
                    }
                }
                prevAng = ang
                hasPrevAng = true
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                val elapsed = SystemClock.uptimeMillis() - downTime
                val moveD = sqrt((px - downX) * (px - downX) + (py - downY) * (py - downY))
                cat.endTouchDrag()
                if (elapsed < 260L && moveD < 28f * resources.displayMetrics.density / 2f) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastTapMs < 320L) {
                        lastTapMs = 0L
                        cat.triggerScrollRoll(20f)
                    } else {
                        lastTapMs = now
                        cat.onTap(px, py)
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val rad = 24f * resources.displayMetrics.density
        cardRect.set(2f, 2f, w - 2f, h - 2f)
        canvas.drawRoundRect(cardRect, rad, rad, bgPaint)

        // Subtle studio dot grid
        val step = 22f * resources.displayMetrics.density
        var gx = step
        while (gx < w - step * 0.5f) {
            var gy = step
            while (gy < h - step * 0.5f) {
                canvas.drawCircle(gx, gy, 1.5f * resources.displayMetrics.density, dotGridPaint)
                gy += step
            }
            gx += step
        }

        hintPaint.textSize = 12f * resources.displayMetrics.density
        canvas.drawText("👆 滑动逗猫 · 单击拍球 · 双击翻滚 · 画圈/摇手机晕倒", 16f * resources.displayMetrics.density, 24f * resources.displayMetrics.density, hintPaint)

        val baseSize = min(w, h) * 0.42f
        val visualSize = (baseSize * (config.scale / 1.15f)).coerceIn(96f * resources.displayMetrics.density, min(w, h) * 0.78f)
        val pal = CatPalette.get(config.coat)
        renderer.drawToCanvas(
            canvas = canvas,
            drawCx = cat.x,
            drawCy = cat.y,
            visualSizePx = visualSize,
            cat = cat,
            pal = pal,
            showBones = config.showBones,
            dotScreenX = targetX,
            dotScreenY = targetY
        )

        canvas.drawRoundRect(cardRect, rad, rad, borderPaint)
    }
}
