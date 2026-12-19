package cz.radimixx.mahjong.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "player")

class PlayerRepository(private val context: Context) {

    private object K {
        val COINS = intPreferencesKey("coins")
        val GEMS = intPreferencesKey("gems")
        val UNLOCKED = intPreferencesKey("unlocked")
        val BEST = stringPreferencesKey("best_scores")
        val STARTER = intPreferencesKey("starter_level")
        val COMBO = intPreferencesKey("combo_level")
        val SKINS = stringSetPreferencesKey("owned_skins")
        val BGS = stringSetPreferencesKey("owned_bgs")
        val SKIN = stringPreferencesKey("skin")
        val BG = stringPreferencesKey("bg")
        val SOUND = booleanPreferencesKey("sound")
        val HAPTICS = booleanPreferencesKey("haptics")
        val HIGHLIGHT = booleanPreferencesKey("highlight")
        val ONE_HAND = booleanPreferencesKey("one_hand")
        val NO_ADS = booleanPreferencesKey("no_ads")
        val STARTER_BOUGHT = booleanPreferencesKey("starter_bought")
        val DAILY_DAY = longPreferencesKey("daily_day")
        val DAILY_STREAK = intPreferencesKey("daily_streak")
        val SAVED = stringPreferencesKey("saved_game")
    }

    suspend fun load(): PlayerState {
        val p = try {
            context.dataStore.data.first()
        } catch (e: Exception) {
            return PlayerState()
        }
        val d = PlayerState()
        return PlayerState(
            coins = p[K.COINS] ?: d.coins,
            gems = p[K.GEMS] ?: d.gems,
            unlockedLevel = p[K.UNLOCKED] ?: d.unlockedLevel,
            bestScores = decodeScores(p[K.BEST]),
            starterPackLevel = p[K.STARTER] ?: d.starterPackLevel,
            comboLevel = p[K.COMBO] ?: d.comboLevel,
            ownedSkins = p[K.SKINS] ?: d.ownedSkins,
            ownedBackgrounds = p[K.BGS] ?: d.ownedBackgrounds,
            selectedSkin = p[K.SKIN] ?: d.selectedSkin,
            selectedBackground = p[K.BG] ?: d.selectedBackground,
            soundOn = p[K.SOUND] ?: d.soundOn,
            hapticsOn = p[K.HAPTICS] ?: d.hapticsOn,
            highlightFree = p[K.HIGHLIGHT] ?: d.highlightFree,
            oneHanded = p[K.ONE_HAND] ?: d.oneHanded,
            noAds = p[K.NO_ADS] ?: d.noAds,
            starterBought = p[K.STARTER_BOUGHT] ?: d.starterBought,
            lastDailyEpochDay = p[K.DAILY_DAY] ?: d.lastDailyEpochDay,
            dailyStreak = p[K.DAILY_STREAK] ?: d.dailyStreak,
            savedGame = p[K.SAVED],
        )
    }

    suspend fun save(s: PlayerState) {
        try {
            context.dataStore.edit { p ->
                p[K.COINS] = s.coins
                p[K.GEMS] = s.gems
                p[K.UNLOCKED] = s.unlockedLevel
                p[K.BEST] = encodeScores(s.bestScores)
                p[K.STARTER] = s.starterPackLevel
                p[K.COMBO] = s.comboLevel
                p[K.SKINS] = s.ownedSkins
                p[K.BGS] = s.ownedBackgrounds
                p[K.SKIN] = s.selectedSkin
                p[K.BG] = s.selectedBackground
                p[K.SOUND] = s.soundOn
                p[K.HAPTICS] = s.hapticsOn
                p[K.HIGHLIGHT] = s.highlightFree
                p[K.ONE_HAND] = s.oneHanded
                p[K.NO_ADS] = s.noAds
                p[K.STARTER_BOUGHT] = s.starterBought
                p[K.DAILY_DAY] = s.lastDailyEpochDay
                p[K.DAILY_STREAK] = s.dailyStreak
                val saved = s.savedGame
                if (saved == null) p.remove(K.SAVED) else p[K.SAVED] = saved
            }
        } catch (e: Exception) {
            // Ukládání je best-effort; při chybě se zkusí znovu při další změně.
        }
    }

    private fun encodeScores(m: Map<Int, Int>): String = m.entries.joinToString(",") { "${it.key}:${it.value}" }

    private fun decodeScores(s: String?): Map<Int, Int> {
        if (s.isNullOrBlank()) return emptyMap()
        val out = HashMap<Int, Int>()
        for (part in s.split(',')) {
            val kv = part.split(':')
            if (kv.size == 2) {
                val k = kv[0].toIntOrNull()
                val v = kv[1].toIntOrNull()
                if (k != null && v != null) out[k] = v
            }
        }
        return out
    }
}
