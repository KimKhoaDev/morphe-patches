/*
 * Looks and motion values follow the tab bar in southstar21-patches (GPL-3.0,
 * https://github.com/southstar21dev/southstar21-patches); this Compose code is its own.
 */
package app.template.glasstabs

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

private val Settle = CubicBezierEasing(0.25f, 1f, 0.35f, 1f)

/** Style 1: frosted pill with a sliding chip. Style 2: clear floating glass with a dot. */
@Composable
fun PillTabs(
    style: Int,
    count: Int,
    selected: () -> Int,
    select: (Int) -> Unit,
    backdrop: Backdrop,
    content: @Composable (Int) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val clear = style == 2
    val material = if (dark) Color(0xFF121212) else Color.White
    BoxWithConstraints(
        Modifier
            .padding(horizontal = if (clear) 40.dp else 22.dp)
            .fillMaxWidth()
            .height(if (clear) 56.dp else 64.dp)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                effects = {
                    vibrancy()
                    blur((if (clear) 1f else 14f).dp.toPx())
                    lens((if (clear) 20f else 12f).dp.toPx(), (if (clear) 32f else 16f).dp.toPx())
                },
                onDrawSurface = { drawRect(material.copy(alpha = if (clear) 0.06f else 0.62f)) }
            )
    ) {
        val cell = maxWidth / count
        val at by animateFloatAsState(selected().toFloat(), spring(dampingRatio = 0.72f, stiffness = 380f))
        if (!clear) {
            Box(
                Modifier.offset(x = cell * at).width(cell).fillMaxHeight().padding(4.dp)
                    .background((if (dark) Color.White else Color.Black).copy(alpha = 0.12f), CircleShape)
            )
        } else {
            Box(
                Modifier.offset(x = cell * at + cell / 2 - 3.dp, y = 49.dp).width(6.dp).height(4.dp)
                    .background(Color(0xFF0088FF), CircleShape)
            )
        }
        Row(Modifier.fillMaxSize()) {
            repeat(count) { index ->
                var down by remember { mutableStateOf(false) }
                val press by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 120 else 280, easing = Settle))
                Spacer(Modifier.width(0.dp))
                Box(
                    Modifier.width(cell).fillMaxHeight()
                        .pointerInput(index) {
                            detectTapGestures(
                                onPress = { down = true; tryAwaitRelease(); down = false },
                                onTap = { select(index) }
                            )
                        }
                        .graphicsLayer { scaleX = 1f - 0.06f * press; scaleY = 1f - 0.1f * press }
                ) { content(index) }
            }
        }
    }
}
