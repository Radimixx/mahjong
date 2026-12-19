package cz.radimixx.mahjong.game

/**
 * DFS solver s pamětí neúspěšných stavů a limitem uzlů.
 * Používá se pro chytrou nápovědu (navrhne tah, po kterém je deska stále řešitelná).
 */
class Solver(private val geom: Geometry, faces: IntArray) {

    sealed interface Result {
        data class Solved(val moves: List<IntArray>) : Result
        data object Unsolvable : Result
        data object Unknown : Result
    }

    private val groups = IntArray(faces.size) { TileFaces.group(faces[it]) }
    private val failed = HashSet<String>()
    private var nodes = 0
    private var budget = 0
    private var exhausted = false

    fun solve(present: BooleanArray, nodeBudget: Int = 40_000): Result {
        failed.clear()
        nodes = 0
        budget = nodeBudget
        exhausted = false
        val state = present.copyOf()
        val path = ArrayList<IntArray>()
        val ok = dfs(state, path)
        return when {
            ok -> Result.Solved(path.toList())
            exhausted -> Result.Unknown
            else -> Result.Unsolvable
        }
    }

    private fun key(state: BooleanArray): String {
        val longs = LongArray((state.size + 63) / 64)
        for (i in state.indices) if (state[i]) longs[i / 64] = longs[i / 64] or (1L shl (i % 64))
        return longs.joinToString(",")
    }

    private fun dfs(state: BooleanArray, path: MutableList<IntArray>): Boolean {
        var anyLeft = false
        for (b in state) if (b) { anyLeft = true; break }
        if (!anyLeft) return true
        if (++nodes > budget) { exhausted = true; return false }
        val k = key(state)
        if (k in failed) return false

        val freeByGroup = HashMap<Int, MutableList<Int>>()
        val totalByGroup = HashMap<Int, Int>()
        for (i in state.indices) {
            if (!state[i]) continue
            val g = groups[i]
            totalByGroup[g] = (totalByGroup[g] ?: 0) + 1
            if (geom.isFree(i, state)) freeByGroup.getOrPut(g) { ArrayList() }.add(i)
        }

        // Bezpečný tah: všechny zbývající kameny skupiny jsou volné a je jich sudý počet.
        for ((g, list) in freeByGroup) {
            if (list.size >= 2 && list.size == totalByGroup[g] && list.size % 2 == 0) {
                val removedNow = ArrayList<IntArray>()
                var idx = 0
                while (idx + 1 < list.size) {
                    val a = list[idx]; val b = list[idx + 1]
                    state[a] = false; state[b] = false
                    removedNow.add(intArrayOf(a, b))
                    path.add(intArrayOf(a, b))
                    idx += 2
                }
                if (dfs(state, path)) return true
                for (m in removedNow) {
                    state[m[0]] = true; state[m[1]] = true
                    path.removeAt(path.size - 1)
                }
                if (!exhausted) failed.add(k)
                return false
            }
        }

        val moves = ArrayList<IntArray>()
        for ((_, list) in freeByGroup) {
            if (list.size < 2) continue
            for (a in 0 until list.size) for (b in a + 1 until list.size) moves.add(intArrayOf(list[a], list[b]))
        }
        moves.sortByDescending { m -> weight(m[0], state) + weight(m[1], state) }

        for (m in moves) {
            state[m[0]] = false; state[m[1]] = false
            path.add(m)
            if (dfs(state, path)) return true
            path.removeAt(path.size - 1)
            state[m[0]] = true; state[m[1]] = true
            if (exhausted) return false
        }
        failed.add(k)
        return false
    }

    private fun weight(i: Int, state: BooleanArray): Int {
        var w = geom.positions[i].z * 4
        for (j in geom.below[i]) if (state[j]) w += 2
        for (j in geom.left[i]) if (state[j]) w += 1
        for (j in geom.right[i]) if (state[j]) w += 1
        return w
    }
}
