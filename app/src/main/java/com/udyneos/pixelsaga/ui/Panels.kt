package com.udyneos.pixelsaga.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.udyneos.pixelsaga.R
import com.udyneos.pixelsaga.game.GameEngine
import com.udyneos.pixelsaga.game.Items
import com.udyneos.pixelsaga.game.Skills
import com.udyneos.pixelsaga.game.Slot
import com.udyneos.pixelsaga.game.SideQuests

private val PanelBg = Color(0xF01B2230)
private val RowBg = Color(0xFF2A3345)
private val Muted = Color(0xFFBFC7D5)

/** Kotak dialog di bawah layar. Ketuk di mana saja untuk lanjut. */
@Composable
fun DialogBox(engine: GameEngine, frame: Long) {
    @Suppress("UNUSED_VARIABLE") val tick = frame
    val d = engine.dialog ?: return
    Box(
        Modifier
            .fillMaxSize()
            .clickable { engine.advanceDialog() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .padding(horizontal = 48.dp, vertical = 20.dp)
                .fillMaxWidth()
                .background(PanelBg, RoundedCornerShape(12.dp))
                .padding(16.dp),
        ) {
            Text(d.speaker, color = Color(0xFFFFD34D), fontSize = 15.sp)
            Text(
                d.lines[d.index.coerceIn(0, d.lines.lastIndex)],
                color = Color.White,
                fontSize = 17.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                stringResource(R.string.dialog_next),
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
            )
        }
    }
}

/** Toko Sari: beli senjata dan zirah yang dijual dengan emas. */
@Composable
fun ShopPanel(engine: GameEngine, frame: Long) {
    @Suppress("UNUSED_VARIABLE") val tick = frame
    Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxHeight(0.9f)
                .width(460.dp)
                .background(PanelBg, RoundedCornerShape(12.dp))
                .padding(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.shop_title), color = Color.White, fontSize = 20.sp)
                Text(stringResource(R.string.hud_gold, engine.state.gold), color = Color(0xFFFFD34D), fontSize = 15.sp)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (item in Items.all.filter { it.price > 0 }) {
                    val owned = item.id in engine.state.inventory
                    ItemRow(engine, item.id) {
                        if (owned) {
                            Text(stringResource(R.string.shop_owned), color = Muted, fontSize = 13.sp)
                        } else {
                            Button(
                                onClick = { engine.buy(item.id) },
                                enabled = engine.state.gold >= item.price,
                            ) { Text(stringResource(R.string.shop_buy, item.price)) }
                        }
                    }
                }
            }
            TextButton(onClick = { engine.shopOpen = false }, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.menu_close))
            }
        }
    }
}

@Composable
private fun ItemRow(engine: GameEngine, id: Int, action: @Composable () -> Unit) {
    val item = Items.all[id]
    Row(
        Modifier.fillMaxWidth().background(RowBg, RoundedCornerShape(8.dp)).padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(engine.texts.item(id), color = Color.White, fontSize = 15.sp)
            Text(
                if (item.slot == Slot.WEAPON) stringResource(R.string.item_atk, item.atk) else stringResource(R.string.item_def, item.def),
                color = Muted,
                fontSize = 12.sp,
            )
        }
        action()
    }
}

private enum class Tab { ITEMS, SKILLS, QUESTS }

/** Menu jeda dengan tiga tab: Barang, Skill, Misi. */
@Composable
fun MenuPanel(
    engine: GameEngine,
    frame: Long,
    sfxOn: Boolean,
    musicOn: Boolean,
    onSfx: (Boolean) -> Unit,
    onMusic: (Boolean) -> Unit,
    onExit: () -> Unit,
) {
    @Suppress("UNUSED_VARIABLE") val tick = frame
    var tab by remember { mutableIntStateOf(0) }
    val st = engine.state

    Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxHeight(0.92f)
                .width(520.dp)
                .background(PanelBg, RoundedCornerShape(12.dp))
                .padding(16.dp),
        ) {
            Text(
                stringResource(R.string.menu_xp, st.level, st.xp, if (st.level >= GameEngine.MAX_LEVEL) 0 else engine.xpNext(st.level)),
                color = Color.White,
                fontSize = 16.sp,
            )
            Text(
                stringResource(R.string.menu_stats, engine.attack().toInt(), engine.defense(), engine.maxHp().toInt()),
                color = Muted,
                fontSize = 13.sp,
            )
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TabButton(stringResource(R.string.tab_items), tab == 0) { tab = 0 }
                TabButton(stringResource(R.string.tab_skills), tab == 1) { tab = 1 }
                TabButton(stringResource(R.string.tab_quests), tab == 2) { tab = 2 }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (tab) {
                    0 -> ItemsTab(engine)
                    1 -> SkillsTab(engine)
                    else -> QuestsTab(engine)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val on = stringResource(R.string.settings_on)
                val off = stringResource(R.string.settings_off)
                TextButton(onClick = { onSfx(!sfxOn) }) {
                    Text(stringResource(R.string.settings_sfx, if (sfxOn) on else off), color = Muted)
                }
                TextButton(onClick = { onMusic(!musicOn) }) {
                    Text(stringResource(R.string.settings_music, if (musicOn) on else off), color = Muted)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onExit) { Text(stringResource(R.string.menu_exit), color = Color(0xFFFF8A8A)) }
                Button(onClick = { engine.menuOpen = false }) { Text(stringResource(R.string.menu_close)) }
            }
        }
    }
}

@Composable
private fun TabButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (selected) Color(0xFF3E7DD6) else RowBg, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) { Text(label, color = Color.White, fontSize = 14.sp) }
}

@Composable
private fun ItemsTab(engine: GameEngine) {
    for (id in engine.state.inventory.sorted()) {
        val item = Items.all[id]
        val worn = if (item.slot == Slot.WEAPON) engine.state.weapon == id else engine.state.armor == id
        ItemRow(engine, id) {
            if (worn) {
                Text(stringResource(R.string.item_equipped), color = Color(0xFF7CE08B), fontSize = 13.sp)
            } else {
                Button(onClick = { engine.equip(id) }) { Text(stringResource(R.string.item_equip)) }
            }
        }
    }
}

@Composable
private fun SkillsTab(engine: GameEngine) {
    Text(stringResource(R.string.menu_points, engine.state.skillPoints), color = Color(0xFFFFD34D), fontSize = 14.sp)
    for (s in Skills.all) {
        val unlocked = engine.hasSkill(s.id)
        Row(
            Modifier.fillMaxWidth().background(RowBg, RoundedCornerShape(8.dp)).padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(engine.texts.skill(s.id), color = if (unlocked) Color.White else Muted, fontSize = 15.sp)
                Text(engine.texts.skillDesc(s.id), color = Muted, fontSize = 12.sp)
                if (s.active) {
                    Text(stringResource(R.string.skill_cooldown, s.cooldown.toInt()), color = Muted, fontSize = 11.sp)
                } else {
                    Text(stringResource(R.string.skill_passive), color = Muted, fontSize = 11.sp)
                }
            }
            when {
                unlocked && s.active && engine.state.selected == s.id ->
                    Text(stringResource(R.string.skill_chosen), color = Color(0xFF7CE08B), fontSize = 13.sp)
                unlocked && s.active ->
                    Button(onClick = { engine.selectSkill(s.id) }) { Text(stringResource(R.string.skill_choose)) }
                unlocked -> Box(Modifier.size(1.dp))
                engine.canUnlock(s.id) ->
                    Button(onClick = { engine.unlockSkill(s.id) }) { Text(stringResource(R.string.skill_unlock)) }
                s.requires >= 0 && !engine.hasSkill(s.requires) ->
                    Text(stringResource(R.string.skill_need, engine.texts.skill(s.requires)), color = Muted, fontSize = 12.sp)
                else -> Box(Modifier.size(1.dp))
            }
        }
    }
}

@Composable
private fun QuestsTab(engine: GameEngine) {
    val st = engine.state
    Text(stringResource(R.string.quest_main), color = Color(0xFFFFD34D), fontSize = 14.sp)
    Text(
        engine.texts.mainObjective(st.mainStep),
        color = Color.White,
        fontSize = 15.sp,
        modifier = Modifier.fillMaxWidth().background(RowBg, RoundedCornerShape(8.dp)).padding(10.dp),
    )
    Text(stringResource(R.string.quest_side), color = Color(0xFFFFD34D), fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
    var any = false
    for (i in SideQuests.all.indices) {
        val s = st.sideState[i]
        if (s == 0) continue
        any = true
        val q = SideQuests.all[i]
        val title = engine.texts.sideTitle(i)
        Column(Modifier.fillMaxWidth().background(RowBg, RoundedCornerShape(8.dp)).padding(10.dp)) {
            Text(
                if (s == 2) stringResource(R.string.quest_done, title) else stringResource(R.string.quest_progress, title, st.sideProgress[i], q.count),
                color = if (s == 2) Color(0xFF7CE08B) else Color.White,
                fontSize = 15.sp,
            )
            Text(engine.texts.sideDesc(i), color = Muted, fontSize = 12.sp)
        }
    }
    if (!any) Text(stringResource(R.string.quest_none), color = Muted, fontSize = 13.sp)
}
