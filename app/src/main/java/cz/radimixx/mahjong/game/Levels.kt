package cz.radimixx.mahjong.game

/**
 * @param groupCount kolik různých druhů kamenů se v levelu použije (víc = těžší)
 * @param timeLimitSec časový limit, null = bez limitu
 */
data class LevelDef(
    val index: Int,
    val layoutId: String,
    val groupCount: Int,
    val timeLimitSec: Int?,
) {
    val layout: Layout get() = Layouts.byId(layoutId)
    val number: Int get() = index + 1
    val title: String get() = "Level $number · ${layout.name}"
}

object Levels {
    val all: List<LevelDef> = listOf(
        LevelDef(0, "start", 8, null),
        LevelDef(1, "cross", 10, null),
        LevelDef(2, "pyramid", 14, null),
        LevelDef(3, "butterfly", 16, null),
        LevelDef(4, "dragon", 18, 480),
        LevelDef(5, "fortress", 20, 480),
        LevelDef(6, "turtle", 24, 900),
        LevelDef(7, "cross", 14, 180),
        LevelDef(8, "pyramid", 20, 360),
        LevelDef(9, "butterfly", 24, 330),
        LevelDef(10, "dragon", 28, 420),
        LevelDef(11, "fortress", 30, 420),
        LevelDef(12, "turtle", 34, 780),
        LevelDef(13, "turtle", 36, 660),
    )

    val count: Int get() = all.size

    fun get(index: Int): LevelDef = all[index.coerceIn(0, all.size - 1)]
}
