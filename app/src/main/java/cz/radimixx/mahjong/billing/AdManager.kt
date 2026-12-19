package cz.radimixx.mahjong.billing

import kotlinx.coroutines.delay

/**
 * Placeholder pro AdMob rewarded reklamy. Pro ostrou verzi nahraď tělo
 * showRewardedAd() voláním RewardedAd.load(...) a show(...) z Google Mobile Ads SDK.
 */
class AdManager {
    val isTestMode: Boolean = true

    /** Simuluje přehrání reklamy; vrací true, pokud hráč dostal odměnu. */
    suspend fun showRewardedAd(): Boolean {
        delay(1800)
        return true
    }
}
