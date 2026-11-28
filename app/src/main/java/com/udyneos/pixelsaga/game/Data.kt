package com.udyneos.pixelsaga.game

import org.json.JSONArray
import org.json.JSONObject

enum class Biome { VILLAGE, PLAINS, FOREST, DESERT, SNOW }
enum class Slot { WEAPON, ARMOR }

/** Nama item ada di R.array.item_names, diurutkan sesuai id. price 0 berarti tidak dijual. */
class ItemDef(val id: Int, val slot: Slot, val atk: Int, val def: Int, val tier: Int, val price: Int)

object Items {
    val all = listOf(
        ItemDef(0, Slot.WEAPON, 3, 0, 0, 0),
        ItemDef(1, Slot.WEAPON, 6, 0, 1, 90),
        ItemDef(2, Slot.WEAPON, 10, 0, 2, 220),
        ItemDef(3, Slot.WEAPON, 15, 0, 3, 480),
        ItemDef(4, Slot.WEAPON, 22, 0, 4, 0),
        ItemDef(5, Slot.ARMOR, 0, 1, 0, 0),
        ItemDef(6, Slot.ARMOR, 0, 2, 1, 80),
        ItemDef(7, Slot.ARMOR, 0, 4, 2, 200),
        ItemDef(8, Slot.ARMOR, 0, 7, 3, 450),
        ItemDef(9, Slot.ARMOR, 0, 11, 4, 0),
    )
}

/**
 * 12 skill. 0..5 aktif, 6..11 pasif. Nama dan deskripsi ada di R.array.skill_names dan skill_descs.
 * Untuk Penyembuh, mult adalah pecahan nyawa maksimal. Untuk Perisai, mult adalah durasi detik.
 */
class SkillDef(val id: Int, val active: Boolean, val requires: Int, val cooldown: Float, val mult: Float, val radius: Float)

object Skills {
    val all = listOf(
        SkillDef(0, true, -1, 6f, 2.5f, 2.5f),
        SkillDef(1, true, 0, 3f, 2.0f, 2.2f),
        SkillDef(2, true, 0, 4f, 3.0f, 0f),
        SkillDef(3, true, 1, 15f, 0.35f, 0f),
        SkillDef(4, true, 2, 20f, 3.0f, 0f),
        SkillDef(5, true, 3, 14f, 4.0f, 4.0f),
        SkillDef(6, false, -1, 0f, 0f, 0f),
        SkillDef(7, false, 6, 0f, 0f, 0f),
        SkillDef(8, false, -1, 0f, 0f, 0f),
        SkillDef(9, false, 7, 0f, 0f, 0f),
        SkillDef(10, false, 6, 0f, 0f, 0f),
        SkillDef(11, false, 8, 0f, 0f, 0f),
    )
}

/** template: 0 gumpalan, 1 humanoid, 2 berkaki empat, 3 laba-laba, 4 kelelawar. */
class EnemyType(
    val id: Int, val hp: Float, val dmg: Float, val speed: Float,
    val xp: Int, val gold: Int, val template: Int, val body: Int, val dark: Int,
    val tier: Int, val scale: Float = 1f,
)

object Enemies {
    val all = listOf(
        EnemyType(0, 30f, 8f, 1.6f, 6, 4, 0, 0xFF63D471.toInt(), 0xFF3AA84C.toInt(), 0),
        EnemyType(1, 45f, 10f, 2.0f, 10, 6, 1, 0xFF6FA84A.toInt(), 0xFF4A7A30.toInt(), 0),
        EnemyType(2, 40f, 12f, 2.8f, 12, 7, 2, 0xFF8A8F98.toInt(), 0xFF5E626A.toInt(), 1),
        EnemyType(3, 50f, 12f, 2.2f, 14, 8, 3, 0xFF4A3A5C.toInt(), 0xFF2A2036.toInt(), 1),
        EnemyType(4, 25f, 9f, 3.0f, 9, 6, 4, 0xFF6B4A8A.toInt(), 0xFF3F2A55.toInt(), 1),
        EnemyType(5, 60f, 15f, 2.0f, 18, 11, 3, 0xFFC9822B.toInt(), 0xFF8A5518.toInt(), 2),
        EnemyType(6, 90f, 16f, 1.4f, 24, 14, 1, 0xFFD9CDA0.toInt(), 0xFFA89B6E.toInt(), 2),
        EnemyType(7, 70f, 14f, 1.7f, 20, 12, 0, 0xFF8FD3FF.toInt(), 0xFF5AA8D8.toInt(), 2),
        EnemyType(8, 80f, 18f, 2.9f, 26, 16, 2, 0xFFE8F1F8.toInt(), 0xFFA9BFD0.toInt(), 3),
        EnemyType(9, 150f, 22f, 1.2f, 40, 24, 1, 0xFF7E96AB.toInt(), 0xFF55697A.toInt(), 3, 1.4f),
    )

    val byBiome: Map<Biome, List<Int>> = mapOf(
        Biome.PLAINS to listOf(0, 1, 2),
        Biome.FOREST to listOf(1, 2, 3, 4),
        Biome.DESERT to listOf(4, 5, 6),
        Biome.SNOW to listOf(7, 8, 9),
    )
}

class BossDef(
    val id: Int, val hp: Float, val dmg: Float, val xp: Int, val gold: Int,
    val template: Int, val body: Int, val dark: Int,
    val biome: Biome, val startX: Int, val startY: Int, val rewardItem: Int,
)

object Bosses {
    val all = listOf(
        BossDef(0, 400f, 15f, 120, 80, 0, 0xFF63D471.toInt(), 0xFF3AA84C.toInt(), Biome.PLAINS, 35, -20, 2),
        BossDef(1, 800f, 20f, 260, 150, 3, 0xFF4A3A5C.toInt(), 0xFF2A2036.toInt(), Biome.FOREST, -60, 40, 8),
        BossDef(2, 1400f, 26f, 450, 260, 1, 0xFFD9CDA0.toInt(), 0xFFA89B6E.toInt(), Biome.DESERT, 90, 50, 3),
        BossDef(3, 2400f, 34f, 800, 450, 1, 0xFF8FD3FF.toInt(), 0xFF5AA8D8.toInt(), Biome.SNOW, -100, -90, 4),
    )
}

class SideQuestDef(val targetType: Int, val count: Int, val xp: Int, val gold: Int, val item: Int)

object SideQuests {
    val all = listOf(
        SideQuestDef(2, 6, 80, 60, -1),
        SideQuestDef(5, 5, 140, 120, 2),
        SideQuestDef(3, 6, 100, 80, 7),
    )
}

/** Hadiah tiap kali kembali ke Tetua, diindeks dari langkah misi utama 2, 4, 6, 8. */
class MainReward(val xp: Int, val gold: Int, val item: Int)

object MainRewards {
    val byStep = mapOf(
        2 to MainReward(60, 100, -1),
        4 to MainReward(150, 200, -1),
        6 to MainReward(300, 300, -1),
        8 to MainReward(500, 500, 9),
    )
}

class Npc(val id: Int, val x: Float, val y: Float, val look: Appearance)

/** Seluruh keadaan pemain yang disimpan ke perangkat. */
class PlayerState {
    var level = 1
    var xp = 0
    var skillPoints = 0
    var gold = 0
    var hp = -1f
    val inventory = ArrayList<Int>().apply { add(0); add(5) }
    var weapon = 0
    var armor = 5
    var unlocked = 1
    var selected = 0
    var mainStep = 0
    val sideState = IntArray(3)
    val sideProgress = IntArray(3)
    var bossMask = 0
    var px = 0.5f
    var py = 2.5f

    /** Skor papan peringkat. Server menghitung ulang rumus yang sama. */
    fun score() = level * 100 + Integer.bitCount(bossMask) * 1000 + mainStep * 50

    fun toJson(): String {
        val o = JSONObject()
        o.put("level", level)
        o.put("xp", xp)
        o.put("sp", skillPoints)
        o.put("gold", gold)
        o.put("hp", hp.toDouble())
        o.put("inv", JSONArray(inventory))
        o.put("weapon", weapon)
        o.put("armor", armor)
        o.put("unlocked", unlocked)
        o.put("selected", selected)
        o.put("main", mainStep)
        o.put("sideState", JSONArray(sideState.toList()))
        o.put("sideProgress", JSONArray(sideProgress.toList()))
        o.put("bosses", bossMask)
        o.put("px", px.toDouble())
        o.put("py", py.toDouble())
        return o.toString()
    }

    companion object {
        fun fromJson(s: String?): PlayerState {
            val st = PlayerState()
            if (s.isNullOrEmpty()) return st
            try {
                val o = JSONObject(s)
                st.level = o.optInt("level", 1)
                st.xp = o.optInt("xp", 0)
                st.skillPoints = o.optInt("sp", 0)
                st.gold = o.optInt("gold", 0)
                st.hp = o.optDouble("hp", -1.0).toFloat()
                val inv = o.optJSONArray("inv")
                if (inv != null) {
                    st.inventory.clear()
                    for (i in 0 until inv.length()) st.inventory.add(inv.getInt(i))
                }
                st.weapon = o.optInt("weapon", 0)
                st.armor = o.optInt("armor", 5)
                st.unlocked = o.optInt("unlocked", 1)
                st.selected = o.optInt("selected", 0)
                st.mainStep = o.optInt("main", 0)
                val ss = o.optJSONArray("sideState")
                val sp = o.optJSONArray("sideProgress")
                for (i in 0 until 3) {
                    if (ss != null && i < ss.length()) st.sideState[i] = ss.getInt(i)
                    if (sp != null && i < sp.length()) st.sideProgress[i] = sp.getInt(i)
                }
                st.bossMask = o.optInt("bosses", 0)
                st.px = o.optDouble("px", 0.5).toFloat()
                st.py = o.optDouble("py", 2.5).toFloat()
            } catch (e: Exception) {
                return PlayerState()
            }
            return st
        }
    }
}
