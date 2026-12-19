package cz.radimixx.mahjong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.radimixx.mahjong.ui.theme.Gold
import cz.radimixx.mahjong.ui.theme.GemColor
import cz.radimixx.mahjong.ui.theme.PanelColor

@Composable
fun CurrencyChip(coins: Int, gems: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x66000000))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🪙 $coins", color = Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.width(12.dp))
        Text("💎 $gems", color = GemColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun MenuButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = if (primary) {
            ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1D00))
        } else {
            ButtonDefaults.buttonColors(containerColor = Color(0xFF214A3E), contentColor = Color(0xFFF3EEDF))
        },
    ) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PowerButton(
    emoji: String,
    label: String,
    badge: String,
    enabled: Boolean,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp, end = 4.dp)
                    .size(size)
                    .clip(CircleShape)
                    .background(if (enabled) Color(0xFF214A3E) else Color(0xFF1A2B26))
                    .border(2.dp, if (enabled) Gold else Color(0xFF3B4A45), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(emoji, fontSize = (size.value * 0.42f).sp)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (badge.startsWith("🪙")) Color(0xFF3A2C08) else Color(0xFF2E9E6E))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(badge, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Text(label, fontSize = 12.sp, color = if (enabled) Color(0xFFF3EEDF) else Color(0xFF7D8A85))
    }
}

/** Panel pro dialogy. */
@Composable
fun DialogPanel(
    title: String,
    subtitle: String?,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(PanelColor)
            .border(2.dp, Gold, RoundedCornerShape(24.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Gold, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Text(subtitle, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@Composable
fun SmallTextButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(text, color = Color(0xFFD2CDBE)) }
}

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
