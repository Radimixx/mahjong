package cz.radimixx.mahjong.data

data class PlayerState(
    val loaded: Boolean = false,
    val coins: Int = 300,
    val gems: Int = 10,
    /** Nejvyšší odemčený level (index). */
    val unlockedLevel: Int = 0,
    val bestScores: Map<Int, Int> = emptyMap(),
    val starterPackLevel: Int = 0,
    val comboLevel: Int = 0,
    val ownedSkins: Set<String> = setOf("classic"),
    val ownedBackgrounds: Set<String> = setOf("felt"),
    val selectedSkin: String = "classic",
    val selectedBackground: String = "felt",
    val soundOn: Boolean = true,
    val hapticsOn: Boolean = true,
    val highlightFree: Boolean = true,
    val oneHanded: Boolean = false,
    val noAds: Boolean = false,
    val starterBought: Boolean = false,
    val lastDailyEpochDay: Long = -1L,
    val dailyStreak: Int = 0,
    val savedGame: String? = null,
)
