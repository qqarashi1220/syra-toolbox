package com.syra.catcursor

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlin.random.Random

class CatAudio(context: Context) {
    private val soundPool: SoundPool
    private val meows = IntArray(4)
    private val chirps = IntArray(2)
    private var purrId = 0
    private var swatId = 0
    private var lastPlayMs = 0L
    private var released = false

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()

        meows[0] = soundPool.load(context, R.raw.meow1, 1)
        meows[1] = soundPool.load(context, R.raw.meow2, 1)
        meows[2] = soundPool.load(context, R.raw.meow3, 1)
        meows[3] = soundPool.load(context, R.raw.meow4, 1)
        chirps[0] = soundPool.load(context, R.raw.chirp1, 1)
        chirps[1] = soundPool.load(context, R.raw.chirp2, 1)
        purrId = soundPool.load(context, R.raw.purr, 1)
        swatId = soundPool.load(context, R.raw.swat, 1)
    }

    fun play(event: String, enabled: Boolean) {
        if (released || !enabled) return
        val now = System.currentTimeMillis()
        val minGap = if (event == "swat") 75L else 180L
        if (now - lastPlayMs < minGap) return
        lastPlayMs = now

        val (sid, vol) = when (event) {
            "meow" -> meows[Random.nextInt(meows.size)] to 0.78f
            "chirp" -> chirps[Random.nextInt(chirps.size)] to 0.65f
            "purr" -> purrId to 0.70f
            "swat" -> swatId to 0.62f
            else -> return
        }
        if (sid != 0) {
            val rate = 0.96f + Random.nextFloat() * 0.08f
            soundPool.play(sid, vol, vol, 1, 0, rate)
        }
    }

    fun release() {
        if (!released) {
            released = true
            soundPool.release()
        }
    }
}
