package com.syra.catcursor

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class Vec3(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f) {
    fun set(nx: Float, ny: Float, nz: Float) { x = nx; y = ny; z = nz }
    fun set(o: Vec3) { x = o.x; y = o.y; z = o.z }
    fun lerpFrom(a: Vec3, b: Vec3, t: Float) {
        x = a.x + (b.x - a.x) * t
        y = a.y + (b.y - a.y) * t
        z = a.z + (b.z - a.z) * t
    }
    fun lerpToward(b: Vec3, t: Float) {
        x += (b.x - x) * t
        y += (b.y - y) * t
        z += (b.z - z) * t
    }
    fun distTo(b: Vec3): Float {
        val dx = b.x - x; val dy = b.y - y; val dz = b.z - z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}

class FloatingParticle(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var age: Float = 0f,
    var maxAge: Float = 1f,
    var size: Float = 1f,
    var kind: String = "z"
)

class CatPose3D {
    val pelvis = Vec3()
    var pelvisR = 11.4f

    val chest = Vec3()
    var chestR = 11.2f

    val head = Vec3()
    var headR = 16.0f
    var headYawOffset = 0f
    var headPitch = 0f
    var headRoll = 0f

    val earLBase = Vec3(); val earLTip = Vec3()
    val earRBase = Vec3(); val earRTip = Vec3()

    val pawFLRoot = Vec3(); val pawFLMid = Vec3(); val pawFLTip = Vec3(); var pawFLR = 4.55f
    val pawFRRoot = Vec3(); val pawFRMid = Vec3(); val pawFRTip = Vec3(); var pawFRR = 4.55f
    val pawBLRoot = Vec3(); val pawBLMid = Vec3(); val pawBLTip = Vec3(); var pawBLR = 4.75f
    val pawBRRoot = Vec3(); val pawBRMid = Vec3(); val pawBRTip = Vec3(); var pawBRR = 4.75f

    val tail = Array(5) { Vec3() }

    var bodyFlipRoll = 0f
    var scrollPitch = 0f
    var bounceY = 0f
    var squashX = 1f
    var squashY = 1f
    var eyeOpen = 1f
    var sleepyLid = 0f
    var eyeScale = 1f
    var sitBlend = 0f
    var stretchBlend = 0f
    var purrBlend = 0f
    var napBlend = 0f
    var eyeMood = "normal"

    fun blendToward(t: CatPose3D, a: Float) {
        pelvis.lerpToward(t.pelvis, a)
        pelvisR += (t.pelvisR - pelvisR) * a
        chest.lerpToward(t.chest, a)
        chestR += (t.chestR - chestR) * a
        head.lerpToward(t.head, a)
        headR += (t.headR - headR) * a
        headYawOffset += (t.headYawOffset - headYawOffset) * a
        headPitch += (t.headPitch - headPitch) * a
        headRoll += (t.headRoll - headRoll) * a

        earLBase.lerpToward(t.earLBase, a); earLTip.lerpToward(t.earLTip, a)
        earRBase.lerpToward(t.earRBase, a); earRTip.lerpToward(t.earRTip, a)

        pawFLRoot.lerpToward(t.pawFLRoot, a); pawFLMid.lerpToward(t.pawFLMid, a); pawFLTip.lerpToward(t.pawFLTip, a)
        pawFLR += (t.pawFLR - pawFLR) * a
        pawFRRoot.lerpToward(t.pawFRRoot, a); pawFRMid.lerpToward(t.pawFRMid, a); pawFRTip.lerpToward(t.pawFRTip, a)
        pawFRR += (t.pawFRR - pawFRR) * a
        pawBLRoot.lerpToward(t.pawBLRoot, a); pawBLMid.lerpToward(t.pawBLMid, a); pawBLTip.lerpToward(t.pawBLTip, a)
        pawBLR += (t.pawBLR - pawBLR) * a
        pawBRRoot.lerpToward(t.pawBRRoot, a); pawBRMid.lerpToward(t.pawBRMid, a); pawBRTip.lerpToward(t.pawBRTip, a)
        pawBRR += (t.pawBRR - pawBRR) * a

        bodyFlipRoll += (t.bodyFlipRoll - bodyFlipRoll) * a
        scrollPitch += (t.scrollPitch - scrollPitch) * a
        bounceY += (t.bounceY - bounceY) * a
        squashX += (t.squashX - squashX) * a
        squashY += (t.squashY - squashY) * a
        sleepyLid += (t.sleepyLid - sleepyLid) * a
        sitBlend += (t.sitBlend - sitBlend) * a
        stretchBlend += (t.stretchBlend - stretchBlend) * a
        purrBlend += (t.purrBlend - purrBlend) * a
        napBlend += (t.napBlend - napBlend) * a
        eyeScale += (t.eyeScale - eyeScale) * a
        eyeMood = t.eyeMood
    }
}

class CatState(startX: Float = 0f, startY: Float = 0f) {
    var x = startX
    var y = startY
    var vx = 0f
    var vy = 0f

    var lastTargetX = startX
    var lastTargetY = startY
    var cursorX = startX + 36f
    var cursorY = startY + 14f

    var yaw = 1.05f
    var targetYaw = 1.05f
    var walkPhase = 0f
    var speed = 0f

    var state = CatBehaviorState.SIT
    var stateTimer = 0f
    var idleTimer = 0f
    var totalTime = 0f

    var swatProgress = 0f
    var swatPawSide = -1
    var swatImpactTimer = 0f
    private var swatImpactFired = false

    var isPointerDown = false
    private var downX = 0f
    private var downY = 0f
    private var downDuration = 0f
    private var dragTotalDist = 0f
    var dragPhase = 0f
    var dragEffort = 0f

    var rollTimer = 0f
    var rollDuration = 1.85f

    var scrollRollTimer = 0f
    var scrollSpinVel = 0f
    var scrollPitchAccum = 0f

    var purrTimer = 0f
    private var purrHeartTimer = 0f

    var stretchTimer = 0f
    var stretchDuration = 2.2f

    var dizzyTimer = 0f
    var dizzyElapsed = 0f
    private var dizzySpinDir = 1f
    private var dizzyFlopSoundPlayed = false

    var meowTimer = 0f

    private var blinkTimer = 0f
    private var blinkDuration = 0f
    private var nextBlinkIn = 2.6f
    private var earTwitchTimer = 0f
    private var nextEarTwitchIn = 4.6f
    private var twitchEarSide = 1

    var lookX = 0f
    var lookY = 0f
    var currentOpacity = 1f

    val livePose = CatPose3D()
    private val targetPose = CatPose3D()
    private val tailTipLive = Vec3()
    private val tailTipVel = Vec3()
    private val tailMidLive = Vec3()
    private var poseInitialized = false

    private var isSettledAtCursor = false
    private var settledCursorX = 0f
    private var settledCursorY = 0f

    private var rapidClickCount = 0
    private var rapidClickResetTimer = 0f
    private var napSpawnZTimer = 0f
    private var wasDeepNap = false

    val particles = ArrayList<FloatingParticle>(16)
    var onSoundEvent: ((String) -> Unit)? = null

    init {
        snapPoseToTarget()
    }

    fun snapPoseToTarget() {
        buildTargetPose()
        livePose.blendToward(targetPose, 1.0f)
        tailMidLive.set(targetPose.tail[2])
        tailTipLive.set(targetPose.tail[4])
        tailTipVel.set(0f, 0f, 0f)
        evaluateSmoothBezierTail(targetPose.tail[0], tailMidLive, tailTipLive)
        livePose.eyeOpen = 1f
        poseInitialized = true
    }

    fun onTap(mx: Float, my: Float, pawSide: Int? = null) {
        cursorX = mx
        cursorY = my
        lastTargetX = mx
        lastTargetY = my
        idleTimer = 0f

        val dx = mx - x
        val dy = my - y
        if (dx * dx + dy * dy > 36f) {
            targetYaw = atan2(dy, dx)
        }
        if (state == CatBehaviorState.NAP) wakeUp(false)

        swatPawSide = pawSide ?: listOf(-1, 1, 0)[Random.nextInt(3)]
        rapidClickCount++
        rapidClickResetTimer = 0.9f
        if (rapidClickCount >= 3) {
            rapidClickCount = 0
            triggerMeow()
        }

        state = CatBehaviorState.SWAT
        stateTimer = 0f
        swatProgress = 0.001f
        swatImpactFired = false
        livePose.squashX = if (swatPawSide == 0) 0.92f else 0.95f
        livePose.squashY = if (swatPawSide == 0) 1.10f else 1.06f
    }

    fun startTouchDrag(mx: Float, my: Float) {
        isPointerDown = true
        downX = mx
        downY = my
        downDuration = 0f
        dragTotalDist = 0f
        idleTimer = 0f
        if (state == CatBehaviorState.NAP) wakeUp(false)
    }

    fun endTouchDrag() {
        isPointerDown = false
        downDuration = 0f
        if (state == CatBehaviorState.DRAG) {
            state = CatBehaviorState.SIT
            stateTimer = 0f
            dragEffort = 0f
            idleTimer = 0f
            isSettledAtCursor = false
            livePose.squashX = 0.90f
            livePose.squashY = 1.12f
            if (dragTotalDist > 40f) emitSound("chirp")
        }
    }

    fun triggerScrollRoll(velocity: Float = 18.0f) {
        if (dizzyTimer > 0f) return
        idleTimer = 0f
        if (state != CatBehaviorState.SCROLL_ROLL) {
            state = CatBehaviorState.SCROLL_ROLL
            stateTimer = 0f
            scrollPitchAccum = wrapAngle(livePose.scrollPitch)
        }
        targetYaw = (PI * 0.5).toFloat()
        scrollSpinVel = velocity.coerceIn(-36f, 36f)
        scrollRollTimer = 0.65f
        emitSound("swat")
    }

    fun triggerPurrTurn(withSound: Boolean = true) {
        state = CatBehaviorState.PURR_TURN
        stateTimer = 0f
        purrTimer = 2.3f
        purrHeartTimer = 0.15f
        idleTimer = 0f
        dizzyTimer = 0f
        spawnParticle("goldheart", -12f, -44f)
        spawnParticle("goldheart", 14f, -48f)
        if (withSound) emitSound("purr")
    }

    fun triggerStretch(withSound: Boolean = true) {
        state = CatBehaviorState.STRETCH
        stateTimer = 0f
        stretchTimer = 0f
        stretchDuration = 2.1f
        idleTimer = 0f
        targetYaw = if (cos(yaw) >= 0f) 0.55f else (PI.toFloat() - 0.55f)
        if (withSound) emitSound("chirp")
    }

    fun triggerNap() {
        state = CatBehaviorState.NAP
        stateTimer = 0f
        napSpawnZTimer = 0.20f
        wasDeepNap = false
        dizzyTimer = 0f
        targetYaw = if (cos(yaw) >= 0f) 0.82f else (PI.toFloat() - 0.82f)
        vx = 0f
        vy = 0f
    }

    fun triggerMeow() {
        meowTimer = 1.05f
        earTwitchTimer = 0.26f
        twitchEarSide = if (Random.nextBoolean()) -1 else 1
        livePose.squashX = 0.94f
        livePose.squashY = 1.07f
        emitSound("meow")
    }

    fun triggerCoatSwitchReaction() {
        if (state == CatBehaviorState.NAP) {
            state = CatBehaviorState.SIT
            stateTimer = 0f
        }
        meowTimer = 0.35f
        earTwitchTimer = 0.28f
        livePose.squashX = 0.91f
        livePose.squashY = 1.10f
        spawnParticle("heart", 0f, -44f)
        emitSound("chirp")
    }

    fun triggerDizzyDemo() {
        dizzySpinDir = if (Random.nextBoolean()) 1f else -1f
        dizzyTimer = 3.4f
        dizzyElapsed = 0f
        dizzyFlopSoundPlayed = false
        idleTimer = 0f
        state = CatBehaviorState.SIT
        emitSound("chirp")
    }

    private fun wakeUp(stretchIfWasNap: Boolean) {
        val doStretch = stretchIfWasNap && (wasDeepNap || stateTimer > 1.5f)
        wasDeepNap = false
        if (doStretch) {
            triggerStretch(true)
            stretchDuration = 1.65f
        } else {
            state = CatBehaviorState.SIT
            stateTimer = 0f
            livePose.squashX = 0.92f
            livePose.squashY = 1.09f
            if (stretchIfWasNap) {
                meowTimer = 0.65f
                emitSound("chirp")
            }
        }
    }

    private fun emitSound(name: String) {
        onSoundEvent?.invoke(name)
    }

    fun getLiveHeadScreenPos(out: FloatArray) {
        val pose = livePose
        var lx = pose.head.x
        var ly = pose.head.y
        var lz = pose.head.z
        if (abs(pose.bodyFlipRoll) > 0.001f) {
            val cosF = cos(pose.bodyFlipRoll)
            val sinF = sin(pose.bodyFlipRoll)
            val cyF = ly - 13.0f
            ly = cyF * cosF - lz * sinF + 13.0f
            lz = cyF * sinF + lz * cosF
        }
        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val wx = (lx * cosY - lz * sinY) * pose.squashX
        var wz = (lx * sinY + lz * cosY) * pose.squashX
        var wy = (ly + pose.bounceY) * pose.squashY
        if (abs(pose.scrollPitch) > 0.001f) {
            val cosP = cos(pose.scrollPitch)
            val sinP = sin(pose.scrollPitch)
            val centerY = 14.0f + pose.bounceY * pose.squashY
            val dyP = wy - centerY
            wy = dyP * cosP - wz * sinP + centerY
            wz = dyP * sinP + wz * cosP
        }
        out[0] = wx
        out[1] = -wy * 0.848f + wz * 0.53f
    }

    private val tmpHead = FloatArray(2)

    private fun spawnNapZ(bigZ: Boolean) {
        getLiveHeadScreenPos(tmpHead)
        val faceSign = if (cos(yaw) >= 0f) 1f else -1f
        particles.add(
            FloatingParticle(
                x = tmpHead[0] + faceSign * 3.5f + (Random.nextFloat() * 2.4f - 1.2f),
                y = tmpHead[1] - 10.5f,
                vx = faceSign * 5.2f,
                vy = -14.5f,
                age = 0f,
                maxAge = 1.85f,
                size = if (bigZ) 1.15f else 0.85f,
                kind = if (bigZ) "Z" else "z"
            )
        )
    }

    fun spawnParticle(kind: String, ox: Float, oy: Float) {
        val isSparkle = (kind == "sparkle")
        val isZ = (kind == "z" || kind == "Z")
        particles.add(
            FloatingParticle(
                x = ox + (Random.nextFloat() * 6f - 3f),
                y = oy,
                vx = when {
                    isSparkle -> Random.nextFloat() * 24f - 12f
                    isZ -> 4.5f
                    else -> Random.nextFloat() * 12f - 6f
                },
                vy = when {
                    isSparkle -> -(Random.nextFloat() * 16f + 6f)
                    isZ -> -16f
                    else -> -24f
                },
                age = 0f,
                maxAge = when {
                    isSparkle -> 0.95f
                    isZ -> 1.95f
                    else -> 1.15f
                },
                size = when {
                    isSparkle -> 0.85f + Random.nextFloat() * 0.35f
                    kind == "Z" -> 1.18f
                    else -> 0.88f
                },
                kind = kind
            )
        )
    }

    /**
     * Full interactive update loop for both Playground / Wallpaper (with moving target)
     * and Floating Pet mode (with external locomotion speed or stationary idle).
     */
    fun update(dtRaw: Float, targetX: Float, targetY: Float, cfg: CatConfig, followDist: Float, externalSpeed: Float = -1f) {
        val dt = min(0.045f, max(0.004f, dtRaw))
        totalTime += dt
        stateTimer += dt
        cursorX = targetX
        cursorY = targetY

        if (rapidClickResetTimer > 0f) {
            rapidClickResetTimer -= dt
            if (rapidClickResetTimer <= 0f) rapidClickCount = 0
        }
        if (meowTimer > 0f) meowTimer = max(0f, meowTimer - dt)
        if (swatImpactTimer > 0f) swatImpactTimer = max(0f, swatImpactTimer - dt)
        if (dizzyTimer > 0f) dizzyTimer = max(0f, dizzyTimer - dt)

        // Blink
        if (blinkDuration > 0f) {
            blinkTimer += dt
            if (blinkTimer >= blinkDuration) {
                blinkDuration = 0f
                blinkTimer = 0f
                nextBlinkIn = 2.6f + Random.nextFloat() * 3.8f
            }
        } else {
            nextBlinkIn -= dt
            if (nextBlinkIn <= 0f) {
                blinkDuration = 0.14f
                blinkTimer = 0f
            }
        }

        // Ear twitch
        if (earTwitchTimer > 0f) {
            earTwitchTimer = max(0f, earTwitchTimer - dt)
        } else {
            nextEarTwitchIn -= dt
            if (nextEarTwitchIn <= 0f) {
                earTwitchTimer = 0.20f
                twitchEarSide = if (Random.nextBoolean()) -1 else 1
                nextEarTwitchIn = 4.2f + Random.nextFloat() * 5.5f
            }
        }

        val moveDx = targetX - lastTargetX
        val moveDy = targetY - lastTargetY
        val targetMoved = sqrt(moveDx * moveDx + moveDy * moveDy)

        if (externalSpeed >= 0f) {
            // Floating pet direct-drive mode (window position already moves in FloatingCatService)
            if (externalSpeed > 10f) {
                idleTimer = 0f
                if (state == CatBehaviorState.NAP) wakeUp(false)
            } else {
                idleTimer += dt
            }
        } else {
            if (targetMoved > 2.0f) {
                lastTargetX = targetX
                lastTargetY = targetY
                idleTimer = 0f
                if (isSettledAtCursor) {
                    val sdX = targetX - settledCursorX
                    val sdY = targetY - settledCursorY
                    if (sdX * sdX + sdY * sdY > 81f) isSettledAtCursor = false
                }
                if (state == CatBehaviorState.NAP && targetMoved > 6f) {
                    isSettledAtCursor = false
                    wakeUp(true)
                }
            } else {
                idleTimer += dt
            }
        }

        if (isPointerDown && dizzyTimer <= 0f && externalSpeed < 0f) {
            idleTimer = 0f
            downDuration += dt
            val ddx = targetX - downX
            val ddy = targetY - downY
            val downMove = sqrt(ddx * ddx + ddy * ddy)
            if (state != CatBehaviorState.DRAG && downDuration >= 0.35f && downMove >= 10f) {
                state = CatBehaviorState.DRAG
                stateTimer = 0f
                swatProgress = 0f
                dragEffort = 0.45f
                isSettledAtCursor = false
            }
        }

        val catToMouseX = targetX - x
        val catToMouseY = targetY - y
        val catToMouseDist = sqrt(catToMouseX * catToMouseX + catToMouseY * catToMouseY)

        when {
            dizzyTimer > 0f -> {
                speed = 0f
                dizzyElapsed += dt
                if (dizzyElapsed < 0.95f) {
                    val u = dizzyElapsed / 0.95f
                    val spinVel = (14.5f * (1f - u * 0.55f)) * dizzySpinDir
                    yaw = wrapAngle(yaw + spinVel * dt)
                    targetYaw = yaw
                } else {
                    targetYaw = if (cos(yaw) >= 0f) 0.16f else (PI.toFloat() - 0.16f)
                    if (!dizzyFlopSoundPlayed) {
                        dizzyFlopSoundPlayed = true
                        emitSound("swat")
                    }
                }
            }

            state == CatBehaviorState.DRAG -> {
                if (!isPointerDown && externalSpeed < 0f) {
                    state = CatBehaviorState.SIT
                    stateTimer = 0f
                    dragEffort = 0f
                } else if (externalSpeed >= 0f) {
                    dragPhase += max(30f, externalSpeed) * dt * 0.045f
                    dragEffort = 0.85f
                } else {
                    val dragDist = max(24f, followDist * 0.72f)
                    var actualDist = 0f
                    if (catToMouseDist > dragDist + 1f) {
                        val nx = catToMouseX / catToMouseDist
                        val ny = catToMouseY / catToMouseDist
                        val tx = targetX - nx * dragDist
                        val ty = targetY - ny * dragDist
                        val snap = 0.82f
                        val dxA = (tx - x) * snap
                        val dyA = (ty - y) * snap
                        x += dxA; y += dyA
                        actualDist = sqrt(dxA * dxA + dyA * dyA)
                        targetYaw = atan2(catToMouseY, catToMouseX)
                    }
                    if (actualDist > 0.4f) {
                        dragTotalDist += actualDist
                        dragPhase += actualDist * (0.14f / max(0.75f, cfg.scale))
                        speed += ((actualDist / dt) - speed) * (1f - exp(-14f * dt))
                        dragEffort += (1f - dragEffort) * (1f - exp(-14f * dt))
                    } else {
                        speed *= 0.001f.pow(dt)
                        dragEffort += (0.16f - dragEffort) * (1f - exp(-10f * dt))
                    }
                }
            }

            state == CatBehaviorState.SWAT -> {
                val swatSpeed = if (swatPawSide == 0) 1.60f else 1.85f
                swatProgress += dt * swatSpeed
                speed *= 0.02f.pow(dt)
                if (!swatImpactFired && swatProgress >= 0.55f) {
                    swatImpactFired = true
                    swatImpactTimer = if (swatPawSide == 0) 0.38f else 0.30f
                    livePose.squashX = if (swatPawSide == 0) 1.16f else 1.10f
                    livePose.squashY = if (swatPawSide == 0) 0.85f else 0.91f
                    emitSound("swat")
                }
                if (swatProgress >= 1.0f) {
                    swatProgress = 0f
                    state = CatBehaviorState.SIT
                    stateTimer = 0f
                }
            }

            state == CatBehaviorState.SCROLL_ROLL -> {
                scrollRollTimer = max(0f, scrollRollTimer - dt)
                scrollPitchAccum += scrollSpinVel * dt
                val coastDecay = if (scrollRollTimer > 0.08f) 0.30f else 0.14f
                scrollSpinVel *= coastDecay.pow(dt)
                speed = 0f
                if (scrollRollTimer <= 0f && abs(scrollSpinVel) < 1.25f) {
                    livePose.scrollPitch = wrapAngle(scrollPitchAccum)
                    scrollPitchAccum = 0f
                    scrollSpinVel = 0f
                    state = CatBehaviorState.SIT
                    stateTimer = 0f
                }
            }

            state == CatBehaviorState.PURR_TURN -> {
                purrTimer -= dt
                speed = 0f
                yaw = wrapAngle(yaw + 3.1f * dt)
                targetYaw = yaw
                purrHeartTimer -= dt
                if (purrHeartTimer <= 0f) {
                    purrHeartTimer = 0.52f
                    spawnParticle("goldheart", Random.nextFloat() * 26f - 13f, -46f)
                }
                if (purrTimer <= 0f) {
                    state = CatBehaviorState.SIT
                    stateTimer = 0f
                }
            }

            state == CatBehaviorState.STRETCH -> {
                stretchTimer += dt
                speed = 0f
                if (stretchTimer >= stretchDuration) {
                    state = CatBehaviorState.SIT
                    stateTimer = 0f
                }
            }

            state == CatBehaviorState.NAP -> {
                speed = 0f
                if (stateTimer > 3.5f) wasDeepNap = true
                napSpawnZTimer -= dt
                if (napSpawnZTimer <= 0f) {
                    napSpawnZTimer = 0.85f
                    val bigZ = ((stateTimer * 1.15f).toInt() % 2) == 1
                    spawnNapZ(bigZ)
                }
                if (externalSpeed < 0f && catToMouseDist > followDist * 1.35f) {
                    isSettledAtCursor = false
                    wakeUp(true)
                }
            }

            externalSpeed >= 0f -> {
                // Floating desktop pet locomotion driven by FloatingCatService
                if (externalSpeed > 12f) {
                    state = CatBehaviorState.WALK
                    speed += (externalSpeed - speed) * (1f - exp(-14f * dt))
                    walkPhase += min(14.5f * dt, externalSpeed * dt * 0.055f)
                } else {
                    speed *= 0.001f.pow(dt)
                    if (speed < 10f) {
                        speed = 0f
                        if (state == CatBehaviorState.WALK) {
                            state = CatBehaviorState.SIT
                            stateTimer = 0f
                        }
                        if (cfg.autoNap && idleTimer >= 2.2f) {
                            triggerNap()
                        }
                    }
                }
            }

            else -> {
                val pulling = catToMouseDist > followDist + 1.5f
                if (pulling) {
                    isSettledAtCursor = false
                    val nx = catToMouseX / catToMouseDist
                    val ny = catToMouseY / catToMouseDist
                    val tx = targetX - nx * followDist
                    val ty = targetY - ny * followDist
                    val stepX = tx - x
                    val stepY = ty - y
                    val stepDist = sqrt(stepX * stepX + stepY * stepY)
                    val snap = if (stepDist > 70f) 0.90f else (1f - exp(-22f * dt))
                    val dxA = stepX * snap
                    val dyA = stepY * snap
                    val actualDist = sqrt(dxA * dxA + dyA * dyA)
                    x += dxA; y += dyA
                    vx = dxA / dt; vy = dyA / dt
                    val instSpeed = (actualDist / dt) * 0.55f
                    speed += (instSpeed - speed) * (1f - exp(-15f * dt))
                    if (actualDist > 0.4f) {
                        state = CatBehaviorState.WALK
                        val rawDPhase = actualDist * 0.065f
                        walkPhase += min(rawDPhase, 15.5f * dt)
                        targetYaw = atan2(catToMouseY, catToMouseX)
                    }
                } else {
                    speed *= 0.0005f.pow(dt)
                    vx = 0f; vy = 0f
                    if (speed < 12f) {
                        speed = 0f
                        if (state == CatBehaviorState.WALK) {
                            state = CatBehaviorState.SIT
                            stateTimer = 0f
                        }
                        if (!isSettledAtCursor) {
                            isSettledAtCursor = true
                            settledCursorX = targetX
                            settledCursorY = targetY
                            if (catToMouseDist > 6f) {
                                val rawYaw = atan2(catToMouseY, catToMouseX)
                                targetYaw = if (rawYaw < -0.55f && rawYaw > -2.59f) {
                                    if (catToMouseX >= 0f) 0.45f else (PI.toFloat() - 0.45f)
                                } else rawYaw
                            }
                        }
                        if (cfg.autoNap && idleTimer >= 2.0f) {
                            triggerNap()
                        }
                    }
                }
            }
        }

        // Smooth shortest-angle Yaw turning
        val yawDiff = wrapAngle(targetYaw - yaw)
        val yawRate = if (state == CatBehaviorState.WALK || state == CatBehaviorState.SCROLL_ROLL) 16f else 9f
        yaw = wrapAngle(yaw + yawDiff * (1f - exp(-yawRate * dt)))

        // Smooth eye gaze
        val eyeDx = targetX - x
        val eyeDy = targetY - (y - 24f)
        val eyeDist = sqrt(eyeDx * eyeDx + eyeDy * eyeDy)
        var tLookX = 0f; var tLookY = 0f
        if (eyeDist > 2f) {
            val mag = min(1f, eyeDist / 120f)
            tLookX = (eyeDx / eyeDist) * mag
            tLookY = (eyeDy / eyeDist) * mag
        }
        val eyeLerp = 1f - exp(-16f * dt)
        lookX += (tLookX - lookX) * eyeLerp
        lookY += (tLookY - lookY) * eyeLerp

        buildTargetPose()
        val poseRate = when {
            state == CatBehaviorState.SWAT -> 34f
            state == CatBehaviorState.WALK && speed > 160f -> 26f
            state == CatBehaviorState.WALK || state == CatBehaviorState.DRAG || state == CatBehaviorState.SCROLL_ROLL -> 20f
            else -> 9.5f
        }
        val alpha = if (poseInitialized) (1f - exp(-poseRate * dt)) else 1f
        livePose.blendToward(targetPose, alpha)
        if (state == CatBehaviorState.SCROLL_ROLL) {
            livePose.scrollPitch = scrollPitchAccum
        }
        updateTailSpringPhysics(dt)

        if (blinkDuration > 0f) {
            val u = blinkTimer / blinkDuration
            livePose.eyeOpen = abs(cos(u * PI.toFloat()))
        } else {
            livePose.eyeOpen += (1f - livePose.eyeOpen) * (1f - exp(-22f * dt))
        }

        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.age += dt
            if (p.age >= p.maxAge) {
                particles.removeAt(i)
            } else {
                if (p.kind == "sparkle") {
                    val d = 0.25f.pow(dt)
                    p.vx *= d; p.vy *= d
                }
                p.x += p.vx * dt
                p.y += p.vy * dt
            }
            i--
        }
    }

    private fun wrapAngle(aIn: Float): Float {
        var a = aIn
        val twoPi = (PI * 2.0).toFloat()
        while (a > PI) a -= twoPi
        while (a < -PI) a += twoPi
        return a
    }

    private fun clamp01(v: Float): Float = if (v < 0f) 0f else if (v > 1f) 1f else v

    // ============================================================
    // 100% FAITHFUL PLUMP 3D ARTICULATED POSE GENERATOR
    // ============================================================
    private fun buildTargetPose() {
        val p = targetPose
        val t = totalTime
        val breathe = sin(t * 2.1f)
        val earLFlick = if (earTwitchTimer > 0f && twitchEarSide < 0) sin(earTwitchTimer * 30f) * 2.6f else 0f
        val earRFlick = if (earTwitchTimer > 0f && twitchEarSide > 0) sin(earTwitchTimer * 30f) * 2.6f else 0f

        p.bodyFlipRoll = 0f
        p.scrollPitch = 0f
        p.bounceY = 0f
        p.squashX = 1f
        p.squashY = 1f
        p.sleepyLid = 0f
        p.sitBlend = 0f
        p.stretchBlend = 0f
        p.purrBlend = 0f
        p.napBlend = 0f
        p.eyeScale = 1f
        p.headYawOffset = 0f
        p.headPitch = 0f
        p.headRoll = 0f
        p.eyeMood = "normal"

        // 0A. SCROLL ROLL (Curled plump kitten ball tumbling vertically)
        if (state == CatBehaviorState.SCROLL_ROLL) {
            val speedNorm = clamp01(abs(scrollSpinVel) / 28f)
            p.eyeMood = "happy"
            p.scrollPitch = scrollPitchAccum
            p.bounceY = (2.2f + speedNorm * 4.5f) + abs(sin(scrollPitchAccum)) * (1.8f + speedNorm * 3.8f)
            p.pelvis.set(-5f, 14f, 0f); p.pelvisR = 12.8f
            p.chest.set(3f, 14.5f, 0f); p.chestR = 12.6f
            p.head.set(7.6f, 18.2f, 0f); p.headR = 14.0f
            p.headYawOffset = 0.25f
            setEars3D(p, 0f, 0f, 0.85f)
            p.pawFLRoot.set(3f, 10f, -4.5f); p.pawFLTip.set(7f, 6.5f, -4.5f); p.pawFLR = 3.6f
            p.pawFRRoot.set(3f, 10f, 4.5f); p.pawFRTip.set(7f, 6.5f, 4.5f); p.pawFRR = 3.6f
            p.pawBLRoot.set(-6f, 10f, -4.5f); p.pawBLTip.set(-8f, 6.5f, -4.5f); p.pawBLR = 3.6f
            p.pawBRRoot.set(-6f, 10f, 4.5f); p.pawBRTip.set(-8f, 6.5f, 4.5f); p.pawBRR = 3.6f
            setTargetBezierTail(p, -12f, 11.5f, 0f, -15.5f, 6f, 4f, -4f, 4.5f, 8f)
            computeBentLegJoints(p, false)
            return
        }

        // 0B. PURR AND TURN
        if (state == CatBehaviorState.PURR_TURN) {
            val purrVib = sin(t * 28f) * 0.45f
            val happyStep = sin(t * 10f)
            p.eyeMood = "happy"
            p.purrBlend = 1f
            p.bounceY = abs(happyStep) * 1.8f
            p.pelvis.set(-11.2f, 16.4f + purrVib, 0f); p.pelvisR = 11.4f
            p.chest.set(5.8f, 17.2f + purrVib, 0f); p.chestR = 11.2f
            p.head.set(9.8f, 30.0f + purrVib, 0f); p.headR = 16.0f
            p.headYawOffset = 0.25f
            setEars3D(p, happyStep * 2f, -happyStep * 2f, 1.06f)
            p.pawFLRoot.set(6.8f, 13.4f, -5.8f); p.pawFLTip.set(7.4f + happyStep * 2.2f, 2.8f + max(0f, happyStep) * 3.6f, -6f); p.pawFLR = 4.55f
            p.pawFRRoot.set(6.8f, 13.4f, 5.8f); p.pawFRTip.set(7.4f - happyStep * 2.2f, 2.8f + max(0f, -happyStep) * 3.6f, 6f); p.pawFRR = 4.55f
            p.pawBLRoot.set(-11.4f, 13.2f, -6f); p.pawBLTip.set(-12f - happyStep * 2f, 2.8f + max(0f, -happyStep) * 3.2f, -6.2f); p.pawBLR = 4.75f
            p.pawBRRoot.set(-11.4f, 13.2f, 6f); p.pawBRTip.set(-12f + happyStep * 2f, 2.8f + max(0f, happyStep) * 3.2f, 6.2f); p.pawBRR = 4.75f
            val sway = sin(t * 7.5f) * 4.5f
            val rx = p.pelvis.x - 5.8f; val ry = p.pelvis.y + 3.8f
            setTargetBezierTail(p, rx, ry, 0f, rx - 4.5f, ry + 14f, sway * 0.45f, rx - 2.5f, ry + 30f, sway)
            computeBentLegJoints(p, false)
            return
        }

        // 0C. DRAG PUSH/PULL
        if (state == CatBehaviorState.DRAG) {
            val pushCycle = sin(dragPhase)
            val stretch01 = (pushCycle * 0.5f + 0.5f) * dragEffort + 0.72f * (1f - dragEffort)
            val altStep = cos(dragPhase) * 3.0f * dragEffort
            val effortVib = if (dragEffort > 0.35f) sin(t * 28f) * 0.35f * dragEffort else 0f
            p.bounceY = (1f - stretch01) * 2.2f * dragEffort
            p.pelvis.set(-10.5f - stretch01 * 5.2f, 16.5f + (1f - stretch01) * 3.2f + effortVib, 0f); p.pelvisR = 11.0f
            p.chest.set(4.8f + stretch01 * 2.2f, 10.0f + (1f - stretch01) * 2.0f, 0f); p.chestR = 10.6f
            p.head.set(10.0f + stretch01 * 2.2f, 18.2f + (1f - stretch01) * 2.2f, 0f); p.headR = 15.4f
            p.headYawOffset = 0.08f
            setEars3D(p, -1.2f * dragEffort, -1.2f * dragEffort, 1.04f)
            p.pawFLRoot.set(6.2f + stretch01 * 2.2f, 8.2f, -4.5f); p.pawFLTip.set(26.8f + stretch01 * 4.5f, 2.8f, -3.6f); p.pawFLR = 4.45f
            p.pawFRRoot.set(6.2f + stretch01 * 2.2f, 8.2f, 4.5f); p.pawFRTip.set(26.8f + stretch01 * 4.5f, 2.8f, 3.6f); p.pawFRR = 4.45f
            p.pawBLRoot.set(p.pelvis.x - 1.2f, p.pelvis.y - 3.6f, -6f); p.pawBLTip.set(p.pelvis.x - 3.2f - stretch01 * 9.5f + altStep, 2.8f + max(0f, -altStep) * 0.8f, -6.4f); p.pawBLR = 4.6f
            p.pawBRRoot.set(p.pelvis.x - 1.2f, p.pelvis.y - 3.6f, 6f); p.pawBRTip.set(p.pelvis.x - 3.2f - stretch01 * 9.5f - altStep, 2.8f + max(0f, altStep) * 0.8f, 6.4f); p.pawBRR = 4.6f
            val tSway = sin(t * 7.5f) * (1.8f + dragEffort * 2.2f)
            val rx = p.pelvis.x - 4.2f; val ry = p.pelvis.y + 5.0f
            setTargetBezierTail(p, rx, ry, 0f, rx - 2.6f, ry + 15f, tSway * 0.4f, rx + 1.8f, ry + 29f, tSway)
            computeBentLegJoints(p, false)
            return
        }

        // 1. 3-STAGE DIZZY SEQUENCE (Self-spin -> Tumble -> True upside-down 四脚朝天!)
        if (dizzyTimer > 0f) {
            p.eyeMood = "dizzy"
            if (dizzyElapsed < 0.95f) {
                val sway = sin(dizzyElapsed * 15f)
                val step = sin(dizzyElapsed * 22f)
                p.bodyFlipRoll = sway * 0.24f
                p.bounceY = abs(step) * 2.5f
                p.pelvis.set(-11.2f, 16.4f, sway * 1.5f); p.pelvisR = 11.4f
                p.chest.set(5.8f, 17.2f, -sway * 1.8f); p.chestR = 11.2f
                p.head.set(9.8f, 30.0f, sway * 2.8f); p.headR = 16.0f
                p.headYawOffset = sway * 0.35f
                setEars3D(p, sway * 3.5f, -sway * 3.5f, 1.05f)
                p.pawFLRoot.set(6.8f, 13.4f, -5.8f); p.pawFLTip.set(7.4f + step * 3.5f, 2.8f + max(0f, step) * 4.5f, -6.2f); p.pawFLR = 4.55f
                p.pawFRRoot.set(6.8f, 13.4f, 5.8f); p.pawFRTip.set(7.4f - step * 3.5f, 2.8f + max(0f, -step) * 4.5f, 6.2f); p.pawFRR = 4.55f
                p.pawBLRoot.set(-11.4f, 13.2f, -6f); p.pawBLTip.set(-12f - step * 3.5f, 2.8f + max(0f, -step) * 4.5f, -6.4f); p.pawBLR = 4.75f
                p.pawBRRoot.set(-11.4f, 13.2f, 6f); p.pawBRTip.set(-12f + step * 3.5f, 2.8f + max(0f, step) * 4.5f, 6.4f); p.pawBRR = 4.75f
                val rx = p.pelvis.x - 5.8f; val ry = p.pelvis.y + 3.8f
                setTargetBezierTail(p, rx, ry, 0f, rx - 11f, ry + 7.5f, -dizzySpinDir * 6f, rx - 21f, ry + 13f, -dizzySpinDir * 12f)
                computeBentLegJoints(p, false)
                return
            }

            val wobble = sin(t * 10f) * 1.6f
            val tumbleArc = if (dizzyElapsed < 1.30f) sin(((dizzyElapsed - 0.95f) / 0.35f) * PI.toFloat()) * 5.5f else 0f
            p.bounceY = tumbleArc
            p.pelvis.set(-10.5f, 9.2f, 0f); p.pelvisR = 11.2f
            p.chest.set(4.5f, 9.2f, 0f); p.chestR = 10.8f
            p.head.set(15.2f, 11.4f, 0.5f); p.headR = 14.6f
            p.headYawOffset = 0.45f
            p.earLBase.set(p.head.x - 0.5f, p.head.y - 6.5f, p.head.z - 7.8f)
            p.earLTip.set(p.head.x - 1.5f, p.head.y - 16.8f, p.head.z - 10.5f)
            p.earRBase.set(p.head.x - 0.5f, p.head.y - 6.5f, p.head.z + 7.8f)
            p.earRTip.set(p.head.x - 1.5f, p.head.y - 16.8f, p.head.z + 10.5f)
            val upY = 31.0f
            p.pawFLRoot.set(6.8f, 12.5f, -5.8f); p.pawFLTip.set(9.5f + wobble, upY, -7.8f); p.pawFLR = 3.8f
            p.pawFRRoot.set(6.8f, 12.5f, 5.8f); p.pawFRTip.set(4.2f - wobble, upY - 1.5f, 7.8f); p.pawFRR = 3.8f
            p.pawBLRoot.set(-10.8f, 12.5f, -5.8f); p.pawBLTip.set(-8.2f - wobble, upY - 1.0f, -7.8f); p.pawBLR = 3.9f
            p.pawBRRoot.set(-10.8f, 12.5f, 5.8f); p.pawBRTip.set(-13.8f + wobble, upY - 0.5f, 7.8f); p.pawBRR = 3.9f
            setTargetBezierTail(p, -16.5f, 8f, 0f, -30f, 8.2f, wobble * 0.3f, -43.5f, 8.6f, wobble * 0.8f)
            computeBentLegJoints(p, true)
            return
        }

        // 2. WALK <-> BOUNDING GALLOP RUN
        if (state == CatBehaviorState.WALK) {
            val ph = walkPhase
            val walkAmp = min(1f, speed / 80f)
            val sprint = clamp01((speed - 115f) / 145f)
            val g = sin(ph)
            val walkLift = abs(g) * (2.5f * walkAmp)

            val wStride = 8.4f * walkAmp
            val wStepLift = 6.2f * walkAmp
            val wfL = sin(ph + 2.3f); val wfR = sin(ph + 2.3f + PI.toFloat())
            val wbL = sin(ph); val wbR = sin(ph + PI.toFloat())

            val ext = sin(ph)
            val extL = sin(ph + 0.22f)
            val extR = sin(ph - 0.16f)
            val airArc = max(0f, sin(ph - 0.18f))
            val runLift = 1.0f + airArc * 9.2f

            p.bounceY = walkLift * (1f - sprint) + runLift * sprint
            p.squashX = 1.0f + ext * (0.07f * sprint)
            p.squashY = 1.0f / p.squashX

            val rPelX = -12.6f - ext * 4.2f; val rPelY = 17.6f - ext * 1.6f
            p.pelvis.set(lerp(-11.2f, rPelX, sprint), lerp(16.4f - g * 1.1f * walkAmp, rPelY, sprint), 0f)
            p.pelvisR = 11.4f - sprint * 0.4f
            p.chest.set(lerp(5.8f, 6.8f + ext * 2.6f, sprint), lerp(17.2f + g * 1.1f * walkAmp, 16.0f - ext * 1.2f + airArc * 1.4f, sprint), 0f)
            p.chestR = 11.2f - sprint * 0.4f
            p.head.set(lerp(9.8f, 12.2f + ext * 2.8f, sprint), lerp(30.0f + g * 0.7f * walkAmp, 28.8f - ext * 0.8f + airArc * 1.0f, sprint), 0f)
            p.headR = 16.0f - sprint * 0.2f

            val sideAmt = cos(yaw)
            if (sin(yaw) > -0.22f) {
                p.headYawOffset = (if (sideAmt >= 0f) 0.34f else -0.34f) * abs(sideAmt) * (1f - sprint * 0.55f)
            }
            setEars3D(p, earLFlick, earRFlick, 1.06f)

            p.pawFLRoot.set(lerp(6.8f, 7.6f + ext * 2.4f, sprint), lerp(13.4f, 13.2f - ext, sprint), lerp(-5.8f, -5.6f, sprint))
            p.pawFLTip.set(
                lerp(7.4f + wfL * wStride, 14.5f + extL * 11.8f, sprint),
                lerp(max(2.8f, 2.8f + max(0f, cos(ph + 2.3f)) * wStepLift), 2.8f + max(0f, -extL) * 4.8f + max(0f, extL) * 3.4f, sprint),
                lerp(-6.0f, -5.4f, sprint)
            )
            p.pawFLR = 4.55f - sprint * 0.15f

            p.pawFRRoot.set(lerp(6.8f, 7.6f + ext * 2.4f, sprint), lerp(13.4f, 13.2f - ext, sprint), lerp(5.8f, 5.6f, sprint))
            p.pawFRTip.set(
                lerp(7.4f + wfR * wStride, 13.2f + extR * 11.0f, sprint),
                lerp(max(2.8f, 2.8f + max(0f, cos(ph + 2.3f + PI.toFloat())) * wStepLift), 2.8f + max(0f, -extR) * 4.8f + max(0f, extR) * 2.6f, sprint),
                lerp(6.0f, 5.4f, sprint)
            )
            p.pawFRR = 4.55f - sprint * 0.15f

            p.pawBLRoot.set(lerp(-11.4f, rPelX - 0.8f, sprint), lerp(13.2f, rPelY - 3.6f, sprint), lerp(-6.0f, -5.8f, sprint))
            p.pawBLTip.set(
                lerp(-12.0f + wbL * wStride, -16.8f - extL * 11.4f, sprint),
                lerp(max(2.8f, 2.8f + max(0f, cos(ph)) * wStepLift), 3.0f + max(0f, extL) * 9.6f + max(0f, -extL) * 2.0f, sprint),
                lerp(-6.2f, -5.8f, sprint)
            )
            p.pawBLR = 4.75f - sprint * 0.20f

            p.pawBRRoot.set(lerp(-11.4f, rPelX - 0.8f, sprint), lerp(13.2f, rPelY - 3.6f, sprint), lerp(6.0f, 5.8f, sprint))
            p.pawBRTip.set(
                lerp(-12.0f + wbR * wStride, -15.8f - extR * 10.6f, sprint),
                lerp(max(2.8f, 2.8f + max(0f, cos(ph + PI.toFloat())) * wStepLift), 3.0f + max(0f, extR) * 8.8f + max(0f, -extR) * 2.0f, sprint),
                lerp(6.2f, 5.8f, sprint)
            )
            p.pawBRR = 4.75f - sprint * 0.20f

            val wag = sin(t * 4.5f) * 2.0f
            val rx = p.pelvis.x - 5.8f; val ry = p.pelvis.y + 3.8f
            setTargetBezierTail(
                p, rx, ry, 0f,
                rx + lerp(-6.2f, -12.6f, sprint), ry + lerp(12.2f, 9.6f + ext * 1.6f, sprint), lerp(2.8f, 0.4f, sprint),
                rx + lerp(-6.8f, -25.8f, sprint), ry + lerp(27.5f, 19.8f + ext * 3.2f, sprint), lerp(4.2f + wag, wag * 0.30f, sprint)
            )
            computeBentLegJoints(p, false)
            return
        }

        // 3. STRETCH ("Downward dog")
        if (state == CatBehaviorState.STRETCH) {
            val sAmt = sin(min(1f, stretchTimer / max(0.1f, stretchDuration)) * PI.toFloat())
            val hold = min(1f, sAmt * 2.2f)
            p.stretchBlend = hold
            p.pelvis.set(-11.0f, 17.8f + hold * 4.5f, 0f); p.pelvisR = 12.2f
            p.chest.set(3.5f, 10.2f - hold * 1.2f, 0f); p.chestR = 11.2f
            p.head.set(12.0f, 19.4f - hold * 1.0f, 0f); p.headR = 15.2f
            p.headYawOffset = 0.28f
            setEars3D(p, earLFlick, earRFlick, 1.04f)
            p.pawFLRoot.set(6f, 7.2f, -5.6f); p.pawFLTip.set(24.5f, 2.8f, -5.0f); p.pawFLR = 4.45f
            p.pawFRRoot.set(6f, 7.2f, 5.6f); p.pawFRTip.set(25.5f, 2.8f, 4.8f); p.pawFRR = 4.45f
            p.pawBLRoot.set(-12f, 14.5f, -6.2f); p.pawBLTip.set(-15f, 3.0f, -6.6f); p.pawBLR = 4.75f
            p.pawBRRoot.set(-12f, 14.5f, 6.2f); p.pawBRTip.set(-15f, 3.0f, 6.6f); p.pawBRR = 4.75f
            val sway = sin(t * 4.0f) * 2.2f
            val rx = p.pelvis.x - 4.0f; val ry = p.pelvis.y + 6.5f
            setTargetBezierTail(p, rx, ry, 0f, rx - 2.5f, ry + 17.5f, sway * 0.45f, rx - 0.5f, ry + 34.5f, sway)
            computeBentLegJoints(p, false)
            return
        }

        // 4. COZY CURLED SLEEPING LOAF (NAP)
        if (state == CatBehaviorState.NAP) {
            val b = breathe * 0.9f
            p.eyeMood = "nap"
            p.napBlend = 1f
            p.sleepyLid = 1f
            p.eyeScale = 0.94f
            p.pelvis.set(-9.5f, 11.4f + b * 0.4f, -1.5f); p.pelvisR = 13.8f + b * 0.2f
            p.chest.set(1.5f, 12.0f + b * 0.55f, 0.5f); p.chestR = 12.8f + b * 0.25f
            p.head.set(10.5f, 13.2f + b * 0.2f, 3.0f); p.headR = 14.8f
            p.headYawOffset = 0.38f
            setEars3D(p, 0f, 0f, 0.95f)
            p.pawFLRoot.set(4f, 6f, -4f); p.pawFLTip.set(11f, 3f, -2f); p.pawFLR = 3.8f
            p.pawFRRoot.set(4f, 6f, 4f); p.pawFRTip.set(12f, 3f, 4f); p.pawFRR = 3.8f
            p.pawBLRoot.set(-11f, 6f, -5f); p.pawBLTip.set(-14f, 3f, -4f); p.pawBLR = 4.0f
            p.pawBRRoot.set(-11f, 6f, 5f); p.pawBRTip.set(-13f, 3f, 5f); p.pawBRR = 4.0f
            setTargetBezierTail(p, -17f, 4.5f, 0f, -14.5f, 2.8f, 12f, 7f, 2.8f, 11.5f)
            computeBentLegJoints(p, false)
            return
        }

        // 5. SWAT (High raise -> slam down!)
        if (state == CatBehaviorState.SWAT) {
            val sp = clamp01(swatProgress)
            val isDouble = (swatPawSide == 0)
            var windUp = 0f
            var slam = 0f
            when {
                sp < 0.30f -> windUp = sin((sp / 0.30f) * PI.toFloat() * 0.5f)
                sp < 0.44f -> windUp = 1f
                sp < 0.58f -> {
                    val u = (sp - 0.44f) / 0.14f
                    windUp = 1f - u
                    slam = u * u * (3f - 2f * u)
                }
                sp < 0.78f -> slam = 1f
                else -> {
                    val u = (sp - 0.78f) / 0.22f
                    slam = 1f - u * u * (3f - 2f * u)
                }
            }
            p.eyeMood = "swat"
            if (isDouble) {
                p.bounceY = windUp * 2.5f + sin(clamp01((sp - 0.40f) / 0.20f) * PI.toFloat()) * 5.2f
                p.pelvis.set(-11f - slam * 1.6f, 15.2f - windUp * 2f + slam * 5.5f, 0f); p.pelvisR = 11.6f
                p.chest.set(5f - windUp * 5.6f + slam * 4.8f, 17.6f + windUp * 10.8f - slam * 6f, 0f); p.chestR = 11.2f
                p.head.set(8.8f - windUp * 5.4f + slam * 6.4f, 30.2f + windUp * 10.8f - slam * 7.2f, 0f); p.headR = 16.0f
                p.headYawOffset = 0.14f
                setEars3D(p, earLFlick, earRFlick, 1.06f)
                p.pawBLRoot.set(-11.4f, 13.2f + slam * 3f, -6f); p.pawBLTip.set(-12.2f - slam * 2.2f, 2.8f, -6.4f); p.pawBLR = 4.75f
                p.pawBRRoot.set(-11.4f, 13.2f + slam * 3f, 6f); p.pawBRTip.set(-12.2f - slam * 2.2f, 2.8f, 6.4f); p.pawBRR = 4.75f
                val pawX = 5.2f + windUp * 0.8f + slam * 22f
                val pawY = 2.8f + windUp * 47f
                val pawZ = 5.8f + windUp * 14.5f - slam * 2.4f
                p.pawFLRoot.set(6f - windUp * 3.6f + slam * 3.6f, 14.8f + windUp * 11.6f - slam * 4.8f, -5.8f)
                p.pawFLTip.set(pawX, pawY, -pawZ); p.pawFLR = 4.55f
                p.pawFRRoot.set(6f - windUp * 3.6f + slam * 3.6f, 14.8f + windUp * 11.6f - slam * 4.8f, 5.8f)
                p.pawFRTip.set(pawX, pawY, pawZ); p.pawFRR = 4.55f
                val rx = p.pelvis.x - 5.8f; val ry = p.pelvis.y + 4.5f
                setTargetBezierTail(p, rx, ry, 0f, rx - 4.5f, ry + 14.5f + slam * 4f, 1.5f, rx - 2f, ry + 30.5f + slam * 5f, 2.5f)
                computeBentLegJoints(p, false)
                if (windUp > 0.1f) {
                    p.pawFLMid.lerpFrom(p.pawFLRoot, p.pawFLTip, 0.5f); p.pawFLMid.y -= 1.5f * windUp; p.pawFLMid.z -= 1.8f * windUp
                    p.pawFRMid.lerpFrom(p.pawFRRoot, p.pawFRTip, 0.5f); p.pawFRMid.y -= 1.5f * windUp; p.pawFRMid.z += 1.8f * windUp
                }
            } else {
                val side = if (swatPawSide < 0) -1f else 1f
                p.pelvis.set(-11.2f - slam * 1.2f, 16.4f - windUp + slam * 3.2f, 0f); p.pelvisR = 11.4f
                p.chest.set(5.8f - windUp * 3f + slam * 4f, 17.2f + windUp * 6.4f - slam * 4.6f, -side * windUp * 2.2f); p.chestR = 11.2f
                p.head.set(9.8f - windUp * 2.8f + slam * 5f, 30.0f + windUp * 5.8f - slam * 5.2f, -side * windUp * 1.8f); p.headR = 16.0f
                p.headYawOffset = 0.22f * side
                setEars3D(p, earLFlick, earRFlick, 1.06f)
                p.pawBLRoot.set(-11.4f, 13.2f + slam * 2f, -6f); p.pawBLTip.set(-12f, 2.8f, -6.2f); p.pawBLR = 4.75f
                p.pawBRRoot.set(-11.4f, 13.2f + slam * 2f, 6f); p.pawBRTip.set(-12f, 2.8f, 6.2f); p.pawBRR = 4.75f
                val activeX = 5.4f + windUp * 1.2f + slam * 21.8f
                val activeY = 2.8f + windUp * 44f
                val activeZ = side * (6f + windUp * 14f - slam * 4.2f)
                if (swatPawSide < 0) {
                    p.pawFLRoot.set(6.4f - windUp * 2.4f + slam * 3f, 14.6f + windUp * 8.8f - slam * 4f, -5.8f)
                    p.pawFLTip.set(activeX, activeY, activeZ); p.pawFLR = 4.55f
                    p.pawFRRoot.set(6.8f, 13.4f - slam * 1.5f, 5.8f); p.pawFRTip.set(7.4f, 2.8f, 6f); p.pawFRR = 4.55f
                } else {
                    p.pawFLRoot.set(6.8f, 13.4f - slam * 1.5f, -5.8f); p.pawFLTip.set(7.4f, 2.8f, -6f); p.pawFLR = 4.55f
                    p.pawFRRoot.set(6.4f - windUp * 2.4f + slam * 3f, 14.6f + windUp * 8.8f - slam * 4f, 5.8f)
                    p.pawFRTip.set(activeX, activeY, activeZ); p.pawFRR = 4.55f
                }
                val rx = p.pelvis.x - 5.8f; val ry = p.pelvis.y + 4.0f
                setTargetBezierTail(p, rx, ry, 0f, rx - 5.5f, ry + 13.5f + slam * 3f, -side * 3f, rx - 4f, ry + 29.5f + slam * 4f, -side * 5f)
                computeBentLegJoints(p, false)
                if (windUp > 0.1f) {
                    if (swatPawSide < 0) {
                        p.pawFLMid.lerpFrom(p.pawFLRoot, p.pawFLTip, 0.5f); p.pawFLMid.y -= 1.6f * windUp; p.pawFLMid.z -= 1.8f * windUp
                    } else {
                        p.pawFRMid.lerpFrom(p.pawFRRoot, p.pawFRTip, 0.5f); p.pawFRMid.y -= 1.6f * windUp; p.pawFRMid.z += 1.8f * windUp
                    }
                }
            }
            return
        }

        // 6. 4-STAGE IDLE (Plump Stand -> Sit -> Sleepy -> Lie Down!)
        val bIdle = breathe * 0.28f
        val sitAmt = clamp01((idleTimer - 0.45f) / 0.55f)
        val sleepy = clamp01((idleTimer - 1.00f) / 0.50f)
        val lieDown = clamp01((idleTimer - 1.40f) / 0.55f)
        p.sitBlend = sitAmt * (1f - lieDown * 0.85f)
        p.napBlend = lieDown
        p.sleepyLid = sleepy * 0.56f

        p.pelvis.set(lerp(lerp(-11.2f, -6f, sitAmt), -10.2f, lieDown), lerp(lerp(16.4f, 13f, sitAmt), 11.4f, lieDown), lerp(0f, -1.2f, lieDown))
        p.pelvisR = (11.4f + sitAmt * 2.8f) * (1f - lieDown) + 13.8f * lieDown
        p.chest.set(lerp(lerp(5.8f, 3.8f, sitAmt), 2f, lieDown), lerp(lerp(17.2f + bIdle * 0.25f, 20f + bIdle * 0.25f, sitAmt), 12.2f, lieDown), lerp(0f, 0.4f, lieDown))
        p.chestR = (11.2f + sitAmt * 1.4f) * (1f - lieDown) + 12.8f * lieDown
        p.head.set(lerp(lerp(9.8f, 3.8f, sitAmt), 10.8f, lieDown), lerp(lerp(30f + bIdle * 0.35f, 34.4f + bIdle * 0.35f, sitAmt), 14f, lieDown), lerp(0f, 2.5f, lieDown))
        p.headR = (16f - sitAmt * 0.2f) * (1f - lieDown) + 14.8f * lieDown

        val sideCos = cos(yaw)
        val sideGlance = if (sin(yaw) > -0.25f) ((if (sideCos >= 0f) 0.42f else -0.42f) * abs(sideCos)) else 0f
        val desiredHeadTurn = wrapAngle(atan2(cursorY - y, cursorX - x) - yaw)
        val baseTurn = (desiredHeadTurn * 0.28f).coerceIn(-0.35f, 0.35f) + sideGlance
        p.headYawOffset = baseTurn.coerceIn(-0.55f, 0.55f) * (1f - lieDown) + 0.35f * lieDown
        setEars3D(p, earLFlick, earRFlick, 1.06f - lieDown * 0.08f)

        p.pawBLRoot.set(lerp(-11.4f, -8.4f, sitAmt), lerp(13.2f, 9.8f, sitAmt), lerp(-6f, -7.2f, sitAmt))
        p.pawBLTip.set(lerp(-12f, -10.4f, sitAmt), lerp(2.8f, 3f, sitAmt), lerp(-6.2f, -8f, sitAmt)); p.pawBLR = 4.75f
        p.pawBRRoot.set(lerp(-11.4f, -8.4f, sitAmt), lerp(13.2f, 9.8f, sitAmt), lerp(6f, 7.2f, sitAmt))
        p.pawBRTip.set(lerp(-12f, -10.4f, sitAmt), lerp(2.8f, 3f, sitAmt), lerp(6.2f, 8f, sitAmt)); p.pawBRR = 4.75f

        p.pawFLRoot.set(lerp(6.8f, 6.6f, sitAmt), lerp(13.4f, 13.4f - lieDown * 6f, sitAmt), lerp(-5.8f, -4.6f, sitAmt))
        p.pawFLTip.set(lerp(7.4f, 9.8f, sitAmt), lerp(2.8f, 3f, sitAmt), lerp(-6f, -4.5f, sitAmt)); p.pawFLR = 4.55f
        p.pawFRRoot.set(lerp(6.8f, 6.6f, sitAmt), lerp(13.4f, 13.4f - lieDown * 6f, sitAmt), lerp(5.8f, 4.6f, sitAmt))
        p.pawFRTip.set(lerp(7.4f, 9.8f, sitAmt), lerp(2.8f, 3f, sitAmt), lerp(6f, 4.5f, sitAmt)); p.pawFRR = 4.55f

        val sway = sin(t * 1.35f) * 1.4f * (1f - lieDown)
        val rStX = p.pelvis.x - 5.8f; val rStY = p.pelvis.y + 3.6f
        val rCurX = lerp(lerp(rStX, -14.5f, sitAmt), -17f, lieDown)
        val rCurY = lerp(lerp(rStY, 4.5f, sitAmt), 4.5f, lieDown)
        val mCurX = lerp(lerp(rStX - 6.2f, -28f, sitAmt), -16f, lieDown)
        val mCurY = lerp(lerp(rStY + 12.5f, 3.2f, sitAmt), 2.8f, lieDown)
        val mCurZ = lerp(lerp(3.2f, sway * 0.4f, sitAmt), 13f, lieDown)
        val eCurX = lerp(lerp(rStX - 6.4f, -42f, sitAmt), 7f, lieDown)
        val eCurY = lerp(lerp(rStY + 28f, 6f, sitAmt), 2.8f, lieDown)
        val eCurZ = lerp(lerp(4.8f + sway, sway, sitAmt), 11.5f, lieDown)
        setTargetBezierTail(p, rCurX, rCurY, 0f, mCurX, mCurY, mCurZ, eCurX, eCurY, eCurZ)
        computeBentLegJoints(p, false)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun computeBentLegJoints(p: CatPose3D, upsideDown: Boolean) {
        val s = if (upsideDown) -1f else 1f
        calcJointMid(p.pawFLRoot, p.pawFLTip, -2.6f * s, 0.8f * s, -0.3f, p.pawFLMid)
        calcJointMid(p.pawFRRoot, p.pawFRTip, -2.6f * s, 0.8f * s, 0.3f, p.pawFRMid)
        calcJointMid(p.pawBLRoot, p.pawBLTip, -3.2f * s, 1.0f * s, -0.4f, p.pawBLMid)
        calcJointMid(p.pawBRRoot, p.pawBRTip, -3.2f * s, 1.0f * s, 0.4f, p.pawBRMid)
    }

    private fun calcJointMid(root: Vec3, tip: Vec3, bx: Float, by: Float, bz: Float, out: Vec3) {
        out.lerpFrom(root, tip, 0.5f)
        val len = root.distTo(tip)
        val amt = clamp01((len - 4f) / 10f)
        out.x += bx * amt; out.y += by * amt; out.z += bz * amt
    }

    private fun setEars3D(p: CatPose3D, flickL: Float, flickR: Float, s: Float) {
        val cy = cos(p.headYawOffset)
        val sy = sin(p.headYawOffset)
        rotHead(p.head, -0.8f * s, 7.8f * s, -8.8f * s, cy, sy, p.earLBase)
        rotHead(p.head, -1.0f * s, (21.6f - abs(flickL) * 0.4f) * s, (-11.6f - flickL * 0.5f) * s, cy, sy, p.earLTip)
        rotHead(p.head, -0.8f * s, 7.8f * s, 8.8f * s, cy, sy, p.earRBase)
        rotHead(p.head, -1.0f * s, (21.6f - abs(flickR) * 0.4f) * s, (11.6f + flickR * 0.5f) * s, cy, sy, p.earRTip)
    }

    private fun rotHead(hd: Vec3, vx: Float, vy: Float, vz: Float, cy: Float, sy: Float, out: Vec3) {
        out.set(hd.x + vx * cy - vz * sy, hd.y + vy, hd.z + vx * sy + vz * cy)
    }

    private fun setTargetBezierTail(p: CatPose3D, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float) {
        for (i in 0..4) {
            val u = i * 0.25f
            val inv = 1f - u
            val a = inv * inv; val b = 2f * inv * u; val c = u * u
            p.tail[i].set(x0 * a + x1 * b + x2 * c, y0 * a + y1 * b + y2 * c, z0 * a + z1 * b + z2 * c)
        }
    }

    private fun evaluateSmoothBezierTail(p0: Vec3, p1: Vec3, p2: Vec3) {
        for (i in 0..4) {
            val u = i * 0.25f
            val inv = 1f - u
            val a = inv * inv; val b = 2f * inv * u; val c = u * u
            livePose.tail[i].set(p0.x * a + p1.x * b + p2.x * c, p0.y * a + p1.y * b + p2.y * c, p0.z * a + p1.z * b + p2.z * c)
        }
    }

    private fun updateTailSpringPhysics(dt: Float) {
        val goalRoot = targetPose.tail[0]
        val goalMid = targetPose.tail[2]
        val goalTip = targetPose.tail[4]
        val midLerp = 1f - exp(-14f * dt)
        tailMidLive.lerpToward(goalMid, midLerp)
        val kStiff = 120f; val kDamp = 22f
        tailTipVel.x += ((goalTip.x - tailTipLive.x) * kStiff - tailTipVel.x * kDamp) * dt
        tailTipVel.y += ((goalTip.y - tailTipLive.y) * kStiff - tailTipVel.y * kDamp) * dt
        tailTipVel.z += ((goalTip.z - tailTipLive.z) * kStiff - tailTipVel.z * kDamp) * dt
        tailTipLive.x += tailTipVel.x * dt
        tailTipLive.y += tailTipVel.y * dt
        tailTipLive.z += tailTipVel.z * dt
        evaluateSmoothBezierTail(goalRoot, tailMidLive, tailTipLive)
    }
}
