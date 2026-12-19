package cz.radimixx.mahjong

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.radimixx.mahjong.audio.Sfx
import cz.radimixx.mahjong.audio.SoundManager
import cz.radimixx.mahjong.billing.AdManager
import cz.radimixx.mahjong.billing.BillingManager
import cz.radimixx.mahjong.billing.FakeBillingManager
import cz.radimixx.mahjong.billing.ProductIds
import cz.radimixx.mahjong.billing.PurchaseResult
import cz.radimixx.mahjong.data.Economy
import cz.radimixx.mahjong.data.PlayerRepository
import cz.radimixx.mahjong.data.PlayerState
import cz.radimixx.mahjong.game.GameSession
import cz.radimixx.mahjong.game.Levels
import cz.radimixx.mahjong.game.Pos
import cz.radimixx.mahjong.game.ShuffleOutcome
import cz.radimixx.mahjong.game.Solver
import cz.radimixx.mahjong.game.TapResult
import cz.radimixx.mahjong.game.TileFaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

sealed interface Screen {
    data object Menu : Screen
    data object LevelSelect : Screen
    data object Shop : Screen
    data object Settings : Screen
    data object Game : Screen
}

sealed interface GameDialog {
    data class Win(
        val levelIndex: Int,
        val score: Int,
        val reward: Int,
        val comboCoins: Int,
        val timeMs: Long,
        val newBest: Boolean,
        val hasNext: Boolean,
    ) : GameDialog
    data object NoMoves : GameDialog
    data object TimeUp : GameDialog
    data object Pause : GameDialog
}

enum class AdReward { SHUFFLE, EXTRA_TIME }

sealed interface GameEvent {
    data class Matched(val a: Int, val b: Int) : GameEvent
    data class Blocked(val index: Int) : GameEvent
    data object Selected : GameEvent
    data object Shuffled : GameEvent
    data object Won : GameEvent
    data object NoMoves : GameEvent
}

/** Data desky – mění se jen při změně kamenů (ne při tiknutí hodin). */
data class BoardUi(
    val version: Int,
    val positions: List<Pos>,
    val faces: List<Int>,
    val removed: List<Boolean>,
    val free: List<Boolean>,
    val selected: Int,
    val remaining: Int,
    val availableMoves: Int,
)

data class GameUi(
    val levelIndex: Int,
    val title: String,
    val board: BoardUi,
    val score: Int,
    val coinsEarned: Int,
    val combo: Int,
    val comboProgress: Float,
    val timeLeftMs: Long,
    val hasTimer: Boolean,
    val elapsedMs: Long,
    val freeUndo: Int,
    val freeHint: Int,
    val freeShuffle: Int,
    val canUndo: Boolean,
    val hint: Pair<Int, Int>?,
    val hintToken: Int,
    val dialog: GameDialog?,
    val adInProgress: Boolean,
    val busy: Boolean,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = PlayerRepository(app)
    val billing: BillingManager = FakeBillingManager()
    private val ads = AdManager()
    private val sound = SoundManager(app)

    private val _player = MutableStateFlow(PlayerState())
    val player: StateFlow<PlayerState> = _player.asStateFlow()

    private val _screen = MutableStateFlow<Screen>(Screen.Menu)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _game = MutableStateFlow<GameUi?>(null)
    val game: StateFlow<GameUi?> = _game.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _purchaseInProgress = MutableStateFlow(false)
    val purchaseInProgress: StateFlow<Boolean> = _purchaseInProgress.asStateFlow()

    private var session: GameSession? = null
    private var dialog: GameDialog? = null
    private var hint: Pair<Int, Int>? = null
    private var hintToken = 0
    private var adInProgress = false
    private var busy = false
    private var inBackground = false
    private var cachedBoard: BoardUi? = null
    private val random = Random.Default

    init {
        viewModelScope.launch {
            val loaded = repo.load()
            _player.value = loaded.copy(loaded = true)
            sound.enabled = loaded.soundOn
            billing.connect()
            _player.drop(1).collect { repo.save(it) }
        }
        startTicker()
    }

    // ---------------------------------------------------------------- navigace

    fun navigate(to: Screen) {
        if (to != Screen.Game && _screen.value == Screen.Game) saveSession()
        _screen.value = to
    }

    fun onBack() {
        when (_screen.value) {
            Screen.Game -> {
                if (dialog == null) pauseGame() else if (dialog == GameDialog.Pause) resumeGame()
            }
            Screen.Menu -> Unit
            else -> navigate(Screen.Menu)
        }
    }

    fun onAppBackground() {
        inBackground = true
        if (_screen.value == Screen.Game && session != null && dialog == null) {
            dialog = GameDialog.Pause
            publish()
        }
        saveSession()
    }

    fun onAppForeground() {
        inBackground = false
    }

    // ---------------------------------------------------------------- hra

    fun hasSavedGame(): Boolean = _player.value.savedGame != null || session != null

    fun continueGame() {
        val s = session ?: _player.value.savedGame?.let { GameSession.decode(it) }
        if (s == null) {
            startLevel(_player.value.unlockedLevel.coerceAtMost(Levels.count - 1), 0.6f)
            return
        }
        session = s
        dialog = null
        hint = null
        cachedBoard = null
        _screen.value = Screen.Game
        publish()
        checkBoardState(announce = false)
    }

    fun startLevel(index: Int, areaAspect: Float) {
        val p = _player.value
        if (index > p.unlockedLevel) return
        val s = GameSession.newGame(
            levelIndex = index,
            areaAspect = areaAspect,
            comboLevel = p.comboLevel,
            freeUndo = Economy.freeUndo(p.starterPackLevel),
            freeHint = Economy.freeHint(p.starterPackLevel),
            freeShuffle = Economy.freeShuffle(p.starterPackLevel),
            random = random,
        )
        session = s
        dialog = null
        hint = null
        cachedBoard = null
        _screen.value = Screen.Game
        saveSession()
        publish()
    }

    fun restartLevel(areaAspect: Float) {
        val s = session ?: return
        startLevel(s.levelIndex, areaAspect)
    }

    fun nextLevel(areaAspect: Float) {
        val s = session ?: return
        val next = (s.levelIndex + 1).coerceAtMost(Levels.count - 1)
        startLevel(next, areaAspect)
    }

    fun quitToMenu() {
        val d = dialog
        if (d is GameDialog.Win) session = null
        dialog = null
        saveSession()
        _screen.value = Screen.Menu
    }

    fun pauseGame() {
        if (session == null || dialog != null) return
        dialog = GameDialog.Pause
        saveSession()
        publish()
    }

    fun resumeGame() {
        if (dialog == GameDialog.Pause) {
            dialog = null
            publish()
        }
    }

    private fun isPlayable(): Boolean = session != null && dialog == null && !adInProgress && !busy

    fun onTileTap(index: Int) {
        val s = session ?: return
        if (!isPlayable()) return
        when (val r = s.tap(index)) {
            is TapResult.Matched -> {
                hint = null
                sound.play(Sfx.MATCH)
                _events.tryEmit(GameEvent.Matched(r.a, r.b))
                checkBoardState(announce = true)
            }
            TapResult.Selected -> {
                sound.play(Sfx.TAP)
                _events.tryEmit(GameEvent.Selected)
            }
            TapResult.Deselected -> sound.play(Sfx.TAP)
            TapResult.Blocked -> {
                sound.play(Sfx.ERROR)
                _events.tryEmit(GameEvent.Blocked(index))
            }
            TapResult.Ignored -> Unit
        }
        saveSession()
        publish()
    }

    private fun checkBoardState(announce: Boolean) {
        val s = session ?: return
        if (s.isWon) {
            onWin(s)
            return
        }
        if (!s.hasMoves()) {
            dialog = GameDialog.NoMoves
            if (announce) {
                sound.play(Sfx.NO_MOVES)
                _events.tryEmit(GameEvent.NoMoves)
            }
        }
    }

    private fun onWin(s: GameSession) {
        val level = s.level
        val reward = Economy.levelReward(level, if (s.hasTimer) s.timeLeftMs else 0L)
        val total = reward + s.coinsEarned
        val prevBest = _player.value.bestScores[level.index] ?: 0
        val newBest = s.score > prevBest
        _player.update { p ->
            p.copy(
                coins = p.coins + total,
                unlockedLevel = maxOf(p.unlockedLevel, (level.index + 1).coerceAtMost(Levels.count - 1)),
                bestScores = if (newBest) p.bestScores + (level.index to s.score) else p.bestScores,
                savedGame = null,
            )
        }
        dialog = GameDialog.Win(
            levelIndex = level.index,
            score = s.score,
            reward = reward,
            comboCoins = s.coinsEarned,
            timeMs = s.elapsedMs,
            newBest = newBest,
            hasNext = level.index + 1 < Levels.count,
        )
        sound.play(Sfx.WIN)
        _events.tryEmit(GameEvent.Won)
    }

    /** Zaplatí mincemi; vrátí false a ohlásí, pokud nestačí. */
    private fun spendCoins(amount: Int): Boolean {
        if (_player.value.coins < amount) {
            _messages.tryEmit("Nemáš dost mincí (potřeba $amount)")
            sound.play(Sfx.ERROR)
            return false
        }
        _player.update { it.copy(coins = it.coins - amount) }
        return true
    }

    private fun canUsePowerUp(): Boolean {
        if (session == null || adInProgress || busy) return false
        val d = dialog
        return d == null || d == GameDialog.NoMoves
    }

    fun useUndo() {
        val s = session ?: return
        if (!canUsePowerUp()) return
        if (!s.canUndo) {
            _messages.tryEmit("Není co vrátit")
            return
        }
        if (s.freeUndo > 0) s.freeUndo-- else if (!spendCoins(Economy.UNDO_COST)) return
        s.undo()
        hint = null
        sound.play(Sfx.TAP)
        if (dialog == GameDialog.NoMoves && s.hasMoves()) dialog = null
        saveSession()
        publish()
    }

    fun useHint() {
        val s = session ?: return
        if (!canUsePowerUp() || dialog != null) return
        val pairs = s.availablePairs()
        if (pairs.isEmpty()) {
            checkBoardState(announce = true)
            publish()
            return
        }
        val useFree = s.freeHint > 0
        if (!useFree && _player.value.coins < Economy.HINT_COST) {
            spendCoins(Economy.HINT_COST)
            return
        }
        busy = true
        publish()
        val (geom, faces, present) = s.hintInput()
        val version = s.version
        viewModelScope.launch {
            val move = withContext(Dispatchers.Default) {
                val res = Solver(geom, faces).solve(present, 25_000)
                if (res is Solver.Result.Solved && res.moves.isNotEmpty()) res.moves.first() else null
            }
            busy = false
            val current = session
            if (current !== s) {
                publish()
                return@launch
            }
            val chosen = if (move != null && s.version == version) move else s.availablePairs().firstOrNull()
            if (chosen == null) {
                publish()
                return@launch
            }
            if (useFree) s.freeHint-- else if (!spendCoins(Economy.HINT_COST)) {
                publish()
                return@launch
            }
            s.clearSelection()
            hint = chosen[0] to chosen[1]
            hintToken++
            sound.play(Sfx.TAP)
            saveSession()
            publish()
        }
    }

    fun useShuffle(paid: Boolean = true) {
        val s = session ?: return
        if (!canUsePowerUp()) return
        if (paid) {
            if (s.freeShuffle > 0) s.freeShuffle-- else if (!spendCoins(Economy.SHUFFLE_COST)) return
        }
        doShuffle(s)
    }

    private fun doShuffle(s: GameSession) {
        val outcome = s.shuffle(random)
        hint = null
        sound.play(Sfx.SHUFFLE)
        _events.tryEmit(GameEvent.Shuffled)
        when (outcome) {
            ShuffleOutcome.SOLVABLE, ShuffleOutcome.MOVES_ONLY -> if (dialog == GameDialog.NoMoves) dialog = null
            ShuffleOutcome.NO_MOVES -> {
                // Geometrie bez možného páru (např. dva kameny na sobě) – Blesk je jistota.
                _messages.tryEmit("Zamíchání nepomohlo – použij Blesk")
                dialog = GameDialog.NoMoves
            }
        }
        saveSession()
        publish()
    }

    fun useAutoPair() {
        val s = session ?: return
        if (!canUsePowerUp()) return
        if (!spendCoins(Economy.AUTOPAIR_COST)) return
        val pair = s.autoPair(random)
        if (pair != null) {
            hint = null
            sound.play(Sfx.MATCH)
            _events.tryEmit(GameEvent.Matched(pair[0], pair[1]))
            dialog = null
            checkBoardState(announce = true)
        }
        saveSession()
        publish()
    }

    fun buyExtraTime() {
        val s = session ?: return
        if (dialog != GameDialog.TimeUp) return
        if (!spendCoins(Economy.EXTRA_TIME_COST)) return
        s.addTime(Economy.EXTRA_TIME_MS)
        dialog = null
        checkBoardState(announce = true)
        saveSession()
        publish()
    }

    fun watchAdFor(reward: AdReward) {
        val s = session ?: return
        if (adInProgress) return
        viewModelScope.launch {
            val granted = if (_player.value.noAds) {
                true
            } else {
                adInProgress = true
                publish()
                val ok = ads.showRewardedAd()
                adInProgress = false
                ok
            }
            if (!granted || session !== s) {
                publish()
                return@launch
            }
            when (reward) {
                AdReward.SHUFFLE -> {
                    dialog = null
                    doShuffle(s)
                    return@launch
                }
                AdReward.EXTRA_TIME -> {
                    s.addTime(Economy.EXTRA_TIME_MS)
                    dialog = null
                    checkBoardState(announce = true)
                }
            }
            saveSession()
            publish()
        }
    }

    private fun startTicker() {
        viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(100)
                val now = SystemClock.elapsedRealtime()
                val dt = now - last
                last = now
                val s = session ?: continue
                if (_screen.value != Screen.Game || dialog != null || adInProgress || inBackground) continue
                val timeUp = s.tick(dt)
                if (timeUp) {
                    dialog = GameDialog.TimeUp
                    sound.play(Sfx.NO_MOVES)
                    _events.tryEmit(GameEvent.NoMoves)
                    saveSession()
                }
                publish()
            }
        }
    }

    private fun saveSession() {
        val s = session
        val data = if (s == null || s.isWon || dialog is GameDialog.Win) null else s.encode()
        if (_player.value.savedGame != data) _player.update { it.copy(savedGame = data) }
    }

    private fun publish() {
        val s = session
        if (s == null) {
            _game.value = null
            return
        }
        val board = cachedBoard?.takeIf { it.version == s.version } ?: buildBoard(s).also { cachedBoard = it }
        _game.value = GameUi(
            levelIndex = s.levelIndex,
            title = s.level.title,
            board = board,
            score = s.score,
            coinsEarned = s.coinsEarned,
            combo = s.combo,
            comboProgress = s.comboProgress(),
            timeLeftMs = s.timeLeftMs,
            hasTimer = s.hasTimer,
            elapsedMs = s.elapsedMs,
            freeUndo = s.freeUndo,
            freeHint = s.freeHint,
            freeShuffle = s.freeShuffle,
            canUndo = s.canUndo,
            hint = hint,
            hintToken = hintToken,
            dialog = dialog,
            adInProgress = adInProgress,
            busy = busy,
        )
    }

    private fun buildBoard(s: GameSession): BoardUi {
        val free = s.freeFlags()
        val counts = HashMap<Int, Int>()
        for (i in free.indices) if (free[i]) {
            val g = TileFaces.group(s.faces[i])
            counts[g] = (counts[g] ?: 0) + 1
        }
        var moves = 0
        for (c in counts.values) moves += c * (c - 1) / 2
        return BoardUi(
            version = s.version,
            positions = s.positions,
            faces = s.faces.toList(),
            removed = s.removed.toList(),
            free = free.toList(),
            selected = s.selected,
            remaining = s.remaining,
            availableMoves = moves,
        )
    }

    // ---------------------------------------------------------------- denní odměna

    fun isDailyAvailable(p: PlayerState): Boolean = p.lastDailyEpochDay != LocalDate.now().toEpochDay()

    fun nextDailyStreak(p: PlayerState): Int {
        val today = LocalDate.now().toEpochDay()
        return if (p.lastDailyEpochDay == today - 1) p.dailyStreak + 1 else 1
    }

    fun claimDaily() {
        val p = _player.value
        if (!isDailyAvailable(p)) return
        val streak = nextDailyStreak(p)
        val (coins, gems) = Economy.dailyReward(streak)
        _player.update {
            it.copy(
                coins = it.coins + coins,
                gems = it.gems + gems,
                lastDailyEpochDay = LocalDate.now().toEpochDay(),
                dailyStreak = streak,
            )
        }
        sound.play(Sfx.WIN)
        _messages.tryEmit(if (gems > 0) "Denní odměna: +$coins mincí, +$gems drahokamů" else "Denní odměna: +$coins mincí")
    }

    // ---------------------------------------------------------------- obchod

    fun buyStarterUpgrade() {
        val p = _player.value
        if (p.starterPackLevel >= Economy.MAX_UPGRADE) return
        if (!spendCoins(Economy.starterPackPrices[p.starterPackLevel])) return
        _player.update { it.copy(starterPackLevel = it.starterPackLevel + 1) }
        sound.play(Sfx.MATCH)
    }

    fun buyComboUpgrade() {
        val p = _player.value
        if (p.comboLevel >= Economy.MAX_UPGRADE) return
        if (!spendCoins(Economy.comboPrices[p.comboLevel])) return
        _player.update { it.copy(comboLevel = it.comboLevel + 1) }
        sound.play(Sfx.MATCH)
    }

    private fun spendGems(amount: Int): Boolean {
        if (_player.value.gems < amount) {
            _messages.tryEmit("Nemáš dost drahokamů (potřeba $amount)")
            sound.play(Sfx.ERROR)
            return false
        }
        _player.update { it.copy(gems = it.gems - amount) }
        return true
    }

    fun buyOrSelectSkin(id: String) {
        val def = Economy.skins.firstOrNull { it.id == id } ?: return
        val p = _player.value
        if (id !in p.ownedSkins) {
            val paid = if (def.gemPrice > 0) spendGems(def.gemPrice) else spendCoins(def.coinPrice)
            if (!paid) return
            _player.update { it.copy(ownedSkins = it.ownedSkins + id) }
            sound.play(Sfx.MATCH)
        }
        _player.update { it.copy(selectedSkin = id) }
    }

    fun buyOrSelectBackground(id: String) {
        val def = Economy.backgrounds.firstOrNull { it.id == id } ?: return
        val p = _player.value
        if (id !in p.ownedBackgrounds) {
            val paid = if (def.gemPrice > 0) spendGems(def.gemPrice) else spendCoins(def.coinPrice)
            if (!paid) return
            _player.update { it.copy(ownedBackgrounds = it.ownedBackgrounds + id) }
            sound.play(Sfx.MATCH)
        }
        _player.update { it.copy(selectedBackground = id) }
    }

    fun exchangeGems() {
        if (!spendGems(Economy.GEM_EXCHANGE_GEMS)) return
        _player.update { it.copy(coins = it.coins + Economy.GEM_EXCHANGE_COINS) }
        sound.play(Sfx.MATCH)
    }

    fun purchase(productId: String) {
        if (_purchaseInProgress.value) return
        val p = _player.value
        if (productId == ProductIds.NO_ADS && p.noAds) return
        if (productId == ProductIds.STARTER_PACK && p.starterBought) return
        viewModelScope.launch {
            _purchaseInProgress.value = true
            val result = billing.purchase(productId)
            _purchaseInProgress.value = false
            when (result) {
                is PurchaseResult.Success -> {
                    grantProduct(result.productId)
                    sound.play(Sfx.WIN)
                    _messages.tryEmit("Nákup proběhl (testovací režim)")
                }
                PurchaseResult.Cancelled -> _messages.tryEmit("Nákup zrušen")
                is PurchaseResult.Error -> _messages.tryEmit("Chyba nákupu: ${result.message}")
            }
        }
    }

    private fun grantProduct(id: String) {
        _player.update { p ->
            when (id) {
                ProductIds.COINS_SMALL -> p.copy(coins = p.coins + 1000)
                ProductIds.COINS_BIG -> p.copy(coins = p.coins + 5000, gems = p.gems + 20)
                ProductIds.GEMS_PACK -> p.copy(gems = p.gems + 60)
                ProductIds.NO_ADS -> p.copy(noAds = true)
                ProductIds.STARTER_PACK -> p.copy(
                    coins = p.coins + 2000,
                    gems = p.gems + 30,
                    ownedSkins = p.ownedSkins + "neon",
                    starterBought = true,
                )
                else -> p
            }
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            val owned = billing.restorePurchases()
            _player.update { p ->
                p.copy(
                    noAds = p.noAds || ProductIds.NO_ADS in owned,
                    starterBought = p.starterBought || ProductIds.STARTER_PACK in owned,
                )
            }
            _messages.tryEmit(if (owned.isEmpty()) "Žádné nákupy k obnovení" else "Nákupy obnoveny")
        }
    }

    // ---------------------------------------------------------------- nastavení

    fun setSound(on: Boolean) {
        sound.enabled = on
        _player.update { it.copy(soundOn = on) }
    }

    fun setHaptics(on: Boolean) = _player.update { it.copy(hapticsOn = on) }
    fun setHighlightFree(on: Boolean) = _player.update { it.copy(highlightFree = on) }
    fun setOneHanded(on: Boolean) = _player.update { it.copy(oneHanded = on) }

    fun resetProgress() {
        session = null
        dialog = null
        cachedBoard = null
        _game.value = null
        _player.value = PlayerState(loaded = true, soundOn = _player.value.soundOn)
        _messages.tryEmit("Postup byl smazán")
    }

    override fun onCleared() {
        saveSession()
        sound.release()
        super.onCleared()
    }
}
