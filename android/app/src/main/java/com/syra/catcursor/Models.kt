package com.syra.catcursor

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences

enum class CatCoatId(val id: Int) {
    BLACK(0),
    ORANGE(1),
    CALICO(2),
    TUXEDO(3),
    SIAMESE(4),
    WHITE(5);

    companion object {
        fun fromId(id: Int): CatCoatId = entries.firstOrNull { it.id == id } ?: BLACK
    }
}

enum class CatBehaviorState {
    SIT,
    WALK,
    SWAT,
    DRAG,
    ROLL,
    SCROLL_ROLL,
    PURR_TURN,
    STRETCH,
    NAP
}

data class CatPalette(
    val id: CatCoatId,
    val nameCn: String,
    val shortLabel: String,
    val baseR: Int, val baseG: Int, val baseB: Int,
    val secR: Int, val secG: Int, val secB: Int,
    val accR: Int, val accG: Int, val accB: Int,
    val belR: Int, val belG: Int, val belB: Int,
    val eyeR: Int, val eyeG: Int, val eyeB: Int,
    val pupR: Int, val pupG: Int, val pupB: Int,
    val ringEyes: Boolean
) {
    companion object {
        fun get(id: CatCoatId): CatPalette = when (id) {
            CatCoatId.ORANGE -> CatPalette(
                id = CatCoatId.ORANGE,
                nameCn = "金渐层 (翡翠绿眼)",
                shortLabel = "金渐层",
                baseR = 232, baseG = 178, baseB = 102,
                secR = 174, secG = 112, secB = 48,
                accR = 244, accG = 206, accB = 146,
                belR = 242, belG = 204, belB = 142,
                eyeR = 124, eyeG = 198, eyeB = 118,
                pupR = 14, pupG = 16, pupB = 15,
                ringEyes = false
            )
            CatCoatId.CALICO -> CatPalette(
                id = CatCoatId.CALICO,
                nameCn = "三花猫 (暖系拼色)",
                shortLabel = "三花",
                baseR = 250, baseG = 246, baseB = 238,
                secR = 236, secG = 136, secB = 48,
                accR = 38, accG = 36, accB = 40,
                belR = 255, belG = 253, belB = 249,
                eyeR = 228, eyeG = 168, eyeB = 42,
                pupR = 22, pupG = 22, pupB = 24,
                ringEyes = false
            )
            CatCoatId.TUXEDO -> CatPalette(
                id = CatCoatId.TUXEDO,
                nameCn = "甜心小猫 (倒V粉腮)",
                shortLabel = "甜心小猫",
                baseR = 34, baseG = 29, baseB = 27,
                secR = 250, secG = 249, secB = 247,
                accR = 56, accG = 48, accB = 44,
                belR = 252, belG = 250, belB = 248,
                eyeR = 158, eyeG = 148, eyeB = 98,
                pupR = 14, pupG = 14, pupB = 16,
                ringEyes = false
            )
            CatCoatId.SIAMESE -> CatPalette(
                id = CatCoatId.SIAMESE,
                nameCn = "暹罗猫 (蓝眼挖煤)",
                shortLabel = "暹罗",
                baseR = 242, baseG = 229, baseB = 206,
                secR = 74, secG = 54, secB = 44,
                accR = 112, accG = 86, accB = 70,
                belR = 248, belG = 239, belB = 224,
                eyeR = 76, eyeG = 168, eyeB = 244,
                pupR = 18, pupG = 28, pupB = 44,
                ringEyes = false
            )
            CatCoatId.WHITE -> CatPalette(
                id = CatCoatId.WHITE,
                nameCn = "小白猫 (云朵雪球)",
                shortLabel = "白猫",
                baseR = 252, baseG = 252, baseB = 254,
                secR = 228, secG = 232, secB = 240,
                accR = 240, accG = 242, accB = 247,
                belR = 255, belG = 255, belB = 255,
                eyeR = 100, eyeG = 186, eyeB = 238,
                pupR = 28, pupG = 34, pupB = 44,
                ringEyes = false
            )
            CatCoatId.BLACK -> CatPalette(
                id = CatCoatId.BLACK,
                nameCn = "黑猫 (经典贴纸)",
                shortLabel = "黑猫",
                baseR = 7, baseG = 7, baseB = 9,
                secR = 26, secG = 26, secB = 30,
                accR = 38, accG = 38, accB = 44,
                belR = 14, belG = 14, belB = 17,
                eyeR = 233, eyeG = 181, eyeB = 58,
                pupR = 7, pupG = 7, pupB = 9,
                ringEyes = true
            )
        }

        fun all(): List<CatPalette> = listOf(
            get(CatCoatId.BLACK),
            get(CatCoatId.ORANGE),
            get(CatCoatId.CALICO),
            get(CatCoatId.TUXEDO),
            get(CatCoatId.SIAMESE),
            get(CatCoatId.WHITE)
        )
    }
}

data class CatConfig(
    var coat: CatCoatId = CatCoatId.BLACK,
    var scale: Float = 1.15f,
    var soundEnabled: Boolean = true,
    var autoNap: Boolean = true,
    var shakeDizzy: Boolean = true,
    var autoRoam: Boolean = true,
    var touchThrough: Boolean = false,
    var showBones: Boolean = false
) {
    fun getFollowDistance(density: Float): Float = 38f * scale * (density / 2.5f).coerceIn(0.8f, 1.5f)
}

object CatPrefs {
    private const val PREF_NAME = "syra_catcursor_prefs"
    const val ACTION_CONFIG_CHANGED = "com.syra.catcursor.ACTION_CONFIG_CHANGED"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun load(ctx: Context): CatConfig {
        val p = prefs(ctx)
        return CatConfig(
            coat = CatCoatId.fromId(p.getInt("coat", CatCoatId.BLACK.id)),
            scale = p.getFloat("scale", 1.15f).coerceIn(0.75f, 2.25f),
            soundEnabled = p.getBoolean("sound", true),
            autoNap = p.getBoolean("auto_nap", true),
            shakeDizzy = p.getBoolean("shake_dizzy", true),
            autoRoam = p.getBoolean("auto_roam", true),
            touchThrough = p.getBoolean("touch_through", false),
            showBones = p.getBoolean("show_bones", false)
        )
    }

    fun save(ctx: Context, cfg: CatConfig) {
        prefs(ctx).edit()
            .putInt("coat", cfg.coat.id)
            .putFloat("scale", cfg.scale)
            .putBoolean("sound", cfg.soundEnabled)
            .putBoolean("auto_nap", cfg.autoNap)
            .putBoolean("shake_dizzy", cfg.shakeDizzy)
            .putBoolean("auto_roam", cfg.autoRoam)
            .putBoolean("touch_through", cfg.touchThrough)
            .putBoolean("show_bones", cfg.showBones)
            .apply()
        ctx.sendBroadcast(Intent(ACTION_CONFIG_CHANGED).setPackage(ctx.packageName))
    }
}
