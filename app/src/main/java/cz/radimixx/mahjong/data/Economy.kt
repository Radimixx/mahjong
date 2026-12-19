package cz.radimixx.mahjong.data

import cz.radimixx.mahjong.game.LevelDef

data class CosmeticDef(val id: String, val name: String, val coinPrice: Int, val gemPrice: Int)

object Economy {
    const val UNDO_COST = 40
    const val HINT_COST = 60
    const val SHUFFLE_COST = 150
    const val AUTOPAIR_COST = 250
    const val EXTRA_TIME_COST = 100
    const val EXTRA_TIME_MS = 60_000L

    const val GEM_EXCHANGE_GEMS = 10
    const val GEM_EXCHANGE_COINS = 500

    const val MAX_UPGRADE = 5

    /** Cena dalšího stupně (index = aktuální stupeň 0..4). */
    val starterPackPrices = listOf(300, 600, 1000, 1600, 2500)
    val comboPrices = listOf(400, 800, 1400, 2200, 3200)

    val skins = listOf(
        CosmeticDef("classic", "Klasické", 0, 0),
        CosmeticDef("minimal", "Minimalistické", 1200, 0),
        CosmeticDef("neon", "Tmavé neonové", 0, 40),
    )

    val backgrounds = listOf(
        CosmeticDef("felt", "Zelené sukno", 0, 0),
        CosmeticDef("wood", "Dřevěný stůl", 800, 0),
        CosmeticDef("navy", "Noční modř", 800, 0),
        CosmeticDef("amethyst", "Ametyst", 0, 25),
    )

    fun freeUndo(@Suppress("UNUSED_PARAMETER") starterLevel: Int): Int = 1
    fun freeHint(starterLevel: Int): Int = 1 + starterLevel
    fun freeShuffle(starterLevel: Int): Int = 1 + (starterLevel + 1) / 2

    fun levelReward(level: LevelDef, timeLeftMs: Long): Int {
        val base = 40 + 15 * level.index
        val timeBonus = if (timeLeftMs > 0) (timeLeftMs / 5_000L).toInt() else 0
        return base + timeBonus
    }

    /** Denní odměna podle série (1..7). Každý 7. den navíc drahokamy. */
    fun dailyReward(streak: Int): Pair<Int, Int> {
        val day = ((streak - 1) % 7) + 1
        val coins = 75 + 25 * day
        val gems = if (day == 7) 5 else 0
        return coins to gems
    }
}
