package cz.radimixx.mahjong.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.rememberTextMeasurer
import cz.radimixx.mahjong.BoardUi
import cz.radimixx.mahjong.GameEvent
import cz.radimixx.mahjong.game.Layout
import cz.radimixx.mahjong.game.Pos
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Přepočet herních půl-jednotek na pixely. */
class BoardMetrics(
    private val cellW: Float,
    private val cellH: Float,
    val depth: Float,
    private val offX: Float,
    private val offY: Float,
    private val minX: Int,
    private val minY: Int,
    private val maxZ: Int,
) {
    fun rect(p: Pos): Rect {
        val l = offX + (p.x - minX) * cellW + (maxZ - p.z) * depth
        val t = offY + (p.y - minY) * cellH + (maxZ - p.z) * depth
        return Rect(l, t, l + 2 * cellW, t + 2 * cellH)
    }

    companion object {
        fun compute(positions: List<Pos>, width: Float, height: Float, alignBottom: Boolean): BoardMetrics {
            if (positions.isEmpty() || width <= 0f || height <= 0f) {
                return BoardMetrics(1f, 1f, 0f, 0f, 0f, 0, 0, 0)
            }
            val pad = minOf(width, height) * 0.03f
            val w = width - 2 * pad
            val h = height - 2 * pad
            val minX = positions.minOf { it.x }
            val maxX = positions.maxOf { it.x }
            val minY = positions.minOf { it.y }
            val maxY = positions.maxOf { it.y }
            val maxZ = positions.maxOf { it.z }
            val spanX = (maxX - minX + 2).toFloat()
            val spanY = (maxY - minY + 2).toFloat()
            val extra = Layout.DEPTH_RATIO * (maxZ + 1)
            val cellW = minOf(w / (spanX + extra), h / (spanY * Layout.TILE_ASPECT + extra))
            val cellH = cellW * Layout.TILE_ASPECT
            val depth = cellW * Layout.DEPTH_RATIO
            val totalW = spanX * cellW + depth * (maxZ + 1)
            val totalH = spanY * cellH + depth * (maxZ + 1)
            val offX = pad + (w - totalW) / 2f
            val offY = if (alignBottom) pad + (h - totalH) else pad + (h - totalH) / 2f
            return BoardMetrics(cellW, cellH, depth, offX, offY, minX, minY, maxZ)
        }
    }
}

private class Ghost(val index: Int, val progress: Animatable<Float, AnimationVector1D>)

@Composable
fun BoardView(
    board: BoardUi,
    skinId: String,
    highlightFree: Boolean,
    hapticsOn: Boolean,
    hint: Pair<Int, Int>?,
    hintToken: Int,
    events: SharedFlow<GameEvent>,
    alignBottom: Boolean,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val metrics = remember(board.positions, widthPx, heightPx, alignBottom) {
            BoardMetrics.compute(board.positions, widthPx, heightPx, alignBottom)
        }
        val drawOrder = remember(board.positions) {
            board.positions.indices.sortedWith(
                compareBy<Int>({ board.positions[it].z }, { board.positions[it].x + board.positions[it].y }, { board.positions[it].y })
            )
        }
        val skin = TileSkins.byId(skinId)
        val measurer = rememberTextMeasurer(cacheSize = 64)
        val glyphs = remember(measurer) { GlyphCache(measurer) }

        val ghosts = remember { mutableStateListOf<Ghost>() }
        val shakeIndex = remember { mutableIntStateOf(-1) }
        val shake = remember { Animatable(0f) }
        val hintAlpha = remember { Animatable(0f) }
        val haptic = LocalHapticFeedback.current
        val hapticsEnabled by rememberUpdatedState(hapticsOn)

        val pulseTransition = rememberInfiniteTransition(label = "pulse")
        val pulse by pulseTransition.animateFloat(
            initialValue = 0.28f,
            targetValue = 0.5f,
            animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pulseValue",
        )

        fun buzz(type: HapticFeedbackType) {
            if (hapticsEnabled) haptic.performHapticFeedback(type)
        }

        LaunchedEffect(events) {
            events.collect { e ->
                when (e) {
                    is GameEvent.Matched -> {
                        buzz(HapticFeedbackType.LongPress)
                        for (idx in listOf(e.a, e.b)) {
                            val g = Ghost(idx, Animatable(0f))
                            ghosts.add(g)
                            launch {
                                g.progress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
                                ghosts.remove(g)
                            }
                        }
                    }
                    is GameEvent.Blocked -> {
                        buzz(HapticFeedbackType.TextHandleMove)
                        shakeIndex.intValue = e.index
                        launch {
                            shake.snapTo(0f)
                            shake.animateTo(1f, tween(320))
                            shakeIndex.intValue = -1
                        }
                    }
                    GameEvent.Selected -> buzz(HapticFeedbackType.TextHandleMove)
                    GameEvent.Won, GameEvent.NoMoves -> buzz(HapticFeedbackType.LongPress)
                    GameEvent.Shuffled -> Unit
                }
                Unit
            }
        }

        LaunchedEffect(hintToken) {
            if (hintToken == 0) return@LaunchedEffect
            repeat(4) {
                hintAlpha.animateTo(0.75f, tween(220))
                hintAlpha.animateTo(0.15f, tween(220))
            }
            hintAlpha.animateTo(0.4f, tween(200))
        }

        val currentBoard by rememberUpdatedState(board)
        val currentMetrics by rememberUpdatedState(metrics)
        val currentOrder by rememberUpdatedState(drawOrder)
        val currentOnTap by rememberUpdatedState(onTap)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { offset: Offset ->
                        val b = currentBoard
                        val order = currentOrder
                        for (k in order.indices.reversed()) {
                            val i = order[k]
                            if (b.removed[i]) continue
                            if (currentMetrics.rect(b.positions[i]).contains(offset)) {
                                currentOnTap(i)
                                break
                            }
                        }
                    })
                }
        ) {
            val depth = metrics.depth
            val shakingIdx = shakeIndex.intValue
            val shakeOffset = if (shakingIdx >= 0) {
                (sin(shake.value * PI * 6).toFloat() * depth * 1.4f * (1f - shake.value))
            } else 0f
            val hintPair = hint
            for (i in drawOrder) {
                if (board.removed[i]) continue
                var r = metrics.rect(board.positions[i])
                if (i == shakingIdx) r = r.translate(shakeOffset, 0f)
                val isSelected = i == board.selected
                val isHint = hintPair != null && (i == hintPair.first || i == hintPair.second)
                val overlay: Color?
                val overlayAlpha: Float
                when {
                    isSelected -> { overlay = Color(0xFFFFD54F); overlayAlpha = pulse }
                    isHint -> { overlay = Color(0xFF40C4FF); overlayAlpha = hintAlpha.value }
                    i == shakingIdx -> { overlay = Color(0xFFFF5252); overlayAlpha = 0.35f * (1f - shake.value) }
                    else -> { overlay = null; overlayAlpha = 0f }
                }
                val dim = if (highlightFree && !board.free[i]) 0.28f else 0f
                drawTile(r, depth, board.faces[i], skin, glyphs, dim, overlay, overlayAlpha)
            }
            // odlétající odebrané kameny
            for (g in ghosts) {
                val t = g.progress.value
                val base = metrics.rect(board.positions[g.index])
                val grow = 1f + 0.25f * t
                val cx = base.center.x
                val cy = base.center.y - base.height * 0.35f * t
                val hw = base.width / 2f * grow
                val hh = base.height / 2f * grow
                val r = Rect(cx - hw, cy - hh, cx + hw, cy + hh)
                drawTile(r, depth, board.faces[g.index], skin, glyphs, 0f, Color(0xFFFFF59D), 0.5f * (1f - t), alpha = 1f - t)
            }
        }
    }
}
