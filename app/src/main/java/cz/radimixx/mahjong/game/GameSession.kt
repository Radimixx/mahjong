package cz.radimixx.mahjong.game

import kotlin.random.Random

sealed interface TapResult {
    data object Ignored : TapResult
    data object Blocked : TapResult
    data object Selected : TapResult
    data object Deselected : TapResult
    data class Matched(val a: Int, val b: Int) : TapResult
}

enum class ShuffleOutcome { SOLVABLE, MOVES_ONLY, NO_MOVES }

/**
 * Kompletní stav jedné partie – čistý Kotlin bez Androidu.
 * Čas se počítá herními milisekundami (elapsedMs), aby pauza nerozbila combo ani limit.
 */
class GameSession private constructor(
    val levelIndex: Int,
    val transposed: Boolean,
    val positions: List<Pos>,
    val faces: IntArray,
    val removed: BooleanArray,
    val comboLevel: Int,
) {
    private class Move(
        val a: Int,
        val b: Int,
        val coins: Int,
        val points: Int,
        val comboBefore: Int,
        val lastMatchBefore: Long,
    )

    val geometry = Geometry(positions)
    val level: LevelDef get() = Levels.get(levelIndex)
    private val history = ArrayList<Move>()

    var selected: Int = -1; private set
    var score: Int = 0; private set
    var coinsEarned: Int = 0; private set
    var combo: Int = 0; private set
    var lastMatchAt: Long = 0L; private set
    var elapsedMs: Long = 0L; private set
    /** -1 = bez časového limitu. */
    var timeLeftMs: Long = -1L; private set
    var freeUndo: Int = 0
    var freeHint: Int = 0
    var freeShuffle: Int = 0
    /** Zvyšuje se při každé změně desky (pro levné překreslování UI). */
    var version: Int = 0; private set

    val hasTimer: Boolean get() = level.timeLimitSec != null
    val canUndo: Boolean get() = history.isNotEmpty()
    val remaining: Int get() = removed.count { !it }
    val isWon: Boolean get() = removed.all { it }
    val totalTiles: Int get() = positions.size

    private fun present(): BooleanArray = BooleanArray(removed.size) { !removed[it] }

    fun isFree(i: Int): Boolean = !removed[i] && geometry.isFree(i, present())

    fun freeFlags(): BooleanArray {
        val p = present()
        return BooleanArray(positions.size) { geometry.isFree(it, p) }
    }

    /** Všechny aktuálně možné páry. */
    fun availablePairs(): List<IntArray> {
        val free = freeFlags()
        val byGroup = HashMap<Int, MutableList<Int>>()
        for (i in positions.indices) if (free[i]) byGroup.getOrPut(TileFaces.group(faces[i])) { ArrayList() }.add(i)
        val out = ArrayList<IntArray>()
        for ((_, list) in byGroup) {
            for (a in 0 until list.size) for (b in a + 1 until list.size) out.add(intArrayOf(list[a], list[b]))
        }
        return out
    }

    fun hasMoves(): Boolean {
        val free = freeFlags()
        val seen = HashSet<Int>()
        for (i in positions.indices) if (free[i]) {
            if (!seen.add(TileFaces.group(faces[i]))) return true
        }
        return false
    }

    fun tap(i: Int): TapResult {
        if (i !in positions.indices || removed[i]) return TapResult.Ignored
        if (!isFree(i)) return TapResult.Blocked
        val sel = selected
        if (sel == -1) {
            selected = i; version++
            return TapResult.Selected
        }
        if (sel == i) {
            selected = -1; version++
            return TapResult.Deselected
        }
        if (TileFaces.matches(faces[sel], faces[i])) {
            removePair(sel, i, scored = true)
            return TapResult.Matched(sel, i)
        }
        selected = i; version++
        return TapResult.Selected
    }

    private fun removePair(a: Int, b: Int, scored: Boolean) {
        if (scored) {
            val within = combo > 0 && elapsedMs - lastMatchAt <= COMBO_WINDOW_MS
            val newCombo = if (within) combo + 1 else 1
            val effective = minOf(newCombo, 12) - 1
            val coins = 1 + (effective * (1.0 + 0.5 * comboLevel)).toInt()
            val points = 10 * newCombo
            history.add(Move(a, b, coins, points, combo, lastMatchAt))
            combo = newCombo
            lastMatchAt = elapsedMs
            coinsEarned += coins
            score += points
        } else {
            history.add(Move(a, b, 0, 0, combo, lastMatchAt))
        }
        removed[a] = true
        removed[b] = true
        selected = -1
        version++
    }

    fun undo(): IntArray? {
        if (history.isEmpty()) return null
        val m = history.removeAt(history.size - 1)
        removed[m.a] = false
        removed[m.b] = false
        coinsEarned -= m.coins
        score -= m.points
        combo = m.comboBefore
        lastMatchAt = m.lastMatchBefore
        selected = -1
        version++
        return intArrayOf(m.a, m.b)
    }

    /** Kopie dat pro výpočet nápovědy na pozadí. */
    fun hintInput(): Triple<Geometry, IntArray, BooleanArray> = Triple(geometry, faces.copyOf(), present())

    /** Smaže výběr (např. po nápovědě). */
    fun clearSelection() {
        if (selected != -1) { selected = -1; version++ }
    }

    /**
     * Zamíchá zbývající kameny. Nejdřív zkusí řešitelné rozložení, potom aspoň
     * rozložení s dostupným tahem.
     */
    fun shuffle(random: Random): ShuffleOutcome {
        val idx = positions.indices.filter { !removed[it] }
        if (idx.size < 2) return ShuffleOutcome.NO_MOVES
        val subPositions = idx.map { positions[it] }
        val subFaces = idx.map { faces[it] }
        val solvable = BoardGenerator.reassignSolvable(subPositions, subFaces, random)
        selected = -1
        version++
        if (solvable != null) {
            for ((k, i) in idx.withIndex()) faces[i] = solvable[k]
            return ShuffleOutcome.SOLVABLE
        }
        val pool = subFaces.toMutableList()
        repeat(60) {
            pool.shuffle(random)
            for ((k, i) in idx.withIndex()) faces[i] = pool[k]
            if (hasMoves()) return ShuffleOutcome.MOVES_ONLY
        }
        return if (hasMoves()) ShuffleOutcome.MOVES_ONLY else ShuffleOutcome.NO_MOVES
    }

    /**
     * Blesk: odstraní pár. Přednostně volný pár doporučený solverem, jinak volný pár,
     * a pokud žádný není, odstraní libovolný volný kámen i s jeho partnerem (i zablokovaným).
     */
    fun autoPair(random: Random): IntArray? {
        if (isWon) return null
        val pairs = availablePairs()
        val chosen: IntArray? = if (pairs.isNotEmpty()) {
            val solved = Solver(geometry, faces).solve(present(), 6_000)
            if (solved is Solver.Result.Solved && solved.moves.isNotEmpty()) solved.moves.first() else pairs[random.nextInt(pairs.size)]
        } else {
            val free = positions.indices.filter { isFree(it) }
            val first = if (free.isNotEmpty()) free[random.nextInt(free.size)] else positions.indices.first { !removed[it] }
            val partner = positions.indices.firstOrNull { it != first && !removed[it] && TileFaces.matches(faces[it], faces[first]) }
            if (partner != null) intArrayOf(first, partner) else null
        }
        if (chosen != null) removePair(chosen[0], chosen[1], scored = false)
        return chosen
    }

    /** Posune herní čas. Vrací true právě ve chvíli, kdy vypršel limit. */
    fun tick(dtMs: Long): Boolean {
        if (dtMs <= 0) return false
        elapsedMs += dtMs
        if (combo > 0 && elapsedMs - lastMatchAt > COMBO_WINDOW_MS) combo = 0
        if (hasTimer && timeLeftMs > 0) {
            timeLeftMs = maxOf(0L, timeLeftMs - dtMs)
            if (timeLeftMs == 0L) return true
        }
        return false
    }

    fun addTime(ms: Long) {
        if (hasTimer) timeLeftMs = maxOf(0L, timeLeftMs) + ms
    }

    /** 0..1 – kolik zbývá z okna pro combo. */
    fun comboProgress(): Float {
        if (combo <= 0) return 0f
        val left = COMBO_WINDOW_MS - (elapsedMs - lastMatchAt)
        return (left.toFloat() / COMBO_WINDOW_MS).coerceIn(0f, 1f)
    }

    fun encode(): String {
        val sb = StringBuilder()
        sb.append("v1;").append(levelIndex).append(';')
            .append(if (transposed) 1 else 0).append(';')
            .append(comboLevel).append(';')
            .append(score).append(';').append(coinsEarned).append(';')
            .append(combo).append(';').append(lastMatchAt).append(';')
            .append(elapsedMs).append(';').append(timeLeftMs).append(';')
            .append(freeUndo).append(';').append(freeHint).append(';').append(freeShuffle).append(';')
            .append(faces.joinToString(",")).append(';')
            .append(removed.joinToString("") { if (it) "1" else "0" }).append(';')
            .append(history.joinToString("|") { "${it.a}.${it.b}.${it.coins}.${it.points}.${it.comboBefore}.${it.lastMatchBefore}" })
        return sb.toString()
    }

    companion object {
        const val COMBO_WINDOW_MS = 5_000L

        fun newGame(
            levelIndex: Int,
            areaAspect: Float,
            comboLevel: Int,
            freeUndo: Int,
            freeHint: Int,
            freeShuffle: Int,
            random: Random = Random.Default,
        ): GameSession {
            val level = Levels.get(levelIndex)
            val layout = level.layout
            val transposed = layout.shouldTranspose(areaAspect)
            val positions = layout.oriented(transposed)
            val faces = BoardGenerator.generateFaces(positions, level.groupCount, random)
                ?: error("Nepodařilo se vygenerovat desku pro ${layout.id}")
            val s = GameSession(level.index, transposed, positions, faces, BooleanArray(positions.size), comboLevel)
            s.freeUndo = freeUndo
            s.freeHint = freeHint
            s.freeShuffle = freeShuffle
            s.timeLeftMs = level.timeLimitSec?.let { it * 1000L } ?: -1L
            return s
        }

        fun decode(data: String): GameSession? = try {
            val p = data.split(';')
            require(p[0] == "v1")
            val levelIndex = p[1].toInt()
            val transposed = p[2] == "1"
            val comboLevel = p[3].toInt()
            val level = Levels.get(levelIndex)
            val positions = level.layout.oriented(transposed)
            val faces = p[13].split(',').map { it.toInt() }.toIntArray()
            val removedStr = p[14]
            require(faces.size == positions.size && removedStr.length == positions.size)
            val removed = BooleanArray(positions.size) { removedStr[it] == '1' }
            val s = GameSession(levelIndex, transposed, positions, faces, removed, comboLevel)
            s.score = p[4].toInt()
            s.coinsEarned = p[5].toInt()
            s.combo = p[6].toInt()
            s.lastMatchAt = p[7].toLong()
            s.elapsedMs = p[8].toLong()
            s.timeLeftMs = p[9].toLong()
            s.freeUndo = p[10].toInt()
            s.freeHint = p[11].toInt()
            s.freeShuffle = p[12].toInt()
            if (p.size > 15 && p[15].isNotEmpty()) {
                for (item in p[15].split('|')) {
                    val v = item.split('.')
                    s.history.add(Move(v[0].toInt(), v[1].toInt(), v[2].toInt(), v[3].toInt(), v[4].toInt(), v[5].toLong()))
                }
            }
            if (s.isWon) null else s
        } catch (e: Exception) {
            null
        }
    }
}
