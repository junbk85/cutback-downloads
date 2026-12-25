package studio.cutback.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.toSize
import kotlin.math.abs

/** One highlighted item at a time, moved by where things are on screen. Dialogs sit on a higher layer and trap the remote. */
class Spatial {
    class Item(var layer: Int, var ok: () -> Unit, var hold: (() -> Unit)?, var moved: (() -> Unit)?, var rect: Rect = Rect.Zero)
    val items = LinkedHashMap<String, Item>()
    var current by mutableStateOf<String?>(null)

    fun layer() = items.values.maxOfOrNull { it.layer } ?: 0
    fun move(k: Key): Boolean {
        val top = layer()
        val pool = items.filterValues { it.layer == top && it.rect != Rect.Zero }
        val a = pool[current]?.rect
        if (a == null) { (pool.keys.firstOrNull { !it.startsWith("rail") } ?: pool.keys.firstOrNull())?.let { select(it) }; return true }
        pick(a, pool.filterKeys { it != current }.mapValues { it.value.rect }, k)?.let { select(it); return true }
        return false
    }
    fun select(id: String) { if (id != current) { current = id; items[id]?.moved?.invoke() } }
    fun ok() { items[current]?.takeIf { it.layer == layer() }?.ok?.invoke() ?: move(Key.DOWN) }
    fun hold() { items[current]?.takeIf { it.layer == layer() }?.let { (it.hold ?: it.ok)() } }

    companion object {
        fun pick(a: Rect, others: Map<String, Rect>, k: Key): String? {
            val h = k == Key.LEFT || k == Key.RIGHT
            val sign = if (k == Key.LEFT || k == Key.UP) -1 else 1
            var best: String? = null
            var cost = Float.MAX_VALUE
            for ((id, r) in others) {
                val dx = r.center.x - a.center.x
                val dy = r.center.y - a.center.y
                val along = sign * if (h) dx else dy
                val side = abs(if (h) dy else dx)
                val gap = maxOf(0f, side - (if (h) a.height + r.height else a.width + r.width) / 2)
                val clear = if (h) abs(dx) >= (a.width + r.width) / 2 - 3 else abs(dy) >= (a.height + r.height) / 2 - 3
                if (along <= 2 || !clear) continue
                // Left and right stay in their own row unless the item really overlaps it.
                if (h && gap > 0f) continue
                val c = along + gap * 4 + side * .55f
                if (c < cost) { cost = c; best = id }
            }
            return best
        }
    }
}

val LocalSpatial = staticCompositionLocalOf { Spatial() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Spot(
    id: String, modifier: Modifier = Modifier, label: String = id, layer: Int = 0, onHold: (() -> Unit)? = null, onMoved: (() -> Unit)? = null, scroll: Boolean = true,
    onOk: () -> Unit, align: Alignment = Alignment.TopStart, content: @Composable BoxScope.(Boolean) -> Unit,
) {
    val sp = LocalSpatial.current
    val item = remember(sp, id) { Spatial.Item(layer, onOk, onHold, onMoved) }
    SideEffect { item.ok = onOk; item.hold = onHold; item.moved = onMoved; item.layer = layer }
    DisposableEffect(sp, id) { sp.items[id] = item; onDispose { if (sp.items[id] === item) sp.items.remove(id) } }
    val on = sp.current == id
    val bring = remember { BringIntoViewRequester() }
    if (scroll) LaunchedEffect(on) { if (on) { withFrameNanos { }; bring.bringIntoView() } }
    Box(modifier.bringIntoViewRequester(bring).onGloballyPositioned { c -> val p = c.positionInRoot(); val s = c.size.toSize(); item.rect = Rect(p, s) }.semantics { contentDescription = label; selected = on }, contentAlignment = align) { content(on) }
}
