package cz.radimixx.mahjong.game

/**
 * Kódování kamenů:
 *  0..8   kruhy 1–9
 *  9..17  bambusy 1–9
 *  18..26 znaky 1–9
 *  27..30 větry (V, J, Z, S)
 *  31..33 draci (červený, zelený, bílý)
 *  34..37 květiny  (libovolná květina páruje s libovolnou květinou)
 *  38..41 roční období (libovolné období páruje s libovolným obdobím)
 *
 * Párovací skupiny: 0..33 = stejný kámen, 34 = květiny, 35 = období.
 */
enum class Suit { DOTS, BAMBOO, CHARACTERS, WIND, DRAGON, FLOWER, SEASON }

object TileFaces {
    const val FACE_COUNT = 42
    const val GROUP_COUNT = 36

    fun group(face: Int): Int = when (face) {
        in 34..37 -> 34
        in 38..41 -> 35
        else -> face
    }

    fun facesOfGroup(group: Int): IntArray = when (group) {
        34 -> intArrayOf(34, 35, 36, 37)
        35 -> intArrayOf(38, 39, 40, 41)
        else -> intArrayOf(group)
    }

    fun matches(a: Int, b: Int): Boolean = group(a) == group(b)

    fun suit(face: Int): Suit = when (face) {
        in 0..8 -> Suit.DOTS
        in 9..17 -> Suit.BAMBOO
        in 18..26 -> Suit.CHARACTERS
        in 27..30 -> Suit.WIND
        in 31..33 -> Suit.DRAGON
        in 34..37 -> Suit.FLOWER
        else -> Suit.SEASON
    }

    /** Hodnota 1..9 pro barvy, jinak pořadí v rámci skupiny (0..3). */
    fun rank(face: Int): Int = when (suit(face)) {
        Suit.DOTS -> face + 1
        Suit.BAMBOO -> face - 9 + 1
        Suit.CHARACTERS -> face - 18 + 1
        Suit.WIND -> face - 27
        Suit.DRAGON -> face - 31
        Suit.FLOWER -> face - 34
        Suit.SEASON -> face - 38
    }
}
