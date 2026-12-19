package cz.radimixx.mahjong

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.radimixx.mahjong.ui.GameScreen
import cz.radimixx.mahjong.ui.LevelSelectScreen
import cz.radimixx.mahjong.ui.MainMenuScreen
import cz.radimixx.mahjong.ui.SettingsScreen
import cz.radimixx.mahjong.ui.ShopScreen
import cz.radimixx.mahjong.ui.theme.Gold
import cz.radimixx.mahjong.ui.theme.MahjongTheme

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MahjongTheme {
                MahjongApp(vm)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onAppForeground()
    }

    override fun onStop() {
        if (!isChangingConfigurations) vm.onAppBackground()
        super.onStop()
    }
}

@Composable
fun MahjongApp(vm: AppViewModel) {
    val player by vm.player.collectAsStateWithLifecycle()
    val screen by vm.screen.collectAsStateWithLifecycle()
    val game by vm.game.collectAsStateWithLifecycle()
    val purchaseInProgress by vm.purchaseInProgress.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(vm) {
        vm.messages.collect { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
    }

    // Poměr stran plochy pro desku (obrazovka bez horní a spodní lišty) – podle něj se layout případně otočí.
    val configuration = LocalConfiguration.current
    val boardAspect = configuration.screenWidthDp.toFloat() /
        (configuration.screenHeightDp - 210).coerceAtLeast(200).toFloat()

    BackHandler(enabled = screen != Screen.Menu) { vm.onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F2A22))
            .systemBarsPadding()
    ) {
        val currentGame = game
        if (!player.loaded) {
            CircularProgressIndicator(color = Gold, modifier = Modifier.align(Alignment.Center))
        } else when (screen) {
            Screen.Menu -> MainMenuScreen(vm, player, boardAspect)
            Screen.LevelSelect -> LevelSelectScreen(vm, player, boardAspect)
            Screen.Shop -> ShopScreen(vm, player, purchaseInProgress)
            Screen.Settings -> SettingsScreen(vm, player)
            Screen.Game -> {
                if (currentGame != null) {
                    GameScreen(vm, currentGame, player, boardAspect)
                } else {
                    MainMenuScreen(vm, player, boardAspect)
                }
            }
        }
    }
}
