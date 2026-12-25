package studio.cutback.ui.shell

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import studio.cutback.ui.*
import studio.cutback.ui.demo.DemoData.art

data class Player(val name: String, val number: String, val pos: String, val height: String, val age: String, val face: String, val weight: String, val role: String, val college: String, val debut: String)
data class Team(val key: String, val league: Int, val group: String, val id: String, val name: String, val abbr: String, val color: Color, val logo: String?, val stats: List<String>, val rank: Int, val scored: List<Double>, val players: List<Player>) {
    fun games(): Int = stats.take(if (league >= 2) 3 else 2).sumOf { it.toIntOrNull() ?: 0 }
}

/** The saved ESPN copy from December 24, 2026, exactly as handed over. It never refreshes. */
object Snapshot {
    val leagues = listOf("NBA", "MLB", "NHL", "La Liga", "NFL")
    val labels = listOf(listOf("W", "L", "PCT", "GB", "L10", "STRK"), listOf("W", "L", "PCT", "DIFF", "STRK"), listOf("W", "L", "OTL", "PTS", "STRK"), listOf("W", "L", "D", "GD", "PTS"), listOf("W", "L", "T", "PCT", "DIFF", "STRK"))
    val rivals = listOf("0_18" to "0_2", "1_10" to "1_2", "2_13" to "2_1", "3_86" to "3_83", "4_2" to "4_15")
    fun parse(json: String): List<Team> { val a = JSONArray(json); return (0 until a.length()).map { i -> val o = a.getJSONObject(i)
        fun l(k: String) = o.getJSONArray(k).let { x -> (0 until x.length()).map { x.getString(it) } }
        val p = o.getJSONArray("p")
        Team(o.getString("key"), o.getInt("l"), o.getString("grp"), o.getString("id"), o.getString("n"), o.getString("a"), Color(0xFF000000 or (o.getString("c").toLongOrNull(16) ?: 0x1B3A6B)), o.getString("logo").ifEmpty { null }?.let { "asset:demo/sports/$it" }, l("stats"), o.optInt("rank", 99), l("sc").map { it.toDoubleOrNull() ?: 0.0 },
            (0 until p.length()).map { j -> player(p.getJSONArray(j)) }) } }
    private fun player(q: JSONArray): Player {
        fun s(n: Int): String = q.optString(n, "—")
        val face = s(5)
        return Player(s(0), s(1), s(2), s(3), s(4), if (face.isEmpty()) "" else "asset:demo/sports/$face", s(6), s(7), s(8), s(9))
    }
    /** Season totals divided by games played. */
    fun compare(t: Team): List<Double> { val g = maxOf(1, t.games()); return listOf(t.stats[0].toDoubleOrNull() ?: 0.0, t.stats[1].toDoubleOrNull() ?: 0.0, 100.0 * (t.stats[0].toDoubleOrNull() ?: 0.0) / g, t.scored.getOrElse(0) { 0.0 } / g, t.scored.getOrElse(1) { 0.0 } / g) }
}

data class Match(val title: String, val league: String, val place: String, val time: String, val score: String?, val art: String, val station: String, val stats: List<Triple<Int, String, Int>> = emptyList()) { val live get() = score != null }
val Matches = listOf(
    Match("Knicks vs Celtics", "NBA", "Madison Square Garden", "Q4 · 2:14", "98–96", "g_nba", "MSG", listOf(Triple(42, "Rebounds", 39), Triple(24, "Assists", 21), Triple(13, "3-pointers", 15))),
    Match("Yankees vs Red Sox", "MLB", "Yankee Stadium", "7th inning", "5–3", "g_mlb", "YES", listOf(Triple(8, "Hits", 6), Triple(6, "Strikeouts", 8), Triple(3, "Walks", 2))),
    Match("Rangers vs Bruins", "NHL", "Madison Square Garden", "3rd · 9:03", "2–1", "g_nhl", "MSG 2", listOf(Triple(27, "Shots", 30), Triple(19, "Hits", 15), Triple(11, "Blocks", 9))),
    Match("Madrid vs Barcelona", "Soccer", "Santiago Bernabéu", "72′", "1–1", "g_soccer", "ESPN", listOf(Triple(52, "Possession %", 48), Triple(11, "Shots", 9), Triple(6, "Corners", 3))),
    Match("Bills vs Dolphins", "NFL", "Buffalo", "9:00 PM", null, "g_nfl", "CBS"), Match("UFC Fight Night", "UFC", "Las Vegas", "9:30 PM", null, "g_ufc", "UFC"), Match("Grand Prix", "F1", "Las Vegas Strip", "10:00 PM", null, "g_f1", "F1 TV"),
    Match("Women's Final", "Tennis", "Arthur Ashe Stadium", "Tomorrow · 3 PM", null, "g_tennis", "ESPN"), Match("WWE SmackDown", "WWE", "Brooklyn", "Tomorrow · 8 PM", null, "g_wwe", "USA"),
)

class SportsModel {
    var teams by mutableStateOf<List<Team>>(emptyList())
    var club by mutableStateOf("0_18"); var rival by mutableStateOf("0_2"); var view by mutableIntStateOf(0); var pos by mutableStateOf("All"); var filter by mutableIntStateOf(-1); var feed by mutableIntStateOf(0)
    var dialog by mutableStateOf<String?>(null)
    suspend fun load(c: Context) { if (teams.isEmpty()) teams = withContext(Dispatchers.IO) { Snapshot.parse(c.assets.open("demo/sports/teams.json").bufferedReader().readText()) } }
    fun team(k: String) = teams.firstOrNull { it.key == k }
    fun open(k: String) { club = k; pos = "All"; val l = k.substringBefore('_').toInt(); val (a, b) = Snapshot.rivals[l]; rival = if (k == a) b else a }
}

@Composable
fun PulseCard(app: App, onDismiss: () -> Unit, onSwitch: () -> Unit) {
    LaunchedEffect(Unit) { app.spatial.current = "ps" }
    Column(Modifier.at(1120, 40, 510, 260).clip(RoundedCornerShape(16.dp)).background(Color(0xFA071830)).border(2.dp, Ink.Ring, RoundedCornerShape(16.dp)).padding(28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { T("Game Pulse", 22, Modifier.padding(end = 14.dp), color = Ink.Ring, weight = FontWeight.SemiBold); Chip("SIMULATED", 28, 16) }
        T("Knicks vs Celtics", 32, Modifier.padding(top = 10.dp), weight = FontWeight.Bold); T("4th quarter, 2:14 left", 23, Modifier.padding(bottom = 20.dp), color = Ink.Soft)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { Btn("ps", "Switch to game", primary = true, layer = 1, scroll = false, onOk = onSwitch); Btn("pd", "Dismiss", layer = 1, scroll = false, onOk = onDismiss) }
    }
}

@Composable
private fun GameCard(app: App, i: Int, w: Int = 362) { val m = Matches[i]
    Card("g$i", m.title, w, w * 9 / 16, art(m.art), onOk = { app.go(Route.Game(i)) }) {
        Row(Modifier.padding(12.dp).fillMaxWidth(), Arrangement.SpaceBetween) { if (m.live) Chip("LIVE", 28, 17) else Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xD9040A16)).padding(horizontal = 10.dp, vertical = 3.dp)) { T(m.time, 17, weight = FontWeight.SemiBold) }; Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xD9040A16)).padding(horizontal = 10.dp, vertical = 3.dp)) { T(m.league, 17, weight = FontWeight.SemiBold) } }
        Row(Modifier.align(Alignment.BottomStart).padding(16.dp).fillMaxWidth(), Arrangement.SpaceBetween) { T(m.title, 23, Modifier.weight(1f), weight = FontWeight.SemiBold); T(if (m.live && !app.prefs.hideScores) m.score!! else if (m.title in app.prefs.games) "★" else if (m.title in app.prefs.events) "✓" else "", 23, weight = FontWeight.Bold) }
    }
}

@Composable
private fun Games(app: App, title: String, ids: List<Int>, shield: Boolean = false) { if (ids.isEmpty()) return
    Row(Modifier.padding(start = 55.dp, end = 35.dp, top = 12.dp).fillMaxWidth().height(54.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { T(title, 31, weight = FontWeight.SemiBold); if (shield) Btn("shield", if (app.prefs.hideScores) "Scores hidden" else "Scores visible", Icons.Eye, small = true) { app.prefs.flipScores() } }
    ids.chunked(4).forEach { r -> Row(Modifier.padding(horizontal = 45.dp, vertical = 12.dp), Arrangement.spacedBy(18.dp)) { r.forEach { GameCard(app, it) } } }
}

@Composable
fun BoxScope.SportsPage(app: App, r: Route.Sports, s: LiveSnapshot) {
    val m = app.sports
    var page by remember { mutableIntStateOf(r.page) }
    val lead = if (m.filter < 0) 0 else m.filter
    LaunchedEffect(Unit) { m.load(app.context) }
    if (page == 0) Hero(art(Matches[lead].art), 640, 560)
    Head("Sports", listOf("Tonight", "Calendar", "Following")[page], s); Start(app, "open")
    Column(Modifier.at(85, 70, 1587, 871).verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(start = 45.dp, top = 6.dp), Arrangement.spacedBy(12.dp)) { listOf("Tonight", "Calendar", "Following").forEachIndexed { i, t -> Tab("pg$i", t, page == i) { page = i; r.page = i } }; Tab("teams", "Teams", false) { app.go(Route.Teams()) }; Tab("vids", "My videos", false) { app.go(Route.Videos()) } }
        when (page) {
            0 -> { val g = Matches[lead]
                Column(Modifier.padding(start = 55.dp, top = 28.dp, bottom = 20.dp)) {
                    T("${g.league}   /   ${if (g.live) "On now" else "Up next"}", 21, color = Ink.Ring, weight = FontWeight.SemiBold); T(g.title, 62, weight = FontWeight.Bold)
                    Row(Modifier.padding(vertical = 14.dp).height(36.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) { if (g.live) Chip("LIVE", 34, 21, dot = true); T(listOfNotNull(g.time, g.score.takeIf { !app.prefs.hideScores }, g.place).joinToString("   •   "), 23); Chip("SIMULATED", 30, 17) }
                    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(18.dp)) {
                        Btn("open", "Game center", Icons.Play, true, true) { app.go(Route.Game(lead)) }; val on = g.title in app.prefs.games; Btn("fol", if (on) "Following" else "Follow", Icons.Star, fillIcon = on) { app.prefs.game(g.title) }
                        Btn("mv", "Multiview", Icons.Quad) { app.go(Route.Multiview(listOf("demo-502", "demo-201", "demo-202", "demo-301"))) }
                    }
                }
                Row(Modifier.padding(start = 55.dp, bottom = 8.dp, top = 18.dp), Arrangement.spacedBy(11.dp)) { Btn("f-1", "All sports", small = true, on = m.filter < 0) { m.filter = -1 }; Matches.forEachIndexed { i, x -> Btn("f$i", x.league, small = true, on = m.filter == i) { m.filter = i } } }
                if (m.filter < 0) { Games(app, "Live now", listOf(0, 1, 2, 3), true); Games(app, "Up next", listOf(4, 5, 6)); Games(app, "Tomorrow", listOf(7, 8)) } else { Games(app, "${Matches[lead].league} spotlight", listOf(lead), true); Games(app, "Around the leagues", Matches.indices.filter { it != lead }.take(4)) }
            }
            1 -> { Games(app, "On now", listOf(0, 1, 2, 3), true); Games(app, "Later tonight", listOf(4, 5, 6)); Games(app, "Tomorrow", listOf(7, 8)); val e = Matches.indices.filter { Matches[it].title in app.prefs.events }; if (e.isEmpty()) T("Save an upcoming event to see it here.", 24, Modifier.padding(start = 55.dp, top = 20.dp), color = Ink.Soft) else Games2(app, "Saved events", e) }
            else -> { val g = Matches.indices.filter { Matches[it].title in app.prefs.games }; val t = m.teams.filter { it.key in app.prefs.teams }
                if (t.isNotEmpty()) { T("Your teams", 31, Modifier.padding(start = 55.dp, top = 24.dp), weight = FontWeight.SemiBold); TeamGrid(app, t) }
                if (g.isEmpty()) T("Choose Follow on a game to add it here.", 24, Modifier.padding(start = 55.dp, top = 20.dp), color = Ink.Soft) else Games(app, "Your matchups", g, true) }
        }
        Spacer(Modifier.height(50.dp))
    }
}
@Composable private fun Games2(app: App, title: String, ids: List<Int>) { T(title, 31, Modifier.padding(start = 55.dp, top = 24.dp, bottom = 6.dp), weight = FontWeight.SemiBold); Row(Modifier.padding(horizontal = 45.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp)) { ids.forEach { i -> Btn("sv$i", Matches[i].title, Icons.Check, small = true) { app.go(Route.Game(i)) } } } }

private fun feeds(g: Match) = listOf(Triple(g.station, "Home broadcast", listOf("1080p", "5.1")), Triple(if (g.league == "NBA") "NBC Sports Boston" else "Away feed", "Away broadcast", listOf("1080p", "5.1")), Triple("ESPN Deportes", "Spanish broadcast", listOf("720p", "Stereo")))

@Composable
private fun StatRows(app: App, g: Match, layer: Int = 0) {
    if (app.prefs.hideScores) { T("Results and stats are hidden to prevent spoilers.", 24, Modifier.padding(bottom = 18.dp), color = Ink.Soft, lines = 2); Btn("reveal", "Reveal scores", Icons.Eye, small = true, layer = layer) { app.prefs.flipScores() }; return }
    if (g.stats.isEmpty()) { T("Stats appear when the event starts.", 24, color = Ink.Soft); return }
    T(g.title.replace(" vs ", "   ${g.score}   "), 30, Modifier.padding(bottom = 18.dp), weight = FontWeight.Bold)
    g.stats.forEach { (a, t, b) -> Row(Modifier.padding(vertical = 10.dp).fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Bar(a.toFloat() / (a + b), Modifier.weight(1f).height(9.dp), color = Color(0xFF2E8CFF)); T("$a", 22, weight = FontWeight.Bold); T(t, 22, color = Ink.Soft); T("$b", 22, weight = FontWeight.Bold); Bar(b.toFloat() / (a + b), Modifier.weight(1f).height(9.dp), color = Color(0xFF2FD28A)) } }
}

@Composable
fun BoxScope.GamePage(app: App, r: Route.Game, s: LiveSnapshot) {
    val g = Matches[r.i]; val m = app.sports
    var tab by remember { mutableIntStateOf(r.tab) }
    Hero(art(g.art), 640, 520); Head("Sports", g.league, s); Start(app, if (g.live) "watch" else "save")
    LaunchedEffect(Unit) { m.load(app.context) }
    TC("${g.league}   /   ${if (g.live) "On now" else "Up next"}", 140, 122, 21, FontWeight.SemiBold, Ink.Ring); TC(g.title, 138, 180, 62, FontWeight.Bold)
    Row(Modifier.at(140, 226).height(38.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) { if (g.live) Chip("LIVE", 34, 21, dot = true); T(listOfNotNull(g.time, g.score.takeIf { !app.prefs.hideScores }, g.place).joinToString("   •   "), 23); Chip("SIMULATED", 30, 17) }
    Row(Modifier.at(140, 290), Arrangement.spacedBy(18.dp)) {
        if (g.live) Btn("watch", "Watch demo", Icons.Play, true, true) { app.go(Route.GamePlayer(r.i)) } else { val on = g.title in app.prefs.events; Btn("save", if (on) "Saved to calendar" else "Save event", if (on) Icons.Check else Icons.Plus, true) { app.prefs.event(g.title) } }
        val on = g.title in app.prefs.games; Btn("fol", if (on) "Following" else "Follow", Icons.Star, fillIcon = on) { app.prefs.game(g.title) }
        Btn("sh", if (app.prefs.hideScores) "Scores hidden" else "Scores visible", Icons.Eye) { app.prefs.flipScores() }
    }
    Column(Modifier.at(140, 400).width(1500.dp)) {
        if (g.live) { T("Choose broadcast", 31, Modifier.padding(bottom = 14.dp), weight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { feeds(g).forEachIndexed { i, (n, d, c) -> Spot("b$i", Modifier.size(486.dp, 150.dp), "$n, $d", onOk = { m.feed = i }) { f -> Column(Modifier.fillMaxSize().ring(f, 12, width = 3).clip(RoundedCornerShape(12.dp)).background(if (m.feed == i) Brush.linearGradient(listOf(Color(0xFF0E56D8), Color(0xFF0A2F8A))) else Brush.linearGradient(listOf(Color(0xFF14233F), Color(0xFF0B1630)))).border(2.dp, if (f) Ink.Ring else Color(0xFF3A4F78), RoundedCornerShape(12.dp)).padding(20.dp)) { T(n, 28, weight = FontWeight.Bold); T(d, 20, Modifier.padding(bottom = 12.dp), color = Ink.Soft); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { c.forEach { Chip(it, 30, 18) } } } } } } }
        Row(Modifier.padding(vertical = 22.dp), Arrangement.spacedBy(12.dp)) { listOf("Event info", "GameCast", "Schedule").forEachIndexed { i, t -> Btn("t$i", t, small = true, on = tab == i) { tab = i; r.tab = i } }
            val l = Snapshot.leagues.indexOf(g.league.replace("Soccer", "La Liga")); if (l >= 0) listOf(Snapshot.rivals[l].first, Snapshot.rivals[l].second).forEach { k -> m.team(k)?.let { t -> Btn("rk$k", "${t.abbr} roster", Icons.People, small = true) { m.open(k); m.view = 2; app.go(Route.Teams()) } } } }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A1730)).border(1.5.dp, Ink.Line, RoundedCornerShape(12.dp)).padding(26.dp)) { when (tab) { 0 -> T(listOf(g.place, g.time, if (g.live) feeds(g)[m.feed].first + "   •   Simulated broadcast" else "Upcoming event").joinToString("   •   "), 23); 1 -> Column(Modifier.width(760.dp)) { StatRows(app, g) }; else -> Column { Matches.filter { !it.live }.forEach { T("${it.time}     ${it.title}", 22, Modifier.padding(vertical = 4.dp)) } } } }
    }
}

@Composable
fun BoxScope.GamePlayerPage(app: App, r: Route.GamePlayer, s: LiveSnapshot) {
    var i by remember { mutableIntStateOf(r.i) }; val g = Matches[i]; val m = app.sports; val st by app.owner.state.collectAsState()
    LaunchedEffect(i) { app.owner.play(app.clip(listOf("msg", "yes", "natgeo", "espn").getOrElse(i) { "msg" }), true) }
    DisposableEffect(Unit) { onDispose { app.owner.stop(); m.dialog = null } }
    app.owner.Surface(Modifier.size(1672.dp, 940.5.dp)); Start(app, "bc")
    Spacer(Modifier.at(0, 720, 1672, 221).background(Color(0xFF02060D)))
    Row(Modifier.at(46, 744).height(46.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { T(g.title, 36, weight = FontWeight.Bold); if (!app.prefs.hideScores && g.score != null) T(g.score, 32, color = Ink.Ring, weight = FontWeight.Bold); StreamChips(st.info, 30, 19, 12); Chip("SIMULATED", 28, 16); T(feeds(g)[m.feed].first, 22, color = Ink.Soft) }
    Row(Modifier.at(46, 830), Arrangement.spacedBy(16.dp)) {
        Btn("bc", "Broadcasts", Icons.Waves, true, scroll = false) { m.dialog = "feeds" }; Btn("lg", "Last game", Icons.Swap, scroll = false) { val o = app.lastGame; app.lastGame = i; i = o }
        Btn("gc", "GameCast", Icons.Bars, scroll = false) { m.dialog = "cast" }; Btn("mv", "Multiview", Icons.Quad, scroll = false) { app.go(Route.Multiview(listOf("demo-502", "demo-201", "demo-202", "demo-301"))) }
        Btn("rs", if (r.resume) "Resume video" else "Back to game", Icons.Back, scroll = false) { app.back() }
    }
    m.dialog?.let { d -> LaunchedEffect(d) { app.spatial.current = "cl" }; DisposableEffect(d) { onDispose { app.spatial.current = if (d == "cast") "gc" else "bc" } }
        Column(Modifier.at(1040, 0, 632, 941).background(Color(0xFF07101F)).padding(36.dp)) { Btn("cl", "Close", Icons.Back, small = true, layer = 1, scroll = false) { m.dialog = null }; T(if (d == "cast") "GameCast" else "Broadcasts", 38, Modifier.padding(vertical = 22.dp), weight = FontWeight.Bold)
            if (d == "cast") StatRows(app, g, 1) else feeds(g).forEachIndexed { j, (n, _, c) -> Spot("fd$j", Modifier.fillMaxWidth(), n, 1, onOk = { m.feed = j; m.dialog = null }) { on -> ListButton("$n     ${c.joinToString("  ")}", on, m.feed == j) } } } }
}

@Composable
private fun TeamGrid(app: App, teams: List<Team>) { teams.chunked(3).forEach { row -> Row(Modifier.padding(horizontal = 45.dp, vertical = 9.dp), Arrangement.spacedBy(18.dp)) { row.forEach { t ->
    Spot("tm${t.key}", Modifier.size(494.dp, 122.dp), t.name, onOk = { app.sports.open(t.key); app.sports.view = 2; if (app.route !is Route.Teams) app.go(Route.Teams()) else app.spatial.current = "v2" }) { on -> Box(Modifier.fillMaxSize().ring(on, 12, width = 3).clip(RoundedCornerShape(12.dp)).background(Brush.horizontalGradient(listOf(t.color.copy(alpha = .85f), t.color.copy(alpha = .35f)))).border(2.dp, if (on) Ink.Ring else Color(0x55FFFFFF), RoundedCornerShape(12.dp))) {
        Art(t.logo, Modifier.at(320, -25, 180, 180).alpha(.18f), ContentScale.Fit); if (t.logo != null) Art(t.logo, Modifier.at(20, 26, 70, 70), ContentScale.Fit); TC(t.name, 108, 48, 25, FontWeight.SemiBold, width = 340); TC(t.stats.take(if (t.league > 1) 3 else 2).joinToString(" – ") + "   •   " + (if (t.league == 3) "Rank " else "Seed ") + t.rank, 108, 82, 19, color = Color(0xFFD9E2F2)); if (t.key in app.prefs.teams) Glyph(Icons.Star, 24, Modifier.at(452, 14), Ink.Gold, fill = true) } }
} } } }

@Composable
fun BoxScope.TeamsPage(app: App, s: LiveSnapshot) {
    val m = app.sports; var person by remember { mutableIntStateOf(-1) }; var picker by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { m.load(app.context) }
    val t = m.team(m.club); if (t == null) { Head("Sports", "Teams", s); TC("Loading teams", 140, 200, 30); return }
    val l = t.league; val lg = m.teams.filter { it.league == l }; val groups = lg.map { it.group }.distinct(); val same = lg.filter { it.group == t.group }.sortedBy { it.rank }
    Start(app, "v${m.view}")
    if (m.view != 3) { Hero(if (t.key == "0_18") art("garden") else art("lights"), 560, 470); if (t.key != "0_18" && t.logo != null) Art(t.logo, Modifier.at(1180, 90, 300, 300).alpha(.9f), ContentScale.Fit) }
    Row(Modifier.at(135, 14), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Btn("bk", "", Icons.Back, small = true) { app.back() }; T("SPORTS", 26, Modifier.padding(horizontal = 14.dp), family = Poster); Snapshot.leagues.forEachIndexed { i, n -> Btn("lg$i", n, small = true, on = l == i) { m.open(Snapshot.rivals[i].first) } } }
    Box(Modifier.at(1290, 20).clip(RoundedCornerShape(8.dp)).background(Color(0xE6040A16)).padding(horizontal = 16.dp, vertical = 6.dp)) { T("Saved ESPN copy, Dec 24, 2026", 19, color = Ink.Soft) }
    val top = if (m.view == 3) 84 else 372
    if (m.view != 3) {
        if (t.logo != null) Art(t.logo, Modifier.at(140, 92, 56, 56), ContentScale.Fit); TC("${t.group.uppercase()}    ◆    ${if (l == 3) "RANK" else "SEED"} ${t.rank}", 212, 121, 19, FontWeight.SemiBold, Color(0xFFD5DEEE), spacing = 2)
        TC(t.name.uppercase(), 140, 206, if (t.name.length > 21) 62 else 80, FontWeight.Normal, family = Poster, width = 1000)
        Row(Modifier.at(142, 262).height(36.dp), Arrangement.spacedBy(26.dp), Alignment.CenterVertically) { t.stats.forEachIndexed { i, v -> Row(verticalAlignment = Alignment.CenterVertically) { T(v, 25, weight = FontWeight.Bold); T(Snapshot.labels[l].getOrElse(i) { "" }, 15, Modifier.padding(start = 7.dp), color = Ink.Soft) } } }
        val f = t.key in app.prefs.teams; Btn("fl", if (f) "Following" else "Follow team", Icons.Star, on = f, small = true, fillIcon = f, modifier = Modifier.at(140, 314)) { app.prefs.team(t.key) }
    }
    Row(Modifier.at(128, top), Arrangement.spacedBy(16.dp)) { listOf("Teams", "Standings", "Roster  ${t.players.size}", "Compare").forEachIndexed { i, n -> Tab("v$i", n, m.view == i) { m.view = i } } }
    val positions = listOf("All") + t.players.map { it.pos }.distinct()
    Row(Modifier.at(760, top + 2, 900, 50).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(9.dp)) { if (m.view == 2) positions.forEach { p -> Btn("po$p", p, small = true, on = m.pos == p) { m.pos = p } } else if (m.view != 3 && groups.size > 1) groups.forEach { g -> Btn("gr$g", g.replace(" Conference", "").replace("American Football", "AFC").replace("National Football", "NFC"), small = true, on = g == t.group) { lg.filter { it.group == g }.minByOrNull { it.rank }?.let { m.open(it.key) } } } }
    val y = top + 64
    when (m.view) {
        0 -> Column(Modifier.at(85, y, 1587, 941 - y).verticalScroll(rememberScrollState())) { TeamGrid(app, same); Spacer(Modifier.height(40.dp)) }
        1 -> Column(Modifier.at(130, y, 1520, 941 - y).verticalScroll(rememberScrollState())) {
            val w = 96
            @Composable fun line(a: String, logo: String?, n: String, v: List<String>, head: Boolean) = Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) { val c = if (head) Ink.Dim else Color.White; val z = if (head) 18 else 22; T(a, z, Modifier.width(70.dp), color = c); if (logo != null) Art(logo, Modifier.size(36.dp), ContentScale.Fit); T(n, z, Modifier.padding(start = 14.dp).weight(1f), color = c, weight = FontWeight.SemiBold); v.forEach { T(it, z, Modifier.width(w.dp), color = if (head) c else if (Regex("W\\d+").matches(it)) Color(0xFF3FE08F) else if (Regex("L\\d+").matches(it)) Color(0xFFFF7A70) else c) } }
            Box(Modifier.fillMaxWidth().height(36.dp)) { line(if (l == 3) "Rank" else "Seed", null, "Team", Snapshot.labels[l], true) }
            same.forEach { x -> Spot("st${x.key}", Modifier.padding(horizontal = 8.dp, vertical = 5.dp).fillMaxWidth().height(56.dp), x.name, onOk = { m.open(x.key); m.view = 2; app.spatial.current = "v2" }) { on -> Box(Modifier.fillMaxSize().ring(on, 8, width = 3).clip(RoundedCornerShape(8.dp)).background(if (x.key == t.key) Color(0xFF123E92) else Color(0xFF0B1730))) { line("${x.rank}", x.logo, x.name, x.stats, false) } } }
            Spacer(Modifier.height(40.dp))
        }
        2 -> Column(Modifier.at(85, y, 1587, 941 - y).verticalScroll(rememberScrollState())) {
            val list = t.players.withIndex().filter { m.pos == "All" || it.value.pos == m.pos }.sortedBy { if (it.value.face.isEmpty()) 1 else 0 }
            if (list.isEmpty()) T("No roster in this saved copy.", 26, Modifier.padding(55.dp), color = Ink.Soft)
            list.chunked(5).forEach { r -> Row(Modifier.padding(horizontal = 45.dp, vertical = 9.dp), Arrangement.spacedBy(16.dp)) { r.forEach { (i, p) -> Spot("pl$i", Modifier.size(290.dp, 232.dp), "${p.name}, number ${p.number}", onOk = { person = i }) { on -> Box(Modifier.fillMaxSize().ring(on, 12, width = 3).clip(RoundedCornerShape(12.dp)).background(Brush.verticalGradient(listOf(t.color.copy(alpha = .75f), Color(0xFF0A1530)))).border(2.dp, if (on) Ink.Ring else Color(0x44FFFFFF), RoundedCornerShape(12.dp))) {
                T(p.number, 84, Modifier.at(12, -6), family = Poster, color = Color(0x44FFFFFF)); if (p.face.isNotEmpty()) Art(p.face, Modifier.at(40, 18, 230, 168), ContentScale.Fit, Alignment.BottomCenter) else if (t.logo != null) Art(t.logo, Modifier.at(110, 46, 110, 110).alpha(.35f), ContentScale.Fit)
                Spacer(Modifier.fillMaxSize().background(Brush.verticalGradient(.55f to Color.Transparent, .85f to Color(0xF2050B18)))); T(p.pos, 18, Modifier.align(Alignment.TopEnd).padding(12.dp), weight = FontWeight.Bold); Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) { T(p.name, 21, weight = FontWeight.SemiBold); T("#${p.number}   •   ${p.height}", 17, color = Ink.Soft) } } } } } }
            Spacer(Modifier.height(40.dp))
        }
        else -> { val u = m.team(m.rival) ?: lg.first { it != t }; val a = Snapshot.compare(t); val b = Snapshot.compare(u); val unit = listOf("Points", "Runs", "Goals", "Goals", "Points")[l]
            Box(Modifier.at(130, y + 6, 1520, 400).clip(RoundedCornerShape(14.dp)).background(Brush.horizontalGradient(listOf(t.color, Color(0xFF050B18), u.color)))) { if (setOf(t.key, u.key) == setOf("0_18", "0_2") && t.key == "0_18") Art(art("rivalry"), Modifier.fillMaxSize()) else { Art(t.logo, Modifier.at(90, 40, 240, 240).alpha(.8f), ContentScale.Fit); Art(u.logo, Modifier.at(1190, 40, 240, 240).alpha(.8f), ContentScale.Fit) }; T("VS", 86, Modifier.align(Alignment.Center), family = Poster, color = Color(0xFFBFE3FF)) }
            listOf(t to 150, u to 1090).forEachIndexed { i, (x, px) -> Spot("sd$i", Modifier.at(px, y + 300, 540, 92), "Change ${x.name}", onOk = { picker = i + 1 }) { on -> Row(Modifier.fillMaxSize().ring(on, 12, width = 3).clip(RoundedCornerShape(12.dp)).background(Color(0xE6061022)).border(2.dp, if (on) Ink.Ring else Color(0xFF3A4F78), RoundedCornerShape(12.dp)).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) { Art(x.logo, Modifier.size(56.dp), ContentScale.Fit); Column(Modifier.padding(start = 16.dp).weight(1f)) { T(x.name, 25, weight = FontWeight.SemiBold); T(x.stats.take(if (l > 1) 3 else 2).joinToString(" – "), 18, color = Ink.Soft) }; Glyph(Icons.Down, 24) } } }
            TC("Season comparison", 140, y + 436, 28, FontWeight.SemiBold); TC("${t.abbr}   /   ${u.abbr}", 1645, y + 436, 20, color = Ink.Soft, right = true)
            listOf("Wins", "Losses", "Games won", "$unit per game", "$unit allowed per game").forEachIndexed { i, n -> val mx = maxOf(a[i], b[i], .001); fun f(v: Double) = (if (i < 2) "%.0f" else "%.1f").format(v) + if (i == 2) "%" else ""
                Row(Modifier.at(140, y + 462 + i * 58, 1505, 50), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) { T(f(a[i]), 23, Modifier.width(90.dp), weight = FontWeight.Bold); Bar((a[i] / mx).toFloat(), Modifier.weight(1f).height(9.dp), color = Color(0xFF2E8CFF)); Box(Modifier.width(300.dp), Alignment.Center) { T(n, 21, color = Ink.Soft) }; Bar((b[i] / mx).toFloat(), Modifier.weight(1f).height(9.dp), color = Color(0xFF2FD28A)); T(f(b[i]), 23, Modifier.width(90.dp), weight = FontWeight.Bold) } }
        }
    }
    if (person >= 0) { val seq = t.players.indices.filter { m.pos == "All" || t.players[it].pos == m.pos }; val p = t.players[person]; val at = seq.indexOf(person); fun shut() { app.spatial.current = "pl$person"; person = -1 }
        LaunchedEffect(Unit) { app.spatial.current = "bioX"; m.dialog = "bio" }; LaunchedEffect(m.dialog) { if (m.dialog == null && app.spatial.current?.startsWith("bio") == true && person >= 0) { kotlinx.coroutines.delay(60); if (m.dialog == null) shut() } }
        Spacer(Modifier.fillMaxSize().background(Color(0xD9000510)))
        Box(Modifier.align(Alignment.Center).size(1140.dp, 580.dp).clip(RoundedCornerShape(18.dp)).background(Brush.horizontalGradient(listOf(t.color, Color(0xFF0A1428), Color(0xFF0A1428)))).border(2.dp, Color(0xFF3A5C96), RoundedCornerShape(18.dp))) {
            T(p.number, 230, Modifier.at(150, 0), family = Poster, color = Color(0x40FFFFFF)); if (p.face.isNotEmpty()) Art(p.face, Modifier.at(10, 120, 540, 460), ContentScale.Fit, Alignment.BottomCenter) else Art(t.logo, Modifier.at(130, 160, 290, 290), ContentScale.Fit)
            Column(Modifier.at(580, 44).width(520.dp)) { T(t.name.uppercase(), 19, color = Ink.Soft, spacing = 1); T(p.name.uppercase(), 52, family = Poster, weight = FontWeight.Normal)
                Row(Modifier.padding(vertical = 18.dp), Arrangement.spacedBy(36.dp)) { listOf("Jersey" to p.number, "Position" to p.pos, "Height" to p.height, "Age" to p.age).forEach { (k, v) -> Column { T(k, 17, color = Ink.Soft); T(v, 25, weight = FontWeight.Bold) } } }
                listOf("Position" to p.role, "Weight" to p.weight, "College" to p.college, "Debut" to p.debut).filter { it.second != "—" && it.second.isNotEmpty() }.forEach { (k, v) -> Row(Modifier.padding(vertical = 8.dp).fillMaxWidth(), Arrangement.SpaceBetween) { T(k, 20, color = Ink.Soft); T(v, 20, weight = FontWeight.SemiBold) } }
                Row(Modifier.padding(top = 20.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Btn("bioP", "Previous", layer = 1, small = true, scroll = false) { person = seq[(at + seq.size - 1) % seq.size] }; Btn("bioX", "Close", primary = true, layer = 1, small = true, scroll = false) { m.dialog = null }; Btn("bioN", "Next", layer = 1, small = true, scroll = false) { person = seq[(at + 1) % seq.size] }; T("${at + 1} / ${seq.size}", 19, color = Ink.Soft) } } } }
    if (picker > 0) { LaunchedEffect(Unit) { m.dialog = "pick"; app.spatial.current = "ck0" }; LaunchedEffect(m.dialog) { if (m.dialog == null && app.spatial.current?.startsWith("ck") == true) { kotlinx.coroutines.delay(60); if (m.dialog == null) { app.spatial.current = "sd${picker - 1}"; picker = 0 } } }
        Spacer(Modifier.fillMaxSize().background(Color(0xD9000510)))
        Column(Modifier.align(Alignment.Center).size(1240.dp, 780.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF07152F)).padding(30.dp)) { T("Choose ${if (picker == 1) "left" else "right"} team", 32, Modifier.padding(bottom = 16.dp), weight = FontWeight.Bold)
            Column(Modifier.verticalScroll(rememberScrollState())) { val other = if (picker == 1) m.rival else m.club; lg.filter { it.key != other }.sortedBy { it.name }.withIndex().chunked(3).forEach { r -> Row { r.forEach { (i, x) -> Spot("ck$i", Modifier.padding(6.dp).width(376.dp), x.name, 1, onOk = { if (picker == 1) m.club = x.key else m.rival = x.key; m.dialog = null }) { on -> ListButton(x.name, on) } } } } } } }
}

@Composable
fun BoxScope.VideosPage(app: App, s: LiveSnapshot) {
    Head("Sports", "My videos", s); Start(app, "open")
    Column(Modifier.at(140, 110).width(1300.dp)) { T("Your own videos", 52, weight = FontWeight.Bold); T("Pick videos stored on this device. They stay on it and are forgotten when you close the app.", 24, Modifier.padding(vertical = 14.dp), color = Ink.Soft); Btn("open", "Open videos", Icons.Plus, true) { app.pickVideos() }; Spacer(Modifier.height(24.dp)); app.videos.forEachIndexed { i, (u, n) -> Btn("v$i", n, Icons.Play, modifier = Modifier.padding(vertical = 8.dp)) { app.go(Route.LocalVideo(u, n)) } } }
}

@Composable
fun BoxScope.LocalVideoPage(app: App, r: Route.LocalVideo) {
    val st by app.owner.state.collectAsState(); val p = app.owner.player
    LaunchedEffect(r) { app.owner.play(Uri.parse(r.uri), false) }; DisposableEffect(r) { onDispose { app.owner.stop() } }
    val w = st.info?.width ?: 16; val h = st.info?.height ?: 9; val k = minOf(1672f / w, 940.5f / h)
    app.owner.Surface(Modifier.align(Alignment.Center).size((w * k).dp, (h * k).dp)); Start(app, "pp")
    Spacer(Modifier.at(0, 800, 1672, 141).background(Color(0xFF02060D))); TC(r.name, 46, 866, 28, FontWeight.SemiBold, width = 700); Row(Modifier.at(800, 850).height(36.dp), verticalAlignment = Alignment.CenterVertically) { StreamChips(st.info, 32, 20, 12); if (st.error != null) T(st.error!!, 22, color = Ink.Gold) }
    Row(Modifier.at(1200, 838), Arrangement.spacedBy(14.dp)) { Btn("pp", "Play / Pause", primary = true, scroll = false) { if (p.playWhenReady) p.pause() else p.play() }; Btn("m", "−10", scroll = false) { p.seekTo(maxOf(0, p.currentPosition - 10_000)) }; Btn("p", "+10", scroll = false) { p.seekTo(p.currentPosition + 10_000) } }
}
