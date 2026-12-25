package app.template.glasstabs

import android.content.Context
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.components.LiquidBottomTab
import com.kyant.backdrop.catalog.components.LiquidBottomTabs
import java.util.function.IntConsumer
import java.util.function.IntSupplier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private class Owner : LifecycleOwner, SavedStateRegistryOwner {
    val registry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
    init {
        controller.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }
}

/**
 * The only class Zalo's side sees. Its signature uses framework types only, because this dex is
 * loaded in its own class loader so its Compose and Kotlin never meet Zalo's copies.
 */
object GlassTabsEntry {
    /** Room around the 64dp bar for the press swell and the refraction to sample. */
    const val PADDING_DP = 16

    @JvmStatic
    fun create(
        context: Context,
        source: View,
        tabs: Array<View>,
        selected: IntSupplier,
        select: IntConsumer,
        baseColor: Int,
        style: IntSupplier,
        longPress: Runnable,
    ): View {
        val index = mutableIntStateOf(selected.asInt)
        val frame = mutableIntStateOf(0)
        val look = mutableIntStateOf(style.asInt)
        val view = ComposeView(context)
        val owner = Owner()
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        val dispatcher = AndroidUiDispatcher.Main
        val recomposer = Recomposer(dispatcher)
        CoroutineScope(dispatcher).launch { recomposer.runRecomposeAndApplyChanges() }
        view.setParentCompositionContext(recomposer)
        view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)

        val preDraw = ViewTreeObserver.OnPreDrawListener {
            index.intValue = selected.asInt
            look.intValue = style.asInt
            if (source.isDirty || tabs.any { it.isDirty }) frame.intValue++
            true
        }
        // A list scrolling deep inside the page never marks the page itself dirty, so listen for it.
        val scrolled = ViewTreeObserver.OnScrollChangedListener { frame.intValue++ }
        val laidOut = ViewTreeObserver.OnGlobalLayoutListener { frame.intValue++ }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.viewTreeObserver.addOnPreDrawListener(preDraw)
                v.viewTreeObserver.addOnScrollChangedListener(scrolled)
                v.viewTreeObserver.addOnGlobalLayoutListener(laidOut)
                // Rows and avatars that load after the first frame.
                for (delay in longArrayOf(300, 1000, 2500)) v.postDelayed({ frame.intValue++ }, delay)
            }
            override fun onViewDetachedFromWindow(v: View) {
                v.viewTreeObserver.removeOnPreDrawListener(preDraw)
                v.viewTreeObserver.removeOnScrollChangedListener(scrolled)
                v.viewTreeObserver.removeOnGlobalLayoutListener(laidOut)
            }
        })

        val here = IntArray(2)
        val there = IntArray(2)
        view.setContent {
            // Re-read the page on every screen frame, so the glass can never show an old picture.
            androidx.compose.runtime.LaunchedEffect(Unit) {
                while (true) androidx.compose.runtime.withFrameNanos { frame.intValue++ }
            }
            val backdrop = rememberLayerBackdrop()
            Box(
                // Holding the last tab opens the settings hub; watched without taking the touch.
                Modifier.fillMaxSize().clearAndSetSemantics {}.pointerInput(Unit) {
                    awaitEachGesture {
                        val start = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (start.position.x < size.width * (tabs.size - 1f) / tabs.size) return@awaitEachGesture
                        val ended = withTimeoutOrNull(600L) {
                            do {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.first()
                            } while (change.pressed &&
                                (change.position - start.position).getDistance() < viewConfiguration.touchSlop)
                        }
                        if (ended == null) longPress.run()
                    }
                },
                contentAlignment = Alignment.Center
            ) {
                // Zalo's page, recorded for the glass to refract; never shown a second time.
                Spacer(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0f }
                        .layerBackdrop(backdrop)
                        .drawBehind {
                            frame.intValue
                            drawRect(androidx.compose.ui.graphics.Color(baseColor))
                            view.getLocationInWindow(here)
                            source.getLocationInWindow(there)
                            drawIntoCanvas { canvas ->
                                val native = canvas.nativeCanvas
                                val save = native.save()
                                // View.draw ignores the view's own scroll, which on a pager is the current page.
                                native.translate(
                                    (there[0] - here[0] - source.scrollX).toFloat(),
                                    (there[1] - here[1] - source.scrollY).toFloat()
                                )
                                source.draw(native)
                                native.restoreToCount(save)
                            }
                        }
                )
                val icon: @androidx.compose.runtime.Composable (android.view.View) -> Unit = { tab ->
                    Spacer(
                        Modifier.fillMaxSize().drawBehind {
                            frame.intValue
                            drawIntoCanvas { canvas ->
                                val native = canvas.nativeCanvas
                                val save = native.save()
                                native.translate((size.width - tab.width) / 2f, (size.height - tab.height) / 2f)
                                tab.draw(native)
                                native.restoreToCount(save)
                            }
                        }
                    )
                }
                if (look.intValue == 0) {
                LiquidBottomTabs(
                    selectedTabIndex = { index.intValue },
                    onTabSelected = { if (it != selected.asInt) select.accept(it) },
                    backdrop = backdrop,
                    tabsCount = tabs.size,
                    modifier = Modifier.padding(horizontal = PADDING_DP.dp)
                ) {
                    tabs.forEachIndexed { position, tab ->
                        LiquidBottomTab({ index.intValue = position; select.accept(position) }) {
                            icon(tab)
                        }
                    }
                }
                } else if (look.intValue == 1) {
                    SouthstarTabs(
                        count = tabs.size,
                        selected = { index.intValue },
                        select = { index.intValue = it; select.accept(it) },
                        backdrop = backdrop
                    ) { icon(tabs[it]) }
                } else {
                    PillTabs(
                        style = look.intValue,
                        count = tabs.size,
                        selected = { index.intValue },
                        select = { index.intValue = it; select.accept(it) },
                        backdrop = backdrop
                    ) { icon(tabs[it]) }
                }
            }
        }
        return view
    }
}
