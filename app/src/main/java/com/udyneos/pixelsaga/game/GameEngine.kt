package com.udyneos.pixelsaga.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Input dari UI. Semua dibaca dan dikonsumsi di thread utama. */
class InputState {
    var moveX = 0f
    var moveY = 0f
    var attack = false
    var dash = false
    var skill = false
}

class Enemy(var x: Float, var y: Float, val chunkX: Int, val chunkY: Int) {
    val maxHp = 30f
    var hp = maxHp
    var knockX = 0f
    var knockY = 0f
    var flash = 0f
    var wanderTimer = 0f
    var wanderX = 0f
    var wanderY = 0f
    var contactCooldown = 0f
}

class FloatText(var x: Float, var y: Float, val text: String, val color: Int) {
    var life = 0.8f
}

class GameEngine(val world: World, startGold: Int) {
    companion object {
        const val PLAYER_RADIUS = 0.3f
        const val ENEMY_RADIUS = 0.35f
        const val MOVE_SPEED = 4.2f
        const val DASH_SPEED = 12f
        const val DASH_TIME = 0.18f
        const val DASH_COOLDOWN = 0.8f
        const val ATTACK_COOLDOWN = 0.35f
        const val ATTACK_RANGE = 1.3f
        const val ATTACK_DAMAGE = 12f
        const val SKILL_COOLDOWN = 6f
        const val SKILL_RADIUS = 2.5f
        const val SKILL_DAMAGE = 30f
        const val SPAWN_RADIUS = 2
    }

    val input = InputState()

    var px = 0.5f
    var py = 2.5f
    var facingX = 0f
    var facingY = 1f
    var hp = 100f
    val maxHp = 100f
    var gold = startGold
    var walkClock = 0f

    var dashLeft = 0f
    var dashCd = 0f
    var attackCd = 0f
    var attackAnim = 0f
    var skillCd = 0f
    var skillAnim = 0f
    var invincible = 0f
    var deathNotice = 0f

    val enemies = ArrayList<Enemy>()
    val texts = ArrayList<FloatText>()
    private val spawned = HashSet<Long>()
    private var evictTimer = 0f

    fun update(dt: Float) {
        tickTimers(dt)
        handleInput(dt)
        updateEnemies(dt)
        updateTexts(dt)
        streamChunks(dt)
        if (hp <= 0f) respawn()
    }

    private fun tickTimers(dt: Float) {
        dashCd = max(0f, dashCd - dt)
        attackCd = max(0f, attackCd - dt)
        attackAnim = max(0f, attackAnim - dt)
        skillCd = max(0f, skillCd - dt)
        skillAnim = max(0f, skillAnim - dt)
        invincible = max(0f, invincible - dt)
        deathNotice = max(0f, deathNotice - dt)
    }

    private fun handleInput(dt: Float) {
        var mx = input.moveX
        var my = input.moveY
        val len = hypot(mx, my)
        if (len > 1f) { mx /= len; my /= len }
        val moving = len > 0.12f

        if (moving) {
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
        input.dash = false

        if (dashLeft > 0f) {
            dashLeft -= dt
            move(facingX * DASH_SPEED * dt, facingY * DASH_SPEED * dt)
        } else if (moving) {
            move(mx * MOVE_SPEED * dt, my * MOVE_SPEED * dt)
        }

        if (input.attack && attackCd <= 0f) {
            attackCd = ATTACK_COOLDOWN
            attackAnim = 0.18f
            doAttack()
        }
        input.attack = false

        if (input.skill && skillCd <= 0f) {
            skillCd = SKILL_COOLDOWN
            skillAnim = 0.4f
            doNova()
        }
        input.skill = false
    }

    private fun doAttack() {
        for (e in enemies) {
            val dx = e.x - px
            val dy = e.y - py
            val d = hypot(dx, dy)
            if (d > ATTACK_RANGE) continue
            val inFront = d < 0.6f || (dx * facingX + dy * facingY) / max(d, 0.0001f) > 0.1f
            if (inFront) hit(e, ATTACK_DAMAGE, dx, dy, 3.5f)
        }
    }

    private fun doNova() {
        for (e in enemies) {
            val dx = e.x - px
            val dy = e.y - py
            if (hypot(dx, dy) <= SKILL_RADIUS) hit(e, SKILL_DAMAGE, dx, dy, 6f)
        }
    }

    private fun hit(e: Enemy, dmg: Float, dx: Float, dy: Float, push: Float) {
        e.hp -= dmg
        e.flash = 0.15f
        val d = max(hypot(dx, dy), 0.0001f)
        e.knockX = dx / d * push
        e.knockY = dy / d * push
        texts.add(FloatText(e.x, e.y - 0.4f, dmg.toInt().toString(), 0xFFFFFFFF.toInt()))
    }

    private fun updateEnemies(dt: Float) {
        val it = enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.hp <= 0f) {
                val g = 3 + (Noise.hash(e.chunkX * 13L + e.chunkY, (e.x * 7).toInt(), (e.y * 7).toInt()) * 6).toInt()
                gold += g
                texts.add(FloatText(e.x, e.y - 0.6f, "+$g", 0xFFFFD34D.toInt()))
                it.remove()
                continue
            }
            e.flash = max(0f, e.flash - dt)
            e.contactCooldown = max(0f, e.contactCooldown - dt)

            val dx = px - e.x
            val dy = py - e.y
            val dist = hypot(dx, dy)

            var vx = 0f
            var vy = 0f
            if (dist < 7f) {
                vx = dx / max(dist, 0.0001f) * 1.6f
                vy = dy / max(dist, 0.0001f) * 1.6f
            } else {
                e.wanderTimer -= dt
                if (e.wanderTimer <= 0f) {
                    e.wanderTimer = 1.5f + Noise.hash(7L, (e.x * 10).toInt(), (e.y * 10).toInt()) * 2f
                    val a = Noise.hash(11L, (e.x * 10).toInt(), (e.y * 10).toInt()) * 6.2832f
                    val moveIt = Noise.hash(13L, (e.x * 10).toInt(), (e.y * 10).toInt()) > 0.4f
                    e.wanderX = if (moveIt) kotlin.math.cos(a) * 0.6f else 0f
                    e.wanderY = if (moveIt) kotlin.math.sin(a) * 0.6f else 0f
                }
                vx = e.wanderX
                vy = e.wanderY
            }
            vx += e.knockX
            vy += e.knockY
            e.knockX *= max(0f, 1f - 10f * dt)
            e.knockY *= max(0f, 1f - 10f * dt)
            moveEnemy(e, vx * dt, vy * dt)

            if (dist < 0.7f && e.contactCooldown <= 0f && invincible <= 0f) {
                hp -= 8f
                invincible = 0.8f
                e.contactCooldown = 0.8f
                texts.add(FloatText(px, py - 0.5f, "-8", 0xFFFF6B6B.toInt()))
                val d = max(dist, 0.0001f)
                move(-dx / d * 0.5f, -dy / d * 0.5f)
            }
        }
    }

    private fun updateTexts(dt: Float) {
        val it = texts.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.life -= dt
            t.y -= 0.9f * dt
            if (t.life <= 0f) it.remove()
        }
    }

    private fun streamChunks(dt: Float) {
        val pcx = Math.floorDiv(kotlin.math.floor(px).toInt(), World.CHUNK)
        val pcy = Math.floorDiv(kotlin.math.floor(py).toInt(), World.CHUNK)
        for (cy in pcy - SPAWN_RADIUS..pcy + SPAWN_RADIUS) {
            for (cx in pcx - SPAWN_RADIUS..pcx + SPAWN_RADIUS) {
                val key = (cx.toLong() shl 32) xor (cy.toLong() and 0xFFFFFFFFL)
                if (spawned.add(key)) {
                    for ((sx, sy) in world.spawnPoints(cx, cy)) enemies.add(Enemy(sx, sy, cx, cy))
                }
            }
        }
        // Musuh yang jauh dilepas, chunk-nya boleh memunculkan musuh lagi nanti.
        val far = World.CHUNK * (SPAWN_RADIUS + 1)
        val it = enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (abs(e.x - px) > far || abs(e.y - py) > far) {
                spawned.remove((e.chunkX.toLong() shl 32) xor (e.chunkY.toLong() and 0xFFFFFFFFL))
                it.remove()
            }
        }
        evictTimer += dt
        if (evictTimer > 5f) {
            evictTimer = 0f
            world.evictFar(pcx, pcy, 6)
        }
    }

    private fun respawn() {
        gold -= gold / 5
        hp = maxHp
        px = 0.5f
        py = 2.5f
        dashLeft = 0f
        invincible = 2f
        deathNotice = 4f
        enemies.clear()
        spawned.clear()
    }

    // ---- tabrakan ----

    private fun blocked(x: Float, y: Float, r: Float): Boolean {
        val x0 = kotlin.math.floor(x - r).toInt()
        val x1 = kotlin.math.floor(x + r).toInt()
        val y0 = kotlin.math.floor(y - r).toInt()
        val y1 = kotlin.math.floor(y + r).toInt()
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
        val steps = max(1, (max(abs(dx), abs(dy)) / 0.25f).toInt() + 1)
        val sx = dx / steps
        val sy = dy / steps
        for (i in 0 until steps) {
            if (!blocked(e.x + sx, e.y, ENEMY_RADIUS)) e.x += sx
            if (!blocked(e.x, e.y + sy, ENEMY_RADIUS)) e.y += sy
        }
    }

    fun hpFraction() = min(1f, max(0f, hp / maxHp))
    fun dashFraction() = 1f - min(1f, dashCd / DASH_COOLDOWN)
    fun skillFraction() = 1f - min(1f, skillCd / SKILL_COOLDOWN)
}
