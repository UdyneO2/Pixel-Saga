package com.udyneos.pixelsaga.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

enum class Tile(val solid: Boolean) {
    GRASS(false),
    DARK_GRASS(false),
    SAND(false),
    PATH(false),
    WATER(true),
    TREE(true),
    ROCK(true),
    WALL(true),
    SNOW(false),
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
 * di luar itu bentuknya ditentukan seed. Empat biome: padang, hutan, gurun, salju.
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
            if (abs(cx - centerCx) > keep || abs(cy - centerCy) > keep) it.remove()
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

    private fun inVillage(x: Int, y: Int) = abs(x) <= VILLAGE_X && abs(y) <= VILLAGE_Y

    /** Biome ditentukan oleh kelembapan dan suhu. Dekat kota selalu padang atau hutan. */
    fun biomeAt(x: Int, y: Int): Biome {
        if (inVillage(x, y)) return Biome.VILLAGE
        val near = (1f - hypot(x.toFloat(), y.toFloat()) / 60f).coerceIn(0f, 1f)
        val moisture = Noise.fbm(seed + 7777L, x / 40f + 100f, y / 40f + 100f).let { it * (1f - near) + 0.5f * near }
        val temp = Noise.fbm(seed + 3333L, x / 70f + 300f, y / 70f + 300f) + near * 0.4f
        return when {
            temp < 0.36f -> Biome.SNOW
            moisture < 0.35f -> Biome.DESERT
            moisture > 0.60f -> Biome.FOREST
            else -> Biome.PLAINS
        }
    }

    private fun generateTile(x: Int, y: Int): Tile {
        if (inVillage(x, y)) return villageTile(x, y)

        val inVillageZone = abs(x) <= VILLAGE_X + 8 && abs(y) <= VILLAGE_Y + 8
        val elevation = Noise.fbm(seed, x / 24f, y / 24f)
        val r = Noise.hash(seed * 31L + 7L, x, y)

        if (elevation < 0.30f) return if (inVillageZone) Tile.GRASS else Tile.WATER
        if (elevation < 0.34f) return if (inVillageZone) Tile.GRASS else Tile.SAND

        return when (biomeAt(x, y)) {
            Biome.DESERT -> if (r < 0.06f) Tile.ROCK else Tile.SAND
            Biome.FOREST -> if (r < 0.25f) Tile.TREE else Tile.DARK_GRASS
            Biome.SNOW -> when {
                r < 0.07f -> Tile.TREE
                r < 0.09f -> Tile.ROCK
                else -> Tile.SNOW
            }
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
        val edge = abs(x) == VILLAGE_X || abs(y) == VILLAGE_Y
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

    /**
     * Cari titik datar di biome tertentu, mulai dari (startX, startY) dan melebar ke luar.
     * Dipakai untuk menaruh boss. Hasilnya tetap untuk satu seed.
     */
    fun findBiomeSpot(biome: Biome, startX: Int, startY: Int): Pair<Float, Float> {
        var r = 0
        while (r <= 400) {
            val steps = if (r == 0) 1 else 16
            for (k in 0 until steps) {
                val a = k * 6.2831855f / steps
                val x = startX + (r * cos(a)).toInt()
                val y = startY + (r * sin(a)).toInt()
                if (biomeAt(x, y) != biome) continue
                var open = true
                loop@ for (dy in -2..2) for (dx in -2..2) {
                    if (isSolid(x + dx, y + dy)) { open = false; break@loop }
                }
                if (open) return Pair(x + 0.5f, y + 0.5f)
            }
            r += 5
        }
        return Pair(startX + 0.5f, startY + 0.5f)
    }
}
