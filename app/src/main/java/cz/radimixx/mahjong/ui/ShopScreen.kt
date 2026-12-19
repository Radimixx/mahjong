package cz.radimixx.mahjong.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.radimixx.mahjong.AppViewModel
import cz.radimixx.mahjong.Screen
import cz.radimixx.mahjong.billing.IapProduct
import cz.radimixx.mahjong.billing.ProductIds
import cz.radimixx.mahjong.data.CosmeticDef
import cz.radimixx.mahjong.data.Economy
import cz.radimixx.mahjong.data.PlayerState
import cz.radimixx.mahjong.ui.theme.Gold
import cz.radimixx.mahjong.ui.theme.PanelColor

@Composable
fun ShopScreen(vm: AppViewModel, player: PlayerState, purchaseInProgress: Boolean) {
    var pendingProduct by remember { mutableStateOf<IapProduct?>(null) }

    ScreenScaffold("Obchod", player, onBack = { vm.navigate(Screen.Menu) }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionTitle("Vylepšení") }
            item {
                val lvl = player.starterPackLevel
                ShopRow(
                    title = "Startovní balíček · stupeň $lvl/${Economy.MAX_UPGRADE}",
                    subtitle = "Na začátku levelu: ${Economy.freeHint(lvl)}× nápověda, ${Economy.freeShuffle(lvl)}× zamíchání" +
                        if (lvl < Economy.MAX_UPGRADE) " → další stupeň: ${Economy.freeHint(lvl + 1)}× / ${Economy.freeShuffle(lvl + 1)}×" else "",
                    price = if (lvl < Economy.MAX_UPGRADE) "🪙 ${Economy.starterPackPrices[lvl]}" else "MAX",
                    enabled = lvl < Economy.MAX_UPGRADE,
                    onClick = vm::buyStarterUpgrade,
                )
            }
            item {
                val lvl = player.comboLevel
                ShopRow(
                    title = "Combo multiplikátor · stupeň $lvl/${Economy.MAX_UPGRADE}",
                    subtitle = "Bonus mincí za combo: ×${"%.1f".format(1.0 + 0.5 * lvl)}" +
                        if (lvl < Economy.MAX_UPGRADE) " → ×${"%.1f".format(1.0 + 0.5 * (lvl + 1))}" else "",
                    price = if (lvl < Economy.MAX_UPGRADE) "🪙 ${Economy.comboPrices[lvl]}" else "MAX",
                    enabled = lvl < Economy.MAX_UPGRADE,
                    onClick = vm::buyComboUpgrade,
                )
            }

            item { SectionTitle("Vzhled kamenů") }
            items(Economy.skins) { def ->
                CosmeticRow(
                    def = def,
                    owned = def.id in player.ownedSkins,
                    selected = player.selectedSkin == def.id,
                    preview = { SkinPreview(def.id) },
                    onClick = { vm.buyOrSelectSkin(def.id) },
                )
            }

            item { SectionTitle("Pozadí stolu") }
            items(Economy.backgrounds) { def ->
                CosmeticRow(
                    def = def,
                    owned = def.id in player.ownedBackgrounds,
                    selected = player.selectedBackground == def.id,
                    preview = {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Backgrounds.preview(def.id))
                                .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(10.dp))
                        )
                    },
                    onClick = { vm.buyOrSelectBackground(def.id) },
                )
            }

            item { SectionTitle("Směnárna") }
            item {
                ShopRow(
                    title = "Vyměnit drahokamy",
                    subtitle = "${Economy.GEM_EXCHANGE_GEMS} 💎 → ${Economy.GEM_EXCHANGE_COINS} 🪙",
                    price = "💎 ${Economy.GEM_EXCHANGE_GEMS}",
                    enabled = true,
                    onClick = vm::exchangeGems,
                )
            }

            item {
                Column {
                    SectionTitle("Balíčky (testovací nákupy)")
                    if (vm.billing.isTestMode) {
                        Text(
                            "Google Play Billing zatím není napojený – nákupy proběhnou lokálně a nic se neplatí.",
                            color = Color(0xAAF3EEDF),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            items(vm.billing.products) { product ->
                val alreadyOwned = (product.id == ProductIds.NO_ADS && player.noAds) ||
                    (product.id == ProductIds.STARTER_PACK && player.starterBought)
                ShopRow(
                    title = product.title,
                    subtitle = product.description,
                    price = if (alreadyOwned) "Zakoupeno" else product.priceLabel,
                    enabled = !alreadyOwned && !purchaseInProgress,
                    onClick = { pendingProduct = product },
                )
            }
        }
    }

    val product = pendingProduct
    if (product != null) {
        AlertDialog(
            onDismissRequest = { pendingProduct = null },
            title = { Text("Testovací nákup") },
            text = { Text("${product.title} (${product.priceLabel})\n\nTestovací režim – žádné peníze nebudou strženy.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingProduct = null
                    vm.purchase(product.id)
                }) { Text("Koupit") }
            },
            dismissButton = {
                TextButton(onClick = { pendingProduct = null }) { Text("Zrušit") }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        color = Gold,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun ShopRow(title: String, subtitle: String, price: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PanelColor)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color(0xFFF3EEDF), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color(0xAAF3EEDF), fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        PriceButton(price, enabled, onClick)
    }
}

@Composable
private fun PriceButton(price: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1D00)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.widthIn(min = 88.dp),
    ) {
        Text(price, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun CosmeticRow(
    def: CosmeticDef,
    owned: Boolean,
    selected: Boolean,
    preview: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PanelColor)
            .border(if (selected) 2.dp else 0.dp, if (selected) Gold else Color.Transparent, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        preview()
        Spacer(Modifier.width(12.dp))
        Text(def.name, color = Color(0xFFF3EEDF), fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        val label = when {
            selected -> "Vybráno"
            owned -> "Použít"
            def.gemPrice > 0 -> "💎 ${def.gemPrice}"
            else -> "🪙 ${def.coinPrice}"
        }
        PriceButton(label, enabled = !selected, onClick = onClick)
    }
}

/** Malý náhled kamene ve vybraném skinu. */
@Composable
private fun SkinPreview(skinId: String) {
    val skin = TileSkins.byId(skinId)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (face in listOf(4, 31, 22)) {
            MiniTile(skin, face)
        }
    }
}

@Composable
private fun MiniTile(skin: TileSkin, face: Int) {
    val measurer = rememberTextMeasurer()
    val glyphs = remember(measurer) { GlyphCache(measurer) }
    Canvas(
        modifier = Modifier
            .width(32.dp)
            .height(44.dp)
    ) {
        val depth = size.width * 0.1f
        val r = Rect(0f, 0f, size.width - depth * 1.6f, size.height - depth * 1.6f)
        drawTile(r, depth, face, skin, glyphs, 0f, null, 0f)
    }
}
