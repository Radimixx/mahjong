package cz.radimixx.mahjong.game

import kotlin.random.Random

/**
 * Generátor se zárukou řešitelnosti.
 *
 * Princip: na plné desce opakovaně vybíráme dvojici kamenů, které jsou v danou chvíli
 * volné, a „odebereme“ je. Vznikne pořadí odebírání, které je platným řešením.
 * Teprve potom každé dvojici přiřadíme stejný symbol. Hráč tak vždy začíná
 * v pozici, pro kterou existuje alespoň jedno kompletní řešení.
 */
object BoardGenerator {

    fun removalOrder(geom: Geometry, random: Random, attempts: Int = 400): List<IntArray>? {
        val n = geom.size
        if (n % 2 != 0) return null
        if (n == 0) return emptyList()
        repeat(attempts) {
            val r = tryOnce(geom, random)
            if (r != null) return r
        }
        return null
    }

    private fun tryOnce(geom: Geometry, random: Random): List<IntArray>? {
        val n = geom.size
        val present = BooleanArray(n) { true }
        var remaining = n
        val order = ArrayList<IntArray>(n / 2)
        val free = ArrayList<Int>()
        while (remaining > 0) {
            free.clear()
            for (i in 0 until n) if (geom.isFree(i, present)) free.add(i)
            if (free.size < 2) return null
            val a = pickWeighted(free, present, geom, random)
            free.remove(a)
            val b = pickWeighted(free, present, geom, random)
            present[a] = false
            present[b] = false
            remaining -= 2
            order.add(intArrayOf(a, b))
        }
        return order
    }

    /** Preferuje vyšší kameny a kameny, které něco zakrývají – snižuje šanci na slepou uličku. */
    private fun pickWeighted(free: List<Int>, present: BooleanArray, geom: Geometry, random: Random): Int {
        val weights = DoubleArray(free.size)
        var total = 0.0
        for ((k, i) in free.withIndex()) {
            var covered = 0
            for (j in geom.below[i]) if (present[j]) covered++
            var sideBlocked = 0
            for (j in geom.left[i]) if (present[j]) sideBlocked++
            for (j in geom.right[i]) if (present[j]) sideBlocked++
            val w = 1.0 + geom.positions[i].z * 2.5 + covered * 1.5 + sideBlocked * 0.5
            weights[k] = w
            total += w
        }
        var r = random.nextDouble() * total
        for (k in free.indices) {
            r -= weights[k]
            if (r <= 0.0) return free[k]
        }
        return free.last()
    }

    /** Nová deska: vrátí pole symbolů (face) pro každou pozici, nebo null. */
    fun generateFaces(positions: List<Pos>, groupCount: Int, random: Random): IntArray? {
        val geom = Geometry(positions)
        val order = removalOrder(geom, random) ?: return null
        val count = groupCount.coerceIn(1, TileFaces.GROUP_COUNT)
        val groups = (0 until TileFaces.GROUP_COUNT).shuffled(random).take(count)
        val pairGroups = List(order.size) { groups[it % count] }.shuffled(random)
        val faces = IntArray(positions.size)
        for ((k, pair) in order.withIndex()) {
            val options = TileFaces.facesOfGroup(pairGroups[k])
            faces[pair[0]] = options[random.nextInt(options.size)]
            faces[pair[1]] = options[random.nextInt(options.size)]
        }
        return faces
    }

    /**
     * Přeskupí existující symboly na daných (zbývajících) pozicích tak, aby deska
     * byla opět řešitelná. Vrací nové pořadí symbolů (indexy odpovídají [positions])
     * nebo null, pokud řešitelné rozložení pro tuto geometrii neexistuje.
     */
    fun reassignSolvable(positions: List<Pos>, faces: List<Int>, random: Random): IntArray? {
        val buckets = HashMap<Int, MutableList<Int>>()
        for (f in faces) buckets.getOrPut(TileFaces.group(f)) { ArrayList() }.add(f)
        val pairGroups = ArrayList<Int>()
        for ((g, list) in buckets) {
            if (list.size % 2 != 0) return null
            list.shuffle(random)
            repeat(list.size / 2) { pairGroups.add(g) }
        }
        pairGroups.shuffle(random)
        val geom = Geometry(positions)
        val order = removalOrder(geom, random, attempts = 200) ?: return null
        val out = IntArray(positions.size)
        for ((k, pair) in order.withIndex()) {
            val bucket = buckets.getValue(pairGroups[k])
            out[pair[0]] = bucket.removeAt(bucket.size - 1)
            out[pair[1]] = bucket.removeAt(bucket.size - 1)
        }
        return out
    }
}
