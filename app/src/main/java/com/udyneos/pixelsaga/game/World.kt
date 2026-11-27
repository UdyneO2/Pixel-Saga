package com.udyneos.pixelsaga.game

import kotlin.math.floor

enum class Tile(val solid: Boolean) {
    GRASS(false),
    DARK_GRASS(false),
    SAND(false),
    PATH(false),
    WATER(true),
    TREE(true),
    ROCK(true),
    WALL(true),
}

object Noise {
    /** Hash deterministik ke 0..1. */
    fun hash(seed: Long, x: Int, y: Int): Float {
        var h = seed + x * 374761393L + y * 668265263L
        h = (h xor (h ushr 13)) * 1274126177L
        h = h xor (h ushr 16)
        return (h and 0xFFFF).toFloat() / 65535f
    }

    private fun smooth(t: Float) = t * t * (3f - 2f * t)

    fun value(seed: Long, x: Float, y: Float): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = smooth(x - x0)
        val fy = smooth(y - y0)
        val a = hash(seed, x0, y0)
        val b = hash(seed, x0 + 1, y0)
        val c = hash(seed, x0, y0 + 1)
        val d = hash(seed, x0 + 1, y0 + 1)
        val top = a + (b - a) * fx
        val bottom = c + (d - c) * fx
        return top + (bottom - top) * fy
    }

    fun fbm(seed: Long, x: Float, y: Float): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        for (i in 0 until 3) {
            sum += value(seed + i * 101L, x * freq, y * freq) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2f
        }
        return sum / norm
    }
}

/**
 * Dunia tak terbatas. Kota di sekitar (0,0) selalu sama,
 * di luar itu bentuknya ditentukan seed.
 */
class World(val seed: Long) {
    companion object {
        const val CHUNK = 16
        const val VILLAGE_X = 12
        const val VILLAGE_Y = 9
    }

    private val chunks = HashMap<Long, ByteArray>()
    private var lastKey = Long.MIN_VALUE
    private var lastChunk: ByteArray? = null

    private fun key(cx: Int, cy: Int) = (cx.toLong() shl 32) xor (cy.toLong() and 0xFFFFFFFFL)

    fun tile(x: Int, y: Int): Tile {
        val cx = Math.floorDiv(x, CHUNK)
        val cy = Math.floorDiv(y, CHUNK)
        val k = key(cx, cy)
        val data = if (k == lastKey && lastChunk != null) {
            lastChunk!!
        } else {
            val d = chunks.getOrPut(k) { generate(cx, cy) }
            lastKey = k
            lastChunk = d
            d
        }
        val lx = Math.floorMod(x, CHUNK)
        val ly = Math.floorMod(y, CHUNK)
        return Tile.values()[data[ly * CHUNK + lx].toInt()]
    }

    fun isSolid(x: Int, y: Int) = tile(x, y).solid

    /** Buang chunk yang jauh dari pusat supaya memori tidak membengkak. */
    fun evictFar(centerCx: Int, centerCy: Int, keep: Int) {
        if (chunks.size < 200) return
        val it = chunks.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            val cx = (e.key shr 32).toInt()
            val cy = e.key.toInt()
            if (kotlin.math.abs(cx - centerCx) > keep || kotlin.math.abs(cy - centerCy) > keep) it.remove()
        }
        lastKey = Long.MIN_VALUE
        lastChunk = null
    }

    private fun generate(cx: Int, cy: Int): ByteArray {
        val data = ByteArray(CHUNK * CHUNK)
        for (ly in 0 until CHUNK) {
            for (lx in 0 until CHUNK) {
                val t = generateTile(cx * CHUNK + lx, cy * CHUNK + ly)
                data[ly * CHUNK + lx] = t.ordinal.toByte()
            }
        }
        return data
    }

    private fun generateTile(x: Int, y: Int): Tile {
        val ax = kotlin.math.abs(x)
        val ay = kotlin.math.abs(y)

        if (ax <= VILLAGE_X && ay <= VILLAGE_Y) return villageTile(x, y)

        val inVillageZone = ax <= VILLAGE_X + 8 && ay <= VILLAGE_Y + 8
        val elevation = Noise.fbm(seed, x / 24f, y / 24f)
        val moisture = Noise.fbm(seed + 7777L, x / 40f + 100f, y / 40f + 100f)
        val r = Noise.hash(seed * 31L + 7L, x, y)

        if (elevation < 0.30f) return if (inVillageZone) Tile.GRASS else Tile.WATER
        if (elevation < 0.34f) return if (inVillageZone) Tile.GRASS else Tile.SAND

        return when {
            moisture < 0.35f -> if (r < 0.06f) Tile.ROCK else Tile.SAND
            moisture > 0.60f -> if (r < 0.25f) Tile.TREE else Tile.DARK_GRASS
            else -> when {
                r < 0.04f -> Tile.TREE
                r < 0.06f -> Tile.ROCK
                else -> Tile.GRASS
            }
        }
    }

    private fun villageTile(x: Int, y: Int): Tile {
        // Jalan silang di tengah.
        if (x in -1..1 || y in -1..1) return Tile.PATH
        // Empat rumah.
        val houseX = (x in -8..-5) || (x in 5..8)
        val houseY = (y in -6..-4) || (y in 4..6)
        if (houseX && houseY) return Tile.WALL
        // Pagar pohon di tepi kota, dengan celah di jalan.
        val edge = kotlin.math.abs(x) == VILLAGE_X || kotlin.math.abs(y) == VILLAGE_Y
        if (edge && Noise.hash(seed, x, y) < 0.55f) return Tile.TREE
        return Tile.GRASS
    }

    /** Titik muncul musuh untuk satu chunk. Kosong di dalam kota. */
    fun spawnPoints(cx: Int, cy: Int): List<Pair<Float, Float>> {
        if (cx in -1..0 && cy in -1..0) return emptyList()
        val h = Noise.hash(seed + 555L, cx, cy)
        val count = when {
            h < 0.35f -> 0
            h < 0.75f -> 1
            h < 0.95f -> 2
            else -> 3
        }
        val out = ArrayList<Pair<Float, Float>>()
        for (i in 0 until count) {
            for (attempt in 0 until 8) {
                val tx = cx * CHUNK + (Noise.hash(seed + 600L + i * 17L + attempt, cx, cy) * CHUNK).toInt().coerceIn(0, CHUNK - 1)
                val ty = cy * CHUNK + (Noise.hash(seed + 900L + i * 31L + attempt, cy, cx) * CHUNK).toInt().coerceIn(0, CHUNK - 1)
                if (!isSolid(tx, ty)) {
                    out.add(Pair(tx + 0.5f, ty + 0.5f))
                    break
                }
            }
        }
        return out
    }
}
