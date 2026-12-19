package cz.radimixx.mahjong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cz.radimixx.mahjong.AdReward
import cz.radimixx.mahjong.AppViewModel
import cz.radimixx.mahjong.GameDialog
import cz.radimixx.mahjong.GameUi
import cz.radimixx.mahjong.data.Economy
import cz.radimixx.mahjong.data.PlayerState
import cz.radimixx.mahjong.ui.theme.Gold

@Composable
fun GameScreen(vm: AppViewModel, game: GameUi, player: PlayerState, boardAspect: Float) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Backgrounds.brush(player.selectedBackground))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!player.oneHanded) {
                TopHud(game, player, onPause = vm::pauseGame)
                ComboBar(game)
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    PauseButton(onClick = vm::pauseGame)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        game.title,
                        color = Color(0xFFF3EEDF),
                        fontSize = 15.sp,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }

            BoardView(
                board = game.board,
                skinId = player.selectedSkin,
                highlightFree = player.highlightFree,
                hapticsOn = player.hapticsOn,
                hint = game.hint,
                hintToken = game.hintToken,
                events = vm.events,
                alignBottom = player.oneHanded,
                onTap = vm::onTileTap,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

            if (player.oneHanded) {
                ComboBar(game)
                TopHud(game, player, onPause = null)
            }

            Text(
                "Kamenů: ${game.board.remaining} · Možné tahy: ${game.board.availableMoves}",
                color = Color(0xCCF3EEDF),
                fontSize = 13.sp,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 2.dp),
            )

            BottomBar(vm, game, player)
        }

        if (game.busy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp),
                color = Gold,
            )
        }

        game.dialog?.let { d ->
            GameDialogs(vm, d, game, player, boardAspect)
        }

        if (game.adInProgress) {
            AdOverlay()
        }
    }
}

@Composable
private fun PauseButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x55000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("⏸", fontSize = 20.sp, color = Color.White)
    }
}

@Composable
private fun TopHud(game: GameUi, player: PlayerState, onPause: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onPause != null) {
            PauseButton(onClick = onPause)
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            if (onPause != null) {
                Text(
                    game.title,
                    color = Color(0xFFF3EEDF),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text("Skóre ${game.score}", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("🪙 ${player.coins}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (game.coinsEarned > 0) {
                Text("+${game.coinsEarned} za level", color = Color(0xFFB9F6CA), fontSize = 11.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        val timeText = if (game.hasTimer) "⏱ ${formatTime(game.timeLeftMs)}" else "⏱ ${formatTime(game.elapsedMs)}"
        val urgent = game.hasTimer && game.timeLeftMs < 30_000
        Text(
            timeText,
            color = if (urgent) Color(0xFFFF6B5B) else Color(0xFFF3EEDF),
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            modifier = Modifier.widthIn(min = 64.dp),
        )
    }
}

@Composable
private fun ComboBar(game: GameUi) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (game.combo >= 2) {
            Text(
                "Combo ×${game.combo}",
                color = Color(0xFFFFD54F),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            Spacer(Modifier.width(8.dp))
            LinearProgressIndicator(
                progress = { game.comboProgress },
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = Color(0xFFFFD54F),
                trackColor = Color(0x33FFFFFF),
            )
        } else {
            Text("Páruj rychle za sebou pro combo bonus", color = Color(0x99F3EEDF), fontSize = 12.sp)
        }
    }
}

@Composable
private fun BottomBar(vm: AppViewModel, game: GameUi, player: PlayerState) {
    val big = player.oneHanded
    val size = if (big) 64.dp else 54.dp
    val playable = game.dialog == null && !game.adInProgress && !game.busy
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x66000000))
            .padding(horizontal = 6.dp, vertical = if (big) 10.dp else 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        PowerButton(
            emoji = "↶",
            label = "Zpět",
            badge = if (game.freeUndo > 0) "${game.freeUndo}×" else "🪙${Economy.UNDO_COST}",
            enabled = playable && game.canUndo,
            size = size,
            onClick = vm::useUndo,
        )
        PowerButton(
            emoji = "💡",
            label = "Nápověda",
            badge = if (game.freeHint > 0) "${game.freeHint}×" else "🪙${Economy.HINT_COST}",
            enabled = playable,
            size = size,
            onClick = vm::useHint,
        )
        PowerButton(
            emoji = "🔀",
            label = "Zamíchat",
            badge = if (game.freeShuffle > 0) "${game.freeShuffle}×" else "🪙${Economy.SHUFFLE_COST}",
            enabled = playable,
            size = size,
            onClick = { vm.useShuffle() },
        )
        PowerButton(
            emoji = "⚡",
            label = "Blesk",
            badge = "🪙${Economy.AUTOPAIR_COST}",
            enabled = playable,
            size = size,
            onClick = vm::useAutoPair,
        )
    }
}

@Composable
private fun AdOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("📺", fontSize = 56.sp)
            Spacer(Modifier.height(12.dp))
            Text("Testovací reklama…", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("(místo pro AdMob rewarded ad)", color = Color(0xAAFFFFFF), fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color = Gold)
        }
    }
}

@Composable
private fun GameDialogs(vm: AppViewModel, dialog: GameDialog, game: GameUi, player: PlayerState, boardAspect: Float) {
    Dialog(
        onDismissRequest = { if (dialog == GameDialog.Pause) vm.resumeGame() },
        properties = DialogProperties(dismissOnBackPress = dialog == GameDialog.Pause, dismissOnClickOutside = false),
    ) {
        when (dialog) {
            is GameDialog.Win -> DialogPanel(
                title = "🎉 Vyhráno!",
                subtitle = if (dialog.newBest) "Nový rekord!" else "Deska je čistá",
            ) {
                Text("Skóre: ${dialog.score}", color = Color.White, fontSize = 18.sp)
                Text("Čas: ${formatTime(dialog.timeMs)}", color = Color.White, fontSize = 16.sp)
                Text("Odměna za level: 🪙 ${dialog.reward}", color = Gold, fontSize = 16.sp)
                Text("Combo mince: 🪙 ${dialog.comboCoins}", color = Gold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                if (dialog.hasNext) {
                    MenuButton("Další level ▶", onClick = { vm.nextLevel(boardAspect) })
                }
                MenuButton("Hrát znovu", onClick = { vm.restartLevel(boardAspect) }, primary = false)
                SmallTextButton("Hlavní menu", onClick = vm::quitToMenu)
            }
            GameDialog.NoMoves -> DialogPanel(
                title = "Žádné další tahy",
                subtitle = "Na desce není volný pár. Vyber záchranu:",
            ) {
                val shuffleLabel = if (game.freeShuffle > 0) {
                    "🔀 Zamíchat (zdarma ${game.freeShuffle}×)"
                } else {
                    "🔀 Zamíchat za ${Economy.SHUFFLE_COST} 🪙"
                }
                MenuButton(shuffleLabel, onClick = { vm.useShuffle() })
                MenuButton(
                    if (player.noAds) "🎁 Zamíchat zdarma (bez reklam)" else "📺 Sledovat reklamu → zamíchat",
                    onClick = { vm.watchAdFor(AdReward.SHUFFLE) },
                    primary = false,
                )
                MenuButton("⚡ Blesk – odstranit pár (${Economy.AUTOPAIR_COST} 🪙)", onClick = vm::useAutoPair, primary = false)
                if (game.canUndo) {
                    val undoLabel = if (game.freeUndo > 0) "↶ Vrátit tah (zdarma)" else "↶ Vrátit tah (${Economy.UNDO_COST} 🪙)"
                    MenuButton(undoLabel, onClick = vm::useUndo, primary = false)
                }
                Row {
                    SmallTextButton("Restartovat", onClick = { vm.restartLevel(boardAspect) })
                    SmallTextButton("Menu", onClick = vm::quitToMenu)
                }
            }
            GameDialog.TimeUp -> DialogPanel(
                title = "⏰ Čas vypršel",
                subtitle = "Druhá šance – přidej si čas a dohraj level.",
            ) {
                MenuButton("+60 s za ${Economy.EXTRA_TIME_COST} 🪙", onClick = vm::buyExtraTime)
                MenuButton(
                    if (player.noAds) "🎁 +60 s zdarma (bez reklam)" else "📺 Sledovat reklamu → +60 s",
                    onClick = { vm.watchAdFor(AdReward.EXTRA_TIME) },
                    primary = false,
                )
                Row {
                    SmallTextButton("Restartovat", onClick = { vm.restartLevel(boardAspect) })
                    SmallTextButton("Menu", onClick = vm::quitToMenu)
                }
            }
            GameDialog.Pause -> DialogPanel(title = "Pauza", subtitle = game.title) {
                MenuButton("▶ Pokračovat", onClick = vm::resumeGame)
                MenuButton("↻ Restartovat level", onClick = { vm.restartLevel(boardAspect) }, primary = false)
                MenuButton("Hlavní menu", onClick = vm::quitToMenu, primary = false)
            }
        }
    }
}
