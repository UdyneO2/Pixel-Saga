package com.udyneos.pixelsaga.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Tampilan first-person lewat raycasting di atas peta tile yang sama.
 * Dinding memakai tekstur sprite tile (SpriteStore), musuh dan NPC digambar sebagai
 * billboard dengan z-buffer. Tidak ada logika game di sini, hanya gambar.
 */
class FpsRenderer(
    private val engine: GameEngine,
    private val sprites: SpriteStore,
) {
    companion object {
        private const val MAX_DIST = 22f
        private const val PLANE = 0.66f
        private const val COLUMN_TARGET = 320
    }

    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val shade = Paint()
    private val line = Paint().apply { isAntiAlias = true; strokeCap = Paint.Cap.ROUND }
    private val bar = Paint()
    private val text = Paint().apply {
        isAntiAlias = false
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val skyPaint = Paint()
    private val floorPaint = Paint()
    private var cacheKey = ""

    private val src = Rect()
    private val dst = RectF()
    private var zbuf = FloatArray(0)

    private class Billboard(val x: Float, val y: Float, val dist: Float, val kind: Int, val ref: Any?)

    fun draw(c: Canvas, w: Int, h: Int) {
        val colW = max(2, w / COLUMN_TARGET)
        val cols = (w + colW - 1) / colW
        if (zbuf.size != cols) zbuf = FloatArray(cols)

        val dirX = cos(engine.yaw)
        val dirY = sin(engine.yaw)
        val planeX = -dirY * PLANE
        val planeY = dirX * PLANE

        drawBackdrop(c, w, h)
        drawWalls(c, w, h, colW, cols, dirX, dirY, planeX, planeY)
        drawBillboards(c, w, h, colW, dirX, dirY, planeX, planeY)
        drawOverlays(c, w, h)
    }

    // ---- langit dan lantai ----

    private fun drawBackdrop(c: Canvas, w: Int, h: Int) {
        val biome = engine.world.biomeAt(floor(engine.px).toInt(), floor(engine.py).toInt())
        val key = "$biome/$w/$h"
        if (key != cacheKey) {
            cacheKey = key
            val (sky, horizon, ground) = when (biome) {
                Biome.DESERT -> Triple(0xFF8EC5E8.toInt(), 0xFFEAD9A8.toInt(), 0xFF9C8450.toInt())
                Biome.SNOW -> Triple(0xFFB9C9D8.toInt(), 0xFFEAF1F7.toInt(), 0xFF9EB0C0.toInt())
                Biome.FOREST -> Triple(0xFF6B9FC2.toInt(), 0xFFA9C79A.toInt(), 0xFF2B5A2B.toInt())
                else -> Triple(0xFF6FB3E6.toInt(), 0xFFBFE0C0.toInt(), 0xFF3F7D3A.toInt())
            }
            skyPaint.shader = LinearGradient(0f, 0f, 0f, h / 2f, sky, horizon, Shader.TileMode.CLAMP)
            floorPaint.shader = LinearGradient(0f, h / 2f, 0f, h.toFloat(), horizon, ground, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h / 2f, skyPaint)
        c.drawRect(0f, h / 2f, w.toFloat(), h.toFloat(), floorPaint)
    }

    // ---- dinding ----

    private fun drawWalls(
        c: Canvas, w: Int, h: Int, colW: Int, cols: Int,
        dirX: Float, dirY: Float, planeX: Float, planeY: Float,
    ) {
        val px = engine.px
        val py = engine.py
        for (i in 0 until cols) {
            val cameraX = 2f * (i + 0.5f) / cols - 1f
            val rayX = dirX + planeX * cameraX
            val rayY = dirY + planeY * cameraX

            var mapX = floor(px).toInt()
            var mapY = floor(py).toInt()
            val deltaX = if (rayX == 0f) 1e30f else abs(1f / rayX)
            val deltaY = if (rayY == 0f) 1e30f else abs(1f / rayY)
            val stepX: Int
            val stepY: Int
            var sideX: Float
            var sideY: Float
            if (rayX < 0f) { stepX = -1; sideX = (px - mapX) * deltaX } else { stepX = 1; sideX = (mapX + 1f - px) * deltaX }
            if (rayY < 0f) { stepY = -1; sideY = (py - mapY) * deltaY } else { stepY = 1; sideY = (mapY + 1f - py) * deltaY }

            var side = 0
            var hit = false
            var dist = MAX_DIST
            var steps = 0
            while (steps++ < 48) {
                if (sideX < sideY) {
                    dist = sideX
                    sideX += deltaX
                    mapX += stepX
                    side = 0
                } else {
                    dist = sideY
                    sideY += deltaY
                    mapY += stepY
                    side = 1
                }
                if (dist > MAX_DIST) break
                if (engine.world.isSolid(mapX, mapY)) { hit = true; break }
            }

            val x0 = (i * colW).toFloat()
            val x1 = x0 + colW
            if (!hit) {
                zbuf[i] = MAX_DIST + 1f
                continue
            }
            val perp = max(dist, 0.05f)
            zbuf[i] = perp

            val lineH = h / perp
            val top = h / 2f - lineH / 2f
            val bottom = h / 2f + lineH / 2f

            var wallX = if (side == 0) py + perp * rayY else px + perp * rayX
            wallX -= floor(wallX)
            var texX = (wallX * 16f).toInt().coerceIn(0, 15)
            if ((side == 0 && rayX > 0f) || (side == 1 && rayY < 0f)) texX = 15 - texX

            val tile = engine.world.tile(mapX, mapY)
            val variant = (Noise.hash(3L, mapX, mapY) * 4f).toInt()
            val bmp: Bitmap = sprites.tile(tile, variant)
            src.set(texX, 0, texX + 1, 16)
            dst.set(x0, top, x1, bottom)
            c.drawBitmap(bmp, src, dst, paint)

            // Makin jauh makin gelap, sisi y sedikit lebih gelap supaya sudut terlihat.
            val a = (perp / MAX_DIST * 210f + if (side == 1) 40f else 0f).toInt().coerceIn(0, 235)
            if (a > 0) {
                shade.color = a shl 24
                c.drawRect(dst, shade)
            }
        }
    }

    // ---- sprite ----

    private fun drawBillboards(
        c: Canvas, w: Int, h: Int, colW: Int,
        dirX: Float, dirY: Float, planeX: Float, planeY: Float,
    ) {
        val list = ArrayList<Billboard>()
        for (e in engine.enemies) list.add(Billboard(e.x, e.y, hypot(e.x - engine.px, e.y - engine.py), 0, e))
        for (n in engine.npcs) list.add(Billboard(n.x, n.y, hypot(n.x - engine.px, n.y - engine.py), 1, n))
        for (p in engine.projectiles) list.add(Billboard(p.x, p.y, hypot(p.x - engine.px, p.y - engine.py), 2, p))
        list.sortByDescending { it.dist }

        val invDet = 1f / (planeX * dirY - dirX * planeY)
        for (b in list) {
            val dx = b.x - engine.px
            val dy = b.y - engine.py
            val tx = invDet * (dirY * dx - dirX * dy)
            val ty = invDet * (-planeY * dx + planeX * dy)
            if (ty < 0.15f || ty > MAX_DIST) continue

            val screenX = (w / 2f) * (1f + tx / ty)
            val unit = h / ty
            val bottom = h / 2f + unit / 2f

            when (b.kind) {
                2 -> {
                    val col = (screenX / colW).toInt()
                    if (col in zbuf.indices && ty < zbuf[col]) {
                        line.style = Paint.Style.FILL
                        line.color = 0xFFFF9A2B.toInt()
                        c.drawCircle(screenX, h / 2f, max(3f, unit * 0.12f), line)
                        line.color = 0xFFFFE08A.toInt()
                        c.drawCircle(screenX, h / 2f, max(1.5f, unit * 0.06f), line)
                    }
                }
                else -> {
                    val e = b.ref as? Enemy
                    val n = b.ref as? Npc
                    val scale = e?.size ?: 1f
                    val bmp = if (e != null) {
                        val frame = ((e.x + e.y) * 2f).toInt() + (System.nanoTime() / 300_000_000L).toInt()
                        sprites.enemy(e.template, e.body, e.dark, frame and 1)
                    } else {
                        sprites.player(n!!.look, 0)
                    }
                    val size = unit * scale
                    val left = screenX - size / 2f
                    val top = bottom - size
                    paint.alpha = if (e != null && e.flash > 0f) 140 else (255 - (ty / MAX_DIST * 120f)).toInt().coerceIn(90, 255)
                    var x = max(0f, left)
                    val xEnd = min(w.toFloat(), left + size)
                    while (x < xEnd) {
                        val col = (x / colW).toInt()
                        if (col in zbuf.indices && ty < zbuf[col]) {
                            val sx = ((x - left) / size * 16f).toInt().coerceIn(0, 15)
                            src.set(sx, 0, sx + 1, 16)
                            dst.set(x, top, x + colW, bottom)
                            c.drawBitmap(bmp, src, dst, paint)
                        }
                        x += colW
                    }
                    paint.alpha = 255

                    val mid = screenX
                    val midCol = (mid / colW).toInt()
                    val visible = midCol in zbuf.indices && ty < zbuf[midCol]
                    if (visible && e != null && (e.boss >= 0 || e.hp < e.maxHp)) {
                        val bw = size * (if (e.boss >= 0) 1.2f else 0.8f)
                        bar.color = 0xAA000000.toInt()
                        c.drawRect(mid - bw / 2f, top - 10f, mid + bw / 2f, top - 4f, bar)
                        bar.color = if (e.boss >= 0) 0xFFD94BC0.toInt() else 0xFFE05252.toInt()
                        c.drawRect(mid - bw / 2f, top - 10f, mid - bw / 2f + bw * (e.hp / e.maxHp).coerceIn(0f, 1f), top - 4f, bar)
                    }
                    if (visible && n != null && ty < 8f) {
                        text.textSize = max(12f, unit * 0.18f)
                        text.color = 0xFF000000.toInt()
                        c.drawText(engine.texts.npc(n.id), mid + 1.5f, top - 6f + 1.5f, text)
                        text.color = 0xFFFFFFFF.toInt()
                        c.drawText(engine.texts.npc(n.id), mid, top - 6f, text)
                    }
                }
            }
        }

        // Angka damage dan emas melayang di atas posisi dunia asalnya.
        for (t in engine.floaters) {
            val dx = t.x - engine.px
            val dy = t.y - engine.py
            val tx = invDet * (dirY * dx - dirX * dy)
            val ty = invDet * (-planeY * dx + planeX * dy)
            if (ty < 0.15f) continue
            val sx = (w / 2f) * (1f + tx / ty)
            val unit = h / ty
            val rise = (0.8f - t.life) * unit * 0.4f
            val sy = h / 2f - unit * 0.1f - rise
            val a = (255 * (t.life / 0.8f)).toInt().coerceIn(0, 255)
            text.textSize = max(14f, unit * 0.22f)
            text.color = 0xFF000000.toInt()
            text.alpha = a
            c.drawText(t.text, sx + 2f, sy + 2f, text)
            text.color = t.color
            text.alpha = a
            c.drawText(t.text, sx, sy, text)
        }
    }

    // ---- overlay layar ----

    private fun drawOverlays(c: Canvas, w: Int, h: Int) {
        // Kilatan merah sesaat setelah terkena serangan.
        if (engine.invincible > 0.55f && engine.shieldTime <= 0f) {
            shade.color = (((engine.invincible - 0.55f) / 0.25f * 110f).toInt().coerceIn(0, 110) shl 24) or 0xE02020
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), shade)
        }

        // Efek skill: wash warna singkat, tebasan sebagai garis diagonal.
        var swing = -1f
        for (f in engine.effects) {
            val p = (f.t / f.duration).coerceIn(0f, 1f)
            if (f.kind == 0) {
                val a = ((1f - p) * 70f).toInt().coerceIn(0, 255)
                shade.color = (a shl 24) or (f.color and 0xFFFFFF)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), shade)
            } else {
                swing = max(swing, p)
                line.style = Paint.Style.STROKE
                line.color = (f.color and 0xFFFFFF) or (((1f - p) * 255f).toInt().coerceIn(0, 255) shl 24)
                line.strokeWidth = h * 0.02f
                val sx = w * (0.78f - 0.30f * p)
                c.drawLine(sx + w * 0.10f, h * 0.30f, sx - w * 0.06f, h * 0.70f, line)
            }
        }

        drawSword(c, w, h, swing)

        if (engine.shieldTime > 0f) {
            line.style = Paint.Style.STROKE
            line.color = 0xAA8FD3FF.toInt()
            line.strokeWidth = h * 0.02f
            c.drawRect(3f, 3f, w - 3f, h - 3f, line)
        }

        // Crosshair dengan garis tepi hitam supaya terbaca di semua latar.
        val cx = w / 2f
        val cy = h / 2f
        val r = h * 0.025f
        val gap = r * 0.35f
        line.style = Paint.Style.STROKE
        line.color = 0xFF000000.toInt()
        line.strokeWidth = 5f
        crosshair(c, cx, cy, r, gap)
        line.color = 0xFFFFFFFF.toInt()
        line.strokeWidth = 2f
        crosshair(c, cx, cy, r, gap)
    }

    private fun crosshair(c: Canvas, cx: Float, cy: Float, r: Float, gap: Float) {
        c.drawLine(cx - r, cy, cx - gap, cy, line)
        c.drawLine(cx + gap, cy, cx + r, cy, line)
        c.drawLine(cx, cy - r, cx, cy - gap, line)
        c.drawLine(cx, cy + gap, cx, cy + r, line)
    }

    /** Pedang sederhana di kanan bawah. swing 0..1 saat menebas, negatif saat diam. */
    private fun drawSword(c: Canvas, w: Int, h: Int, swing: Float) {
        val px = w * 0.82f
        val py = h * 1.02f
        val angle = if (swing < 0f) -72f else -72f + 70f * swing
        val rad = Math.toRadians(angle.toDouble())
        val len = h * 0.46f
        val ex = px + (cos(rad) * len).toFloat()
        val ey = py + (sin(rad) * len).toFloat()
        line.style = Paint.Style.STROKE
        line.strokeWidth = h * 0.035f
        line.color = 0xFF9AA2AE.toInt()
        c.drawLine(px + (cos(rad) * h * 0.1f).toFloat(), py + (sin(rad) * h * 0.1f).toFloat(), ex, ey, line)
        line.color = 0xFF6B4423.toInt()
        c.drawLine(px, py, px + (cos(rad) * h * 0.1f).toFloat(), py + (sin(rad) * h * 0.1f).toFloat(), line)
    }
}
