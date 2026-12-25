package studio.cutback.ui.shell

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.cutback.ui.*
import studio.cutback.ui.demo.*

/** Every page of the app. The stack below decides what Back returns to. */
sealed class Route {
    /** The highlighted item when you left, so Back puts you exactly where you were. */
    var focus: String? = null
    class Live : Route()
    class Multiview(val ids: List<String>) : Route()
    class Network(val id: String) : Route()
    class Home : Route()
    class Discover(var tab: Int = 0) : Route()
    class Details(val film: String, var tab: Int = 0) : Route()
    class Sources(val film: String) : Route()
    class Person(val id: Int) : Route()
    class Series : Route()
    class Search : Route()
    class Film(val film: String, val from: Long, var pulse: Boolean = false) : Route()
    class Sports(var page: Int = 0) : Route()
    class Game(val i: Int, var tab: Int = 0) : Route()
    class GamePlayer(val i: Int, val resume: Boolean = false) : Route()
    class Teams : Route()
    class Videos : Route()
    class LocalVideo(val uri: String, val name: String) : Route()
    class Favorites : Route()
    class Settings : Route()
}

/** Things the person chose, kept on this device across restarts and updates. */
class Prefs(c: Context) {
    private val p = c.getSharedPreferences("cutback_shell", Context.MODE_PRIVATE)
    private fun set(k: String, d: Set<String> = emptySet()) = mutableStateOf(p.getStringSet(k, d)!!.toSet())
    private val w = set("watchlist"); private val f = set("teams", setOf("0_18")); private val g = set("games"); private val e = set("events"); private val m = set("maintained")
    var hideScores by mutableStateOf(p.getBoolean("hide", true)); private set
    val watchlist by w; val teams by f; val games by g; val events by e; val people by m
    fun watch(id: String) = save("watchlist", w, id)
    fun team(id: String) = save("teams", f, id)
    fun game(id: String) = save("games", g, id)
    fun event(id: String) = save("events", e, id)
    fun person(id: String) = save("maintained", m, id)
    private fun save(k: String, s: MutableState<Set<String>>, id: String) { s.value = s.value.flip(id); p.edit().putStringSet(k, s.value).apply() }
    fun flipScores() { hideScores = !hideScores; p.edit().putBoolean("hide", hideScores).apply() }
    fun position(film: String) = p.getLong("at_$film", DemoFilms.started[film] ?: 0)
    fun position(film: String, ms: Long) = p.edit().putLong("at_$film", ms).apply()
    fun source(film: String) = p.getInt("src_$film", 0)
    fun source(film: String, i: Int) = p.edit().putInt("src_$film", i).apply()
}

class App(val context: Context, val live: LiveHost, val owner: PictureOwner, val prefs: Prefs, val clips: String, val onLeave: () -> Unit) {
    val stack = mutableStateListOf<Route>(Route.Live())
    val route get() = stack.last()
    val spatial = Spatial()
    val control = LiveControl(live, ::outside)
    var toast by mutableStateOf<String?>(null)
    var pickVideos: () -> Unit = { toast = "No file picker on this device" }
    val videos = mutableStateListOf<Pair<String, String>>()
    var lastGame by mutableIntStateOf(1)
    val sports = SportsModel()

    private fun outside(a: Act) {
        when (a) {
            is Act.Rail -> rail(a.index)
            is Act.Network -> go(Route.Network(a.id))
            Act.Multiview -> { val s = live.state.value; val ids = (listOfNotNull(s.playback.channelId) + listOf("demo-502", "demo-202", "demo-301") + s.channels.map { it.id }).distinct().take(4); live.stop(); go(Route.Multiview(ids)) }
            Act.Leave -> onLeave()
            else -> Unit
        }
    }
    fun go(r: Route) { route.focus = spatial.current; spatial.current = null; stack += r }
    fun back() {
        if (stack.size > 1) { stack.removeAt(stack.lastIndex); spatial.current = route.focus }
        else if (route !is Route.Live) root(Route.Live()) else onLeave()
    }
    private fun root(r: Route) {
        stack.clear(); if (r !is Route.Live) stack += Route.Live(); stack += r; spatial.current = null
        if (r is Route.Live) control.nav = control.nav.copy(zone = Zone.GRID, rail = LiveNav.RAIL_LIVE, page = studio.cutback.ui.Page.GUIDE, panel = Panel.NONE)
        else control.nav = control.nav.copy(zone = Zone.GRID, rail = LiveNav.RAIL_LIVE)
    }
    fun rail(i: Int) = root(when (i) { 0 -> Route.Search(); 1 -> Route.Home(); 2 -> Route.Discover(); 3 -> Route.Live(); 4 -> Route.Sports(); 5 -> Route.Favorites(); else -> Route.Settings() })
    /** Home and Sports can start a channel; Back then returns to where it was started. */
    fun watch(channel: String) { go(Route.Live()); control.nav = LiveNav(page = studio.cutback.ui.Page.PLAYER); live.tune(channel) }
    fun clip(name: String) = android.net.Uri.parse("asset:///$clips/$name.mp4")
}

@Composable
fun Shell(app: App) {
    val r = app.route
    if (r is Route.Live) {
        LiveScreen(app.live, app.control) { app.owner.Surface(it) }
        // Live opened from another page: leaving the player goes back there instead of to the guide.
        val nested = app.stack.size > 1 && app.stack[app.stack.lastIndex - 1] !is Route.Live
        LaunchedEffect(app.control.nav.page) { if (nested && app.control.nav.page == Page.GUIDE) app.back() }
    } else {
        val remote = remember { Remote() }
        val focus = remember { FocusRequester() }
        LaunchedEffect(r) { delay(30); runCatching { focus.requestFocus() } }
        androidx.activity.compose.BackHandler { if (app.sports.dialog != null) app.sports.dialog = null else app.back() }
        Box(Modifier.fillMaxSize().focusRequester(focus).onPreviewKeyEvent { e ->
            val (mine, k) = remote.read(e)
            when (k) {
                null -> Unit
                studio.cutback.ui.Key.OK -> app.spatial.ok()
                studio.cutback.ui.Key.LONG_OK -> app.spatial.hold()
                studio.cutback.ui.Key.BACK -> if (app.sports.dialog != null) app.sports.dialog = null else app.back()
                studio.cutback.ui.Key.CH_UP, studio.cutback.ui.Key.CH_DOWN, studio.cutback.ui.Key.GUIDE -> Unit
                else -> if (!edge(app, k)) app.spatial.move(k)
            }
            mine
        }.focusable()) {
            CompositionLocalProvider(LocalSpatial provides app.spatial) {
                Frame {
                    Spacer(Modifier.fillMaxSize().background(Ink.Night))
                    key(r) { Page(app, r) }
                }
            }
        }
    }
    app.toast?.let { t ->
        LaunchedEffect(t) { delay(3000); app.toast = null }
        Frame { Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 60.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xF7143060)).padding(horizontal = 30.dp, vertical = 16.dp)) { T(t, 24, weight = FontWeight.SemiBold) } }
    }
}

/** Left at the edge of a page always lands on the active menu icon. */
private fun edge(app: App, k: studio.cutback.ui.Key): Boolean {
    val sp = app.spatial
    val cur = sp.current ?: return false
    if (sp.layer() != 0 || app.route.rail() == null) return false
    if (k == studio.cutback.ui.Key.LEFT && !cur.startsWith("rail")) {
        val r = sp.items[cur]?.rect ?: return false
        val inner = sp.items.filter { !it.key.startsWith("rail") && it.key != cur }.mapValues { it.value.rect }
        if (Spatial.pick(r, inner, k) == null) { app.route.focus = cur; sp.select("rail${app.route.rail()}"); return true }
    }
    if (k == studio.cutback.ui.Key.RIGHT && cur.startsWith("rail")) { app.route.focus?.takeIf { it in sp.items }?.let { sp.select(it); return true } }
    return false
}

fun Route.rail(): Int? = when (this) {
    is Route.Search -> 0; is Route.Home -> 1; is Route.Discover, is Route.Details, is Route.Person, is Route.Series, is Route.Sources -> 2
    is Route.Network -> 3; is Route.Sports, is Route.Game, is Route.Teams, is Route.Videos -> 4; is Route.Favorites -> 5; is Route.Settings -> 6
    else -> null
}

@Composable
fun SideRail(app: App, active: Int) {
    Box(Modifier.size(85.dp, 941.dp).background(Ink.Rail)) {
        Spacer(Modifier.at(0, 0, 5, 941).background(Color(0xFF0FC4EA)))
        RailIcons.forEachIndexed { i, (d, name) ->
            Spot("rail$i", Modifier.at(6, 144f + i * 98.8f - 36, 74, 72), name, scroll = false, onOk = { app.rail(i) }, align = Alignment.Center) { on ->
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(if (active == i) Brush.verticalGradient(listOf(Color(0xFF1257FF), Color(0xFF0836E6))) else SolidColor(Color.Transparent)).then(if (on) Modifier.border(3.dp, Ink.Ring, RoundedCornerShape(10.dp)) else Modifier), contentAlignment = Alignment.Center) { Glyph(d, 37, stroke = 1.6) }
            }
        }
    }
}

@Composable
fun BoxScope.Page(app: App, r: Route) {
    val s by app.live.state.collectAsState()
    when (r) {
        is Route.Live -> Unit
        is Route.Multiview -> MultiviewPage(app, r, s)
        is Route.Network -> NetworkPage(app, r, s)
        is Route.Home -> HomePage(app, s)
        is Route.Discover -> DiscoverPage(app, r, s)
        is Route.Details -> DetailsPage(app, r, s)
        is Route.Sources -> SourcesPage(app, r, s)
        is Route.Person -> PersonPage(app, r, s)
        is Route.Series -> SeriesPage(app, s)
        is Route.Search -> SearchPage(app, s)
        is Route.Film -> FilmPlayer(app, r, s)
        is Route.Sports -> SportsPage(app, r, s)
        is Route.Game -> GamePage(app, r, s)
        is Route.GamePlayer -> GamePlayerPage(app, r, s)
        is Route.Teams -> TeamsPage(app, s)
        is Route.Videos -> VideosPage(app, s)
        is Route.LocalVideo -> LocalVideoPage(app, r)
        is Route.Favorites -> FavoritesPage(app, s)
        is Route.Settings -> SettingsPage(app, s)
    }
    r.rail()?.let { a -> SideRail(app, a) }
}

/** Puts the highlight on [id] the first time a page opens, and back where it was on return. */
@Composable
fun Start(app: App, id: String) = LaunchedEffect(app.route) { if (app.spatial.current == null) app.spatial.current = app.route.focus ?: id }

@Composable
fun BoxScope.Head(a: String, b: String, s: LiveSnapshot, right: String? = null) { Crumb(a, b, clock(s.now, s.zone), true); if (right != null) TC(right, 1500, 37, 22, color = Ink.Soft, right = true) }

@Composable
fun Btn(id: String, label: String, icon: String? = null, primary: Boolean = false, fillIcon: Boolean = false, layer: Int = 0, modifier: Modifier = Modifier, small: Boolean = false, on: Boolean = false, scroll: Boolean = true, onOk: () -> Unit) {
    val r = RoundedCornerShape(10.dp)
    Spot(id, modifier, label, layer, scroll = scroll, onOk = onOk) { f ->
        Row(
            Modifier.height(if (small) 46.dp else 58.dp).ring(f, 10, width = 3).clip(r)
                .background(if (primary || on) Brush.verticalGradient(listOf(Color(0xFF1565FF), Color(0xFF0A3CE8))) else SolidColor(Color(0xD90A1833)))
                .border(1.5.dp, if (f) Ink.Ring else if (primary || on) Color(0xFF3F8CFF) else Color(0xFF50648C), r).padding(horizontal = if (small) 20.dp else 26.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) { Glyph(icon, if (small) 22 else 27, fill = fillIcon, stroke = 1.8); if (label.isNotEmpty()) Spacer(Modifier.width(if (small) 10.dp else 14.dp)) }
            if (label.isNotEmpty()) T(label, if (small) 20 else 24, weight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun Card(id: String, label: String, w: Number, h: Number, art: String?, modifier: Modifier = Modifier, radius: Number = 11, hold: (() -> Unit)? = null, moved: (() -> Unit)? = null, shade: Boolean = true, align: Alignment = Alignment.Center, onOk: () -> Unit, content: @Composable BoxScope.(Boolean) -> Unit = {}) {
    val r = RoundedCornerShape(radius.toFloat().dp)
    Spot(id, modifier.size(w.toFloat().dp, h.toFloat().dp), label, onHold = hold, onMoved = moved, onOk = onOk) { on ->
        Box(Modifier.fillMaxSize().ring(on, radius, width = 4).clip(r).background(Color(0xFF081224))) {
            Art(art, Modifier.fillMaxSize(), align = align)
            if (shade) Spacer(Modifier.fillMaxSize().background(Brush.verticalGradient(.5f to Color.Transparent, 1f to Color(0xF2030812))))
            content(on)
            Spacer(Modifier.fillMaxSize().border(if (on) 4.dp else 1.5.dp, if (on) Ink.Ring else Color(0xFF34445F), r))
        }
    }
}

@Composable
fun Tab(id: String, label: String, active: Boolean, onOk: () -> Unit) = Spot(id, Modifier.height(52.dp), label, onOk = onOk) { f ->
    Box(Modifier.width(IntrinsicSize.Max).fillMaxHeight().clip(RoundedCornerShape(9.dp)).background(if (f) Color(0xFF0B3EC4) else Color.Transparent).padding(horizontal = 12.dp)) {
        T(label, 25, Modifier.align(Alignment.Center).padding(bottom = 6.dp), weight = if (active) FontWeight.SemiBold else FontWeight.Normal)
        if (active) Spacer(Modifier.align(Alignment.BottomCenter).matchParentWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Ink.Cyan))
    }
}
private fun Modifier.matchParentWidth() = this.fillMaxWidth()

@Composable
fun BoxScope.SettingsPage(app: App, s: LiveSnapshot) {
    Head("Settings", "Demo", s); Start(app, "hide")
    Column(Modifier.at(140, 110).width(1300.dp)) {
        T("Demo settings", 48, weight = FontWeight.Bold)
        T("This is the demo with sample channels. Playlists, guides and accounts are set up in the full CUTBACK app.", 24, Modifier.padding(top = 8.dp, bottom = 34.dp), color = Ink.Soft, lines = 2)
        Btn("hide", if (app.prefs.hideScores) "Sports scores: hidden" else "Sports scores: visible", Icons.Eye) { app.prefs.flipScores() }
        Spacer(Modifier.height(18.dp))
        Btn("videos", "Open your own videos", Icons.Play) { app.go(Route.Videos()) }
        T("What is simulated here", 28, Modifier.padding(top = 46.dp, bottom = 12.dp), weight = FontWeight.SemiBold)
        listOf("Channels, show times, films and games are samples.", "Live clips are slowly moving stills with a running counter and a test tone.", "Sports standings and rosters are a saved copy from December 24, 2026.", "Quality labels on channels are read from the clips themselves. Labels on films are examples.").forEach { T("•  $it", 23, Modifier.padding(vertical = 5.dp), color = Ink.Soft) }
        T("Artwork and logos belong to their owners and are placeholders for private review.", 20, Modifier.padding(top = 30.dp), color = Ink.Dim)
    }
}

@Composable
fun BoxScope.FavoritesPage(app: App, s: LiveSnapshot) {
    Head("Favorites", "Channels", s)
    val fav = s.channels.filter { it.id in s.favorites }
    Start(app, if (fav.isEmpty()) "guide" else "f_${fav[0].id}")
    T("Favorites", 48, Modifier.at(140, 90), weight = FontWeight.Bold)
    if (fav.isEmpty()) Column(Modifier.at(140, 180)) { T("Hold OK on a channel in the guide to add it here.", 25, color = Ink.Soft); Spacer(Modifier.height(24.dp)); Btn("guide", "Open guide", Icons.Guide, true) { app.rail(3) } }
    Column(Modifier.at(140, 180, 1510, 740).verticalScroll(rememberScrollState())) {
        fav.chunked(4).forEach { row -> Row(Modifier.padding(10.dp), Arrangement.spacedBy(22.dp)) { row.forEach { c ->
            val p = s.current(c.id)
            Card("f_${c.id}", "${c.name}, ${p.title}", 350, 197, p.tile ?: p.thumb ?: p.art, hold = { app.live.toggleFavorite(c.id) }, onOk = { app.watch(c.id) }) { Logo(c, Modifier.at(14, 12, 110, 34), Alignment.CenterStart, 18); T(p.title, 23, Modifier.align(Alignment.BottomStart).padding(16.dp), weight = FontWeight.SemiBold) }
        } } }
    }
}
