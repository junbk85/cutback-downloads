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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Where the picture sits. It always keeps its shape: opaque panels cover its edges, it is never stretched. */
fun videoBounds(panel: Panel): FloatArray = if (panel == Panel.MINI) floatArrayOf(-143.7f, 0f, 1436.4f, 808f) else floatArrayOf(0f, 0f, 1672f, 940.5f)

@Composable
fun BoxScope.PlayerOverlays(n: LiveNav, s: LiveSnapshot) {
    val id = s.playback.channelId
    val ch = s.byId[id]
    val p = id?.let { s.current(it) }
    if (s.playback.status == PlayStatus.ERROR) ErrorCard(s.playback.error, n.panel == Panel.MINI)
    else if (s.playback.status == PlayStatus.BUFFERING) Box(Modifier.at(if (n.panel == Panel.MINI) 474 else 736, 40, 200, 48).clip(RoundedCornerShape(24.dp)).background(Color(0xD9040C1C)), contentAlignment = Alignment.Center) { T("Loading", 22) }
    when (n.panel) {
        Panel.NONE -> Unit
        Panel.DECK, Panel.AUDIO -> { Deck(n, s, ch, p); if (n.panel == Panel.AUDIO) AudioPanel(n, s) }
        Panel.MINI -> MiniGuide(n, s, ch, p)
    }
}

@Composable
private fun BoxScope.ErrorCard(text: String?, mini: Boolean) = Column(
    Modifier.at(if (mini) 220 else 486, 300, 700, 250).clip(RoundedCornerShape(18.dp)).background(Color(0xF207152F)).border(2.dp, Color(0xFF26437A), RoundedCornerShape(18.dp)).padding(36.dp),
) {
    T("This channel isn't playing", 34, weight = FontWeight.Bold)
    T(text ?: "The stream stopped.", 23, Modifier.padding(top = 10.dp, bottom = 26.dp), color = Ink.Soft, lines = 2)
    Row(verticalAlignment = Alignment.CenterVertically) { KeyCap("OK"); T("Try again", 23, Modifier.padding(start = 12.dp, end = 40.dp)); KeyCap("Back"); T("Guide", 23, Modifier.padding(start = 12.dp)) }
}

@Composable
private fun BoxScope.Deck(n: LiveNav, s: LiveSnapshot, ch: Channel?, p: Program?) {
    Spacer(Modifier.at(0, 678, 1672, 263).background(Color(0xFF02060D)))
    Logo(ch, Modifier.at(46, 689, 74, 40), size = 18)
    Spacer(Modifier.at(149, 693, 2, 32).background(Color(0x88FFFFFF)))
    Row(Modifier.at(181, 688).height(42.dp).widthIn(max = 1000.dp), verticalAlignment = Alignment.CenterVertically) {
        T(heading(p, ch), 28, Modifier.weight(1f, fill = false), weight = FontWeight.SemiBold)
        Spacer(Modifier.width(27.dp)); Chip("LIVE", 28, 18.5); Spacer(Modifier.width(16.dp)); StreamChips(s.playback.info, 28, 18.5, 16)
        if (s.demo) { Spacer(Modifier.width(16.dp)); Chip("DEMO", 28, 16) }
    }
    val top = n.deckTop && n.panel == Panel.DECK
    DeckButton(Icons.Guide, "Guide", 1210, 122, top && n.deckButton == 0)
    TC("|", 1339, 708, 24, color = Ink.Dim)
    DeckButton(Icons.Speaker, "Audio", 1354, 122, top && n.deckButton == 1)
    TC("|", 1483, 708, 24, color = Ink.Dim)
    DeckButton(Icons.Quad, "Multiview", 1492, 170, top && n.deckButton == 2)
    val tiles = recentTiles(s)
    val xs = listOf(28, 359, 688, 1009, 1332); val ws = listOf(318, 317, 308, 311, 315)
    tiles.forEachIndexed { i, c -> key(c.id) { Tile(c, s, xs[i], 749, ws[i], 176, !n.deckTop && n.panel == Panel.DECK && n.tile == i, c.id == s.playback.channelId) } }
}

@Composable
private fun BoxScope.DeckButton(icon: String, t: String, x: Int, w: Int, on: Boolean) = Row(
    Modifier.at(x, 684, w, 48).semantics { contentDescription = t; selected = on }.ring(on, 9, width = 2.5).clip(RoundedCornerShape(9.dp)).background(if (on) Color(0xFF0B45EE) else Color.Transparent).padding(start = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
) { Glyph(icon, 31, stroke = 1.6); T(t, 21, Modifier.padding(start = 14.dp), weight = FontWeight.Normal) }

@Composable
fun BoxScope.Tile(c: Channel, s: LiveSnapshot, x: Number, y: Number, w: Number, h: Number, on: Boolean, playing: Boolean) {
    val p = s.current(c.id)
    val r = RoundedCornerShape(11.dp)
    Box(Modifier.at(x, y, w, h).semantics { contentDescription = "${c.name}, ${p.title}"; selected = on }.ring(on, 11, width = 4).clip(r).background(Color(0xFF081224))) {
        Art(p.tile ?: p.thumb ?: p.art, Modifier.fillMaxSize(), align = Alignment.TopCenter)
        Spacer(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x59000000), .3f to Color.Transparent, .5f to Color.Transparent, .82f to Color(0xE6030812), 1f to Color(0xFF030812))))
        Logo(c, Modifier.at(12, 9, 105, 30), Alignment.CenterStart, 17)
        Row(Modifier.at(18, h.toFloat() - 58, w.toFloat() - 32, 34), verticalAlignment = Alignment.CenterVertically) {
            if (playing) { Box(Modifier.size(14.dp).background(Color(0xFFFF2B3A), CircleShape)); Spacer(Modifier.width(9.dp)) }
            T(heading(p, c), 21, weight = FontWeight.SemiBold)
        }
        if (!p.placeholder) Bar(p.progress(s.now), Modifier.at(14, h.toFloat() - 18, w.toFloat() - 28, 6), Color(0xFF555C68), Ink.Ring)
        Spacer(Modifier.fillMaxSize().border(if (on) 4.dp else 1.5.dp, if (on) Ink.Ring else Color(0xFF3A4354), r))
    }
}

@Composable
private fun BoxScope.AudioPanel(n: LiveNav, s: LiveSnapshot) = Column(
    Modifier.at(1240, 250, 404, 412).clip(RoundedCornerShape(16.dp)).background(Color(0xF7061228)).border(2.dp, Color(0xFF26437A), RoundedCornerShape(16.dp)).padding(26.dp),
) {
    T("Audio", 30, Modifier.padding(bottom = 18.dp), weight = FontWeight.Bold)
    if (s.playback.audioTracks.isEmpty()) T("This channel has one audio track.", 22, color = Ink.Soft, lines = 2)
    val from = maxOf(0, n.audio - 3)
    s.playback.audioTracks.drop(from).take(4).forEachIndexed { i, t -> ListButton(t, i + from == n.audio, i + from == s.playback.audioTrack) }
}

@Composable
private fun BoxScope.MiniGuide(n: LiveNav, s: LiveSnapshot, ch: Channel?, p: Program?) {
    // Left: what is playing
    Spacer(Modifier.at(0, 808, 1149, 133).background(Color(0xFF02060D)))
    Logo(ch, Modifier.at(27, 823, 74, 40), size = 18)
    Spacer(Modifier.at(118, 829, 2, 29).background(Color(0x88FFFFFF)))
    Row(Modifier.at(140, 822).height(42.dp).width(612.dp), verticalAlignment = Alignment.CenterVertically) {
        T(heading(p, ch), 26, Modifier.weight(1f, fill = false), weight = FontWeight.SemiBold)
        Spacer(Modifier.width(22.dp)); Chip("LIVE", 28, 18.5); Spacer(Modifier.width(14.dp)); StreamChips(s.playback.info, 28, 18.5, 14)
    }
    Spacer(Modifier.at(760, 829, 2, 29).background(Color(0x88FFFFFF)))
    Pill(Icons.Swap, "Last channel", 789, 824, 172, n.miniButtons && n.miniButton == 0, lastChannel(s) != null)
    Pill(Icons.Quad, "Multiview", 978, 824, 154, n.miniButtons && n.miniButton == 1, true)
    if (p != null && !p.placeholder) {
        TC(clock(p.start, s.zone), 30, 899, 21, FontWeight.Normal)
        Bar(p.progress(s.now), Modifier.at(124, 896.5, 900, 8), Color(0xFF4A505B), Ink.Ring)
        TC(clock(p.end, s.zone), 1129, 899, 21, FontWeight.Normal, right = true)
    } else TC("No guide data for this channel", 30, 899, 21, color = Ink.Dim)

    // Right: now and next
    Spacer(Modifier.at(1149, 0, 523, 941).background(Brush.verticalGradient(listOf(Color(0xFF030D22), Color(0xFF020817)))))
    TC("Mini Guide", 1180, 38, 40, FontWeight.SemiBold)
    TC(clock(s.now, s.zone), 1652, 37, 25.5, FontWeight.Normal, right = true)
    TC("NOW & NEXT", 1180, 93, 23, FontWeight.SemiBold, Color(0xFF98A5BC), spacing = 1)
    Spacer(Modifier.at(1180, 117, 473, 1.5).background(Color(0xFF6B7890)))
    val size = s.channels.size
    val top = (n.mini - 2).coerceIn(0, maxOf(0, size - 5))
    var y = 118f
    s.channels.drop(top).take(5).forEachIndexed { k, c ->
        val i = k + top
        val on = i == n.mini
        val h = if (on) 271f else 104.5f
        key(c.id) { MiniRow(c, s, y, h, on, on && !n.miniButtons, k < 4 && i + 1 != n.mini && !on) }
        y += h
    }
    Spacer(Modifier.at(1180, 862, 473, 1.5).background(Color(0xFF6B7890)))
    Row(Modifier.at(1230, 878).height(36.dp), verticalAlignment = Alignment.CenterVertically) { KeyCap("OK"); T("Switch", 23, Modifier.padding(start = 15.dp), weight = FontWeight.Normal) }
    Row(Modifier.at(1456, 878).height(36.dp), verticalAlignment = Alignment.CenterVertically) { KeyCap("Back"); T("Close", 23, Modifier.padding(start = 17.dp), weight = FontWeight.Normal) }
}

@Composable
private fun BoxScope.Pill(icon: String, t: String, x: Int, y: Int, w: Int, on: Boolean, enabled: Boolean) {
    val r = RoundedCornerShape(10.dp)
    Row(Modifier.at(x, y, w, 40).semantics { contentDescription = t; selected = on }.ring(on, 10, width = 2.5).clip(r).background(if (on) Color(0xFF0B45EE) else Color.Transparent).border(1.8.dp, if (on) Ink.Ring else Color(0xFFB9C2D2), r), Arrangement.Center, Alignment.CenterVertically) {
        val c = if (enabled) Color.White else Ink.Dim
        Glyph(icon, 27, color = c, stroke = 1.6); T(t, 20.5, Modifier.padding(start = 11.dp), color = c, weight = FontWeight.Normal)
    }
}

@Composable
private fun BoxScope.MiniRow(c: Channel, s: LiveSnapshot, y: Float, h: Float, big: Boolean, focus: Boolean, line: Boolean) {
    val p = s.current(c.id)
    val nx = s.next(c.id)
    val playing = c.id == s.playback.channelId
    val label = "${c.name}, ${p.title}"
    Box(Modifier.at(1149, y, 523, h).semantics { contentDescription = label; selected = focus }) {
        if (big) {
            val r = RoundedCornerShape(15.dp)
            Box(Modifier.at(16, 2, 491, 265).ring(focus, 15, width = 4).clip(r).background(Color(0xFF030A18))) {
                Art(p.art ?: p.thumb, Modifier.at(0, 0, 491, 183))
                Logo(c, Modifier.at(16, 199, 78, 44), size = 17)
                val k = s.formats[c.id]?.resolution
                if (k == "4K") Chip("4K", 30, 20, modifier = Modifier.at(103, 207))
                Spacer(Modifier.at(173, 198, 2, 48).background(Color(0x88FFFFFF)))
                Titles(c, p, nx, s, playing, 196, 208, 243, 280)
                Spacer(Modifier.fillMaxSize().border(if (focus) 4.dp else 2.dp, if (focus) Ink.Ring else Color(0xFF3A4A68), r))
            }
        } else {
            Logo(c, Modifier.at(36, h / 2 - 22, 108, 44), size = 19)
            Spacer(Modifier.at(173, h / 2 - 25, 2, 50).background(Color(0x88FFFFFF)))
            Titles(c, p, nx, s, playing, 206, h / 2 - 17, h / 2 + 18, 296)
            if (line) Spacer(Modifier.at(31, h - 1.5f, 473, 1.5).background(Color(0xFF2B374C)))
        }
    }
}

@Composable
private fun BoxScope.Titles(c: Channel, p: Program, nx: Program?, s: LiveSnapshot, playing: Boolean, x: Int, y1: Number, y2: Number, w: Int) {
    Row(Modifier.at(x, y1.toFloat() - 20).height(40.dp).widthIn(max = w.dp), verticalAlignment = Alignment.CenterVertically) {
        if (playing) { Box(Modifier.size(18.dp).background(Color(0xFFFF2B3A), CircleShape)); Spacer(Modifier.width(10.dp)) }
        T(heading(p, c), if (heading(p, c).length > 18) 25 else 27.5, weight = FontWeight.SemiBold)
    }
    if (p.placeholder && nx == null) TC("No guide data", x, y2, 22.5, FontWeight.Normal, Ink.Dim, w)
    if (nx != null) TC("${clock(nx.start, s.zone, false)}   ${nx.title}", x, y2, 22.5, FontWeight.Normal, Ink.Soft, w)
}
