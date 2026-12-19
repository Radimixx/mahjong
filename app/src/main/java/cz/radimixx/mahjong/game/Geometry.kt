package cz.radimixx.mahjong.game

import kotlin.math.abs

/**
 * Pozice kamene v půl-jednotkách: kámen zabírá 2×2 buňky (x..x+1, y..y+1), z = vrstva.
 */
data class Pos(val x: Int, val y: Int, val z: Int)

/**
 * Předpočítané sousedství kamenů. Kámen je volný, pokud:
 *  - žádný přítomný kámen ve vyšší vrstvě ho nepřekrývá a zároveň
 *  - má volnou levou NEBO pravou stranu ve stejné vrstvě.
 */
class Geometry(val positions: List<Pos>) {
    val size: Int = positions.size
    val above: Array<IntArray>
    val below: Array<IntArray>
    val left: Array<IntArray>
    val right: Array<IntArray>

    init {
        val ab = Array(size) { ArrayList<Int>() }
        val be = Array(size) { ArrayList<Int>() }
        val le = Array(size) { ArrayList<Int>() }
        val ri = Array(size) { ArrayList<Int>() }
        for (i in 0 until size) {
            val p = positions[i]
            for (j in 0 until size) {
                if (i == j) continue
                val q = positions[j]
                val dx = q.x - p.x
                val dy = q.y - p.y
                if (q.z > p.z && abs(dx) < 2 && abs(dy) < 2) {
                    ab[i].add(j)
                    be[j].add(i)
                }
                if (q.z == p.z && abs(dy) < 2) {
                    if (dx == -2) le[i].add(j)
                    if (dx == 2) ri[i].add(j)
                }
            }
        }
        above = Array(size) { ab[it].toIntArray() }
        below = Array(size) { be[it].toIntArray() }
        left = Array(size) { le[it].toIntArray() }
        right = Array(size) { ri[it].toIntArray() }
    }

    fun isFree(i: Int, present: BooleanArray): Boolean {
        if (!present[i]) return false
        for (j in above[i]) if (present[j]) return false
        var leftFree = true
        for (j in left[i]) if (present[j]) { leftFree = false; break }
        if (leftFree) return true
        for (j in right[i]) if (present[j]) return false
        return true
    }

    fun freeIndices(present: BooleanArray): List<Int> {
        val out = ArrayList<Int>()
        for (i in 0 until size) if (isFree(i, present)) out.add(i)
        return out
    }

    /** Vrátí true, pokud se žádné dva kameny ve stejné vrstvě nepřekrývají. */
    fun isValid(): Boolean {
        for (i in 0 until size) for (j in i + 1 until size) {
            val p = positions[i]
            val q = positions[j]
            if (p.z == q.z && abs(p.x - q.x) < 2 && abs(p.y - q.y) < 2) return false
        }
        return true
    }
}
