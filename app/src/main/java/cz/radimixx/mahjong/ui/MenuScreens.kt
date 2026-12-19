package cz.radimixx.mahjong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.radimixx.mahjong.AppViewModel
import cz.radimixx.mahjong.Screen
import cz.radimixx.mahjong.data.Economy
import cz.radimixx.mahjong.data.PlayerState
import cz.radimixx.mahjong.game.LevelDef
import cz.radimixx.mahjong.game.Levels
import cz.radimixx.mahjong.ui.theme.Gold
import cz.radimixx.mahjong.ui.theme.PanelColor

@Composable
fun ScreenScaffold(
    title: String,
    player: PlayerState,
    onBack: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Backgrounds.brush(player.selectedBackground))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                TextButton(onClick = onBack) { Text("← Zpět", color = Color(0xFFF3EEDF), fontSize = 16.sp) }
            }
            Text(
                title,
                color = Gold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            )
            CurrencyChip(player.coins, player.gems)
        }
        content()
    }
}

@Composable
fun MainMenuScreen(vm: AppViewModel, player: PlayerState, boardAspect: Float) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Backgrounds.brush(player.selectedBackground)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("🀄", fontSize = 64.sp)
            Text("Mahjong", fontSize = 42.sp, fontWeight = FontWeight.Bold, color = Gold)
            Text("Solitaire", fontSize = 22.sp, color = Color(0xFFF3EEDF))
            CurrencyChip(player.coins, player.gems)
            Spacer(Modifier.height(4.dp))

            if (vm.isDailyAvailable(player)) {
                val streak = vm.nextDailyStreak(player)
                val (coins, gems) = Economy.dailyReward(streak)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(PanelColor)
                        .border(1.dp, Gold, RoundedCornerShape(18.dp))
                        .clickable(onClick = vm::claimDaily)
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("🎁 Denní odměna – den $streak", color = Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        if (gems > 0) "+$coins 🪙  +$gems 💎 · klepni pro vyzvednutí" else "+$coins 🪙 · klepni pro vyzvednutí",
                        color = Color(0xFFF3EEDF),
                        fontSize = 14.sp,
                    )
                }
            }

            val saved = player.savedGame != null
            if (saved) {
                MenuButton("▶ Pokračovat", onClick = vm::continueGame)
            }
            val nextLevel = player.unlockedLevel.coerceAtMost(Levels.count - 1)
            MenuButton(
                "Hrát · Level ${nextLevel + 1}",
                onClick = { vm.startLevel(nextLevel, boardAspect) },
                primary = !saved,
            )
            MenuButton("Levely", onClick = { vm.navigate(Screen.LevelSelect) }, primary = false)
            MenuButton("Obchod", onClick = { vm.navigate(Screen.Shop) }, primary = false)
            MenuButton("Nastavení", onClick = { vm.navigate(Screen.Settings) }, primary = false)
        }
    }
}

@Composable
fun LevelSelectScreen(vm: AppViewModel, player: PlayerState, boardAspect: Float) {
    ScreenScaffold("Levely", player, onBack = { vm.navigate(Screen.Menu) }) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(Levels.all) { level ->
                LevelCard(
                    level = level,
                    unlocked = level.index <= player.unlockedLevel,
                    best = player.bestScores[level.index],
                    onClick = { vm.startLevel(level.index, boardAspect) },
                )
            }
        }
    }
}

@Composable
private fun LevelCard(level: LevelDef, unlocked: Boolean, best: Int?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .aspectRatio(0.8f)
            .clip(RoundedCornerShape(18.dp))
            .background(if (unlocked) PanelColor else Color(0x88000000))
            .border(1.5.dp, if (unlocked) Gold else Color(0xFF3B4A45), RoundedCornerShape(18.dp))
            .clickable(enabled = unlocked, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (!unlocked) {
            Text("🔒", fontSize = 30.sp)
            Text("Level ${level.number}", color = Color(0xFF7D8A85), fontSize = 14.sp)
        } else {
            Text("${level.number}", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(level.layout.name, color = Color(0xFFF3EEDF), fontSize = 13.sp, textAlign = TextAlign.Center)
            Text("${level.layout.tileCount} kamenů", color = Color(0xAAF3EEDF), fontSize = 11.sp)
            Text(
                level.timeLimitSec?.let { "⏱ ${formatTime(it * 1000L)}" } ?: "bez limitu",
                color = Color(0xAAF3EEDF),
                fontSize = 11.sp,
            )
            if (best != null) Text("★ $best", color = Color(0xFFFFD54F), fontSize = 12.sp)
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, player: PlayerState) {
    var confirmReset by remember { mutableStateOf(false) }
    ScreenScaffold("Nastavení", player, onBack = { vm.navigate(Screen.Menu) }) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingSwitch("Zvuky", "Efekty při párování a výhře", player.soundOn, vm::setSound)
            SettingSwitch("Vibrace", "Jemná haptická odezva", player.hapticsOn, vm::setHaptics)
            SettingSwitch("Zvýraznit volné kameny", "Zablokované kameny jsou ztmavené", player.highlightFree, vm::setHighlightFree)
            SettingSwitch("Jednoruční režim", "Ovládání a deska u spodního okraje, větší tlačítka", player.oneHanded, vm::setOneHanded)
            Spacer(Modifier.height(8.dp))
            MenuButton("Obnovit nákupy", onClick = vm::restorePurchases, primary = false)
            MenuButton("Smazat postup", onClick = { confirmReset = true }, primary = false)
            Text(
                "Verze 1.0 · nákupy a reklamy běží v testovacím režimu",
                color = Color(0x99F3EEDF),
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Smazat postup?") },
            text = { Text("Přijdeš o mince, drahokamy, vylepšení, skiny i odemčené levely. Nejde to vrátit.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    vm.resetProgress()
                }) { Text("Smazat", color = Color(0xFFFF6B5B)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Zrušit") }
            },
        )
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PanelColor)
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color(0xFFF3EEDF), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color(0xAAF3EEDF), fontSize = 13.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Gold),
        )
    }
}
