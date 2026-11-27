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
        drawEntities(c, left, top, ts)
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

    private fun drawEntities(c: Canvas, left: Float, top: Float, ts: Float) {
        // Urut berdasarkan y supaya yang di bawah menimpa yang di atas.
        val order = ArrayList<Any>(engine.enemies.size + 1)
        order.addAll(engine.enemies)
        order.add(engine)
        order.sortBy { if (it is Enemy) it.y else engine.py }

        val bob = (engine.walkClock * 10f).toInt()
        for (o in order) {
            if (o is Enemy) {
                val frame = ((o.x + o.y) * 2f + System.nanoTime() / 300_000_000L).toInt() and 1
                drawSprite(c, sprites.slime(frame), o.x, o.y, left, top, ts, false, o.flash > 0f)
                if (o.hp < o.maxHp) drawBar(c, o.x, o.y - 0.55f, left, top, ts, 0.8f, o.hp / o.maxHp, 0xFFE05252.toInt())
            } else {
                val blink = engine.invincible > 0f && ((System.nanoTime() / 80_000_000L) and 1L) == 0L
                if (!blink) {
                    val bmp = sprites.player(appearance, if (engine.input.moveX != 0f || engine.input.moveY != 0f) bob else 0)
                    drawSprite(c, bmp, engine.px, engine.py, left, top, ts, engine.facingX < 0f, false)
                }
            }
        }
    }

    private fun drawSprite(
        c: Canvas, bmp: Bitmap, wx: Float, wy: Float,
        left: Float, top: Float, ts: Float, flip: Boolean, flash: Boolean,
    ) {
        val sx = (wx - left) * ts
        val sy = (wy - top) * ts
        c.drawOval(sx - ts * 0.3f, sy + ts * 0.18f, sx + ts * 0.3f, sy + ts * 0.42f, shadow)
        dst.set(sx - ts / 2f, sy - ts * 0.8f, sx + ts / 2f, sy + ts * 0.2f)
        c.save()
        if (flip) c.scale(-1f, 1f, sx, sy)
        if (flash) paint.alpha = 140 else paint.alpha = 255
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

    private fun drawEffects(c: Canvas, left: Float, top: Float, ts: Float) {
        val sx = (engine.px - left) * ts
        val sy = (engine.py - top) * ts - ts * 0.3f

        if (engine.attackAnim > 0f) {
            val p = 1f - engine.attackAnim / 0.18f
            val angle = Math.toDegrees(Math.atan2(engine.facingY.toDouble(), engine.facingX.toDouble())).toFloat()
            val r = ts * (0.7f + 0.5f * p)
            ring.color = 0xFFFFFFFF.toInt()
            ring.alpha = (255 * (1f - p)).toInt()
            ring.strokeWidth = ts * 0.12f
            arc.set(sx - r, sy - r, sx + r, sy + r)
            c.drawArc(arc, angle - 55f, 110f, false, ring)
        }

        if (engine.skillAnim > 0f) {
            val p = 1f - engine.skillAnim / 0.4f
            val r = ts * GameEngine.SKILL_RADIUS * p
            ring.color = 0xFF8FD3FF.toInt()
            ring.alpha = (255 * (1f - p)).toInt()
            ring.strokeWidth = ts * 0.2f
            c.drawCircle(sx, sy, r, ring)
        }
    }

    private fun drawTexts(c: Canvas, left: Float, top: Float, ts: Float) {
        text.textSize = ts * 0.4f
        for (t in engine.texts) {
            val sx = (t.x - left) * ts
            val sy = (t.y - top) * ts
            text.color = 0xFF000000.toInt()
            text.alpha = (255 * (t.life / 0.8f)).toInt().coerceIn(0, 255)
            c.drawText(t.text, sx + 2f, sy + 2f, text)
            text.color = t.color
            text.alpha = (255 * (t.life / 0.8f)).toInt().coerceIn(0, 255)
            c.drawText(t.text, sx, sy, text)
        }
    }
}
