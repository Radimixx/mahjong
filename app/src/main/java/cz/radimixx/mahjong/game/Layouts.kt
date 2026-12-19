package cz.radimixx.mahjong.game

class Layout(val id: String, val name: String, val positions: List<Pos>) {
    val tileCount: Int get() = positions.size

    fun transposed(): List<Pos> = positions.map { Pos(it.y, it.x, it.z) }

    /** Pozice v požadované orientaci. */
    fun oriented(transposed: Boolean): List<Pos> = if (transposed) transposed() else positions

    /**
     * Rozhodne, zda layout otočit (prohodit osy), aby kameny byly na ploše
     * s daným poměrem stran (šířka / výška) co největší.
     */
    fun shouldTranspose(areaAspect: Float): Boolean {
        val normal = fitScore(positions, areaAspect)
        val swapped = fitScore(transposed(), areaAspect)
        return swapped > normal * 1.08f
    }

    companion object {
        const val TILE_ASPECT = 1.3f // výška / šířka kamene
        const val DEPTH_RATIO = 0.22f // posun vrstvy vůči půl-šířce

        /** Velikost půl-šířky kamene, pokud je plocha šířky [aspect] a výšky 1. */
        fun fitScore(pos: List<Pos>, aspect: Float): Float {
            val minX = pos.minOf { it.x }
            val maxX = pos.maxOf { it.x }
            val minY = pos.minOf { it.y }
            val maxY = pos.maxOf { it.y }
            val maxZ = pos.maxOf { it.z }
            val spanX = (maxX - minX + 2).toFloat()
            val spanY = (maxY - minY + 2).toFloat()
            val extra = DEPTH_RATIO * (maxZ + 1)
            val byW = aspect / (spanX + extra)
            val byH = 1f / (spanY * TILE_ASPECT + extra)
            return minOf(byW, byH)
        }
    }
}

private class LayoutBuilder {
    val list = ArrayList<Pos>()

    fun row(z: Int, y: Int, xStart: Int, count: Int) {
        for (i in 0 until count) list.add(Pos(xStart + 2 * i, y, z))
    }

    fun rect(z: Int, x0: Int, y0: Int, cols: Int, rows: Int) {
        for (r in 0 until rows) row(z, y0 + 2 * r, x0, cols)
    }

    fun tile(x: Int, y: Int, z: Int) {
        list.add(Pos(x, y, z))
    }
}

private fun layout(id: String, name: String, block: LayoutBuilder.() -> Unit): Layout {
    val b = LayoutBuilder()
    b.block()
    return Layout(id, name, b.list.toList())
}

object Layouts {

    val start = layout("start", "Malý čtverec") {
        rect(0, 0, 0, 6, 4)
        rect(1, 2, 2, 4, 2)
        rect(2, 4, 3, 2, 1)
    }

    val cross = layout("cross", "Kříž") {
        rect(0, 4, 0, 3, 7)
        rect(0, 0, 4, 2, 3)
        rect(0, 10, 4, 2, 3)
        rect(1, 4, 4, 3, 3)
    }

    val pyramid = layout("pyramid", "Pyramida") {
        rect(0, 0, 0, 8, 6)
        rect(1, 2, 2, 6, 4)
        rect(2, 4, 4, 4, 2)
        row(3, 5, 6, 2)
    }

    val butterfly = layout("butterfly", "Motýl") {
        rect(0, 0, 0, 4, 3)
        rect(0, 0, 8, 4, 3)
        rect(0, 8, 1, 1, 6)
        rect(0, 10, 0, 4, 3)
        rect(0, 10, 8, 4, 3)
        rect(1, 2, 1, 2, 2)
        rect(1, 12, 1, 2, 2)
        rect(1, 2, 9, 2, 2)
        rect(1, 12, 9, 2, 2)
        rect(1, 8, 3, 1, 4)
    }

    val dragon = layout("dragon", "Drak") {
        row(0, 0, 0, 8)
        row(0, 2, 12, 2)
        row(0, 4, 0, 8)
        row(0, 6, 0, 2)
        row(0, 8, 0, 8)
        row(0, 10, 12, 2)
        row(0, 12, 0, 8)
        for (y in listOf(0, 4, 8, 12)) {
            row(1, y, 2, 6)
            row(2, y, 4, 4)
        }
        row(3, 0, 6, 2)
    }

    val fortress = layout("fortress", "Hrad") {
        rect(0, 0, 0, 8, 6)
        rect(1, 0, 0, 2, 2)
        rect(1, 12, 0, 2, 2)
        rect(1, 0, 8, 2, 2)
        rect(1, 12, 8, 2, 2)
        tile(1, 1, 2)
        tile(13, 1, 2)
        tile(1, 9, 2)
        tile(13, 9, 2)
        rect(1, 4, 3, 4, 3)
        rect(2, 6, 4, 2, 2)
    }

    /** Klasická „želva“ – 144 kamenů. */
    val turtle = layout("turtle", "Želva") {
        row(0, 0, 2, 12)
        row(0, 2, 6, 8)
        row(0, 4, 4, 10)
        row(0, 6, 2, 12)
        row(0, 8, 2, 12)
        row(0, 10, 4, 10)
        row(0, 12, 6, 8)
        row(0, 14, 2, 12)
        tile(0, 7, 0)
        tile(26, 7, 0)
        tile(28, 7, 0)
        rect(1, 8, 2, 6, 6)
        rect(2, 10, 4, 4, 4)
        rect(3, 12, 6, 2, 2)
        tile(13, 7, 4)
    }

    val all: List<Layout> = listOf(start, cross, pyramid, butterfly, dragon, fortress, turtle)

    fun byId(id: String): Layout = all.first { it.id == id }
}
