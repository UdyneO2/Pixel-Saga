package com.udyneos.pixelsaga.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.util.Random

/**
 * Semua gambar game lewat sini. Kalau ada PNG di assets/sprites/<nama>.png,
 * PNG itu dipakai. Kalau tidak, sprite sementara digambar lewat kode.
 *
 * Nama file yang dicari:
 *   tile_<jenis>_<0..3>.png   contoh tile_grass_0.png
 *   slime_<0..1>.png
 */
class SpriteStore(private val context: Context) {
    private val cache = HashMap<String, Bitmap>()

    private fun asset(name: String): Bitmap? = try {
        context.assets.open("sprites/$name.png").use { BitmapFactory.decodeStream(it) }
    } catch (e: Exception) {
        null
    }

    private inline fun cached(key: String, make: () -> Bitmap): Bitmap =
        cache.getOrPut(key) { asset(key) ?: make() }

    fun tile(t: Tile, variant: Int): Bitmap {
        val v = variant and 3
        return cached("tile_${t.name.lowercase()}_$v") { makeTile(t, v) }
    }

    fun slime(frame: Int): Bitmap = cached("slime_${frame and 1}") { makeSlime(frame and 1) }

    fun player(a: Appearance, frame: Int): Bitmap {
        val key = "player_${a.skin}_${a.hairStyle}_${a.hairColor}_${a.outfitStyle}_${a.outfitColor}_${frame and 1}"
        return cache.getOrPut(key) { makePlayer(a, frame and 1) }
    }

    /** Sprite musuh dan boss. template: 0 gumpalan, 1 humanoid, 2 berkaki empat, 3 laba-laba, 4 kelelawar. */
    fun enemy(template: Int, body: Int, dark: Int, frame: Int): Bitmap {
        val key = "enemy_${template}_${body.toUInt().toString(16)}_${dark.toUInt().toString(16)}_${frame and 1}"
        return cache.getOrPut(key) { makeEnemy(template, body, dark, frame and 1) }
    }

    // ---- penggambar sprite sementara ----

    private fun bmp(): Bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)

    private fun Bitmap.rect(x: Int, y: Int, w: Int, h: Int, color: Int) {
        for (yy in y until y + h) for (xx in x until x + w) {
            if (xx in 0 until width && yy in 0 until height) setPixel(xx, yy, color)
        }
    }

    private fun Bitmap.fill(color: Int) = rect(0, 0, width, height, color)

    private fun shade(c: Int, f: Float): Int {
        val r = ((c shr 16 and 0xFF) * f).toInt().coerceIn(0, 255)
        val g = ((c shr 8 and 0xFF) * f).toInt().coerceIn(0, 255)
        val b = ((c and 0xFF) * f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun speckle(b: Bitmap, base: Int, rnd: Random, count: Int, lo: Float, hi: Float) {
        for (i in 0 until count) {
            val x = rnd.nextInt(16)
            val y = rnd.nextInt(16)
            b.setPixel(x, y, shade(base, lo + rnd.nextFloat() * (hi - lo)))
        }
    }

    private fun makeTile(t: Tile, variant: Int): Bitmap {
        val b = bmp()
        val rnd = Random(t.ordinal * 31L + variant)
        when (t) {
            Tile.GRASS -> {
                val base = 0xFF5FA84A.toInt(); b.fill(base); speckle(b, base, rnd, 22, 0.8f, 1.2f)
            }
            Tile.DARK_GRASS -> {
                val base = 0xFF3F7D3A.toInt(); b.fill(base); speckle(b, base, rnd, 24, 0.75f, 1.2f)
            }
            Tile.SAND -> {
                val base = 0xFFDCC58B.toInt(); b.fill(base); speckle(b, base, rnd, 20, 0.85f, 1.1f)
            }
            Tile.SNOW -> {
                val base = 0xFFEEF3F8.toInt(); b.fill(base); speckle(b, base, rnd, 18, 0.88f, 1.0f)
            }
            Tile.PATH -> {
                val base = 0xFFA98B5E.toInt(); b.fill(base); speckle(b, base, rnd, 26, 0.8f, 1.15f)
            }
            Tile.WATER -> {
                val base = 0xFF3A74C9.toInt(); b.fill(base)
                for (i in 0 until 5) b.rect(rnd.nextInt(12), rnd.nextInt(16), 3, 1, shade(base, 1.35f))
            }
            Tile.TREE -> {
                val ground = 0xFF3F7D3A.toInt(); b.fill(ground); speckle(b, ground, rnd, 12, 0.8f, 1.1f)
                b.rect(7, 10, 2, 5, 0xFF6B4423.toInt())
                b.rect(3, 2, 10, 8, 0xFF2D6A31.toInt())
                b.rect(4, 1, 8, 1, 0xFF2D6A31.toInt())
                b.rect(5, 3, 3, 2, 0xFF3F8A42.toInt())
                b.rect(9, 6, 3, 2, 0xFF245628.toInt())
            }
            Tile.ROCK -> {
                val ground = 0xFF5FA84A.toInt(); b.fill(ground); speckle(b, ground, rnd, 14, 0.8f, 1.1f)
                b.rect(3, 6, 10, 7, 0xFF8A8F98.toInt())
                b.rect(4, 5, 8, 1, 0xFF8A8F98.toInt())
                b.rect(5, 6, 3, 2, 0xFFB5BAC2.toInt())
                b.rect(3, 12, 10, 1, 0xFF5E626A.toInt())
            }
            Tile.WALL -> {
                val base = 0xFF9C5B3A.toInt(); b.fill(base)
                for (row in 0 until 4) {
                    b.rect(0, row * 4 + 3, 16, 1, 0xFF6E3E26.toInt())
                    val off = if (row % 2 == 0) 0 else 4
                    var x = off
                    while (x < 16) { b.rect(x, row * 4, 1, 3, 0xFF6E3E26.toInt()); x += 8 }
                }
                speckle(b, base, rnd, 10, 0.9f, 1.15f)
            }
        }
        return b
    }

    private fun makeSlime(frame: Int): Bitmap {
        val b = bmp()
        val body = 0xFF63D471.toInt()
        val dark = 0xFF3AA84C.toInt()
        val squash = if (frame == 0) 0 else 1
        b.rect(4, 7 + squash, 8, 6 - squash, body)
        b.rect(3, 9 + squash, 10, 4 - squash, body)
        b.rect(5, 6 + squash, 6, 1, body)
        b.rect(3, 12, 10, 1, dark)
        b.rect(6, 9 + squash, 1, 2, 0xFF1B2A1E.toInt())
        b.rect(9, 9 + squash, 1, 2, 0xFF1B2A1E.toInt())
        b.rect(5, 8 + squash, 2, 1, 0xFFB9F5C1.toInt())
        return b
    }

    private fun makeEnemy(template: Int, body: Int, dark: Int, frame: Int): Bitmap {
        val b = bmp()
        val eye = 0xFF1B1B1B.toInt()
        val glow = 0xFFFFE066.toInt()
        val red = 0xFFFF5A5A.toInt()
        when (template) {
            1 -> { // humanoid
                val lift = if (frame == 0) 0 else 1
                b.rect(5, 2, 6, 5, body)
                b.rect(6, 4, 1, 1, glow)
                b.rect(9, 4, 1, 1, glow)
                b.rect(4, 7, 8, 5, dark)
                b.rect(3, 7 + lift, 1, 4, body)
                b.rect(12, 7 + (1 - lift), 1, 4, body)
                b.rect(5, 12, 2, 3 - lift, dark)
                b.rect(9, 12, 2, 2 + lift, dark)
            }
            2 -> { // berkaki empat
                val lift = if (frame == 0) 0 else 1
                b.rect(2, 7, 9, 4, body)
                b.rect(10, 5, 4, 4, body)
                b.rect(11, 4, 1, 1, dark)
                b.rect(13, 4, 1, 1, dark)
                b.rect(13, 6, 1, 1, eye)
                b.rect(0, 6, 3, 2, dark)
                b.rect(3, 11, 2, 3 - lift, dark)
                b.rect(6, 11, 2, 2 + lift, dark)
                b.rect(9, 11, 2, 3 - lift, dark)
                b.rect(12, 9, 1, 2 + lift, dark)
            }
            3 -> { // laba-laba atau kalajengking
                val lift = if (frame == 0) 0 else 1
                b.rect(5, 6, 6, 5, body)
                b.rect(4, 7, 1, 3, dark)
                b.rect(11, 7, 1, 3, dark)
                for (k in 0 until 3) {
                    b.rect(1, 6 + k * 2 + lift, 4, 1, dark)
                    b.rect(11, 6 + k * 2 + (1 - lift), 4, 1, dark)
                }
                b.rect(6, 7, 1, 1, red)
                b.rect(9, 7, 1, 1, red)
            }
            4 -> { // kelelawar
                val up = frame == 0
                b.rect(7, 6, 2, 4, body)
                b.rect(7, 4, 1, 2, dark)
                b.rect(8, 4, 1, 2, dark)
                if (up) {
                    b.rect(2, 4, 5, 2, dark)
                    b.rect(9, 4, 5, 2, dark)
                } else {
                    b.rect(2, 7, 5, 2, dark)
                    b.rect(9, 7, 5, 2, dark)
                }
                b.rect(7, 7, 1, 1, red)
                b.rect(8, 7, 1, 1, red)
            }
            else -> { // gumpalan
                val squash = frame
                b.rect(4, 7 + squash, 8, 6 - squash, body)
                b.rect(3, 9 + squash, 10, 4 - squash, body)
                b.rect(5, 6 + squash, 6, 1, body)
                b.rect(3, 12, 10, 1, dark)
                b.rect(6, 9 + squash, 1, 2, eye)
                b.rect(9, 9 + squash, 1, 2, eye)
                b.rect(5, 8 + squash, 2, 1, 0xFFFFFFFF.toInt() and 0x99FFFFFF.toInt())
            }
        }
        return b
    }

    private fun makePlayer(a: Appearance, frame: Int): Bitmap {
        val b = bmp()
        val skin = Appearance.SKIN[a.skin.coerceIn(0, Appearance.SKIN.lastIndex)]
        val hair = Appearance.HAIR[a.hairColor.coerceIn(0, Appearance.HAIR.lastIndex)]
        val outfit = Appearance.OUTFIT[a.outfitColor.coerceIn(0, Appearance.OUTFIT.lastIndex)]
        val outfitDark = shade(outfit, 0.7f)
        val pants = 0xFF3B3F4A.toInt()

        // kaki
        val legL = if (frame == 0) 3 else 2
        val legR = if (frame == 0) 2 else 3
        b.rect(5, 13, 2, legL, pants)
        b.rect(9, 13, 2, legR, pants)

        // badan
        when (a.outfitStyle) {
            1 -> { b.rect(5, 8, 6, 5, outfit); b.rect(4, 8, 1, 4, outfit); b.rect(11, 8, 1, 4, outfit) }
            2 -> { b.rect(4, 8, 8, 6, outfit); b.rect(4, 13, 8, 1, outfitDark) }
            3 -> { b.rect(5, 8, 6, 5, 0xFFA9AFBA.toInt()); b.rect(5, 11, 6, 1, outfit); b.rect(4, 8, 1, 2, outfit); b.rect(11, 8, 1, 2, outfit) }
            else -> { b.rect(5, 8, 6, 5, outfit); b.rect(5, 12, 6, 1, outfitDark) }
        }

        // kepala
        b.rect(5, 3, 6, 5, skin)
        b.rect(6, 5, 1, 1, 0xFF1B1B1B.toInt())
        b.rect(9, 5, 1, 1, 0xFF1B1B1B.toInt())

        // rambut
        when (a.hairStyle) {
            1 -> { b.rect(4, 2, 8, 2, hair); b.rect(4, 4, 1, 5, hair); b.rect(11, 4, 1, 5, hair) }
            2 -> { b.rect(5, 2, 6, 1, hair); b.rect(5, 1, 1, 1, hair); b.rect(7, 0, 1, 2, hair); b.rect(9, 1, 1, 1, hair); b.rect(10, 1, 1, 1, hair) }
            3 -> { b.rect(4, 2, 8, 3, hair); b.rect(4, 5, 1, 2, hair) }
            else -> b.rect(5, 2, 6, 2, hair)
        }
        return b
    }
}
