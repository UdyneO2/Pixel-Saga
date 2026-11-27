package com.udyneos.pixelsaga.game

import android.content.Context

data class Appearance(
    val name: String = "",
    val skin: Int = 1,
    val hairStyle: Int = 0,
    val hairColor: Int = 0,
    val outfitStyle: Int = 0,
    val outfitColor: Int = 0,
) {
    companion object {
        val SKIN = intArrayOf(0xFFF6D5B8.toInt(), 0xFFE8B98F.toInt(), 0xFFC68E5E.toInt(), 0xFF8D5A3B.toInt(), 0xFF5A3825.toInt())
        val HAIR = intArrayOf(0xFF2B1B12.toInt(), 0xFF6B3F1D.toInt(), 0xFFD8B04A.toInt(), 0xFFB8442C.toInt(), 0xFFB9BEC7.toInt(), 0xFF3C5FB8.toInt())
        val OUTFIT = intArrayOf(0xFF3E7DD6.toInt(), 0xFFC23B3B.toInt(), 0xFF3F9A4C.toInt(), 0xFF8A4FC0.toInt(), 0xFFD89B2B.toInt(), 0xFF4A4F57.toInt())
        const val HAIR_STYLES = 4
        const val OUTFIT_STYLES = 4
    }
}

/** Penyimpanan lokal sederhana untuk Phase 1: karakter, seed, emas. */
class SaveStore(context: Context) {
    private val prefs = context.getSharedPreferences("pixelsaga_save", Context.MODE_PRIVATE)

    fun hasCharacter() = prefs.contains("name")

    fun loadAppearance() = Appearance(
        name = prefs.getString("name", "") ?: "",
        skin = prefs.getInt("skin", 1),
        hairStyle = prefs.getInt("hairStyle", 0),
        hairColor = prefs.getInt("hairColor", 0),
        outfitStyle = prefs.getInt("outfitStyle", 0),
        outfitColor = prefs.getInt("outfitColor", 0),
    )

    fun saveAppearance(a: Appearance) {
        prefs.edit()
            .putString("name", a.name)
            .putInt("skin", a.skin)
            .putInt("hairStyle", a.hairStyle)
            .putInt("hairColor", a.hairColor)
            .putInt("outfitStyle", a.outfitStyle)
            .putInt("outfitColor", a.outfitColor)
            .apply()
    }

    fun seed(): Long {
        if (!prefs.contains("seed")) prefs.edit().putLong("seed", System.nanoTime() and 0xFFFFFFFFL).apply()
        return prefs.getLong("seed", 1L)
    }

    fun newWorld() {
        prefs.edit().putLong("seed", System.nanoTime() and 0xFFFFFFFFL).putInt("gold", 0).apply()
    }

    var gold: Int
        get() = prefs.getInt("gold", 0)
        set(v) {
            prefs.edit().putInt("gold", v).apply()
        }
}
