/*
 * The tab bar of southstar21-patches for YouTube Music (GPL-3.0,
 * https://github.com/southstar21dev/southstar21-patches) rewritten in Compose: same springs,
 * drop scale, drag squash and glide-then-switch timing as its LiquidGlassLens.
 */
package app.template.glasstabs

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.southstar21.extension.shared.liquidglass.Spring
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.math.abs

@Composable
fun SouthstarTabs(
    count: Int,
    selected: () -> Int,
    select: (Int) -> Unit,
    backdrop: Backdrop,
    content: @Composable (Int) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val material = if (dark) Color(0xFF121212) else Color.White
    val inPill = count - 1
    val x = remember { Spring(420f, 0.68f, 0.002f).apply { snap(selected().toFloat()) } }
    val press = remember { Spring(560f, 0.62f, 0.002f) }
    val scaleX = remember { Spring(250f, 0.6f, 0.001f).apply { snap(1f) } }
    val scaleY = remember { Spring(250f, 0.7f, 0.001f).apply { snap(1f) } }
    val squash = remember { Spring(300f, 0.5f, 0.0005f) }
    var tick by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var pending by remember { mutableIntStateOf(-1) }

    fun inflate(up: Boolean) {
        press.target = if (up) 1f else 0f
        scaleX.target = if (up) 1.30f else 1f
        scaleY.target = if (up) 1.30f else 1f
    }

    LaunchedEffect(Unit) {
        var last = 0L
        var known = selected()
        while (true) withFrameNanos { now ->
            val dt = if (last == 0L) 1f / 60f else ((now - last) / 1e9f).coerceAtMost(0.032f)
            last = now
            // A page switched from elsewhere: swell, glide there and deflate.
            if (selected() != known) {
                known = selected()
                if (!held && known < inPill && abs(x.target - known) > 0.01f) { x.target = known.toFloat(); inflate(true) }
            }
            squash.target = if (dragging) x.velocity / (inPill - 1).coerceAtLeast(1) / 10f else 0f
            for (spring in arrayOf(x, press, scaleX, scaleY, squash)) spring.step(dt)
            val distance = abs(x.value - x.target)
            // Switch the page as the drop arrives, not before.
            if (pending >= 0 && distance < 0.2f) { select(pending); known = pending; pending = -1 }
            if (!held && pending < 0 && distance < 0.08f && press.target != 0f) inflate(false)
            tick++
        }
    }

    val tabsLayer = rememberLayerBackdrop()
    Row(
        Modifier.padding(horizontal = 8.dp).fillMaxWidth().height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val cell = maxWidth / inPill
            val row: @Composable () -> Unit = {
                Row(Modifier.fillMaxSize()) {
                    repeat(inPill) { Box(Modifier.width(cell).fillMaxHeight()) { content(it) } }
                }
            }
            Box(
                Modifier.fillMaxSize().drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = { vibrancy(); blur(4.dp.toPx()); lens(16.dp.toPx(), 24.dp.toPx()) },
                    onDrawSurface = { drawRect(material.copy(alpha = 0.45f)) }
                )
            )
            Box(Modifier.fillMaxSize().layerBackdrop(tabsLayer)) { row() }
            // The drop: a grey capsule at rest, clear bending glass while lifted.
            Box(
                Modifier
                    .graphicsLayer {
                        tick
                        val v = squash.value
                        translationX = x.value * size.width
                        this.scaleX = scaleX.value / (1f - (v * 0.75f).coerceIn(-0.2f, 0.2f))
                        this.scaleY = scaleY.value * (1f - (v * 0.25f).coerceIn(-0.2f, 0.2f))
                        alpha = if (selected() < inPill || held) 1f else press.value.coerceIn(0f, 1f)
                    }
                    .width(cell).fillMaxHeight().padding(4.dp)
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(backdrop, tabsLayer),
                        shape = { CircleShape },
                        effects = {
                            tick
                            val p = press.value.coerceIn(0f, 1f)
                            lens(12.dp.toPx() * p, 18.dp.toPx() * p, chromaticAberration = true)
                        },
                        onDrawSurface = {
                            tick
                            val p = press.value.coerceIn(0f, 1f)
                            drawRect((if (dark) Color.White else Color.Black).copy(alpha = 0.18f * (1f - p)))
                        }
                    )
            )
            Box(
                Modifier.fillMaxSize().pointerInput(inPill) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val width = size.width / inPill.toFloat()
                        fun at(px: Float) = (px / width - 0.5f).coerceIn(0f, inPill - 1f)
                        held = true
                        x.target = (down.position.x / width).toInt().coerceIn(0, inPill - 1).toFloat()
                        inflate(true)
                        while (true) {
                            val change = awaitPointerEvent().changes.first()
                            if (!change.pressed) break
                            if (dragging || abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                                dragging = true
                                x.target = at(change.position.x)
                                change.consume()
                            }
                        }
                        val target = Math.round(x.target)
                        x.target = target.toFloat()
                        pending = target
                        dragging = false
                        held = false
                    }
                }
            )
        }
        // The last tab floats on its own, as the now-playing circle does.
        var down by remember { mutableStateOf(false) }
        val bubble = remember { Spring(250f, 0.6f, 0.001f).apply { snap(1f) } }
        Box(
            Modifier.size(64.dp)
                .graphicsLayer {
                    tick
                    bubble.target = if (down) 1.18f else 1f
                    bubble.step(1f / 60f)
                    this.scaleX = bubble.value
                    this.scaleY = bubble.value
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = { vibrancy(); blur(4.dp.toPx()); lens(16.dp.toPx(), 24.dp.toPx()) },
                    onDrawSurface = {
                        drawRect(material.copy(alpha = 0.45f))
                        if (selected() == count - 1) drawRect(Color.White.copy(alpha = 0.14f))
                    }
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        down = true
                        var inside = true
                        while (true) {
                            val change = awaitPointerEvent().changes.first()
                            inside = change.position.x in 0f..size.width.toFloat() && change.position.y in 0f..size.height.toFloat()
                            if (!change.pressed) break
                        }
                        down = false
                        if (inside) select(count - 1)
                    }
                }
        ) { content(count - 1) }
    }
}
