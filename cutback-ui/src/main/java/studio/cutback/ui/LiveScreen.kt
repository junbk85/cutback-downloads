package studio.cutback.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Turns raw remote events into one press each. A held OK fires once as LONG_OK and its release does nothing. */
class Remote(private val holdMs: Long = 550) {
    private var okAt = 0L
    private var long = false
    fun read(e: KeyEvent): Pair<Boolean, Key?> {
        val n = e.nativeKeyEvent
        val ok = e.key == androidx.compose.ui.input.key.Key.DirectionCenter || e.key == androidx.compose.ui.input.key.Key.Enter || e.key == androidx.compose.ui.input.key.Key.NumPadEnter
        if (ok) {
            if (e.type == KeyEventType.KeyDown) {
                if (n.repeatCount == 0) { okAt = n.eventTime; long = false }
                else if (!long && okAt > 0 && (n.isLongPress || n.eventTime - okAt >= holdMs)) { long = true; return true to Key.LONG_OK }
                return true to null
            }
            val fire = okAt > 0 && !long
            okAt = 0L; long = false
            return true to if (fire) Key.OK else null
        }
        val k = when (e.key) {
            androidx.compose.ui.input.key.Key.DirectionUp -> Key.UP
            androidx.compose.ui.input.key.Key.DirectionDown -> Key.DOWN
            androidx.compose.ui.input.key.Key.DirectionLeft -> Key.LEFT
            androidx.compose.ui.input.key.Key.DirectionRight -> Key.RIGHT
            androidx.compose.ui.input.key.Key.Back, androidx.compose.ui.input.key.Key.Escape -> Key.BACK
            androidx.compose.ui.input.key.Key.ChannelUp, androidx.compose.ui.input.key.Key.PageUp -> Key.CH_UP
            androidx.compose.ui.input.key.Key.ChannelDown, androidx.compose.ui.input.key.Key.PageDown -> Key.CH_DOWN
            androidx.compose.ui.input.key.Key.Guide -> Key.GUIDE
            else -> return false to null
        }
        if (k == Key.BACK) return true to if (e.type == KeyEventType.KeyUp) Key.BACK else null
        return true to if (e.type == KeyEventType.KeyDown) k else null
    }
}

class LiveControl(private val host: LiveHost, private val outside: (Act) -> Unit, start: LiveNav = LiveNav()) {
    var nav by mutableStateOf(start)
    var touched by mutableIntStateOf(0)
    /** Test aid: keeps the deck open while slow test machines take a screenshot. */
    var steady = false
    fun press(k: Key) {
        val s = host.state.value
        val (n, acts) = reduce(nav, k, s)
        nav = n
        touched++
        acts.forEach { a ->
            when (a) {
                is Act.Tune -> host.tune(a.id)
                Act.Stop -> host.stop()
                Act.Retry -> host.retry()
                is Act.Favorite -> host.toggleFavorite(a.id)
                is Act.Remind -> host.toggleReminder(a.id, a.program)
                is Act.StartOver -> host.startOver(a.id)
                is Act.Audio -> host.pickAudio(a.index)
                else -> outside(a)
            }
        }
    }
}

/**
 * Guide, Player and Mini Guide. [video] draws the one shared picture; it stays in place while panels
 * open and close, so switching panels never restarts the stream.
 */
@Composable
fun LiveScreen(host: LiveHost, control: LiveControl, video: @Composable (Modifier) -> Unit) {
    val s by host.state.collectAsState()
    val n = control.nav.settle(s)
    val remote = remember { Remote() }
    val focus = remember { FocusRequester() }
    var held by remember { mutableStateOf(false) }
    // The page that was open before may still be letting go of the remote, so ask a few times.
    LaunchedEffect(Unit) { repeat(12) { if (!held) runCatching { focus.requestFocus() }; delay(120) } }
    androidx.activity.compose.BackHandler { control.press(Key.BACK) }
    LaunchedEffect(control.touched, n.panel) { if (n.page == Page.PLAYER && n.panel == Panel.DECK) { delay(if (control.steady) 600_000 else 15_000); control.nav = control.nav.copy(panel = Panel.NONE) } }
    val ids = if (n.page == Page.GUIDE) n.rows(s).drop(maxOf(0, n.top - 5)).take(15).map { it.id } else if (n.panel == Panel.MINI) s.channels.drop(maxOf(0, n.mini - 5)).take(12).map { it.id } else emptyList()
    LaunchedEffect(ids, n.windowStart) { if (ids.isNotEmpty()) host.showing(n.windowStart, n.windowStart + LiveNav.SPAN + LiveSnapshot.SLOT, ids) }
    Box(Modifier.fillMaxSize().focusRequester(focus).onFocusChanged { held = it.hasFocus }.onPreviewKeyEvent { e -> val (mine, k) = remote.read(e); if (k != null) control.press(k); mine }.focusable()) {
        Frame {
            if (n.page == Page.GUIDE) GuideScreen(n, s)
            else {
                Spacer(Modifier.fillMaxSize().background(Color.Black))
                val b = videoBounds(n.panel)
                video(Modifier.offset(b[0].dp, b[1].dp).requiredSize(b[2].dp, b[3].dp))
                PlayerOverlays(n, s)
            }
        }
    }
}
