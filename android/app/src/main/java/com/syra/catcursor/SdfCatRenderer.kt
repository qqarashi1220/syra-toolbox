package com.syra.catcursor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * ZERO-GC TRUE 3D REAL-TIME SDF RAYMARCHING ENGINE FOR ANDROID.
 * Renders our exact plump 3D mochi kitten into a crisp reusable ARGB_8888 Bitmap
 * + full-DPI Canvas overlays for particles (zZZ, 7 orbiting dizzy stars, MEOW! bubble,
 * purr arcs, gold hearts, swat ticks) and 3D colorful skeleton.
 */
class SdfCatRenderer(private val bufSize: Int = 136) {
    private val pitchSin = 0.53f
    private val pitchCos = 0.848f

    private val depthBuf = FloatArray(bufSize * bufSize)
    private val maskBuf = FloatArray(bufSize * bufSize)
    private val rgbBuf = IntArray(bufSize * bufSize * 3)
    private val pixels = IntArray(bufSize * bufSize)
    val bitmap: Bitmap = Bitmap.createBitmap(bufSize, bufSize, Bitmap.Config.ARGB_8888)

    // Pre-allocated world-space joint Vec3s (zero allocations per frame!)
    private val wPel = Vec3(); private val wChs = Vec3(); private val wHd = Vec3()
    private val wElB = Vec3(); private val wElT = Vec3(); private val wErB = Vec3(); private val wErT = Vec3()
    private val wFL0 = Vec3(); private val wFLm = Vec3(); private val wFL1 = Vec3()
    private val wFR0 = Vec3(); private val wFRm = Vec3(); private val wFR1 = Vec3()
    private val wBL0 = Vec3(); private val wBLm = Vec3(); private val wBL1 = Vec3()
    private val wBR0 = Vec3(); private val wBRm = Vec3(); private val wBR1 = Vec3()
    private val wT0 = Vec3(); private val wT1 = Vec3(); private val wT2 = Vec3(); private val wT3 = Vec3(); private val wT4 = Vec3()
    private val wNeckEnd = Vec3()

    private class Cap3D {
        var ax = 0f; var ay = 0f; var az = 0f
        var dx = 0f; var dy = 0f; var dz = 0f
        var invLenSq = 0f; var r1 = 0f; var dr = 0f

        fun set(a: Vec3, b: Vec3, rad1: Float, rad2: Float) {
            ax = a.x; ay = a.y; az = a.z
            dx = b.x - a.x; dy = b.y - a.y; dz = b.z - a.z
            val lsq = dx * dx + dy * dy + dz * dz
            invLenSq = if (lsq > 0.0001f) 1f / lsq else 0f
            r1 = rad1; dr = rad2 - rad1
        }

        fun eval(px: Float, py: Float, pz: Float): Float {
            val pax = px - ax; val pay = py - ay; val paz = pz - az
            var h = (pax * dx + pay * dy + paz * dz) * invLenSq
            if (h < 0f) h = 0f else if (h > 1f) h = 1f
            val rx = pax - dx * h; val ry = pay - dy * h; val rz = paz - dz * h
            return sqrt(rx * rx + ry * ry + rz * rz) - (r1 + dr * h)
        }
    }

    private val cSpine = Cap3D(); private val cNeck = Cap3D()
    private val cEarL = Cap3D(); private val cEarR = Cap3D()
    private val cFLU = Cap3D(); private val cFLL = Cap3D()
    private val cFRU = Cap3D(); private val cFRL = Cap3D()
    private val cBLU = Cap3D(); private val cBLL = Cap3D()
    private val cBRU = Cap3D(); private val cBRL = Cap3D()
    private val cT0 = Cap3D(); private val cT1 = Cap3D(); private val cT2 = Cap3D(); private val cT3 = Cap3D()

    private val bPts = arrayOf(wPel, wChs, wHd, wElT, wErT, wFL1, wFR1, wBL1, wBR1, wT0, wT2, wT4)
    private val bRads = FloatArray(12)

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val tmpPath = Path()
    private val tmpRect = RectF()
    private val dstRect = RectF()

    private fun toWorld(
        local: Vec3, cosYaw: Float, sinYaw: Float,
        cosFlip: Float, sinFlip: Float, cosPitch: Float, sinPitch: Float,
        bounceY: Float, squashX: Float, squashY: Float, out: Vec3
    ) {
        val lx = local.x
        var ly = local.y
        var lz = local.z
        if (sinFlip != 0f) {
            val dy = ly - 13f
            ly = (dy * cosFlip - lz * sinFlip) + 13f
            lz = dy * sinFlip + lz * cosFlip
        }
        val wx = (lx * cosYaw - lz * sinYaw) * squashX
        var wz = (lx * sinYaw + lz * cosYaw) * squashX
        var wy = (ly + bounceY) * squashY
        if (sinPitch != 0f) {
            val centerY = 14f + bounceY * squashY
            val dyP = wy - centerY
            val ny = dyP * cosPitch - wz * sinPitch
            val nz = dyP * sinPitch + wz * cosPitch
            wy = ny + centerY
            wz = nz
        }
        out.set(wx, wy, wz)
    }

    /**
     * Renders the 3D cat centered at (drawCx, drawCy) with visual diameter `visualSizePx`
     * directly onto the destination Android Canvas!
     */
    fun drawToCanvas(
        canvas: Canvas,
        drawCx: Float,
        drawCy: Float,
        visualSizePx: Float,
        cat: CatState,
        pal: CatPalette,
        showBones: Boolean,
        dotScreenX: Float = Float.NaN,
        dotScreenY: Float = Float.NaN
    ) {
        val w = bufSize
        val h = bufSize
        val cx = w * 0.50f
        val cy = h * 0.65f
        val internalScale = w / 118.0f
        val invScale = 1f / internalScale

        val pose = cat.livePose
        val cosYaw = cos(cat.yaw); val sinYaw = sin(cat.yaw)
        val cosFlip = cos(pose.bodyFlipRoll); val sinFlip = sin(pose.bodyFlipRoll)
        val cosSP = cos(pose.scrollPitch); val sinSP = sin(pose.scrollPitch)
        val bY = pose.bounceY; val sqX = pose.squashX; val sqY = pose.squashY

        toWorld(pose.pelvis, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wPel)
        toWorld(pose.chest, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wChs)
        toWorld(pose.head, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wHd)
        toWorld(pose.earLBase, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wElB)
        toWorld(pose.earLTip, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wElT)
        toWorld(pose.earRBase, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wErB)
        toWorld(pose.earRTip, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wErT)

        toWorld(pose.pawFLRoot, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wFL0)
        toWorld(pose.pawFLMid, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wFLm)
        toWorld(pose.pawFLTip, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wFL1)
        toWorld(pose.pawFRRoot, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wFR0)
        toWorld(pose.pawFRMid, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wFRm)
        toWorld(pose.pawFRTip, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wFR1)
        toWorld(pose.pawBLRoot, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wBL0)
        toWorld(pose.pawBLMid, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wBLm)
        toWorld(pose.pawBLTip, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wBL1)
        toWorld(pose.pawBRRoot, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wBR0)
        toWorld(pose.pawBRMid, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wBRm)
        toWorld(pose.pawBRTip, cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wBR1)

        toWorld(pose.tail[0], cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wT0)
        toWorld(pose.tail[1], cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wT1)
        toWorld(pose.tail[2], cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wT2)
        toWorld(pose.tail[3], cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wT3)
        toWorld(pose.tail[4], cosYaw, sinYaw, cosFlip, sinFlip, cosSP, sinSP, bY, sqX, sqY, wT4)

        val pelR = pose.pelvisR; val chsR = pose.chestR; val hdR = pose.headR
        val pFLr = pose.pawFLR; val pFRr = pose.pawFRR; val pBLr = pose.pawBLR; val pBRr = pose.pawBRR

        wNeckEnd.set(wHd.x, wHd.y - 2f, wHd.z)
        cSpine.set(wPel, wChs, (pelR + chsR) * 0.50f, (pelR + chsR) * 0.50f)
        cNeck.set(wChs, wNeckEnd, 10.2f, 10.2f)
        cEarL.set(wElB, wElT, 7.4f, 1.85f)
        cEarR.set(wErB, wErT, 7.4f, 1.85f)
        cFLU.set(wFL0, wFLm, pFLr * 1.18f, pFLr)
        cFLL.set(wFLm, wFL1, pFLr, pFLr * 0.88f)
        cFRU.set(wFR0, wFRm, pFRr * 1.18f, pFRr)
        cFRL.set(wFRm, wFR1, pFRr, pFRr * 0.88f)
        cBLU.set(wBL0, wBLm, pBLr * 1.22f, pBLr * 1.02f)
        cBLL.set(wBLm, wBL1, pBLr * 1.02f, pBLr * 0.88f)
        cBRU.set(wBR0, wBRm, pBRr * 1.22f, pBRr * 1.02f)
        cBRL.set(wBRm, wBR1, pBRr * 1.02f, pBRr * 0.88f)
        cT0.set(wT0, wT1, 3.15f, 2.65f)
        cT1.set(wT1, wT2, 2.65f, 2.20f)
        cT2.set(wT2, wT3, 2.20f, 1.72f)
        cT3.set(wT3, wT4, 1.72f, 1.28f)

        val faceYaw = cat.yaw + pose.headYawOffset
        val cosF = cos(faceYaw); val sinF = sin(faceYaw)
        val isDizzyUpsideDown = (cat.dizzyTimer > 0f && pose.earLTip.y < pose.head.y)
        val isNapEyes = (pose.eyeMood == "nap")
        val isHappyEyes = (pose.eyeMood == "happy")
        val isDizzyEyes = (pose.eyeMood == "dizzy")
        val eyeOpen = max(0.08f, pose.eyeOpen)
        val sleepyLid = pose.sleepyLid
        val lookX = cat.lookX; val lookY = cat.lookY
        val totalTime = cat.totalTime
        val meowAmt = if (cat.meowTimer > 0f) sin(min(1f, cat.meowTimer / 0.42f) * PI.toFloat()) else 0f

        bRads[0] = pelR; bRads[1] = chsR; bRads[2] = hdR; bRads[3] = 4f; bRads[4] = 4f
        bRads[5] = pFLr + 2f; bRads[6] = pFRr + 2f; bRads[7] = pBLr + 2f; bRads[8] = pBRr + 2f
        bRads[9] = 4f; bRads[10] = 4f; bRads[11] = 4f

        var minSx = 1e9f; var maxSx = -1e9f; var minSy = 1e9f; var maxSy = -1e9f
        for (i in 0..11) {
            val pt = bPts[i]
            val sx = pt.x
            val sy = -pt.y * pitchCos + pt.z * pitchSin
            val r = bRads[i] + 5f
            if (sx - r < minSx) minSx = sx - r
            if (sx + r > maxSx) maxSx = sx + r
            if (sy - r < minSy) minSy = sy - r
            if (sy + r > maxSy) maxSy = sy + r
        }

        val stickerPx = max(1.65f, 1.85f * internalScale)
        val padPx = ceil(stickerPx).toInt() + 4
        val minPx = max(0, floor(cx + minSx * internalScale).toInt() - padPx)
        val maxPx = min(w - 1, ceil(cx + maxSx * internalScale).toInt() + padPx)
        val minPy = max(0, floor(cy + minSy * internalScale).toInt() - padPx)
        val maxPy = min(h - 1, ceil(cy + maxSy * internalScale).toInt() + padPx + 8)

        val baseR = pal.baseR.toFloat(); val baseG = pal.baseG.toFloat(); val baseB = pal.baseB.toFloat()
        val secR = pal.secR.toFloat(); val secG = pal.secG.toFloat(); val secB = pal.secB.toFloat()
        val accR = pal.accR.toFloat(); val accG = pal.accG.toFloat(); val accB = pal.accB.toFloat()
        val belR = pal.belR.toFloat(); val belG = pal.belG.toFloat(); val belB = pal.belB.toFloat()
        val eyeR = pal.eyeR.toFloat(); val eyeG = pal.eyeG.toFloat(); val eyeB = pal.eyeB.toFloat()
        val pupR = pal.pupR.toFloat(); val pupG = pal.pupG.toFloat(); val pupB = pal.pupB.toFloat()
        val ringEyes = pal.ringEyes
        val coatId = pal.id.id
        val aaStep = 0.72f / max(0.55f, internalScale)

        // Clear working area
        pixels.fill(0)
        for (py in minPy..maxPy) {
            val rowBase = py * w
            for (px in minPx..maxPx) {
                depthBuf[rowBase + px] = 1e6f
                maskBuf[rowBase + px] = 0f
            }
        }

        // === PASS 1: TRUE 3D SDF RAYMARCHING ===
        for (py in minPy..maxPy) {
            val sy = (py - cy) * invScale
            val baseY = -sy * pitchCos
            val baseZ = sy * pitchSin
            val rowBase = py * w

            for (px in minPx..maxPx) {
                val sx = (px - cx) * invScale
                var t = -52f
                var minDist = 1e6f
                var hitT = 1e6f
                var hit = false

                for (step in 0 until 20) {
                    val wx = sx
                    val wy = baseY - t * pitchSin
                    val wz = baseZ - t * pitchCos

                    val dPel = sdSphere(wx - wPel.x, wy - wPel.y, wz - wPel.z, pelR)
                    val dChs = sdSphere(wx - wChs.x, wy - wChs.y, wz - wChs.z, chsR)
                    val dTorso = smin(smin(dPel, dChs, 6.2f), cSpine.eval(wx, wy, wz), 4.0f)

                    val dHead = sdSphere(wx - wHd.x, (wy - wHd.y) * 1.03f, (wz - wHd.z) * 0.96f, hdR)
                    val dUpper = smin(dHead, cNeck.eval(wx, wy, wz), 5.2f)

                    val dEars = min(cEarL.eval(wx, wy, wz), cEarR.eval(wx, wy, wz))
                    val dBodyHead = smin(smin(dTorso, dUpper, 5.0f), dEars, 2.4f)

                    val dFL = min(cFLU.eval(wx, wy, wz), cFLL.eval(wx, wy, wz))
                    val dFR = min(cFRU.eval(wx, wy, wz), cFRL.eval(wx, wy, wz))
                    val dBL = min(cBLU.eval(wx, wy, wz), cBLL.eval(wx, wy, wz))
                    val dBR = min(cBRU.eval(wx, wy, wz), cBRL.eval(wx, wy, wz))
                    val dPaws = min(min(dFL, dFR), min(dBL, dBR))
                    val dTail = min(min(cT0.eval(wx, wy, wz), cT1.eval(wx, wy, wz)), min(cT2.eval(wx, wy, wz), cT3.eval(wx, wy, wz)))

                    val d = smin(smin(dBodyHead, dPaws, 2.0f), dTail, 2.2f)
                    if (d < minDist) minDist = d
                    if (d < 0.09f) {
                        hit = true
                        hitT = t + d
                        break
                    }
                    t += d
                    if (t > 56f) break
                }

                val idx = rowBase + px
                if (!hit && minDist > aaStep) continue

                maskBuf[idx] = if (hit) 1f else clamp01(1f - minDist / aaStep)
                val useT = if (hit) hitT else t
                depthBuf[idx] = useT

                val hx = sx
                val hy = baseY - useT * pitchSin
                val hz = baseZ - useT * pitchCos

                val rHx = hx - wHd.x
                var rHy = hy - wHd.y
                var rHz = hz - wHd.z
                if (sinSP != 0f) {
                    val uHy = rHy * cosSP + rHz * sinSP
                    val uHz = -rHy * sinSP + rHz * cosSP
                    rHy = uHy; rHz = uHz
                }
                val hlFwd = rHx * cosF + rHz * sinF
                val hlRight = -rHx * sinF + rHz * cosF
                val hlUp = if (isDizzyUpsideDown) -rHy else rHy
                val headDistSq = rHx * rHx + rHy * rHy + rHz * rHz

                var fr = baseR; var fg = baseG; var fb = baseB

                when (coatId) {
                    1 -> { // All-gold Green-eyed Golden Shaded
                        val inHead = headDistSq < (hdR + 2.4f) * (hdR + 2.4f)
                        val spineShade = clamp01((hy - 12f) / 22f)
                        fr = fr * (1f - spineShade * 0.24f) + secR * (spineShade * 0.24f)
                        fg = fg * (1f - spineShade * 0.28f) + secG * (spineShade * 0.28f)
                        fb = fb * (1f - spineShade * 0.30f) + secB * (spineShade * 0.30f)

                        val dTailTip = sdSphere(hx - wT4.x, hy - wT4.y, hz - wT4.z, 7.5f)
                        if (dTailTip < 0f) {
                            val tt = clamp01(-dTailTip / 7.5f) * 0.68f
                            fr = fr * (1f - tt) + 128f * tt; fg = fg * (1f - tt) + 78f * tt; fb = fb * (1f - tt) + 34f * tt
                        }
                        if (inHead && hlFwd > 1.8f) {
                            val fwdFade = clamp01((hlFwd - 1.8f) * 0.40f)
                            val dMuzzle = (-2.6f - hlUp) - abs(hlRight) * 0.22f
                            val muzzleM = clamp01((dMuzzle + 2.6f) * 0.22f) * 0.52f * fwdFade
                            val bDx = abs(hlRight) - 4.2f; val bDy = hlUp - 5.2f
                            val browM = clamp01(1f - sqrt(bDx * bDx / 9.5f + bDy * bDy / 14f)) * 0.42f * fwdFade
                            val wl = max(muzzleM, browM)
                            if (wl > 0.01f) { fr = fr * (1f - wl) + belR * wl; fg = fg * (1f - wl) + belG * wl; fb = fb * (1f - wl) + belB * wl }
                        }
                        if (inHead && hlFwd > 2.2f && hlUp > 2.5f && hlUp < 12.2f && abs(hlRight) < 6.8f) {
                            val cs = clamp01(1f - abs(hlRight) / 1.45f)
                            val ss = clamp01(1f - abs(abs(hlRight) - 4.4f) / 1.25f) * clamp01((10.5f - hlUp) * 0.25f)
                            val tf = clamp01((hlUp - 2.5f) * 0.28f) * clamp01((12.2f - hlUp) * 0.30f)
                            val ms = max(cs * 0.72f, ss * 0.58f) * tf
                            if (ms > 0.01f) { fr = fr * (1f - ms) + secR * ms; fg = fg * (1f - ms) + secG * ms; fb = fb * (1f - ms) + secB * ms }
                        }
                        val dEL = cEarL.eval(hx, hy, hz); val dER = cEarR.eval(hx, hy, hz)
                        if (min(dEL, dER) < 0.75f && hlFwd > -1.5f) {
                            val eb = if (dEL < dER) wElB else wErB
                            val et = if (dEL < dER) wElT else wErT
                            val exE = et.x - eb.x; val eyE = et.y - eb.y; val ezE = et.z - eb.z
                            val lsq = exE * exE + eyE * eyE + ezE * ezE
                            val hE = if (lsq > 0.01f) ((hx - eb.x) * exE + (hy - eb.y) * eyE + (hz - eb.z) * ezE) / lsq else 0f
                            if (hE > 0.14f && hE < 0.85f) {
                                val earFwd = (hx - (eb.x + exE * hE)) * cosF + (hz - (eb.z + ezE * hE)) * sinF
                                if (earFwd > 0.35f) {
                                    val pm = clamp01((earFwd - 0.35f) * 0.55f) * clamp01(1f - abs(hE - 0.48f) * 2.1f)
                                    fr = fr * (1f - pm) + 244f * pm; fg = fg * (1f - pm) + 180f * pm; fb = fb * (1f - pm) + 188f * pm
                                }
                            }
                        }
                        if (inHead && hlFwd > 4.2f) {
                            val bDx = abs(hlRight) - 8.1f; val bDy = hlUp + 5.8f
                            val bDist = sqrt(bDx * bDx / (4.6f * 4.6f) + bDy * bDy / (3.1f * 3.1f))
                            if (bDist < 1f) {
                                val bl = (1f - bDist) * (1f - bDist) * 0.48f
                                fr = fr * (1f - bl) + 246f * bl; fg = fg * (1f - bl) + 148f * bl; fb = fb * (1f - bl) + 160f * bl
                            }
                            val ny = hlUp + 4.9f
                            if (ny > -1.4f && ny < 1.05f) {
                                val nd = 2.0f * clamp01((ny + 1.48f) / 2.45f) - abs(hlRight)
                                if (nd > -0.35f) {
                                    val nm = clamp01((nd + 0.35f) * 1.8f)
                                    val rim = nd < 0.38f && ny < 0.4f
                                    fr = fr * (1f - nm) + (if (rim) 148f else 232f) * nm
                                    fg = fg * (1f - nm) + (if (rim) 78f else 122f) * nm
                                    fb = fb * (1f - nm) + (if (rim) 76f else 128f) * nm
                                }
                            }
                            if (abs(hlRight) < 4.2f && hlUp < -6f && hlUp > -9.1f) {
                                val mx = abs(hlRight) - 1.9f
                                val md = abs(hlUp - (-7.55f + mx * mx * 0.22f))
                                if (md < 0.62f) {
                                    val sm = clamp01(1f - md / 0.62f) * 0.60f
                                    fr = fr * (1f - sm) + 132f * sm; fg = fg * (1f - sm) + 86f * sm; fb = fb * (1f - sm) + 74f * sm
                                }
                            }
                        }
                    }

                    2 -> { // Calico
                        val g1 = sdSphere(hx - wElB.x, hy - wElB.y, hz - wElB.z, 12f)
                        val c1 = sdSphere(hx - wErB.x, hy - wErB.y, hz - wErB.z, 11f)
                        val g2 = sdSphere(hx - wPel.x, hy - (wPel.y + 2f), hz - wPel.z, 11.2f)
                        val dtc = min(min(cT0.eval(hx, hy, hz), cT1.eval(hx, hy, hz)), min(cT2.eval(hx, hy, hz), cT3.eval(hx, hy, hz)))
                        if (g1 < 0f || g2 < 0f) { fr = secR; fg = secG; fb = secB }
                        if (c1 < 0f || dtc < 0.8f) { fr = accR; fg = accG; fb = accB }
                    }

                    3 -> { // Pink-cheek Sweetie Cow-Cat
                        val bib = sdSphere(hx - (wChs.x + cosYaw * 4.8f), hy - (wChs.y - 0.5f), hz - (wChs.z + sinYaw * 4.8f), 11.4f)
                        val pawsW = min(
                            min(sdSphere(hx - wFL1.x, hy - wFL1.y, hz - wFL1.z, 4.9f), sdSphere(hx - wFR1.x, hy - wFR1.y, hz - wFR1.z, 4.9f)),
                            min(sdSphere(hx - wBL1.x, hy - wBL1.y, hz - wBL1.z, 4.8f), sdSphere(hx - wBR1.x, hy - wBR1.y, hz - wBR1.z, 4.8f))
                        )
                        val whiteBody = clamp01(-min(bib, pawsW) * 0.85f)
                        val inHead = headDistSq < (hdR + 2.4f) * (hdR + 2.4f)
                        var whiteFace = 0f
                        if (inHead && hlFwd > 1.5f) {
                            val dBlaze = (11.4f - abs(hlRight) * 1.52f) - hlUp
                            val dCheeks = (-2.4f - hlUp) + (hlFwd - 3.5f) * 0.25f
                            whiteFace = clamp01((max(dBlaze, dCheeks) + 0.8f) * 0.52f) * clamp01((hlFwd - 1.5f) * 0.45f)
                        }
                        val wm = max(whiteBody, whiteFace)
                        if (wm > 0.01f) { fr = fr * (1f - wm) + belR * wm; fg = fg * (1f - wm) + belG * wm; fb = fb * (1f - wm) + belB * wm }

                        val dEL = cEarL.eval(hx, hy, hz); val dER = cEarR.eval(hx, hy, hz)
                        if (min(dEL, dER) < 0.75f && hlFwd > -1.5f) {
                            val eb = if (dEL < dER) wElB else wErB
                            val et = if (dEL < dER) wElT else wErT
                            val exE = et.x - eb.x; val eyE = et.y - eb.y; val ezE = et.z - eb.z
                            val lsq = exE * exE + eyE * eyE + ezE * ezE
                            val hE = if (lsq > 0.01f) ((hx - eb.x) * exE + (hy - eb.y) * eyE + (hz - eb.z) * ezE) / lsq else 0f
                            if (hE > 0.14f && hE < 0.86f) {
                                val earFwd = (hx - (eb.x + exE * hE)) * cosF + (hz - (eb.z + ezE * hE)) * sinF
                                if (earFwd > 0.35f) {
                                    val pm = clamp01((earFwd - 0.35f) * 0.55f) * clamp01(1f - abs(hE - 0.48f) * 2.1f)
                                    fr = fr * (1f - pm) + 245f * pm; fg = fg * (1f - pm) + 178f * pm; fb = fb * (1f - pm) + 186f * pm
                                }
                            }
                        }
                        if (inHead && hlFwd > 4.2f) {
                            val bDx = abs(hlRight) - 7.8f; val bDy = hlUp + 6.2f
                            val bDist = sqrt(bDx * bDx / (4.4f * 4.4f) + bDy * bDy / (3.1f * 3.1f))
                            if (bDist < 1f && wm > 0.25f) {
                                val bl = (1f - bDist) * (1f - bDist) * 0.52f * wm
                                fr = fr * (1f - bl) + 246f * bl; fg = fg * (1f - bl) + 146f * bl; fb = fb * (1f - bl) + 162f * bl
                            }
                            val ny = hlUp + 5.1f
                            if (ny > -1.35f && ny < 1.05f) {
                                val nd = 1.95f * clamp01((ny + 1.45f) / 2.4f) - abs(hlRight)
                                if (nd > -0.35f) {
                                    val nm = clamp01((nd + 0.35f) * 1.8f)
                                    fr = fr * (1f - nm) + 244f * nm; fg = fg * (1f - nm) + 132f * nm; fb = fb * (1f - nm) + 158f * nm
                                }
                            }
                            if (abs(hlRight) < 4.2f && hlUp < -6.1f && hlUp > -9.2f) {
                                val mx = abs(hlRight) - 2.0f
                                val md = abs(hlUp - (-7.65f + mx * mx * 0.22f))
                                if (md < 0.62f) {
                                    val sm = clamp01(1f - md / 0.62f) * 0.62f
                                    fr = fr * (1f - sm) + 128f * sm; fg = fg * (1f - sm) + 92f * sm; fb = fb * (1f - sm) + 88f * sm
                                }
                            }
                        }
                    }

                    4 -> { // Siamese
                        val mask = sdSphere((hlFwd - 10f) * 0.9f, (hlUp + 1f) * 1.15f, hlRight * 0.82f, 9.6f)
                        val ears = min(sdSphere(hx - wElT.x, hy - wElT.y, hz - wElT.z, 9.5f), sdSphere(hx - wErT.x, hy - wErT.y, hz - wErT.z, 9.5f))
                        val pawsS = min(
                            min(sdSphere(hx - wFL1.x, hy - wFL1.y, hz - wFL1.z, 5.2f), sdSphere(hx - wFR1.x, hy - wFR1.y, hz - wFR1.z, 5.2f)),
                            min(sdSphere(hx - wBL1.x, hy - wBL1.y, hz - wBL1.z, 5.2f), sdSphere(hx - wBR1.x, hy - wBR1.y, hz - wBR1.z, 5.2f))
                        )
                        val dtc = min(min(cT0.eval(hx, hy, hz), cT1.eval(hx, hy, hz)), min(cT2.eval(hx, hy, hz), cT3.eval(hx, hy, hz)))
                        if (mask < 0f || ears < 0f || pawsS < 0f || dtc < 0.8f) { fr = secR; fg = secG; fb = secB }
                    }
                }

                // === TRUE 3D SURFACE-WRAPPED EYES ===
                if (hlFwd > 3.0f && headDistSq < (hdR + 1.8f) * (hdR + 1.8f)) {
                    val eyeSep = 6.55f
                    val eyeCenterY = -1.6f
                    val ex = abs(hlRight) - eyeSep
                    val ey = hlUp - eyeCenterY
                    val darkArc = (coatId == 3 || coatId == 1)

                    when {
                        isNapEyes -> {
                            val arcY = ey + 0.8f - ex * ex * 0.14f
                            if (abs(ex) < 3.6f && abs(arcY) < 0.95f) {
                                val em = clamp01(1f - abs(arcY) / 0.95f)
                                fr = fr * (1f - em) + (if (darkArc) 64f else eyeR) * em
                                fg = fg * (1f - em) + (if (darkArc) 46f else eyeG) * em
                                fb = fb * (1f - em) + (if (darkArc) 34f else eyeB) * em
                            }
                        }
                        isHappyEyes -> {
                            val arcY = ey - 0.8f + ex * ex * 0.16f
                            if (abs(ex) < 3.5f && abs(arcY) < 0.95f) {
                                val em = clamp01(1f - abs(arcY) / 0.95f)
                                fr = fr * (1f - em) + (if (darkArc) 64f else eyeR) * em
                                fg = fg * (1f - em) + (if (darkArc) 46f else eyeG) * em
                                fb = fb * (1f - em) + (if (darkArc) 34f else eyeB) * em
                            }
                        }
                        isDizzyEyes -> {
                            val distE = sqrt(ex * ex + ey * ey)
                            if (distE < 4.2f) {
                                val ang = atan2(ey, ex) + totalTime * 9.5f * (if (hlRight >= 0f) 1f else -1f)
                                val spiral = sin(distE * 3.8f - ang)
                                if (spiral > 0.25f) {
                                    val sm = clamp01((spiral - 0.25f) * 3f)
                                    fr = fr * (1f - sm) + (if (darkArc) 72f else eyeR) * sm
                                    fg = fg * (1f - sm) + (if (darkArc) 54f else eyeG) * sm
                                    fb = fb * (1f - sm) + (if (darkArc) 38f else eyeB) * sm
                                }
                            }
                        }
                        else -> {
                            val bigDoe = darkArc
                            val erx = if (bigDoe) 4.35f else 3.75f
                            val ery = (if (bigDoe) 4.78f else 4.35f) * eyeOpen
                            if (eyeOpen < 0.24f) {
                                if (abs(ex) < 3.6f && abs(ey) < 0.9f) {
                                    fr = if (bigDoe) 60f else eyeR
                                    fg = if (bigDoe) 44f else eyeG
                                    fb = if (bigDoe) 34f else eyeB
                                }
                            } else {
                                val normE = sqrt((ex * ex) / (erx * erx) + (ey * ey) / (ery * ery))
                                val lidCutY = ery * (1f - sleepyLid * 1.45f)
                                if (normE < 1.08f && ey < lidCutY) {
                                    val irisMask = clamp01((1.05f - normE) * 6.5f)
                                    val pShiftR = (lookX * 0.85f).coerceIn(-0.9f, 0.9f)
                                    val pShiftY = (-lookY * 0.95f).coerceIn(-0.9f, 0.9f)
                                    val pex = (if (hlRight >= 0f) hlRight - eyeSep else hlRight + eyeSep) - pShiftR
                                    val pey = ey - pShiftY
                                    var erColR = eyeR; var erColG = eyeG; var erColB = eyeB

                                    if (bigDoe) {
                                        val isc = if (coatId == 1) 0.88f else 0.84f
                                        val psc = if (coatId == 1) 0.62f else 0.64f
                                        val normIris = sqrt((pex * pex) / ((erx * isc) * (erx * isc)) + (pey * pey) / ((ery * (isc + 0.02f)) * (ery * (isc + 0.02f))))
                                        val normPup = sqrt((pex * pex) / ((erx * psc) * (erx * psc)) + (pey * pey) / ((ery * (psc + 0.02f)) * (ery * (psc + 0.02f))))
                                        erColR = 248f; erColG = 248f; erColB = 246f
                                        if (normIris < 1.02f) {
                                            val im = clamp01((1.02f - normIris) * 6f)
                                            val irR: Float; val irG: Float; val irB: Float
                                            if (coatId == 1) {
                                                val gg = clamp01((0.98f - normIris) * 2.2f)
                                                irR = 72f + gg * 82f; irG = 148f + gg * 76f; irB = 82f + gg * 64f
                                            } else {
                                                irR = if (normIris > 0.84f) 68f else eyeR
                                                irG = if (normIris > 0.84f) 62f else eyeG
                                                irB = if (normIris > 0.84f) 44f else eyeB
                                            }
                                            erColR = erColR * (1f - im) + irR * im
                                            erColG = erColG * (1f - im) + irG * im
                                            erColB = erColB * (1f - im) + irB * im
                                        }
                                        if (normPup < 1.02f) {
                                            val pm = clamp01((1.02f - normPup) * 6.5f)
                                            erColR = erColR * (1f - pm) + pupR * pm
                                            erColG = erColG * (1f - pm) + pupG * pm
                                            erColB = erColB * (1f - pm) + pupB * pm
                                        }
                                        val linerStart = if (coatId == 1) 0.84f else 0.90f
                                        if (normE > linerStart) {
                                            val rm = clamp01((normE - linerStart) / (1.04f - linerStart))
                                            erColR = erColR * (1f - rm) + 24f * rm
                                            erColG = erColG * (1f - rm) + 20f * rm
                                            erColB = erColB * (1f - rm) + 18f * rm
                                        }
                                        val sp1 = sqrt((pex - 1.15f) * (pex - 1.15f) + (pey - 1.35f) * (pey - 1.35f))
                                        val sp2 = sqrt((pex + 1.05f) * (pex + 1.05f) + (pey + 1.25f) * (pey + 1.25f))
                                        if (sp1 < 1.18f) {
                                            val sm = clamp01((1.18f - sp1) * 2.5f)
                                            erColR = erColR * (1f - sm) + 255f * sm; erColG = erColG * (1f - sm) + 255f * sm; erColB = erColB * (1f - sm) + 255f * sm
                                        } else if (sp2 < 0.62f) {
                                            val sm = clamp01((0.62f - sp2) * 2.2f) * 0.72f
                                            erColR = erColR * (1f - sm) + 255f * sm; erColG = erColG * (1f - sm) + 255f * sm; erColB = erColB * (1f - sm) + 255f * sm
                                        }
                                    } else {
                                        val prx = erx * 0.70f; val pry = ery * 0.72f
                                        val normP = sqrt((pex * pex) / (prx * prx) + (pey * pey) / (pry * pry))
                                        if (normP < 1.05f) {
                                            val pm = clamp01((1.02f - normP) * 6.5f)
                                            erColR = erColR * (1f - pm) + pupR * pm
                                            erColG = erColG * (1f - pm) + pupG * pm
                                            erColB = erColB * (1f - pm) + pupB * pm
                                            if (!ringEyes && pex < -0.5f && pey > 0.4f && normP < 0.55f) {
                                                erColR = 255f; erColG = 255f; erColB = 255f
                                            }
                                        }
                                    }
                                    val finalE = irisMask * clamp01((lidCutY - ey) * 2.5f)
                                    fr = fr * (1f - finalE) + erColR * finalE
                                    fg = fg * (1f - finalE) + erColG * finalE
                                    fb = fb * (1f - finalE) + erColB * finalE
                                }
                            }
                        }
                    }

                    if (meowAmt > 0.05f && abs(hlRight) < 2.2f && abs(hlUp - (eyeCenterY - 5.2f)) < (1.0f + meowAmt * 1.8f)) {
                        fr = 244f; fg = 132f; fb = 154f
                    }
                }

                val rgbIdx = idx * 3
                rgbBuf[rgbIdx] = clamp255(fr)
                rgbBuf[rgbIdx + 1] = clamp255(fg)
                rgbBuf[rgbIdx + 2] = clamp255(fb)
            }
        }

        // === PASS 2: CREASE LINES + THIN WHITE STICKER OUTLINE + 3D GROUND SHADOW ===
        val rInt = ceil(stickerPx + 1f).toInt()
        val outerRimPx = stickerPx + 0.65f
        val outerRimR2 = outerRimPx * outerRimPx
        val shCx = wPel.x * 0.45f + wChs.x * 0.55f + 3.5f
        val shCy = (wPel.z * 0.45f + wChs.z * 0.55f) * pitchSin + 3.0f

        for (py in minPy..maxPy) {
            val rowBase = py * w
            val ly = (py - cy) * invScale
            val shDy = (ly - shCy) / 8.5f
            val shDy2 = shDy * shDy

            for (px in minPx..maxPx) {
                val idx = rowBase + px
                val catMask = maskBuf[idx]

                val lx = (px - cx) * invScale
                val shDx = (lx - shCx) / 23f
                val shDist2 = shDx * shDx + shDy2
                var outA = if (shDist2 < 1f) (1f - shDist2) * (1f - shDist2) * 0.16f else 0f
                var outR = 0f; var outG = 0f; var outB = 0f

                if (catMask >= 0.999f) {
                    val rgbIdx = idx * 3
                    var fr = rgbBuf[rgbIdx].toFloat()
                    var fg = rgbBuf[rgbIdx + 1].toFloat()
                    var fb = rgbBuf[rgbIdx + 2].toFloat()

                    val dC = depthBuf[idx]
                    var maxJump = 0f
                    if (px > minPx && maskBuf[idx - 1] > 0.8f) { val j = depthBuf[idx - 1] - dC; if (j > maxJump) maxJump = j }
                    if (px < maxPx && maskBuf[idx + 1] > 0.8f) { val j = depthBuf[idx + 1] - dC; if (j > maxJump) maxJump = j }
                    if (py > minPy && maskBuf[idx - w] > 0.8f) { val j = depthBuf[idx - w] - dC; if (j > maxJump) maxJump = j }
                    if (py < maxPy && maskBuf[idx + w] > 0.8f) { val j = depthBuf[idx + w] - dC; if (j > maxJump) maxJump = j }
                    if (maxJump > 5.2f) {
                        val cr = clamp01((maxJump - 5.2f) / 6f)
                        if (coatId == 0) {
                            val add = cr * 42f; fr += add; fg += add; fb += add * 1.05f
                        } else {
                            val mul = 1f - cr * 0.16f; fr *= mul; fg *= mul; fb *= mul
                        }
                    }
                    outR = fr; outG = fg; outB = fb; outA = 1f
                } else {
                    var minD2 = 1e9f
                    val y0 = max(minPy, py - rInt); val y1 = min(maxPy, py + rInt)
                    val x0 = max(minPx, px - rInt); val x1 = min(maxPx, px + rInt)
                    for (ny in y0..y1) {
                        val dy = ny - py; val dy2 = dy * dy; val nRow = ny * w
                        for (nx in x0..x1) {
                            if (maskBuf[nRow + nx] > 0.45f) {
                                val dx = nx - px
                                val d2 = (dx * dx + dy2).toFloat()
                                if (d2 < minD2) minD2 = d2
                            }
                        }
                    }
                    if (minD2 <= outerRimR2 + 2f) {
                        val distPx = sqrt(minD2)
                        val stickerCov = clamp01(stickerPx + 0.55f - distPx)
                        val rimCov = clamp01(outerRimPx + 0.7f - distPx) * (if (coatId == 5) 0.24f else 0.14f)
                        outA = max(outA, rimCov)
                        if (stickerCov > 0.001f) {
                            outR = outR * (1f - stickerCov) + 255f * stickerCov
                            outG = outG * (1f - stickerCov) + 255f * stickerCov
                            outB = outB * (1f - stickerCov) + 255f * stickerCov
                            outA = stickerCov + outA * (1f - stickerCov)
                        }
                    }
                    if (catMask > 0.001f) {
                        val rgbIdx = idx * 3
                        var fr = rgbBuf[rgbIdx].toFloat()
                        var fg = rgbBuf[rgbIdx + 1].toFloat()
                        var fb = rgbBuf[rgbIdx + 2].toFloat()
                        if (coatId == 5 || coatId == 2) {
                            fr = fr * 0.80f + 56f * 0.20f; fg = fg * 0.80f + 62f * 0.20f; fb = fb * 0.80f + 74f * 0.20f
                        }
                        outR = outR * (1f - catMask) + fr * catMask
                        outG = outG * (1f - catMask) + fg * catMask
                        outB = outB * (1f - catMask) + fb * catMask
                        outA = catMask + outA * (1f - catMask)
                    }
                }

                outA *= cat.currentOpacity
                if (outA > 0.003f) {
                    val a = clamp255(outA * 255f)
                    val r = clamp255(outR)
                    val g = clamp255(outG)
                    val b = clamp255(outB)
                    pixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }

        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)

        // Draw dot strictly UNDERNEATH cat if caller provided a target dot coordinate!
        val drawScale = visualSizePx / 118.0f
        if (!dotScreenX.isNaN() && !dotScreenY.isNaN()) {
            val dotR = 5.2f * drawScale
            fillPaint.color = Color.WHITE
            canvas.drawCircle(dotScreenX, dotScreenY, dotR + 2.1f * drawScale, fillPaint)
            fillPaint.color = Color.rgb(12, 12, 16)
            canvas.drawCircle(dotScreenX, dotScreenY, dotR, fillPaint)
        }

        // Draw crisp 3D cat Bitmap
        val halfW = visualSizePx * 0.50f
        val topY = drawCy - visualSizePx * 0.65f
        dstRect.set(drawCx - halfW, topY, drawCx + halfW, topY + visualSizePx)
        canvas.drawBitmap(bitmap, null, dstRect, bmpPaint)

        // Draw crisp vector 3D colorful skeleton if enabled
        if (showBones) {
            drawSkeletonOverlay(canvas, drawCx, drawCy, drawScale, cat)
        }

        // Draw full-DPI particles, 7 orbiting dizzy stars, purr arcs, MEOW! bubble, swat burst!
        canvas.save()
        canvas.translate(drawCx, drawCy)
        canvas.scale(drawScale, drawScale)
        drawParticles(canvas, cat)

        val headSx = wHd.x
        val headSy = -wHd.y * pitchCos + wHd.z * pitchSin

        if (cat.dizzyTimer > 0f) {
            val haloX = headSx
            val haloY = headSy - 21f
            val fade = clamp01(cat.dizzyTimer / 0.35f) * cat.currentOpacity
            val baseAng = cat.totalTime * 4.6f
            for (i in 0 until 7) {
                val a = baseAng + i * (PI.toFloat() * 2f / 7f)
                val cs = cos(a); val sn = sin(a)
                val bob = sin(cat.totalTime * 6f + i * 1.7f) * 1.4f
                val sx = haloX + cs * 20.5f
                val sy = haloY + sn * 6.8f + bob
                val depthScale = 0.78f + 0.34f * ((sn + 1f) * 0.5f)
                val alpha = (fade * (0.65f + 0.35f * ((sn + 1f) * 0.5f)) * 250f).toInt()
                if (alpha > 4) drawOrbitStar(canvas, sx, sy, 3.0f * depthScale, a * 0.6f, alpha)
            }
        }

        if (pose.purrBlend > 0.15f) {
            val vib = sin(cat.totalTime * 26f) * 1.2f
            val pa = (200f * pose.purrBlend * cat.currentOpacity).toInt()
            val pyC = -17f
            drawPurrArcPair(canvas, -29f - vib, pyC - 9f, 10f, 18f, 138f, 84f, pa)
            drawPurrArcPair(canvas, -34f - vib, pyC - 11f, 12f, 22f, 142f, 76f, pa)
            drawPurrArcPair(canvas, 19f + vib, pyC - 9f, 10f, 18f, -42f, 84f, pa)
            drawPurrArcPair(canvas, 22f + vib, pyC - 11f, 12f, 22f, -38f, 76f, pa)
        }

        if (cat.meowTimer > 0f) {
            val tNorm = clamp01(cat.meowTimer / 1.05f)
            val pop = if (tNorm > 0.82f) clamp01((1f - tNorm) / 0.18f) else 1f
            val fadeOut = if (tNorm < 0.25f) tNorm / 0.25f else 1f
            val bScale = 0.65f + 0.35f * sin(pop * PI.toFloat() * 0.5f)
            val ba = (248f * fadeOut * cat.currentOpacity).toInt()
            if (ba > 8) drawMeowBubble(canvas, headSx - 4f, headSy - 36f, bScale, ba)
        }

        canvas.restore()

        // Swat radial burst ticks around target dot
        if (!dotScreenX.isNaN() && !dotScreenY.isNaN() && cat.swatImpactTimer > 0f) {
            val maxDur = if (cat.swatPawSide == 0) 0.38f else 0.30f
            val tNorm = clamp01(cat.swatImpactTimer / maxDur)
            val expand = (1f - tNorm) * (if (cat.swatPawSide == 0) 11f else 7.5f) * drawScale
            val ta = (235f * tNorm * cat.currentOpacity).toInt()
            val angles = if (cat.swatPawSide == 0) {
                floatArrayOf(0f, 0.78f, 1.57f, 2.35f, 3.14f, -2.35f, -1.57f, -0.78f)
            } else {
                floatArrayOf(-2.45f, -1.85f, -1.25f, 0.35f, 2.75f)
            }
            val r0 = (9.5f * drawScale) + expand
            val r1 = r0 + (7.5f * tNorm + 3.0f) * drawScale
            for (ang in angles) {
                val ca = cos(ang); val sa = sin(ang)
                strokePaint.color = Color.argb(ta, 255, 255, 255); strokePaint.strokeWidth = 3.6f * drawScale
                canvas.drawLine(dotScreenX + ca * r0, dotScreenY + sa * r0, dotScreenX + ca * r1, dotScreenY + sa * r1, strokePaint)
                strokePaint.color = Color.argb(ta, 24, 24, 28); strokePaint.strokeWidth = 1.8f * drawScale
                canvas.drawLine(dotScreenX + ca * r0, dotScreenY + sa * r0, dotScreenX + ca * r1, dotScreenY + sa * r1, strokePaint)
            }
        }
    }

    private fun drawPurrArcPair(c: Canvas, l: Float, t: Float, w: Float, h: Float, start: Float, sweep: Float, a: Int) {
        tmpRect.set(l, t, l + w, t + h)
        strokePaint.color = Color.argb((a * 0.85f).toInt(), 255, 255, 255); strokePaint.strokeWidth = 3.0f
        c.drawArc(tmpRect, start, sweep, false, strokePaint)
        strokePaint.color = Color.argb(a, 95, 95, 100); strokePaint.strokeWidth = 1.4f
        c.drawArc(tmpRect, start, sweep, false, strokePaint)
    }

    private fun drawParticles(c: Canvas, cat: CatState) {
        for (i in 0 until cat.particles.size) {
            val p = cat.particles[i]
            val life = p.age / p.maxAge
            val fade = clamp01(if (life < 0.18f) life / 0.18f else 1f - (life - 0.18f) / 0.82f) * cat.currentOpacity
            val a = (fade * 245f).toInt()
            if (a <= 4) continue
            when (p.kind) {
                "z", "Z" -> {
                    val grow = 0.62f + 0.46f * sin(min(1f, life * 1.35f) * PI.toFloat() * 0.5f)
                    val fSize = (if (p.kind == "Z") 13.0f else 9.6f) * grow
                    val zx = p.x + sin(p.age * 4.2f) * 2.0f
                    val zy = p.y
                    textPaint.textSize = max(6f, fSize)
                    textPaint.color = Color.argb(a, 255, 255, 255)
                    c.drawText(p.kind, zx - 1.1f, zy, textPaint)
                    c.drawText(p.kind, zx + 1.1f, zy, textPaint)
                    c.drawText(p.kind, zx, zy - 1.1f, textPaint)
                    c.drawText(p.kind, zx, zy + 1.1f, textPaint)
                    textPaint.color = Color.argb(a, 18, 18, 22)
                    c.drawText(p.kind, zx, zy, textPaint)
                }
                "heart", "goldheart" -> {
                    val col = if (p.kind == "goldheart") Color.argb(a, 240, 186, 54) else Color.argb(a, 240, 108, 138)
                    drawHeart(c, p.x, p.y, 5.2f * p.size, a, col)
                }
                "sparkle" -> {
                    val r = 4.6f * p.size * (0.6f + 0.4f * fade)
                    tmpPath.reset()
                    tmpPath.moveTo(p.x, p.y - r)
                    tmpPath.lineTo(p.x + r * 0.28f, p.y - r * 0.28f)
                    tmpPath.lineTo(p.x + r, p.y)
                    tmpPath.lineTo(p.x + r * 0.28f, p.y + r * 0.28f)
                    tmpPath.lineTo(p.x, p.y + r)
                    tmpPath.lineTo(p.x - r * 0.28f, p.y + r * 0.28f)
                    tmpPath.lineTo(p.x - r, p.y)
                    tmpPath.lineTo(p.x - r * 0.28f, p.y - r * 0.28f)
                    tmpPath.close()
                    fillPaint.color = Color.argb(a, 238, 186, 56)
                    c.drawPath(tmpPath, fillPaint)
                }
            }
        }
    }

    private fun drawOrbitStar(c: Canvas, x: Float, y: Float, outerR: Float, rotRad: Float, alpha: Int) {
        val innerR = outerR * 0.45f
        tmpPath.reset()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val ang = rotRad - PI.toFloat() * 0.5f + i * (PI.toFloat() / 5f)
            val px = x + cos(ang) * r
            val py = y + sin(ang) * r
            if (i == 0) tmpPath.moveTo(px, py) else tmpPath.lineTo(px, py)
        }
        tmpPath.close()
        strokePaint.color = Color.argb((alpha * 0.82f).toInt(), 255, 255, 255)
        strokePaint.strokeWidth = 1.25f
        c.drawPath(tmpPath, strokePaint)
        fillPaint.color = Color.argb(alpha, 240, 190, 56)
        c.drawPath(tmpPath, fillPaint)
    }

    private fun drawMeowBubble(c: Canvas, bx: Float, by: Float, s: Float, alpha: Int) {
        c.save()
        c.translate(bx, by)
        c.scale(s, s)
        val bw = 44f; val bh = 20f
        tmpRect.set(-bw * 0.5f, -bh * 0.5f, bw * 0.5f, bh * 0.5f)
        fillPaint.color = Color.argb(alpha, 255, 255, 255)
        strokePaint.color = Color.argb(alpha, 24, 24, 28); strokePaint.strokeWidth = 1.6f
        c.drawOval(tmpRect, fillPaint); c.drawOval(tmpRect, strokePaint)
        c.drawCircle(6.5f, bh * 0.5f + 4.5f, 2.5f, fillPaint); c.drawCircle(6.5f, bh * 0.5f + 4.5f, 2.5f, strokePaint)
        c.drawCircle(10.6f, bh * 0.5f + 9.6f, 1.6f, fillPaint); c.drawCircle(10.6f, bh * 0.5f + 9.6f, 1.6f, strokePaint)
        textPaint.textSize = 9.0f
        textPaint.color = Color.argb(alpha, 20, 20, 24)
        c.drawText("MEOW!", 0f, 3.2f, textPaint)
        c.restore()
    }

    private fun drawHeart(c: Canvas, x: Float, y: Float, s: Float, alpha: Int, col: Int) {
        tmpPath.reset()
        tmpPath.moveTo(x, y + s * 0.7f)
        tmpPath.cubicTo(x - s * 1.4f, y - s * 0.2f, x - s * 0.7f, y - s * 1.3f, x, y - s * 0.4f)
        tmpPath.cubicTo(x + s * 0.7f, y - s * 1.3f, x + s * 1.4f, y - s * 0.2f, x, y + s * 0.7f)
        tmpPath.close()
        strokePaint.color = Color.argb(alpha, 255, 255, 255); strokePaint.strokeWidth = 2.2f
        c.drawPath(tmpPath, strokePaint)
        fillPaint.color = col
        c.drawPath(tmpPath, fillPaint)
    }

    // === 3D COLORFUL SKELETON OVERLAY (Mechanism Mode!) ===
    private val tmpBone = Vec3()
    private fun projBone(lx: Float, ly: Float, lz: Float, cat: CatState, cx: Float, cy: Float, sc: Float): Pair<Float, Float> {
        val p = cat.livePose
        tmpBone.set(lx, ly, lz)
        toWorld(tmpBone, cos(cat.yaw), sin(cat.yaw), cos(p.bodyFlipRoll), sin(p.bodyFlipRoll), cos(p.scrollPitch), sin(p.scrollPitch), p.bounceY, p.squashX, p.squashY, tmpBone)
        return (cx + tmpBone.x * sc) to (cy + (-tmpBone.y * pitchCos + tmpBone.z * pitchSin) * sc)
    }

    private fun drawBoneChain(c: Canvas, pts: List<Pair<Float, Float>>, col: Int, lw: Float, jr: Float) {
        strokePaint.color = col; strokePaint.strokeWidth = lw
        for (i in 0 until pts.size - 1) {
            c.drawLine(pts[i].first, pts[i].second, pts[i + 1].first, pts[i + 1].second, strokePaint)
        }
        fillPaint.color = Color.WHITE
        strokePaint.strokeWidth = max(1.4f, lw * 0.72f)
        for (pt in pts) {
            c.drawCircle(pt.first, pt.second, jr, fillPaint)
            c.drawCircle(pt.first, pt.second, jr, strokePaint)
        }
    }

    private fun drawSkeletonOverlay(c: Canvas, cx: Float, cy: Float, sc: Float, cat: CatState) {
        val p = cat.livePose
        val pelX = p.pelvis.x - 0.5f; val pelY = p.pelvis.y + 1.8f; val pelZ = p.pelvis.z
        val chsX = p.chest.x + 0.4f; val chsY = p.chest.y + 1.2f; val chsZ = p.chest.z
        val pel = projBone(pelX, pelY, pelZ, cat, cx, cy, sc)
        val midSp = projBone((pelX + chsX) * 0.5f, (pelY + chsY) * 0.5f + 0.6f, (pelZ + chsZ) * 0.5f, cat, cx, cy, sc)
        val chs = projBone(chsX, chsY, chsZ, cat, cx, cy, sc)
        val neck = projBone(chsX + (p.head.x - chsX) * 0.45f - 0.5f, chsY + (p.head.y - chsY) * 0.45f + 0.4f, chsZ + (p.head.z - chsZ) * 0.45f, cat, cx, cy, sc)
        val hpX = p.head.x - 1.2f; val hpY = p.head.y - 0.8f; val hpZ = p.head.z
        val headP = projBone(hpX, hpY, hpZ, cat, cx, cy, sc)

        val earLB = projBone(hpX + (p.earLTip.x - hpX) * 0.52f - 0.4f, hpY + (p.earLTip.y - hpY) * 0.52f + 0.8f, hpZ + (p.earLTip.z - hpZ) * 0.52f - 1f, cat, cx, cy, sc)
        val earLT = projBone(p.earLTip.x, p.earLTip.y, p.earLTip.z, cat, cx, cy, sc)
        val earRB = projBone(hpX + (p.earRTip.x - hpX) * 0.52f - 0.4f, hpY + (p.earRTip.y - hpY) * 0.52f + 0.8f, hpZ + (p.earRTip.z - hpZ) * 0.52f + 1f, cat, cx, cy, sc)
        val earRT = projBone(p.earRTip.x, p.earRTip.y, p.earRTip.z, cat, cx, cy, sc)

        fun buildLeg(rootPt: Pair<Float, Float>, rx: Float, ry: Float, rz: Float, pr: Vec3, pm: Vec3, pt: Vec3, k: Float, dy: Float): List<Pair<Float, Float>> = listOf(
            rootPt,
            projBone(rx + (pr.x - rx) * k, ry + (pr.y - ry) * k + dy, rz + (pr.z - rz) * k, cat, cx, cy, sc),
            projBone(pm.x, pm.y, pm.z, cat, cx, cy, sc),
            projBone(pt.x, pt.y, pt.z, cat, cx, cy, sc),
            projBone(pt.x + 3.4f, pt.y - 0.4f, pt.z, cat, cx, cy, sc)
        )

        val legFL = buildLeg(chs, chsX, chsY, chsZ, p.pawFLRoot, p.pawFLMid, p.pawFLTip, 0.65f, 1.2f)
        val legFR = buildLeg(chs, chsX, chsY, chsZ, p.pawFRRoot, p.pawFRMid, p.pawFRTip, 0.65f, 1.2f)
        val legBL = buildLeg(pel, pelX, pelY, pelZ, p.pawBLRoot, p.pawBLMid, p.pawBLTip, 0.68f, 1.0f)
        val legBR = buildLeg(pel, pelX, pelY, pelZ, p.pawBRRoot, p.pawBRMid, p.pawBRTip, 0.68f, 1.0f)

        val tailPts = ArrayList<Pair<Float, Float>>(12)
        tailPts.add(pel)
        for (i in 1 until 12) {
            val u = (i - 1) / 10f; val inv = 1f - u
            val a = inv * inv; val b = 2f * inv * u; val c2 = u * u
            tailPts.add(
                projBone(
                    p.tail[0].x * a + p.tail[2].x * b + p.tail[4].x * c2,
                    p.tail[0].y * a + p.tail[2].y * b + p.tail[4].y * c2,
                    p.tail[0].z * a + p.tail[2].z * b + p.tail[4].z * c2,
                    cat, cx, cy, sc
                )
            )
        }

        val lw = max(2.2f, 0.92f * sc)
        val jr = max(2.8f, 1.12f * sc)
        val tjr = max(2.2f, 0.94f * sc)

        val colGold = Color.argb(245, 232, 184, 62)
        val colGreen = Color.argb(245, 112, 214, 152)
        val colRed = Color.argb(245, 240, 108, 128)
        val colBlue = Color.argb(245, 88, 194, 242)
        val colPurple = Color.argb(245, 178, 126, 248)

        val leftNearer = wFL0.z >= wFR0.z
        if (leftNearer) { drawBoneChain(c, legBR, colBlue, lw, jr); drawBoneChain(c, legFR, colBlue, lw, jr) }
        else { drawBoneChain(c, legBL, colRed, lw, jr); drawBoneChain(c, legFL, colRed, lw, jr) }

        drawBoneChain(c, tailPts, colPurple, lw * 1.05f, tjr)
        drawBoneChain(c, listOf(headP, earLB, earLT), colGreen, lw, jr)
        drawBoneChain(c, listOf(headP, earRB, earRT), colGreen, lw, jr)
        drawBoneChain(c, listOf(pel, midSp, chs, neck, headP), colGold, lw * 1.05f, jr)

        if (leftNearer) { drawBoneChain(c, legBL, colRed, lw, jr); drawBoneChain(c, legFL, colRed, lw, jr) }
        else { drawBoneChain(c, legBR, colBlue, lw, jr); drawBoneChain(c, legFR, colBlue, lw, jr) }
    }

    private fun smin(a: Float, b: Float, k: Float): Float {
        val h = max(k - abs(a - b), 0f) / k
        return min(a, b) - h * h * k * 0.25f
    }

    private fun sdSphere(x: Float, y: Float, z: Float, r: Float): Float =
        sqrt(x * x + y * y + z * z) - r

    private fun clamp01(v: Float): Float = if (v < 0f) 0f else if (v > 1f) 1f else v
    private fun clamp255(v: Float): Int {
        val i = (v + 0.5f).toInt()
        return if (i < 0) 0 else if (i > 255) 255 else i
    }
}
