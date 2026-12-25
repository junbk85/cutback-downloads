package studio.cutback.ui.shell

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.cutback.ui.*
import studio.cutback.ui.demo.DemoData.art

data class Source(val name: String, val chips: List<String>)
data class Film(val id: String, val title: String, val year: Int, val length: String, val rating: String, val genre: String, val story: String, val by: String, val poster: String, val hero: String, val cast: List<Int> = emptyList(), val sources: List<Source>, val chapters: List<String> = emptyList())

/** Sample catalogue for the Cinema designs. Real titles and artwork stand in for whatever your own services return. */
object DemoFilms {
    /** The one sample video every film plays. */
    const val LENGTH = 180_000L
    private fun src(vararg first: String) = listOf(Source("Home server · HEVC", first.toList()), Source("Home server · AVC", listOf("1080p", "5.1")), Source("Travel copy · AVC", listOf("720p", "Stereo")))
    val all = listOf(
        Film("interstellar", "Interstellar", 2014, "2h 49m", "PG-13", "Sci-Fi", "A pilot journeys beyond our solar system to find a new home for humanity.", "Christopher Nolan", "poster_interstellar", "interstellar_hero", listOf(0, 1), src("4K", "HDR10", "5.1"), listOf("ch1", "ch2", "ch3", "ch4")),
        Film("dune", "Dune: Part Two", 2024, "2h 46m", "PG-13", "Sci-Fi", "Paul Atreides joins the Fremen and must choose between love and the fate of the galaxy.", "Denis Villeneuve", "poster_dune", "dune_coll", sources = src("4K", "Dolby Vision", "5.1"), chapters = listOf("tonight_dune", "dune_mini", "dune_hero", "dune_tile")),
        Film("topgun", "Top Gun: Maverick", 2022, "2h 10m", "PG-13", "Action", "A veteran pilot trains a new class for a mission nobody expects to survive.", "Joseph Kosinski", "poster_topgun", "topgun_scene", sources = src("4K", "HDR10", "5.1")),
        Film("batman", "The Batman", 2022, "2h 56m", "PG-13", "Crime", "In his second year of fighting crime, a detective in a mask follows a killer's riddles.", "Matt Reeves", "poster_batman", "poster_batman", sources = src("4K", "Dolby Vision", "5.1")),
        Film("oppenheimer", "Oppenheimer", 2023, "3h 0m", "R", "Drama", "The physicist who led the race to build the first atomic bomb faces what he made.", "Christopher Nolan", "poster_oppenheimer", "poster_oppenheimer", sources = src("4K", "HDR10", "5.1")),
        Film("bladerunner", "Blade Runner 2049", 2017, "2h 44m", "R", "Sci-Fi", "A young officer uncovers a secret that leads him to a man missing for thirty years.", "Denis Villeneuve", "poster_bladerunner", "poster_bladerunner", sources = src("4K", "Dolby Vision", "5.1")),
    )
    val penguin = Film("penguin", "The Penguin", 2024, "1 season", "TV-MA", "Crime", "Oz Cobb makes a play for control of Gotham's underworld.", "Lauren LeFranc", "penguin_hero", "penguin_hero", sources = src("4K", "Dolby Vision", "5.1"))
    val collection = listOf(2013 to "Prisoners", 2015 to "Sicario", 2016 to "Arrival", 2017 to "Blade Runner 2049", 2021 to "Dune", 2024 to "Dune: Part Two")
    val people = listOf("Matthew McConaughey" to "Actor  •  Producer", "Anne Hathaway" to "Actor", "Christopher Nolan" to "Director")
    val films = listOf("The Lincoln Lawyer" to 2011, "Mud" to 2012, "Dallas Buyers Club" to 2013, "The Wolf of Wall Street" to 2013, "Interstellar" to 2014, "The Gentlemen" to 2019)
    val started = mapOf("interstellar" to 129_000L, "penguin" to 101_000L, "dune" to 45_000L, "topgun" to 118_000L)
    fun of(id: String) = all.firstOrNull { it.id == id } ?: penguin
}

@Composable
private fun Chips(f: Film, i: Int, h: Int = 36, size: Int = 21) = Row(Modifier.height(h.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { f.sources[i].chips.forEach { Chip(it, h, size) } }

private fun leftOf(app: App, f: String): String? { val at = app.prefs.position(f); return if (at in 5_000..(DemoFilms.LENGTH - 5_000)) mmss(DemoFilms.LENGTH - at) + " left" else null }
fun mmss(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }

@Composable
private fun BoxScope.TitleBlock(app: App, f: Film, y: Int = 100, story: Boolean = false) {
    TC(f.title.uppercase(), 140, y + 50, if (f.title.length > 16) 44 else 54, FontWeight.Medium, spacing = if (f.title.length > 16) 3 else 10, width = 1000)
    TC(listOf(f.year.toString(), f.length, f.rating, f.genre).joinToString("     •     "), 143, y + 110, 24, FontWeight.Normal)
    Box(Modifier.at(143, y + 146)) { Chips(f, app.prefs.source(f.id)) }
    if (story) { T(f.story, 25, Modifier.at(143, y + 206).width(640.dp), weight = FontWeight.Normal, lines = 3, height = 34); T("Directed by ${f.by}", 22, Modifier.at(143, y + 320), color = Ink.Soft) }
}

@Composable
private fun Actions(app: App, f: Film, x: Int, y: Int, over: Boolean) {
    val at = app.prefs.position(f.id)
    val left = leftOf(app, f.id)
    Row(Modifier.at(x, y), Arrangement.spacedBy(20.dp)) {
        Btn("play", if (left != null) "Resume" else "Play", Icons.Play, true, true) { app.go(Route.Film(f.id, if (left != null) at else 0)) }
        if (over && left != null) Btn("over", "Start over", Icons.Restart) { app.go(Route.Film(f.id, 0)) }
        Btn("list", "Watchlist", if (f.id in app.prefs.watchlist) Icons.Check else Icons.Plus) { app.prefs.watch(f.id) }
        if (over) Btn("sources", "Sources", Icons.Layers) { app.go(Route.Sources(f.id)) }
    }
    if (left != null) Row(Modifier.at(x, y + 74).height(30.dp), verticalAlignment = Alignment.CenterVertically) { Bar(at.toFloat() / DemoFilms.LENGTH, Modifier.size(390.dp, 8.dp)); T(left, 20, Modifier.padding(start = 18.dp)) }
}

@Composable
private fun Posters(app: App, films: List<Film>, y: Int, onMove: (Film) -> Unit) = Row(Modifier.at(112, y, 1560, 400).horizontalScroll(rememberScrollState()).padding(18.dp), Arrangement.spacedBy(14.dp)) {
    films.forEach { f -> Card("p_${f.id}", f.title, 240, 360, art(f.poster), hold = { app.prefs.watch(f.id) }, moved = { onMove(f) }, shade = false, onOk = { app.go(Route.Details(f.id)) }) {
        Row(Modifier.align(Alignment.TopCenter).padding(top = 12.dp), Arrangement.spacedBy(6.dp)) { f.sources[app.prefs.source(f.id)].chips.forEach { Chip(it.replace("Dolby Vision", "Dolby V"), 26, 15) } }
        val at = app.prefs.position(f.id); if (at > 5000) Bar(at.toFloat() / DemoFilms.LENGTH, Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth().height(7.dp))
    } }
}

@Composable
fun BoxScope.DiscoverPage(app: App, r: Route.Discover, s: LiveSnapshot) {
    var f by remember { mutableStateOf(DemoFilms.all[0]) }
    var tab by remember { mutableIntStateOf(r.tab) }
    var genre by remember { mutableStateOf<String?>(null) }
    if (tab == 1) Hero(art("dune_coll"), 640, 560) else Hero(art(f.hero), 600, 560)
    Head("Movies", listOf("Discover", "Collections", "Genres", "Years", "Watchlist")[tab], s); Start(app, "p_interstellar")
    TitleBlock(app, if (tab == 1) DemoFilms.of("dune") else f); Actions(app, if (tab == 1) DemoFilms.of("dune") else f, 140, 308, false)
    Row(Modifier.at(130, 418), Arrangement.spacedBy(26.dp)) { listOf("Discover", "Collections", "Genres", "Years", "Watchlist").forEachIndexed { i, t -> Tab("tab$i", t, tab == i) { tab = i; r.tab = i; genre = null } } }
    val list = when (tab) { 2 -> DemoFilms.all.filter { genre == null || it.genre == genre }; 3 -> DemoFilms.all.sortedByDescending { it.year }; 4 -> DemoFilms.all.filter { it.id in app.prefs.watchlist }; else -> DemoFilms.all }
    if (tab == 1) {
        TC("Denis Villeneuve", 140, 512, 30, FontWeight.SemiBold); TC("/     By release year", 400, 512, 24, color = Ink.Soft)
        Row(Modifier.at(112, 530, 1560, 410).padding(18.dp), Arrangement.spacedBy(14.dp)) { DemoFilms.collection.forEachIndexed { i, (y, t) -> Column(horizontalAlignment = Alignment.CenterHorizontally) { T("$y", 23, Modifier.padding(bottom = 10.dp), weight = FontWeight.Bold); Card("c$i", "$t, $y", 240, 330, art("coll${i + 1}"), shade = false, onOk = { DemoFilms.all.firstOrNull { it.title == t }?.let { app.go(Route.Details(it.id)) } ?: run { app.toast = "$t isn't in the sample library" } }) } } }
    } else {
        TC(when (tab) { 0 -> "Trending Movies"; 2 -> genre ?: "All genres"; 3 -> "Newest first"; else -> "Your watchlist" }, 140, 507, 30, FontWeight.SemiBold)
        if (tab == 2) Row(Modifier.at(420, 484), Arrangement.spacedBy(12.dp)) { DemoFilms.all.map { it.genre }.distinct().forEach { g -> Btn("g_$g", g, small = true, on = genre == g) { genre = if (genre == g) null else g } } }
        else { Spacer(Modifier.at(430, 507, 1110, 2).background(Color(0xFF1B5C9E))); TC("%02d / %02d".format(list.indexOf(f) + 1, list.size), 1645, 507, 22, right = true) }
        if (list.isEmpty()) TC("Nothing saved yet. Choose Watchlist on any film to keep it here.", 140, 600, 25, color = Ink.Soft)
        Posters(app, list, if (tab == 2) 540 else 530) { f = it }
    }
}

@Composable
fun BoxScope.DetailsPage(app: App, r: Route.Details, s: LiveSnapshot) {
    val f = DemoFilms.of(r.film)
    var tab by remember { mutableIntStateOf(r.tab) }
    Hero(art(if (f.id == "interstellar") "interstellar_wave" else f.hero), if (f.hero.startsWith("poster")) 1000 else 640, 640)
    Head("Movies", "Details", s); Start(app, "play")
    TitleBlock(app, f, 90, true); Actions(app, f, 140, 452, true)
    val tabs = listOf("Chapters", "Cast & Crew", "Extras", "More Like This")
    Row(Modifier.at(130, 586), Arrangement.spacedBy(26.dp)) { tabs.forEachIndexed { i, t -> Tab("tab$i", t, tab == i) { tab = i; r.tab = i } } }
    Spacer(Modifier.at(140, 640, 1510, 1.5).background(Ink.Line))
    Row(Modifier.at(108, 664, 1564, 260).horizontalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(14.dp)) {
        when (tab) {
            0 -> if (f.chapters.isEmpty()) T("This source has no chapters.", 25, color = Ink.Soft) else f.chapters.forEachIndexed { i, a -> val at = i * DemoFilms.LENGTH / f.chapters.size; Card("ch$i", "Chapter ${i + 1}", 372, 208, art(a), onOk = { app.go(Route.Film(f.id, at)) }) { Box(Modifier.align(Alignment.BottomEnd).padding(12.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xD9040A16)).padding(horizontal = 9.dp, vertical = 2.dp)) { T(mmss(at), 18) } } }
            1 -> { val ids = if (f.by == "Christopher Nolan") f.cast + 2 else f.cast; if (ids.isEmpty()) T("No cast in the sample data for this film.", 25, color = Ink.Soft); ids.forEach { i -> Card("w$i", DemoFilms.people[i].first, 372, 208, art("person${i + 1}"), onOk = { app.go(Route.Person(i)) }) { T(DemoFilms.people[i].first, 24, Modifier.align(Alignment.BottomStart).padding(16.dp), weight = FontWeight.SemiBold) } } }
            2 -> T("No extras in the sample data for this film.", 25, color = Ink.Soft)
            else -> DemoFilms.all.filter { it != f }.sortedByDescending { (if (it.genre == f.genre) 2 else 0) + (if (it.by == f.by) 1 else 0) }.forEach { x -> Card("m_${x.id}", x.title, 372, 208, art(x.hero), onOk = { app.go(Route.Details(x.id)) }) { T(x.title, 24, Modifier.align(Alignment.BottomStart).padding(16.dp), weight = FontWeight.SemiBold) } }
        }
    }
}

@Composable
fun BoxScope.SourcesPage(app: App, r: Route.Sources, s: LiveSnapshot) {
    val f = DemoFilms.of(r.film)
    var pick by remember { mutableIntStateOf(app.prefs.source(f.id)) }
    Art(art(f.hero), Modifier.at(85, 0, 900, 941)); Spacer(Modifier.at(85, 0, 900, 941).background(Brush.horizontalGradient(.45f to Color(0x33020714), 1f to Ink.Night)))
    Head("Movies", "Sources", s); Start(app, "s$pick")
    TC("Choose source", 900, 250, 46, FontWeight.SemiBold); TC("Sample sources     •     Best match first", 900, 302, 23, color = Ink.Soft)
    f.sources.forEachIndexed { i, x ->
        Spot("s$i", Modifier.at(900, 346 + i * 138, 740, 122), x.name, onOk = { pick = i; app.prefs.source(f.id, i) }) { on ->
            Box(Modifier.fillMaxSize().ring(on, 12, width = 3).clip(RoundedCornerShape(12.dp)).background(if (on) Color(0xFF0B2C5E) else Color(0xE6081428)).border(2.dp, if (on) Ink.Ring else Color(0xFF44587E), RoundedCornerShape(12.dp))) {
                Row(Modifier.at(26, 20).height(36.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { x.chips.forEach { Chip(it, 35, 21) } }
                T(x.name, 24, Modifier.at(26, 70), weight = FontWeight.SemiBold); if (pick == i) TC("✓  Selected", 706, 61, 23, FontWeight.SemiBold, Ink.Ring, right = true)
            }
        }
    }
    Btn("go", "Play this source", Icons.Play, true, true, modifier = Modifier.at(900, 780)) { app.go(Route.Film(f.id, app.prefs.position(f.id))) }
    TC(f.title.uppercase(), 140, 780, 46, spacing = 8, width = 700); TC("${f.year}     •     ${f.length}", 143, 840, 24)
}

@Composable
fun BoxScope.PersonPage(app: App, r: Route.Person, s: LiveSnapshot) {
    val (name, job) = DemoFilms.people[r.id]
    Hero(art(if (r.id == 0) "cast_hero" else "person${r.id + 1}"), 830, 520); Head("Movies", "Cast", s)
    T(name, 66, Modifier.at(140, 100).width(720.dp), weight = FontWeight.Bold, lines = 2, height = 76); TC(job, 143, 290, 27)
    val mine = if (r.id == 0) DemoFilms.films.mapIndexed { i, f -> Triple(f.first, f.second, "film${i + 1}") } else DemoFilms.all.filter { r.id == 1 && it.id == "interstellar" || r.id == 2 && it.by == name }.map { Triple(it.title, it.year, it.poster) }
    Start(app, "fm0")
    Row(Modifier.at(140, 350), Arrangement.spacedBy(18.dp)) { val on = "$name" in app.prefs.people; Btn("follow", if (on) "Following" else "Follow", Icons.Star, fillIcon = on) { app.prefs.person(name) } }
    TC("Selected films", 140, 505, 32, FontWeight.SemiBold); TC("By year", 1645, 505, 23, right = true)
    Row(Modifier.at(112, 526, 1560, 410).horizontalScroll(rememberScrollState()).padding(18.dp), Arrangement.spacedBy(16.dp)) { mine.forEachIndexed { i, (t, y, a) -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Card("fm$i", "$t, $y", 236, 326, art(a), shade = false, onOk = { DemoFilms.all.firstOrNull { it.title == t }?.let { app.go(Route.Details(it.id)) } ?: run { app.toast = "$t isn't in the sample library" } }); T("$y", 22, Modifier.padding(top = 8.dp)) } } }
}

@Composable
fun BoxScope.SeriesPage(app: App, s: LiveSnapshot) {
    val f = DemoFilms.penguin
    Hero(art("penguin_hero"), 700, 520); Head("TV Shows", "In Progress", s); Start(app, "e2")
    TitleBlock(app, f, 80); T(f.story, 24, Modifier.at(143, 274).width(640.dp), weight = FontWeight.Normal, lines = 2, height = 33)
    Actions(app, f, 140, 358, false)
    TC("Season 1", 140, 500, 32, FontWeight.SemiBold); TC("4 of 8 episodes in the sample", 1645, 500, 22, color = Ink.Soft, right = true)
    Row(Modifier.at(112, 520, 1560, 290).horizontalScroll(rememberScrollState()).padding(18.dp), Arrangement.spacedBy(16.dp)) { listOf("After Hours", "Inside Man", "Bliss", "Cent'Anni").forEachIndexed { i, t -> Column { Card("e$i", "Episode ${i + 1}, $t", 368, 207, art("ep${i + 1}"), onOk = { app.go(Route.Film("penguin", if (i == 2) app.prefs.position("penguin") else 0)) }) { if (i < 2) Glyph(Icons.Check, 28, Modifier.align(Alignment.TopEnd).padding(12.dp), stroke = 2.4); if (i == 2) Bar(app.prefs.position("penguin").toFloat() / DemoFilms.LENGTH, Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth().height(7.dp)) }; T("%02d  %s".format(i + 1, t), 24, Modifier.padding(top = 10.dp), weight = FontWeight.SemiBold) } } }
}

@Composable
fun BoxScope.HomePage(app: App, s: LiveSnapshot) {
    val f = DemoFilms.all[0]
    Hero(art("interstellar_wave"), 640, 500); Head("Home", "Tonight", s); Start(app, "play"); TitleBlock(app, f); Actions(app, f, 140, 308, false)
    Column(Modifier.at(85, 416, 1587, 525).verticalScroll(rememberScrollState())) {
        T("Continue Watching", 32, Modifier.padding(start = 55.dp, top = 8.dp), weight = FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 45.dp, vertical = 16.dp), Arrangement.spacedBy(18.dp)) {
            listOf("interstellar" to "interstellar_hero", "penguin" to "penguin_hero", "dune" to "dune_coll", "topgun" to "topgun_scene").forEach { (id, a) -> val x = DemoFilms.of(id); Card("cw_$id", x.title, 372, 210, art(a), onOk = { app.go(if (id == "penguin") Route.Series() else Route.Film(id, app.prefs.position(id))) }) { Row(Modifier.padding(12.dp), Arrangement.spacedBy(8.dp)) { x.sources[app.prefs.source(id)].chips.take(2).forEach { Chip(it, 28, 16) } }; T(x.title, 24, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 28.dp), weight = FontWeight.SemiBold); Bar(app.prefs.position(id).toFloat() / DemoFilms.LENGTH, Modifier.align(Alignment.BottomCenter).padding(14.dp).fillMaxWidth().height(7.dp)) } }
        }
        T("Live Now", 32, Modifier.padding(start = 55.dp, top = 4.dp), weight = FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 45.dp, vertical = 16.dp), Arrangement.spacedBy(18.dp)) {
            s.channels.take(6).forEach { c -> val p = s.current(c.id); Card("ln_${c.id}", "${c.name}, ${p.title}", 372, 210, p.tile ?: p.art ?: p.thumb, hold = { app.go(Route.Network(c.id)) }, onOk = { app.watch(c.id) }) { Chip("LIVE", 30, 18, modifier = Modifier.padding(14.dp)); Logo(c, Modifier.align(Alignment.TopEnd).padding(12.dp).size(90.dp, 34.dp), Alignment.CenterEnd, 16); T(p.title, 24, Modifier.align(Alignment.BottomStart).padding(16.dp), weight = FontWeight.SemiBold) } }
        }
    }
}

@Composable
fun BoxScope.SearchPage(app: App, s: LiveSnapshot) {
    var q by remember { mutableStateOf("") }
    var kind by remember { mutableIntStateOf(0) }
    Crumb("Search", null, clock(s.now, s.zone), true); Start(app, "k_A")
    Row(Modifier.at(140, 90, 440, 62).clip(RoundedCornerShape(10.dp)).background(Color(0xFF0C1B36)).border(2.dp, Color(0xFF44587E), RoundedCornerShape(10.dp)).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) { Glyph(Icons.Search, 28); T(q.ifEmpty { "Type a title or name" }, 25, Modifier.padding(start = 16.dp), color = if (q.isEmpty()) Ink.Dim else Color.White) }
    Row(Modifier.at(140, 172), Arrangement.spacedBy(12.dp)) { listOf("All", "Movies", "People", "Live").forEachIndexed { i, t -> Btn("kind$i", t, small = true, on = kind == i) { kind = i } } }
    Column(Modifier.at(136, 244), Arrangement.spacedBy(10.dp)) {
        ("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789").chunked(6).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { c -> KeyBtn("k_$c", "$c", 65) { if (q.length < 30) q += if (q.isEmpty() || q.endsWith(' ')) c else c.lowercaseChar() } } } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { KeyBtn("space", "Space", 215) { if (q.isNotEmpty()) q += " " }; KeyBtn("del", "Delete", 215) { q = q.dropLast(1) } }
    }
    val x = q.trim()
    val films = if (kind > 1) emptyList() else (DemoFilms.all + DemoFilms.penguin).filter { x.isEmpty() || it.title.contains(x, true) }
    val people = if (kind == 1 || kind == 3) emptyList() else DemoFilms.people.withIndex().filter { x.isEmpty() || it.value.first.contains(x, true) }
    val live = if (kind in 1..2) emptyList() else s.channels.filter { c -> x.isNotEmpty() && (c.name.contains(x, true) || s.current(c.id).title.contains(x, true)) }.take(8)
    Column(Modifier.at(620, 74, 1052, 867).verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (films.isEmpty() && people.isEmpty() && live.isEmpty()) T("Nothing found for \"$x\"", 30, Modifier.padding(top = 20.dp), color = Ink.Soft)
        @Composable fun group(t: String, n: Int, item: @Composable (Int) -> Unit) { if (n > 0) { T(t, 30, Modifier.padding(vertical = 14.dp), weight = FontWeight.SemiBold); (0 until n).chunked(3).forEach { r -> Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(16.dp)) { r.forEach { item(it) } } } } }
        group("Movies & shows", films.size) { i -> val f = films[i]; Card("r_${f.id}", f.title, 322, 182, art(f.hero), onOk = { app.go(if (f.id == "penguin") Route.Series() else Route.Details(f.id)) }) { T(f.title, 23, Modifier.align(Alignment.BottomStart).padding(16.dp), weight = FontWeight.SemiBold) } }
        group("Live now", live.size) { i -> val c = live[i]; val p = s.current(c.id); Card("l_${c.id}", "${c.name}, ${p.title}", 322, 182, p.tile ?: p.art, onOk = { app.watch(c.id) }) { T("${c.name}: ${p.title}", 22, Modifier.align(Alignment.BottomStart).padding(16.dp), weight = FontWeight.SemiBold) } }
        group("People", people.size) { i -> val (k, p) = people[i]; Card("w_$k", p.first, 322, 182, art("person${k + 1}"), onOk = { app.go(Route.Person(k)) }) { T(p.first, 23, Modifier.align(Alignment.BottomStart).padding(16.dp), weight = FontWeight.SemiBold) } }
    }
}

@Composable
private fun KeyBtn(id: String, t: String, w: Int, onOk: () -> Unit) = Spot(id, Modifier.size(w.dp, 62.dp), t, onOk = onOk) { on -> Box(Modifier.fillMaxSize().ring(on, 9, width = 3).clip(RoundedCornerShape(9.dp)).background(if (on) Color(0xFF0B45EE) else Color(0xFF16233C)), contentAlignment = Alignment.Center) { T(t, 25, weight = FontWeight.SemiBold) } }

/** Film player: the picture never moves; the deck below it is solid. */
@Composable
fun BoxScope.FilmPlayer(app: App, r: Route.Film, s: LiveSnapshot) {
    val f = DemoFilms.of(r.film)
    val st by app.owner.state.collectAsState()
    val p = app.owner.player
    var at by remember { mutableLongStateOf(r.from) }
    var len by remember { mutableLongStateOf(DemoFilms.LENGTH) }
    var pulse by remember { mutableStateOf(false) }
    LaunchedEffect(r) { app.owner.play(app.clip("vod"), false, app.prefs.position(f.id).takeIf { r.pulse } ?: r.from); r.pulse = true
        while (true) { delay(500); if (p.duration > 0) len = p.duration; at = p.currentPosition; if (at > 1000) app.prefs.position(f.id, if (at > len - 5000) 0 else at) } }
    DisposableEffect(r) { onDispose { app.owner.stop() } }
    app.owner.Surface(Modifier.size(1672.dp, 940.5.dp)); Start(app, "pp")
    if (st.status == PlayStatus.ERROR) Box(Modifier.align(Alignment.Center).clip(RoundedCornerShape(14.dp)).background(Color(0xF207152F)).padding(34.dp)) { T(st.error ?: "Not playing", 28) }
    Spacer(Modifier.at(0, 706, 1672, 235).background(Color(0xFF02060D)))
    Row(Modifier.at(46, 722).height(44.dp), verticalAlignment = Alignment.CenterVertically) { T(f.title, 32, weight = FontWeight.Bold); Spacer(Modifier.width(22.dp)); StreamChips(st.info, 30, 19, 12); Spacer(Modifier.width(14.dp)); Chip("SIMULATED", 28, 16); T("Sample video", 20, Modifier.padding(start = 12.dp), color = Ink.Dim) }
    TC("${mmss(maxOf(0, len - at))} left", 1626, 744, 24, FontWeight.SemiBold, right = true)
    // Chapter marks split the line; the light part is what you have watched.
    val n = maxOf(1, f.chapters.size)
    for (i in 0 until n) { val a = i.toFloat() / n; val w = 1580f / n - 5; Bar(((at.toFloat() / len - a) * n).coerceIn(0f, 1f), Modifier.at(46 + a * 1580, 786, w, 7), Color(0xFF4A505B), Ink.Ring) }
    Box(Modifier.at(46 + 1580 * (at.toFloat() / len).coerceIn(0f, 1f) - 9, 780.5, 18, 18).background(Color.White, CircleShape))
    TC(mmss(at), 46, 818, 20, color = Ink.Soft)
    Row(Modifier.at(46, 850), Arrangement.spacedBy(14.dp)) {
        Btn("pp", if (p.playWhenReady && st.status != PlayStatus.IDLE) "Pause" else "Play", if (p.playWhenReady) Icons.Pause else Icons.Play, true, scroll = false) { if (p.playWhenReady) p.pause() else p.play(); at += 1 }
        Btn("m10", "−10", scroll = false) { p.seekTo(maxOf(0, p.currentPosition - 10_000)); at = p.currentPosition }
        Btn("p30", "+30", scroll = false) { p.seekTo(minOf(len - 1000, p.currentPosition + 30_000)); at = p.currentPosition }
        if (f.chapters.isNotEmpty()) Btn("next", "Next chapter", scroll = false) { val c = len / n; p.seekTo(minOf(len - 1000, (p.currentPosition / c + 1) * c)); at = p.currentPosition }
        Btn("aud", "Audio", Icons.Speaker, scroll = false) { app.toast = st.tracks.joinToString().ifEmpty { "One audio track" } }
        Btn("pulse", "Game Pulse", Icons.Pulse, scroll = false) { pulse = true }
    }
    if (pulse) PulseCard(app, onDismiss = { pulse = false; app.spatial.current = "pulse" }) { p.pause(); app.prefs.position(f.id, p.currentPosition); app.go(Route.GamePlayer(0, true)) }
}
