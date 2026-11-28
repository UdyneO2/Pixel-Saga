package com.udyneos.pixelsaga.game

import android.content.res.Resources
import com.udyneos.pixelsaga.R

/** Pembungkus resource teks supaya mesin game tidak perlu tahu soal Context. */
class Texts(private val res: Resources) {
    private fun arr(id: Int): Array<String> = res.getStringArray(id)

    private val itemNames by lazy { arr(R.array.item_names) }
    private val skillNames by lazy { arr(R.array.skill_names) }
    private val skillDescs by lazy { arr(R.array.skill_descs) }
    private val enemyNames by lazy { arr(R.array.enemy_names) }
    private val bossNames by lazy { arr(R.array.boss_names) }
    private val npcNames by lazy { arr(R.array.npc_names) }
    private val sideTitles by lazy { arr(R.array.side_titles) }
    private val sideDescs by lazy { arr(R.array.side_descs) }
    private val mainObjectives by lazy { arr(R.array.main_objectives) }

    fun str(id: Int, vararg args: Any): String = res.getString(id, *args)

    fun item(id: Int) = itemNames[id]
    fun skill(id: Int) = skillNames[id]
    fun skillDesc(id: Int) = skillDescs[id]
    fun enemy(id: Int) = enemyNames[id]
    fun boss(id: Int) = bossNames[id]
    fun npc(id: Int) = npcNames[id]
    fun sideTitle(id: Int) = sideTitles[id]
    fun sideDesc(id: Int) = sideDescs[id]
    fun mainObjective(step: Int) = mainObjectives[step.coerceIn(0, mainObjectives.lastIndex)]

    fun elder(key: String): List<String> = arr(
        when (key) {
            "0" -> R.array.dlg_elder_0
            "2" -> R.array.dlg_elder_2
            "4" -> R.array.dlg_elder_4
            "6" -> R.array.dlg_elder_6
            "8" -> R.array.dlg_elder_8
            "wait" -> R.array.dlg_elder_wait
            else -> R.array.dlg_elder_done
        },
    ).toList()

    /** kind: offer, progress, done, after */
    fun side(quest: Int, kind: String): List<String> {
        val id = when (quest) {
            0 -> when (kind) {
                "offer" -> R.array.dlg_side0_offer
                "progress" -> R.array.dlg_side0_progress
                "done" -> R.array.dlg_side0_done
                else -> R.array.dlg_side0_after
            }
            1 -> when (kind) {
                "offer" -> R.array.dlg_side1_offer
                "progress" -> R.array.dlg_side1_progress
                "done" -> R.array.dlg_side1_done
                else -> R.array.dlg_side1_after
            }
            else -> when (kind) {
                "offer" -> R.array.dlg_side2_offer
                "progress" -> R.array.dlg_side2_progress
                "done" -> R.array.dlg_side2_done
                else -> R.array.dlg_side2_after
            }
        }
        return arr(id).toList()
    }
}
