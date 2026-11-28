package com.udyneos.pixelsaga.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.floor

class Renderer(
    private val engine: GameEngine,
    private val sprites: SpriteStore,
    private val appearance: Appearance,
) {
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val shadow = Paint().apply { color = 0x55000000; isAntiAlias = true }
    private val ring = Paint().apply { style = Paint.Style.STROKE; isAntiAlias = true }
    private val fill = Paint().apply { isAntiAlias = true }
    private val bar = Paint()
    private val text = Paint().apply {
        isAntiAlias = false
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val dst = RectF()
    private val arc = RectF()

    fun draw(c: Canvas, w: Int, h: Int) {
        val ts = h / 9f
        val left = engine.px - w / (2f * ts)
        val top = engine.py - h / (2f * ts)

        c.drawColor(0xFF1B2230.toInt())
        drawTiles(c, left, top, w, h, ts)
        drawTelegraphs(c, left, top, ts)
        drawEntities(c, left, top, ts)
        drawProjectiles(c, left, top, ts)
        drawEffects(c, left, top, ts)
        drawTexts(c, left, top, ts)
    }

    private fun drawTiles(c: Canvas, left: Float, top: Float, w: Int, h: Int, ts: Float) {
        val x0 = floor(left).toInt()
        val y0 = floor(top).toInt()
        val x1 = ceil(left + w / ts).toInt()
        val y1 = ceil(top + h / ts).toInt()
        for (ty in y0..y1) {
            for (tx in x0..x1) {
                val tile = engine.world.tile(tx, ty)
                val variant = (Noise.hash(3L, tx, ty) * 4f).toInt()
                val sx = (tx - left) * ts
                val sy = (ty - top) * ts
                dst.set(sx, sy, sx + ts + 1f, sy + ts + 1f)
                c.drawBitmap(sprites.tile(tile, variant), null, dst, paint)
            }
        }
    }

    /** Lingkaran merah di bawah boss yang sedang bersiap menyerbu. */
    private fun drawTelegraphs(c: Canvas, left: Float, top: Float, ts: Float) {
        for (e in engine.enemies) {
            if (e.boss >= 0 && e.state == 1) {
                val sx = (e.x - left) * ts
                val sy = (e.y - top) * ts
                fill.color = 0x44FF3030
                c.drawCircle(sx, sy, ts * 0.9f * e.size, fill)
                ring.color = 0xCCFF4040.toInt()
                ring.alpha = 200
                ring.strokeWidth = ts * 0.08f
                // Garis arah serbuan.
                c.drawLine(sx, sy, sx + e.dirX * ts * 4f, sy + e.dirY * ts * 4f, ring)
            }
        }
    }

    private fun drawEntities(c: Canvas, left: Float, top: Float, ts: Float) {
        // Urut berdasarkan y supaya yang di bawah menimpa yang di atas.
        val order = ArrayList<Any>(engine.enemies.size + engine.npcs.size + 1)
        order.addAll(engine.enemies)
        order.addAll(engine.npcs)
        order.add(engine)
        order.sortBy {
            when (it) {
                is Enemy -> it.y
                is Npc -> it.y
                else -> engine.py
            }
        }

        val moving = engine.input.moveX != 0f || engine.input.moveY != 0f
        val bob = (engine.walkClock * 10f).toInt()
        val tick = (System.nanoTime() / 300_000_000L).toInt()

        for (o in order) {
            when (o) {
                is Enemy -> {
                    val frame = ((o.x + o.y) * 2f).toInt() + tick
                    val bmp = sprites.enemy(o.template, o.body, o.dark, frame and 1)
                    drawSprite(c, bmp, o.x, o.y, left, top, ts, o.size, false, o.flash > 0f)
                    if (o.boss >= 0) {
                        drawBar(c, o.x, o.y - 0.95f * o.size, left, top, ts, 2.2f, o.hp / o.maxHp, 0xFFD94BC0.toInt())
                    } else if (o.hp < o.maxHp) {
                        drawBar(c, o.x, o.y - 0.55f * o.size, left, top, ts, 0.8f * o.size, o.hp / o.maxHp, 0xFFE05252.toInt())
                    }
                }
                is Npc -> {
                    drawSprite(c, sprites.player(o.look, 0), o.x, o.y, left, top, ts, 1f, false, false)
                    drawLabel(c, engine.texts.npc(o.id), o.x, o.y - 0.95f, left, top, ts)
                }
                else -> {
                    val blink = engine.invincible > 0f && engine.shieldTime <= 0f &&
                        ((System.nanoTime() / 80_000_000L) and 1L) == 0L
                    if (!blink) {
                        val bmp = sprites.player(appearance, if (moving) bob else 0)
                        drawSprite(c, bmp, engine.px, engine.py, left, top, ts, 1f, engine.facingX < 0f, false)
                    }
                }
            }
        }
    }

    private fun drawSprite(
        c: Canvas, bmp: Bitmap, wx: Float, wy: Float,
        left: Float, top: Float, ts: Float, scale: Float, flip: Boolean, flash: Boolean,
    ) {
        val sx = (wx - left) * ts
        val sy = (wy - top) * ts
        c.drawOval(sx - ts * 0.3f * scale, sy + ts * 0.18f, sx + ts * 0.3f * scale, sy + ts * 0.42f, shadow)
        val half = ts * scale / 2f
        dst.set(sx - half, sy + ts * 0.2f - ts * scale, sx + half, sy + ts * 0.2f)
        c.save()
        if (flip) c.scale(-1f, 1f, sx, sy)
        paint.alpha = if (flash) 140 else 255
        c.drawBitmap(bmp, null, dst, paint)
        paint.alpha = 255
        c.restore()
    }

    private fun drawBar(
        c: Canvas, wx: Float, wy: Float, left: Float, top: Float, ts: Float,
        widthTiles: Float, fraction: Float, color: Int,
    ) {
        val sx = (wx - left) * ts
        val sy = (wy - top) * ts
        val bw = widthTiles * ts
        bar.color = 0xAA000000.toInt()
        c.drawRect(sx - bw / 2f, sy, sx + bw / 2f, sy + ts * 0.1f, bar)
        bar.color = color
        c.drawRect(sx - bw / 2f, sy, sx - bw / 2f + bw * fraction.coerceIn(0f, 1f), sy + ts * 0.1f, bar)
    }

    private fun drawLabel(c: Canvas, label: String, wx: Float, wy: Float, left: Float, top: Float, ts: Float) {
        text.textSize = ts * 0.3f
        val sx = (wx - left) * ts
        val sy = (wy - top) * ts
        text.color = 0xFF000000.toInt()
        c.drawText(label, sx + 1.5f, sy + 1.5f, text)
        text.color = 0xFFFFFFFF.toInt()
        c.drawText(label, sx, sy, text)
    }

    private fun drawProjectiles(c: Canvas, left: Float, top: Float, ts: Float) {
        for (p in engine.projectiles) {
            val sx = (p.x - left) * ts
            val sy = (p.y - top) * ts
            fill.color = 0xFFFF9A2B.toInt()
            c.drawCircle(sx, sy, ts * 0.16f, fill)
            fill.color = 0xFFFFE08A.toInt()
            c.drawCircle(sx, sy, ts * 0.08f, fill)
        }
    }

    private fun drawEffects(c: Canvas, left: Float, top: Float, ts: Float) {
        for (f in engine.effects) {
            val p = (f.t / f.duration).coerceIn(0f, 1f)
            val sx = (f.x - left) * ts
            val sy = (f.y - top) * ts
            ring.color = f.color
            ring.alpha = (255 * (1f - p)).toInt()
            if (f.kind == 0) {
                ring.strokeWidth = ts * 0.2f
                c.drawCircle(sx, sy, ts * f.radius * p, ring)
            } else {
                val r = ts * (f.radius * 0.7f + f.radius * 0.5f * p)
                ring.strokeWidth = ts * 0.12f
                arc.set(sx - r, sy - r, sx + r, sy + r)
                c.drawArc(arc, f.angle - 55f, 110f, false, ring)
            }
        }

        if (engine.shieldTime > 0f) {
            val sx = (engine.px - left) * ts
            val sy = (engine.py - top) * ts - ts * 0.3f
            ring.color = 0xFF8FD3FF.toInt()
            ring.alpha = 180
            ring.strokeWidth = ts * 0.08f
            c.drawCircle(sx, sy, ts * 0.65f, ring)
        }
    }

    private fun drawTexts(c: Canvas, left: Float, top: Float, ts: Float) {
        text.textSize = ts * 0.4f
        for (t in engine.floaters) {
            val sx = (t.x - left) * ts
            val sy = (t.y - top) * ts
            val a = (255 * (t.life / 0.8f)).toInt().coerceIn(0, 255)
            text.color = 0xFF000000.toInt()
            text.alpha = a
            c.drawText(t.text, sx + 2f, sy + 2f, text)
            text.color = t.color
            text.alpha = a
            c.drawText(t.text, sx, sy, text)
        }
    }
}
