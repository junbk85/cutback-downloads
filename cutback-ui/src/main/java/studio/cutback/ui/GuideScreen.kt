package studio.cutback.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val RailIcons = listOf(Icons.Search to "Search", Icons.Home to "Home", Icons.Film to "Movies", Icons.Tv to "Live TV", Icons.Waves to "Sports", Icons.Star to "Favorites", Icons.Sliders to "Settings")

@Composable
fun BoxScope.Rail(active: Int, focus: Int?) {
    Box(Modifier.at(0, 0, 85, 941).background(Ink.Rail)) {
        Spacer(Modifier.at(0, 0, 5, 941).background(Color(0xFF0FC4EA)))
        RailIcons.forEachIndexed { i, (d, name) ->
            val cy = 144f + i * 98.8f
            Box(
                Modifier.at(6, cy - 36, 74, 72).semantics { contentDescription = name; selected = focus == i }.clip(RoundedCornerShape(10.dp))
                    .background(if (active == i) Brush.verticalGradient(listOf(Color(0xFF1257FF), Color(0xFF0836E6))) else SolidColor(Color.Transparent))
                    .then(if (focus == i) Modifier.border(3.dp, Ink.Ring, RoundedCornerShape(10.dp)) else Modifier),
                contentAlignment = Alignment.Center,
            ) { Glyph(d, 37, stroke = 1.6) }
        }
    }
    if (focus != null) Box(Modifier.at(94, 144f + focus * 98.8f - 24).height(48.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF0C2A63)).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { T(RailIcons[focus].second, 22, weight = FontWeight.SemiBold) }
}

@Composable
fun BoxScope.Crumb(a: String, b: String?, now: String, demo: Boolean) {
    Row(Modifier.at(125, 18).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        T(a, 29.5, weight = FontWeight.SemiBold)
        if (b != null) { T("/", 29, Modifier.padding(horizontal = 25.dp), weight = FontWeight.Normal); T(b, 29.5) }
        if (demo) { Spacer(Modifier.width(26.dp)); Chip("DEMO", 27, 16) }
    }
    TC(now, 1645, 37, 28, right = true)
}

@Composable
fun BoxScope.Hero(art: String?, x: Int = 740, h: Int = 440) {
    // Art fades to midnight with two plain gradients over the picture.
    Box(Modifier.at(x, 0, 1672 - x, h).drawWithContent {
        drawContent()
        drawRect(Brush.horizontalGradient(0f to Ink.Night, .3f to Color.Transparent))
        drawRect(Brush.verticalGradient(.62f to Color.Transparent, 1f to Ink.Night))
    }) { Art(art, Modifier.fillMaxSize(), align = Alignment.TopCenter) }
}

@Composable
fun BoxScope.GuideScreen(n: LiveNav, s: LiveSnapshot) {
    val rows = n.rows(s)
    val ch = n.focusedChannel(s)
    val p = n.focusedProgram(s)
    val z = s.zone
    Spacer(Modifier.fillMaxSize().background(Ink.Night))
    if (p != null) Hero(p.art)
    Rail(LiveNav.RAIL_LIVE, if (n.zone == Zone.RAIL) n.rail else null)
    Crumb("Live TV", "Guide", clock(s.now, z), s.demo)

    if (ch != null && p != null) {
        val live = p.airing(s.now)
        Logo(ch, Modifier.at(133, 100, 146, 78), Alignment.CenterStart, 30)
        if (live && !p.placeholder || s.formats[ch.id] != null) Spacer(Modifier.at(304, 120, 2, 40).background(Color(0x99FFFFFF)))
        Row(Modifier.at(325, 122).height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            if (live && !p.placeholder) { Chip("LIVE", 36, 22.5, dot = true); Spacer(Modifier.width(15.dp)) }
            StreamChips(s.formats[ch.id], 36, 22.5)
        }
        TC(heading(p, ch), 135, 216, if (heading(p, ch).length > 26) 42 else 58, FontWeight.Bold, width = 850)
        val meta = listOfNotNull(p.league, p.place, if (p.placeholder) null else span(p.start, p.end, z))
        Row(Modifier.at(140, 254).height(36.dp).widthIn(max = 840.dp), verticalAlignment = Alignment.CenterVertically) {
            if (p.placeholder) T("No guide data for this time", 24, color = Ink.Soft)
            meta.forEachIndexed { i, m ->
                if (i > 0) Box(Modifier.padding(horizontal = 24.dp).size(8.dp).background(Color.White, CircleShape))
                T(m, 24.5, weight = FontWeight.Normal)
            }
        }
        if (!p.placeholder) {
            if (live) { Bar(p.progress(s.now), Modifier.at(140, 310, 414, 14)); TC(left(p.end - s.now), 578, 315, 24, FontWeight.Normal) }
            else TC(startsIn(p.start - s.now), 140, 315, 24, FontWeight.Normal, Ink.Cyan)
        }
        s.next(ch.id)?.let { UpNext(ch, it, s, n.zone == Zone.UP_NEXT) }
    }

    // Categories
    Spacer(Modifier.at(148, 428, 1180, 2).background(Brush.horizontalGradient(listOf(Ink.Line, Color.Transparent))))
    WholeItems(Modifier.at(134, 374, 1010, 56)) {
        val first = maxOf(0, n.tab - 5)
        s.categories.drop(first).take(9).forEachIndexed { k, c ->
            val i = k + first
            val on = i == n.tab
            Box(Modifier.padding(start = 14.dp, end = 36.dp).height(56.dp).semantics { contentDescription = c.title; selected = on && n.zone == Zone.TABS }.then(
                if (on && n.zone == Zone.TABS) Modifier.drawBehind { drawRoundRect(Color(0xFF0B3EC4), Offset(-14.dp.toPx(), 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width + 28.dp.toPx(), size.height - 10.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(10.dp.toPx())) } else Modifier)) {
                T(c.title, 26, Modifier.align(Alignment.Center).padding(bottom = 10.dp), weight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                if (on) Spacer(Modifier.matchParentSize().drawBehind { drawRoundRect(Ink.Cyan, Offset(0f, size.height - 8.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 8.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())) })
            }
        }
    }

    // Times
    val w0 = n.windowStart
    val pxPerMs = 1259f / LiveNav.SPAN
    TC(dayName(w0, s.now, z), 136, 479, 29, FontWeight.SemiBold)
    for (i in 0..3) TC(clock(w0 + i * LiveSnapshot.SLOT, z), 402 + i * LiveSnapshot.SLOT * pxPerMs, 478, 25, FontWeight.Normal)
    val markX = 391 + (s.now - w0) * pxPerMs
    if (markX in 391f..1650f) Spacer(Modifier.at(markX - 11, 490, 22, 15).drawBehind { drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }, Ink.Cyan) })

    if (rows.isEmpty()) {
        Column(Modifier.at(130, 540, 1520, 300), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            T(when { s.loading -> "Loading your channels"; n.category(s) == LiveSnapshot.FAVORITES -> "No favorites yet"; s.channels.isEmpty() -> "Add a playlist to start watching"; else -> "Nothing in this category" }, 34, weight = FontWeight.SemiBold)
            T(when { s.loading -> "This can take a minute the first time."; n.category(s) == LiveSnapshot.FAVORITES -> "Hold OK on a channel to add it."; s.channels.isEmpty() -> s.notice ?: "Open Settings on the left and add your playlist and guide."; else -> "Pick another category above." }, 24, Modifier.padding(top = 12.dp), color = Ink.Soft)
        }
    }
    var y = 521f
    rows.drop(n.top).take(LiveNav.ROWS).forEachIndexed { k, c ->
        val sel = k + n.top == n.row
        val h = if (sel) 80f else 56f
        key(c.id) { GuideRow(c, y, h, n, s, sel, pxPerMs) }
        y += h + 7.7f
    }

    // Footer
    Row(Modifier.at(133, 878).height(38.dp), verticalAlignment = Alignment.CenterVertically) {
        KeyCap("OK"); T(if (p != null && !p.airing(s.now)) "Options" else "Watch", 23, Modifier.padding(start = 12.dp), weight = FontWeight.Normal)
        T("|", 24, Modifier.padding(horizontal = 26.dp), color = Ink.Dim)
        T("Hold", 23, Modifier.padding(end = 9.dp), weight = FontWeight.Normal); KeyCap("OK"); T("Options", 23, Modifier.padding(start = 12.dp), weight = FontWeight.Normal)
        T("|", 24, Modifier.padding(horizontal = 26.dp), color = Ink.Dim)
        Glyph(Icons.Star, 28, fill = true); T("Favorites", 23, Modifier.padding(start = 13.dp), weight = FontWeight.Normal)
        if (s.notice != null && rows.isNotEmpty()) T(s.notice, 21, Modifier.padding(start = 40.dp).widthIn(max = 500.dp), color = Ink.Gold)
    }
    TC("${minOf(LiveNav.ROWS, rows.size)} of ${rows.size} channels", 1643, 897, 23, FontWeight.Normal, right = true)
    n.sheet?.let { OptionSheet(it, s) }
}

private fun startsIn(ms: Long): String { val m = (ms + 59_999) / 60_000; return if (m >= 60) "Starts in ${m / 60}h${if (m % 60 > 0) " ${m % 60}m" else ""}" else "Starts in ${m}m" }

fun dayName(t: Long, now: Long, zone: java.util.TimeZone): String {
    fun day(x: Long) = Math.floorDiv(x + zone.getOffset(x), 86_400_000L)
    val hour = java.util.Calendar.getInstance(zone).apply { timeInMillis = t }.get(java.util.Calendar.HOUR_OF_DAY)
    return when (day(t) - day(now)) {
        0L -> if (hour >= 17) "Tonight" else "Today"
        1L -> if (hour < 4) "Tonight" else "Tomorrow"
        else -> java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.US).apply { timeZone = zone }.format(java.util.Date(t))
    }
}

/** A row that leaves out anything that would not fit whole. */
@Composable
private fun WholeItems(modifier: Modifier, content: @Composable () -> Unit) = androidx.compose.ui.layout.Layout(content, modifier) { items, c ->
    val made = items.map { it.measure(androidx.compose.ui.unit.Constraints(maxHeight = c.maxHeight)) }
    layout(c.maxWidth, c.maxHeight) { var x = 0; for (m in made) { if (x + m.width > c.maxWidth) break; m.place(x, 0); x += m.width } }
}

@Composable
fun KeyCap(t: String) = Box(Modifier.height(31.dp).border(2.dp, Color(0xFFD9E1EE), RoundedCornerShape(7.dp)).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { T(t, 19, weight = FontWeight.SemiBold) }

@Composable
private fun BoxScope.UpNext(ch: Channel, p: Program, s: LiveSnapshot, focus: Boolean) {
    val on = reminderKey(ch.id, p) in s.reminders
    val r = RoundedCornerShape(13.dp)
    Box(Modifier.at(1148, 300, 497, 109).semantics { contentDescription = "Up next ${p.title}, reminder ${if (on) "on" else "off"}"; selected = focus }.ring(focus, 13).clip(r).background(Color(0xFA061630)).border(2.dp, if (focus) Ink.Ring else Color(0xFF26437A), r)) {
        Art(p.thumb ?: p.art, Modifier.at(13, 12, 150, 86).clip(RoundedCornerShape(7.dp)))
        TC(p.title, 181, 33, 24.5, FontWeight.SemiBold, width = 246)
        Row(Modifier.at(181, 52).height(34.dp), verticalAlignment = Alignment.CenterVertically) {
            T("UP NEXT", 20, weight = FontWeight.SemiBold, color = Ink.Cyan)
            Box(Modifier.padding(horizontal = 14.dp).size(7.dp).background(Color.White, CircleShape))
            T(clock(p.start, s.zone), 21, weight = FontWeight.Normal)
        }
        Glyph(Icons.Bell, 40, Modifier.at(434, 31), stroke = 1.5, color = if (on) Ink.Gold else Color.White, fill = on)
    }
}

@Composable
private fun BoxScope.GuideRow(c: Channel, y: Float, h: Float, n: LiveNav, s: LiveSnapshot, sel: Boolean, pxPerMs: Float) {
    val r = RoundedCornerShape(8.dp)
    val focusGrid = sel && n.zone == Zone.GRID
    Box(Modifier.at(130, y, 252, h).clip(r).background(Ink.Slot)) {
        if (c.number != null) TC("${c.number}", 18, h / 2, 26, FontWeight.Normal, width = 70)
        val fav = c.id in s.favorites
        Logo(c, Modifier.at(if (c.number == null) 14 else 98, 6, if (c.number == null) 190 else if (fav) 98 else 138, h - 12), size = 18)
        if (fav) Glyph(Icons.Star, 31, Modifier.at(210, h / 2 - 15.5f), color = Ink.Gold, fill = true)
    }
    val w0 = n.windowStart
    val w1 = w0 + LiveNav.SPAN
    val focus = if (sel) s.programAt(c.id, n.cursor) else null
    var t = w0
    var guard = 0
    while (t < w1 && guard++ < 40) {
        val p = s.programAt(c.id, t)
        val a = maxOf(p.start, w0)
        val b = minOf(p.end, w1)
        val x0 = 391 + (a - w0) * pxPerMs
        val x1 = 391 + (b - w0) * pxPerMs - if (p.end < w1) 8f else 0f
        val here = focus?.start == p.start && focus.id == p.id
        val hot = here && focusGrid
        if (x1 - x0 > 4) key(p.id) { Cell(p, x0, y, x1 - x0, h, s, hot, here, sel) }
        t = maxOf(p.end, t + 60_000)
    }
}

@Composable
private fun BoxScope.Cell(p: Program, x: Float, y: Float, w: Float, h: Float, s: LiveSnapshot, hot: Boolean, here: Boolean, tall: Boolean) {
    val r = RoundedCornerShape(if (tall) 11.dp else 7.dp)
    val airing = p.airing(s.now)
    val bg = when {
        hot -> Brush.verticalGradient(listOf(Color(0xFF0B4BFA), Color(0xFF0526C9), Color(0xFF0A3CEB)))
        here -> Brush.verticalGradient(listOf(Color(0xFF123B86), Color(0xFF0E2E6C)))
        p.placeholder -> SolidColor(Color(0xFF071430))
        else -> Brush.verticalGradient(listOf(Ink.Cell, Ink.CellDeep))
    }
    Box(Modifier.at(x, y, w, h).semantics { contentDescription = "${p.title}, ${span(p.start, p.end, s.zone)}"; selected = hot }.ring(hot, 11, width = 2.5).clip(r).background(bg).then(if (hot) Modifier.border(2.5.dp, Ink.Ring, r) else Modifier.border(1.dp, Color(0xFF15346D), r))) {
        val picture = tall && here && airing && p.thumb != null && w > 620
        if (picture) Art(p.thumb, Modifier.at(11, 6, 168, h - 12).clip(RoundedCornerShape(6.dp)))
        val pad = if (picture) 199f else if (w < 90) 10f else 30f
        val tail = if (hot && airing && w > 420) 90 else 12
        Row(Modifier.at(pad, 0, maxOf(1f, w - pad - tail), h), verticalAlignment = Alignment.CenterVertically) {
            if (w > 44) T(p.title, if (tall) 29.5 else 28, Modifier.weight(1f, fill = false), weight = FontWeight.SemiBold, color = if (p.placeholder) Ink.Dim else Color.White)
            if (airing && p.liveEvent && w > 330) { Spacer(Modifier.width(21.dp)); Chip("LIVE", 34, 22) }
            if (airing && !p.placeholder && w > 330 && !tall) s.formats[chOf(p)]?.resolution?.takeIf { it == "4K" }?.let { Spacer(Modifier.width(21.dp)); Chip(it, 33, 22) }
            val ch = chOf(p); if (ch != null && reminderKey(ch, p) in s.reminders) { Spacer(Modifier.width(16.dp)); Glyph(Icons.Bell, 24, color = Ink.Gold, fill = true) }
        }
        if (hot && airing && w > 420) Box(Modifier.at(w - 81, h / 2 - 22.5f, 45, 45).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { Glyph(Icons.Play, 25, Modifier.padding(start = 2.dp), color = Color(0xFF0A35D8), fill = true) }
    }
}

/** Program ids start with their channel id, set by whoever fills the guide. */
fun chOf(p: Program): String? = p.id.substringBefore('|', "").ifEmpty { null }

@Composable
fun BoxScope.OptionSheet(sh: Sheet, s: LiveSnapshot) {
    val ch = s.byId[sh.channelId]
    Spacer(Modifier.fillMaxSize().background(Color(0xB3000510)))
    val h = 190 + sh.options.size * 72
    Column(Modifier.align(Alignment.Center).width(620.dp).height(h.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF07152F)).border(2.dp, Color(0xFF26437A), RoundedCornerShape(18.dp)).padding(horizontal = 34.dp, vertical = 28.dp)) {
        T(sh.program.title, 32, weight = FontWeight.Bold)
        T(listOfNotNull(ch?.name, if (sh.program.placeholder) null else span(sh.program.start, sh.program.end, s.zone)).joinToString("   •   "), 21, Modifier.padding(top = 6.dp, bottom = 24.dp), color = Ink.Soft)
        sh.options.forEachIndexed { i, o -> ListButton(o.label, i == sh.index) }
    }
}

@Composable
fun ListButton(t: String, on: Boolean, check: Boolean = false) = Row(
    Modifier.padding(bottom = 10.dp).fillMaxWidth().height(62.dp).semantics { contentDescription = t; selected = on }.ring(on, 10, width = 2.5).clip(RoundedCornerShape(10.dp)).background(if (on) Color(0xFF0B45EE) else Color(0xFF0C2047)).padding(horizontal = 24.dp),
    verticalAlignment = Alignment.CenterVertically,
) { T(t, 25, Modifier.weight(1f), weight = FontWeight.SemiBold); if (check) Glyph(Icons.Check, 28, stroke = 2.4) }
