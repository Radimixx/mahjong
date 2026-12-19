package cz.radimixx.mahjong.billing

import kotlinx.coroutines.delay

data class IapProduct(
    val id: String,
    val title: String,
    val description: String,
    val priceLabel: String,
    val consumable: Boolean,
)

sealed interface PurchaseResult {
    data class Success(val productId: String, val purchaseToken: String) : PurchaseResult
    data object Cancelled : PurchaseResult
    data class Error(val message: String) : PurchaseResult
}

/**
 * Rozhraní pro nákupy. Pro Google Play Billing stačí napsat třídu
 * `PlayBillingManager : BillingManager` (BillingClient, queryProductDetails,
 * launchBillingFlow, acknowledge/consume) a vyměnit ji v AppViewModel.
 */
interface BillingManager {
    val isTestMode: Boolean
    val products: List<IapProduct>
    suspend fun connect(): Boolean
    suspend fun purchase(productId: String): PurchaseResult
    /** Vrátí ID dříve zakoupených nespotřebních produktů. */
    suspend fun restorePurchases(): List<String>
}

object ProductIds {
    const val COINS_SMALL = "coins_1000"
    const val COINS_BIG = "coins_5000"
    const val GEMS_PACK = "gems_60"
    const val NO_ADS = "no_ads"
    const val STARTER_PACK = "starter_pack"
}

/** Lokální testovací implementace – nákup vždy projde, nic se neplatí. */
class FakeBillingManager : BillingManager {
    override val isTestMode: Boolean = true

    private val owned = mutableSetOf<String>()

    override val products: List<IapProduct> = listOf(
        IapProduct(ProductIds.STARTER_PACK, "Startovní balíček", "2 000 mincí + 30 drahokamů + neonové kameny (jednorázově)", "49 Kč", consumable = false),
        IapProduct(ProductIds.COINS_SMALL, "Hrst mincí", "1 000 mincí", "29 Kč", consumable = true),
        IapProduct(ProductIds.COINS_BIG, "Truhla mincí", "5 000 mincí + 20 drahokamů", "99 Kč", consumable = true),
        IapProduct(ProductIds.GEMS_PACK, "Váček drahokamů", "60 drahokamů", "59 Kč", consumable = true),
        IapProduct(ProductIds.NO_ADS, "Bez reklam", "Záchranné odměny okamžitě, bez sledování reklam", "79 Kč", consumable = false),
    )

    override suspend fun connect(): Boolean = true

    override suspend fun purchase(productId: String): PurchaseResult {
        val product = products.firstOrNull { it.id == productId }
            ?: return PurchaseResult.Error("Neznámý produkt")
        delay(700)
        if (!product.consumable) {
            if (productId in owned) return PurchaseResult.Error("Už zakoupeno")
            owned.add(productId)
        }
        return PurchaseResult.Success(productId, "test-token-${System.currentTimeMillis()}")
    }

    override suspend fun restorePurchases(): List<String> {
        delay(400)
        return owned.toList()
    }
}
