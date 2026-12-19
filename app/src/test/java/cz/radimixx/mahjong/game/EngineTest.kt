package cz.radimixx.mahjong.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EngineTest {

    @Test
    fun layoutsAreValidAndEven() {
        for (l in Layouts.all) {
            assertTrue("${l.id} překrývá kameny", Geometry(l.positions).isValid())
            assertEquals("${l.id} má lichý počet", 0, l.tileCount % 2)
        }
        assertEquals(144, Layouts.turtle.tileCount)
    }

    @Test
    fun generatedBoardsAreNeverUnsolvable() {
        val rnd = Random(7)
        for (lv in Levels.all) {
            repeat(15) {
                for (tr in listOf(false, true)) {
                    val pos = lv.layout.oriented(tr)
                    val faces = BoardGenerator.generateFaces(pos, lv.groupCount, rnd)
                    assertNotNull(faces)
                    val res = Solver(Geometry(pos), faces!!).solve(BooleanArray(pos.size) { true }, 40_000)
                    assertNotEquals("Level ${lv.number} neřešitelný", Solver.Result.Unsolvable, res)
                }
            }
        }
    }

    @Test
    fun everyLevelCanBeWonWithHints() {
        val rnd = Random(11)
        for (lv in Levels.all) {
            val s = GameSession.newGame(lv.index, 0.6f, 1, 1, 1, 1, rnd)
            var guard = 0
            while (!s.isWon && guard++ < 400) {
                val (geom, f, p) = s.hintInput()
                val res = Solver(geom, f).solve(p, 40_000)
                val mv = if (res is Solver.Result.Solved) res.moves.first() else s.availablePairs().firstOrNull()
                if (mv == null) {
                    if (s.shuffle(rnd) == ShuffleOutcome.NO_MOVES) s.autoPair(rnd)
                    continue
                }
                s.tap(mv[0])
                assertTrue(s.tap(mv[1]) is TapResult.Matched)
            }
            assertTrue("Level ${lv.number} nedohrán", s.isWon)
        }
    }

    @Test
    fun saveRoundTripAndUndo() {
        val rnd = Random(3)
        val s = GameSession.newGame(6, 1.5f, 2, 1, 3, 2, rnd)
        repeat(5) {
            val pair = s.availablePairs().first()
            s.tap(pair[0]); s.tap(pair[1])
            s.tick(1200)
        }
        val restored = GameSession.decode(s.encode())
        assertNotNull(restored)
        assertEquals(s.encode(), restored!!.encode())
        val before = s.remaining
        assertNotNull(s.undo())
        assertEquals(before + 2, s.remaining)
    }

    @Test
    fun deadEndsAreAlwaysRescued() {
        val rnd = Random(5)
        repeat(40) {
            val s = GameSession.newGame(13, 0.6f, 0, 1, 1, 1, rnd)
            while (!s.isWon) {
                val pairs = s.availablePairs()
                if (pairs.isEmpty()) {
                    if (s.shuffle(rnd) == ShuffleOutcome.NO_MOVES) assertNotNull(s.autoPair(rnd))
                    continue
                }
                val m = pairs[rnd.nextInt(pairs.size)]
                s.tap(m[0]); s.tap(m[1])
            }
        }
    }
}
