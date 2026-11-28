package com.udyneos.pixelsaga.game

import com.udyneos.pixelsaga.R
import com.udyneos.pixelsaga.audio.Sfx
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Input dari UI. Semua dibaca dan dikonsumsi di thread utama. */
class InputState {
    var moveX = 0f
    var moveY = 0f
    var attack = false
    var dash = false
    var skill = false
    var swap = false
    var talk = false
    /** Putaran kamera (radian) yang menumpuk dari geseran jari, hanya dipakai mode first-person. */
    var turn = 0f

    fun clearButtons() {
        attack = false; dash = false; skill = false; swap = false; talk = false
    }
}

class Enemy(
    val type: Int,
    var x: Float,
    var y: Float,
    val chunkX: Int,
    val chunkY: Int,
    val boss: Int = -1,
) {
    var maxHp = 30f
    var hp = 30f
    var dmg = 8f
    var speed = 1.6f
    var template = 0
    var body = 0
    var dark = 0
    var size = 1f
    var xp = 0
    var gold = 0

    var knockX = 0f
    var knockY = 0f
    var flash = 0f
    var stun = 0f
    var wanderTimer = 0f
    var wanderX = 0f
    var wanderY = 0f
    var contactCooldown = 0f

    // Pola boss: 0 mengejar, 1 bersiap menyerbu, 2 menyerbu.
    var state = 0
    var stateTimer = 3.5f
    var dirX = 0f
    var dirY = 0f
    var summoned = false
}

class FloatText(var x: Float, var y: Float, val text: String, val color: Int) {
    var life = 0.8f
}

class Projectile(var x: Float, var y: Float, val vx: Float, val vy: Float, val dmg: Float) {
    var life = 1.2f
}

/** kind 0 cincin yang membesar, kind 1 busur searah hadap. */
class Effect(val kind: Int, val x: Float, val y: Float, val angle: Float, val radius: Float, val color: Int, val duration: Float) {
    var t = 0f
}

class Dialog(val speaker: String, val lines: List<String>, val onClose: () -> Unit = {}) {
    var index = 0
}

class GameEngine(val world: World, val texts: Texts, val state: PlayerState) {
    companion object {
        const val PLAYER_RADIUS = 0.3f
        const val ENEMY_RADIUS = 0.35f
        const val MOVE_SPEED = 4.2f
        const val DASH_SPEED = 12f
        const val DASH_TIME = 0.18f
        const val DASH_COOLDOWN = 0.8f
        const val ATTACK_COOLDOWN = 0.35f
        const val ATTACK_RANGE = 1.3f
        const val SPAWN_RADIUS = 2
        const val MAX_LEVEL = 20
        const val TALK_RANGE = 1.8f
        const val AUTOSAVE_SECONDS = 15f
    }

    val input = InputState()
    private val rnd = Random(System.nanoTime())

    var px = state.px
    var py = state.py
    var facingX = 0f
    var facingY = 1f
    var hp = 1f
    var walkClock = 0f

    /** Mode kamera. false: dari atas, true: first-person lewat raycasting. */
    var fpsMode = false
    var yaw = 0f

    fun setFirstPerson(on: Boolean) {
        if (on && !fpsMode) yaw = atan2(facingY, facingX)
        fpsMode = on
    }

    var dashLeft = 0f
    var dashCd = 0f
    var attackCd = 0f
    var invincible = 0f
    var shieldTime = 0f
    private val skillCd = FloatArray(Skills.all.size)

    var noticeText = ""
    var noticeTimer = 0f

    val enemies = ArrayList<Enemy>()
    val floaters = ArrayList<FloatText>()
    val projectiles = ArrayList<Projectile>()
    val effects = ArrayList<Effect>()
    private val spawned = HashSet<Long>()
    private var evictTimer = 0f
    private var saveTimer = 0f

    val npcs = listOf(
        Npc(0, 3.5f, -2.5f, Appearance("", 0, 3, 4, 3, 4)),
        Npc(1, -3.5f, -2.5f, Appearance("", 2, 2, 1, 1, 2)),
        Npc(2, 3.5f, 2.5f, Appearance("", 1, 1, 3, 2, 3)),
        Npc(3, -3.5f, 2.5f, Appearance("", 3, 1, 0, 2, 0)),
    )
    var nearNpc: Npc? = null

    val bossSpots: List<Pair<Float, Float>> = Bosses.all.map { world.findBiomeSpot(it.biome, it.startX, it.startY) }

    var dialog: Dialog? = null
    var shopOpen = false
    var menuOpen = false
    var onSave: ((PlayerState) -> Unit)? = null
    var onSfx: ((Sfx) -> Unit)? = null

    val paused: Boolean get() = dialog != null || shopOpen || menuOpen

    init {
        hp = if (state.hp < 0f) maxHp() else min(state.hp, maxHp())
    }

    // ---- statistik turunan ----

    fun hasSkill(id: Int) = (state.unlocked and (1 shl id)) != 0
    fun maxHp() = 100f + 15f * (state.level - 1) + if (hasSkill(6)) 30f else 0f
    fun attack() = 8f + 2f * (state.level - 1) + Items.all[state.weapon].atk + if (hasSkill(7)) 4f else 0f
    fun defense() = Items.all[state.armor].def
    private fun speedMul() = if (hasSkill(8)) 1.1f else 1f
    private fun goldMul() = if (hasSkill(11)) 1.25f else 1f
    fun xpNext(level: Int) = 25 * level + 5 * level * level

    // ---- siklus per frame ----

    fun update(dt: Float) {
        noticeTimer = max(0f, noticeTimer - dt)
        if (paused) {
            input.clearButtons()
            input.turn = 0f
            return
        }
        tickTimers(dt)
        handleInput(dt)
        updateProjectiles(dt)
        updateEnemies(dt)
        updateTexts(dt)
        updateEffects(dt)
        streamChunks(dt)
        findNearNpc()
        if (hasSkill(10)) hp = min(maxHp(), hp + dt)
        if (hp <= 0f) respawn()

        saveTimer += dt
        if (saveTimer >= AUTOSAVE_SECONDS) {
            saveTimer = 0f
            save()
        }
    }

    fun save() {
        state.hp = hp
        state.px = px
        state.py = py
        onSave?.invoke(state)
    }

    private fun tickTimers(dt: Float) {
        dashCd = max(0f, dashCd - dt)
        attackCd = max(0f, attackCd - dt)
        invincible = max(0f, invincible - dt)
        shieldTime = max(0f, shieldTime - dt)
        for (i in skillCd.indices) skillCd[i] = max(0f, skillCd[i] - dt)
    }

    private fun handleInput(dt: Float) {
        var mx = input.moveX
        var my = input.moveY
        val len = hypot(mx, my)
        if (len > 1f) { mx /= len; my /= len }
        val moving = len > 0.12f

        if (fpsMode) {
            // Joystick relatif terhadap arah pandang: atas maju, kanan geser ke kanan.
            yaw += input.turn
            input.turn = 0f
            facingX = kotlin.math.cos(yaw)
            facingY = kotlin.math.sin(yaw)
            val forward = -my
            val strafe = mx
            mx = forward * facingX + strafe * (-facingY)
            my = forward * facingY + strafe * facingX
            if (moving) walkClock += dt
        } else if (moving) {
            val n = max(hypot(mx, my), 0.0001f)
            facingX = mx / n
            facingY = my / n
            walkClock += dt
        }

        if (input.dash && dashCd <= 0f) {
            dashLeft = DASH_TIME
            dashCd = DASH_COOLDOWN
            invincible = max(invincible, DASH_TIME + 0.05f)
        }

        if (dashLeft > 0f) {
            dashLeft -= dt
            move(facingX * DASH_SPEED * dt, facingY * DASH_SPEED * dt)
        } else if (moving) {
            val s = MOVE_SPEED * speedMul()
            move(mx * s * dt, my * s * dt)
        }

        if (input.attack && attackCd <= 0f) {
            attackCd = ATTACK_COOLDOWN
            doAttack()
        }
        if (input.skill) castSkill(state.selected)
        if (input.swap) swapSkill()
        if (input.talk) nearNpc?.let { interact(it) }
        input.clearButtons()
    }

    // ---- serangan dan skill ----

    private fun doAttack() {
        onSfx?.invoke(Sfx.SWING)
        effects.add(Effect(1, px, py - 0.3f, Math.toDegrees(Math.atan2(facingY.toDouble(), facingX.toDouble())).toFloat(), 1.0f, 0xFFFFFFFF.toInt(), 0.18f))
        val dmg = attack()
        for (e in enemies.toList()) {
            val dx = e.x - px
            val dy = e.y - py
            val d = hypot(dx, dy)
            if (d > ATTACK_RANGE + e.size * 0.3f) continue
            val inFront = d < 0.6f || (dx * facingX + dy * facingY) / max(d, 0.0001f) > 0.1f
            if (inFront) damageEnemy(e, dmg, dx, dy, 3.5f)
        }
    }

    private fun castSkill(id: Int) {
        val s = Skills.all[id]
        if (!s.active || !hasSkill(id) || skillCd[id] > 0f) return
        skillCd[id] = s.cooldown
        onSfx?.invoke(Sfx.SKILL)
        val atk = attack()
        when (id) {
            0 -> {
                areaHit(s.radius, atk * s.mult, 6f, 0f)
                effects.add(Effect(0, px, py - 0.3f, 0f, s.radius, 0xFF8FD3FF.toInt(), 0.4f))
            }
            1 -> {
                for (e in enemies.toList()) {
                    val dx = e.x - px
                    val dy = e.y - py
                    val d = hypot(dx, dy)
                    if (d <= s.radius + e.size * 0.3f && (dx * facingX + dy * facingY) / max(d, 0.0001f) > -0.05f) {
                        damageEnemy(e, atk * s.mult, dx, dy, 5f)
                    }
                }
                effects.add(Effect(1, px, py - 0.3f, Math.toDegrees(Math.atan2(facingY.toDouble(), facingX.toDouble())).toFloat(), s.radius, 0xFFFFE08A.toInt(), 0.25f))
            }
            2 -> projectiles.add(Projectile(px, py - 0.2f, facingX * 11f, facingY * 11f, atk * s.mult))
            3 -> {
                val amount = maxHp() * s.mult
                hp = min(maxHp(), hp + amount)
                floaters.add(FloatText(px, py - 0.5f, "+${amount.toInt()}", 0xFF7CE08B.toInt()))
                effects.add(Effect(0, px, py - 0.3f, 0f, 1.2f, 0xFF7CE08B.toInt(), 0.5f))
            }
            4 -> {
                invincible = max(invincible, s.mult)
                shieldTime = s.mult
            }
            5 -> {
                areaHit(s.radius, atk * s.mult, 2f, 1.2f)
                effects.add(Effect(0, px, py - 0.3f, 0f, s.radius, 0xFFB08A5A.toInt(), 0.5f))
            }
        }
    }

    private fun areaHit(radius: Float, dmg: Float, push: Float, stun: Float) {
        for (e in enemies.toList()) {
            val dx = e.x - px
            val dy = e.y - py
            if (hypot(dx, dy) <= radius + e.size * 0.3f) {
                damageEnemy(e, dmg, dx, dy, push)
                if (stun > 0f) e.stun = max(e.stun, if (e.boss >= 0) stun * 0.4f else stun)
            }
        }
    }

    private fun swapSkill() {
        val n = Skills.all.size
        var i = state.selected
        for (step in 1..n) {
            i = (i + 1) % n
            val s = Skills.all[i]
            if (s.active && hasSkill(i)) { state.selected = i; return }
        }
    }

    private fun damageEnemy(e: Enemy, base: Float, dx: Float, dy: Float, push: Float) {
        val crit = hasSkill(9) && rnd.nextFloat() < 0.15f
        val dmg = if (crit) base * 2f else base
        e.hp -= dmg
        e.flash = 0.15f
        onSfx?.invoke(Sfx.HIT)
        val d = max(hypot(dx, dy), 0.0001f)
        val k = if (e.boss >= 0) 0.3f else 1f
        e.knockX = dx / d * push * k
        e.knockY = dy / d * push * k
        floaters.add(FloatText(e.x, e.y - 0.4f * e.size, dmg.toInt().toString(), if (crit) 0xFFFFD34D.toInt() else 0xFFFFFFFF.toInt()))
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            var gone = p.life <= 0f || world.isSolid(floor(p.x).toInt(), floor(p.y).toInt())
            if (!gone) {
                for (e in enemies) {
                    if (hypot(e.x - p.x, e.y - p.y) < 0.5f * e.size + 0.1f) {
                        damageEnemy(e, p.dmg, p.vx, p.vy, 3f)
                        gone = true
                        break
                    }
                }
            }
            if (gone) it.remove()
        }
    }

    // ---- musuh ----

    private fun hurtPlayer(amount: Float) {
        if (invincible > 0f) return
        val dmg = max(1f, amount - defense())
        hp -= dmg
        onSfx?.invoke(Sfx.HURT)
        invincible = 0.8f
        floaters.add(FloatText(px, py - 0.5f, "-${dmg.toInt()}", 0xFFFF6B6B.toInt()))
    }

    private fun updateEnemies(dt: Float) {
        for (e in enemies.toList()) {
            if (e.hp <= 0f) {
                killEnemy(e)
                continue
            }
            e.flash = max(0f, e.flash - dt)
            e.contactCooldown = max(0f, e.contactCooldown - dt)
            e.stun = max(0f, e.stun - dt)

            val dx = px - e.x
            val dy = py - e.y
            val dist = hypot(dx, dy)

            var vx = 0f
            var vy = 0f
            var contactDmg = e.dmg

            if (e.stun <= 0f) {
                if (e.boss >= 0) {
                    val v = bossAi(e, dt, dx, dy, dist)
                    vx = v.first
                    vy = v.second
                    if (e.state == 2) contactDmg = e.dmg * 1.5f
                } else if (dist < 7f) {
                    vx = dx / max(dist, 0.0001f) * e.speed
                    vy = dy / max(dist, 0.0001f) * e.speed
                } else {
                    wander(e, dt)
                    vx = e.wanderX
                    vy = e.wanderY
                }
            }
            vx += e.knockX
            vy += e.knockY
            e.knockX *= max(0f, 1f - 10f * dt)
            e.knockY *= max(0f, 1f - 10f * dt)
            moveEnemy(e, vx * dt, vy * dt)

            val reach = 0.45f + 0.35f * e.size
            if (e.stun <= 0f && dist < reach && e.contactCooldown <= 0f && invincible <= 0f) {
                hurtPlayer(contactDmg)
                e.contactCooldown = 0.8f
                val d = max(dist, 0.0001f)
                move(-dx / d * 0.5f, -dy / d * 0.5f)
            }
        }
    }

    private fun wander(e: Enemy, dt: Float) {
        e.wanderTimer -= dt
        if (e.wanderTimer <= 0f) {
            e.wanderTimer = 1.5f + rnd.nextFloat() * 2f
            val a = rnd.nextFloat() * 6.2832f
            val go = rnd.nextFloat() > 0.4f
            e.wanderX = if (go) cos(a) * e.speed * 0.4f else 0f
            e.wanderY = if (go) sin(a) * e.speed * 0.4f else 0f
        }
    }

    /** Boss mengejar pelan, lalu bersiap dan menyerbu lurus. Di bawah separuh nyawa ia memanggil dua anak buah. */
    private fun bossAi(e: Enemy, dt: Float, dx: Float, dy: Float, dist: Float): Pair<Float, Float> {
        val d = max(dist, 0.0001f)
        if (!e.summoned && e.hp < e.maxHp * 0.5f) {
            e.summoned = true
            val list = Enemies.byBiome[Bosses.all[e.boss].biome] ?: listOf(0)
            for (k in 0 until 2) {
                val type = list[k % list.size]
                val m = makeEnemy(type, e.x + (if (k == 0) 1.2f else -1.2f), e.y + 0.5f)
                if (!world.isSolid(floor(m.x).toInt(), floor(m.y).toInt())) enemies.add(m)
            }
        }
        e.stateTimer -= dt
        when (e.state) {
            0 -> {
                if (e.stateTimer <= 0f) {
                    e.state = 1
                    e.stateTimer = 0.7f
                    e.dirX = dx / d
                    e.dirY = dy / d
                }
                return Pair(dx / d * e.speed, dy / d * e.speed)
            }
            1 -> {
                if (e.stateTimer <= 0f) {
                    e.state = 2
                    e.stateTimer = 0.45f
                }
                return Pair(0f, 0f)
            }
            else -> {
                if (e.stateTimer <= 0f) {
                    e.state = 0
                    e.stateTimer = 3.5f
                }
                return Pair(e.dirX * 9f, e.dirY * 9f)
            }
        }
    }

    private fun makeEnemy(type: Int, x: Float, y: Float): Enemy {
        val t = Enemies.all[type]
        val s = 1f + hypot(x, y) / 160f
        val e = Enemy(type, x, y, Math.floorDiv(floor(x).toInt(), World.CHUNK), Math.floorDiv(floor(y).toInt(), World.CHUNK))
        e.maxHp = t.hp * s
        e.hp = e.maxHp
        e.dmg = t.dmg * (1f + (s - 1f) * 0.7f)
        e.speed = t.speed
        e.template = t.template
        e.body = t.body
        e.dark = t.dark
        e.size = t.scale
        e.xp = (t.xp * (1f + hypot(x, y) / 300f)).toInt()
        e.gold = t.gold
        return e
    }

    private fun makeBoss(i: Int): Enemy {
        val b = Bosses.all[i]
        val (bx, by) = bossSpots[i]
        val e = Enemy(-1, bx, by, 0, 0, i)
        e.maxHp = b.hp
        e.hp = b.hp
        e.dmg = b.dmg
        e.speed = 1.5f
        e.template = b.template
        e.body = b.body
        e.dark = b.dark
        e.size = 2.2f
        e.xp = b.xp
        e.gold = b.gold
        return e
    }

    private fun killEnemy(e: Enemy) {
        enemies.remove(e)
        val g = (e.gold * goldMul()).toInt()
        state.gold += g
        onSfx?.invoke(Sfx.GOLD)
        floaters.add(FloatText(e.x, e.y - 0.6f * e.size, "+$g", 0xFFFFD34D.toInt()))
        addXp(e.xp)

        if (e.boss >= 0) {
            state.bossMask = state.bossMask or (1 shl e.boss)
            notify(texts.str(R.string.notice_boss, texts.boss(e.boss)))
            giveItem(Bosses.all[e.boss].rewardItem)
            syncMain()
        } else {
            onKill(e.type)
            // Peluang jatuh item sesuai tingkat musuh.
            if (rnd.nextFloat() < 0.10f) {
                val tier = Enemies.all[e.type].tier
                val pool = Items.all.filter { it.tier == tier && it.id !in state.inventory }
                if (pool.isNotEmpty()) giveItem(pool[rnd.nextInt(pool.size)].id)
            }
        }
    }

    private fun onKill(type: Int) {
        for (i in SideQuests.all.indices) {
            val q = SideQuests.all[i]
            if (state.sideState[i] == 1 && q.targetType == type && state.sideProgress[i] < q.count) {
                state.sideProgress[i]++
            }
        }
    }

    private fun addXp(amount: Int) {
        if (state.level >= MAX_LEVEL) return
        state.xp += amount
        while (state.level < MAX_LEVEL && state.xp >= xpNext(state.level)) {
            state.xp -= xpNext(state.level)
            state.level++
            state.skillPoints++
            hp = maxHp()
            onSfx?.invoke(Sfx.LEVELUP)
            notify(texts.str(R.string.notice_levelup, state.level))
        }
        if (state.level >= MAX_LEVEL) state.xp = 0
    }

    fun giveItem(id: Int) {
        if (id < 0 || id in state.inventory) return
        state.inventory.add(id)
        notify(texts.str(R.string.notice_item, texts.item(id)))
    }

    fun notify(text: String, seconds: Float = 3.5f) {
        noticeText = text
        noticeTimer = seconds
    }

    private fun updateTexts(dt: Float) {
        val it = floaters.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.life -= dt
            t.y -= 0.9f * dt
            if (t.life <= 0f) it.remove()
        }
    }

    private fun updateEffects(dt: Float) {
        val it = effects.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.t += dt
            if (f.t >= f.duration) it.remove()
        }
    }

    private fun chunkKey(cx: Int, cy: Int) = (cx.toLong() shl 32) xor (cy.toLong() and 0xFFFFFFFFL)

    private fun streamChunks(dt: Float) {
        val pcx = Math.floorDiv(floor(px).toInt(), World.CHUNK)
        val pcy = Math.floorDiv(floor(py).toInt(), World.CHUNK)
        for (cy in pcy - SPAWN_RADIUS..pcy + SPAWN_RADIUS) {
            for (cx in pcx - SPAWN_RADIUS..pcx + SPAWN_RADIUS) {
                if (spawned.add(chunkKey(cx, cy))) {
                    for ((sx, sy) in world.spawnPoints(cx, cy)) {
                        val list = Enemies.byBiome[world.biomeAt(floor(sx).toInt(), floor(sy).toInt())] ?: continue
                        val type = list[(Noise.hash(world.seed + 41L, floor(sx).toInt(), floor(sy).toInt()) * list.size).toInt().coerceIn(0, list.size - 1)]
                        enemies.add(makeEnemy(type, sx, sy))
                    }
                }
            }
        }

        // Musuh biasa yang jauh dilepas, chunk-nya boleh memunculkan musuh lagi nanti.
        val far = World.CHUNK * (SPAWN_RADIUS + 1)
        val it = enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.boss < 0 && (abs(e.x - px) > far || abs(e.y - py) > far)) {
                spawned.remove(chunkKey(e.chunkX, e.chunkY))
                it.remove()
            }
        }

        // Boss muncul saat pemain mendekat dan hilang (nyawa pulih) saat pemain pergi jauh.
        for (i in Bosses.all.indices) {
            if ((state.bossMask and (1 shl i)) != 0) continue
            val present = enemies.firstOrNull { it.boss == i }
            val d = hypot(bossSpots[i].first - px, bossSpots[i].second - py)
            if (present == null && d < 40f) enemies.add(makeBoss(i))
            if (present != null && d > 90f && hypot(present.x - px, present.y - py) > 90f) enemies.remove(present)
        }

        evictTimer += dt
        if (evictTimer > 5f) {
            evictTimer = 0f
            world.evictFar(pcx, pcy, 6)
        }
    }

    private fun respawn() {
        state.gold -= state.gold / 5
        hp = maxHp()
        px = 0.5f
        py = 2.5f
        dashLeft = 0f
        invincible = 2f
        shieldTime = 0f
        enemies.clear()
        projectiles.clear()
        spawned.clear()
        notify(texts.str(R.string.notice_defeated), 4f)
        save()
    }

    // ---- NPC, dialog, misi ----

    private fun findNearNpc() {
        nearNpc = npcs.filter { hypot(it.x - px, it.y - py) <= TALK_RANGE }
            .minByOrNull { hypot(it.x - px, it.y - py) }
    }

    fun advanceDialog() {
        val d = dialog ?: return
        d.index++
        if (d.index >= d.lines.size) {
            dialog = null
            d.onClose()
        }
    }

    private fun interact(npc: Npc) {
        val name = texts.npc(npc.id)
        when (npc.id) {
            0 -> elderTalk(name)
            1 -> sideTalk(name, 0) {}
            2 -> sideTalk(name, 1) { shopOpen = true }
            else -> sideTalk(name, 2) { hp = maxHp() }
        }
    }

    /** Kalau boss sudah tumbang sebelum bicara dengan Tetua, langkah misi ikut maju. */
    private fun syncMain() {
        while (state.mainStep in 1..7 && state.mainStep % 2 == 1 && (state.bossMask and (1 shl ((state.mainStep - 1) / 2))) != 0) {
            state.mainStep++
        }
    }

    private fun elderTalk(name: String) {
        syncMain()
        val step = state.mainStep
        when {
            step == 0 -> dialog = Dialog(name, texts.elder("0")) { state.mainStep = 1; syncMain() }
            step % 2 == 1 && step < 9 -> {
                val boss = texts.boss((step - 1) / 2)
                dialog = Dialog(name, texts.elder("wait").map { String.format(it, boss) })
            }
            step in 2..8 -> {
                val reward = MainRewards.byStep[step]
                dialog = Dialog(name, texts.elder(step.toString())) {
                    if (reward != null) {
                        state.gold += reward.gold
                        addXp(reward.xp)
                        giveItem(reward.item)
                    }
                    state.mainStep = step + 1
                    syncMain()
                }
            }
            else -> dialog = Dialog(name, texts.elder("done"))
        }
    }

    private fun sideTalk(name: String, quest: Int, extra: () -> Unit) {
        val q = SideQuests.all[quest]
        when (state.sideState[quest]) {
            0 -> dialog = Dialog(name, texts.side(quest, "offer")) {
                state.sideState[quest] = 1
                extra()
            }
            1 -> {
                if (state.sideProgress[quest] >= q.count) {
                    dialog = Dialog(name, texts.side(quest, "done")) {
                        state.sideState[quest] = 2
                        state.gold += q.gold
                        addXp(q.xp)
                        giveItem(q.item)
                        notify(texts.str(R.string.notice_side_done, texts.sideTitle(quest)))
                        extra()
                    }
                } else {
                    val lines = texts.side(quest, "progress").map { String.format(it, state.sideProgress[quest], q.count) }
                    dialog = Dialog(name, lines) { extra() }
                }
            }
            else -> dialog = Dialog(name, texts.side(quest, "after")) { extra() }
        }
    }

    /** Tujuan aktif untuk HUD: teks, lalu koordinat dunia. Null kalau misi utama sudah tamat. */
    fun objective(): Triple<String, Float, Float>? {
        val step = state.mainStep
        if (step >= 9) return null
        val text = texts.mainObjective(step)
        return if (step % 2 == 1) {
            val spot = bossSpots[(step - 1) / 2]
            Triple(text, spot.first, spot.second)
        } else {
            Triple(text, npcs[0].x, npcs[0].y)
        }
    }

    // ---- inventori, toko, skill ----

    fun equip(id: Int) {
        if (id !in state.inventory) return
        val item = Items.all[id]
        if (item.slot == Slot.WEAPON) state.weapon = id else state.armor = id
        hp = min(hp, maxHp())
    }

    fun buy(id: Int) {
        val item = Items.all[id]
        if (item.price <= 0 || id in state.inventory || state.gold < item.price) return
        state.gold -= item.price
        state.inventory.add(id)
    }

    fun canUnlock(id: Int): Boolean {
        val s = Skills.all[id]
        return state.skillPoints > 0 && !hasSkill(id) && (s.requires < 0 || hasSkill(s.requires))
    }

    fun unlockSkill(id: Int) {
        if (!canUnlock(id)) return
        state.skillPoints--
        state.unlocked = state.unlocked or (1 shl id)
        if (Skills.all[id].active && Skills.all.count { it.active && hasSkill(it.id) } == 2) state.selected = id
    }

    fun selectSkill(id: Int) {
        if (Skills.all[id].active && hasSkill(id)) state.selected = id
    }

    // ---- tabrakan ----

    private fun blocked(x: Float, y: Float, r: Float): Boolean {
        val x0 = floor(x - r).toInt()
        val x1 = floor(x + r).toInt()
        val y0 = floor(y - r).toInt()
        val y1 = floor(y + r).toInt()
        for (ty in y0..y1) for (tx in x0..x1) if (world.isSolid(tx, ty)) return true
        return false
    }

    private fun move(dx: Float, dy: Float) {
        // Langkah dipecah supaya dash cepat tidak menembus tile.
        val steps = max(1, (max(abs(dx), abs(dy)) / 0.25f).toInt() + 1)
        val sx = dx / steps
        val sy = dy / steps
        for (i in 0 until steps) {
            if (!blocked(px + sx, py, PLAYER_RADIUS)) px += sx
            if (!blocked(px, py + sy, PLAYER_RADIUS)) py += sy
        }
    }

    private fun moveEnemy(e: Enemy, dx: Float, dy: Float) {
        val r = ENEMY_RADIUS * min(e.size, 1.6f)
        val steps = max(1, (max(abs(dx), abs(dy)) / 0.25f).toInt() + 1)
        val sx = dx / steps
        val sy = dy / steps
        for (i in 0 until steps) {
            if (!blocked(e.x + sx, e.y, r)) e.x += sx
            if (!blocked(e.x, e.y + sy, r)) e.y += sy
        }
    }

    // ---- nilai untuk HUD ----

    fun hpFraction() = min(1f, max(0f, hp / maxHp()))
    fun xpFraction() = if (state.level >= MAX_LEVEL) 1f else state.xp.toFloat() / xpNext(state.level)
    fun dashFraction() = 1f - min(1f, dashCd / DASH_COOLDOWN)
    fun skillFraction(): Float {
        val s = Skills.all[state.selected]
        return if (s.cooldown <= 0f) 1f else 1f - min(1f, skillCd[state.selected] / s.cooldown)
    }
}
