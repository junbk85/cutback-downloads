package studio.cutback.ui.shell

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.net.Uri
import android.view.SurfaceView
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.exoplayer.ExoPlayer
import studio.cutback.ui.*
import studio.cutback.ui.demo.*

/** How many pictures this box says it can decode at once. The rest show a still picture instead of failing. */
fun pictureLimit(c: Context): Int {
    val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    if (am.isLowRamDevice) return 1
    val codec = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder && it.supportedTypes.any { t -> t.equals("video/avc", true) } }.maxOf { it.getCapabilitiesForType("video/avc").maxSupportedInstances } }.getOrDefault(2)
    return codec.coerceIn(1, 4)
}

@Composable
fun BoxScope.MultiviewPage(app: App, r: Route.Multiview, s: LiveSnapshot) {
    val ctx = LocalContext.current
    val ids = remember(r) { r.ids.toMutableStateList() }
    var layout by remember { mutableIntStateOf(4) }
    var sound by remember { mutableIntStateOf(0) }
    var swap by remember { mutableIntStateOf(-1) }
    val limit = remember { pictureLimit(ctx) }
    val failed = remember { mutableStateMapOf<Int, Boolean>() }
    val shown = ids.take(layout)
    // Four small players, but only one ever has sound.
    val players = remember(r) { List(4) { ExoPlayer.Builder(ctx).build().apply { repeatMode = Player.REPEAT_MODE_ONE; volume = 0f; videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING } } }
    DisposableEffect(players) { app.owner.stop(); onDispose { players.forEach { it.release() } } }
    players.forEachIndexed { i, p ->
        val id = ids.getOrNull(i).takeIf { i < layout && i < limit }
        LaunchedEffect(p, id) {
            failed.remove(i)
            if (id == null) { p.stop(); p.clearMediaItems() }
            else { p.setMediaItem(MediaItem.fromUri(app.clip(DemoData.clip(id)))); p.prepare(); p.playWhenReady = !app.owner.holdFirstFrame }
        }
        DisposableEffect(p) { val l = object : Player.Listener { override fun onPlayerError(e: PlaybackException) { failed[i] = true } }; p.addListener(l); onDispose { p.removeListener(l) } }
        val hear = i == sound && id != null
        LaunchedEffect(hear) {
            p.volume = if (hear) 1f else 0f
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !hear).build()
        }
    }
    Row(Modifier.at(34, 8).height(44.dp), verticalAlignment = Alignment.CenterVertically) { T("Live TV", 28, weight = FontWeight.SemiBold); T("/", 27, Modifier.padding(horizontal = 25.dp)); T("Multiview", 28); Spacer(Modifier.width(24.dp)); Chip("DEMO", 27, 16) }
    TC("${shown.size} channels", 1494, 30, 26, right = true); Glyph(Icons.Quad, 30, Modifier.at(1300, 15), color = Ink.Ring); TC(clock(s.now, s.zone), 1645, 30, 27, right = true)
    Start(app, "mv0")
    val boxes = when (layout) {
        2 -> listOf(listOf(10, 235, 820, 461), listOf(842, 235, 820, 461))
        3 -> listOf(listOf(10, 70, 1100, 619), listOf(1126, 70, 536, 302), listOf(1126, 387, 536, 302))
        else -> listOf(listOf(10, 70, 820, 394), listOf(842, 70, 820, 394), listOf(10, 474, 820, 384), listOf(842, 474, 820, 384))
    }
    shown.forEachIndexed { i, id ->
        val b = boxes[i]
        val c = s.byId[id]
        val p = s.current(id)
        key(i) { Spot("mv$i", Modifier.at(b[0], b[1], b[2], b[3]), "${c?.name}, ${p.title}", scroll = false, onHold = { app.go(Route.Live()); app.control.nav = LiveNav(page = Page.PLAYER); app.live.tune(id) }, onOk = { if (sound == i) swap = i else sound = i }) { on ->
            val rr = RoundedCornerShape(12.dp)
            Box(Modifier.fillMaxSize().ring(on, 12, width = 4).clip(rr).background(Color.Black)) {
                if (i < limit && failed[i] != true) {
                    // The player itself crops the picture to fill the pane, so it is never squeezed and never spills over.
                    AndroidView({ SurfaceView(it).also { v -> players[i].setVideoSurfaceView(v) } }, Modifier.fillMaxSize(), onRelease = { players[i].clearVideoSurfaceView(it) })
                } else Art(p.tile ?: p.thumb ?: p.art, Modifier.fillMaxSize())
                Spacer(Modifier.fillMaxSize().background(Brush.verticalGradient(.58f to Color.Transparent, 1f to Color(0xE6030812))))
                Logo(c, Modifier.at(26, 16, 130, 56), Alignment.CenterStart, 24)
                if (sound == i) Row(Modifier.align(Alignment.TopEnd).padding(18.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xB3040C1C)).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Glyph(Icons.Speaker, 32, color = Ink.Ring, stroke = 2); T("Audio", 24, Modifier.padding(start = 12.dp)) }
                if (i >= limit || failed[i] == true) Box(Modifier.align(Alignment.Center).clip(RoundedCornerShape(9.dp)).background(Color(0xCC040C1C)).padding(14.dp)) { T(if (failed[i] == true) "This picture isn't playing" else "Still picture: this box has no decoder left", 21) }
                Row(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(p.title, 31, Modifier.widthIn(max = (b[2] - 330).dp), weight = FontWeight.SemiBold); Spacer(Modifier.width(20.dp)); if (p.airing(s.now) && !p.placeholder) Chip("LIVE", 33, 21)
                    val inf = s.formats[id]; listOfNotNull(inf?.resolution, inf?.frameRate, inf?.hdr?.label).forEach { Spacer(Modifier.width(14.dp)); Chip(it, 33, 21) }
                }
                Bar(p.progress(s.now), Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 13.dp).fillMaxWidth().height(9.dp))
                Spacer(Modifier.fillMaxSize().border(if (on) 4.dp else 1.5.dp, if (on) Ink.Ring else Color(0xFF3A4354), rr))
            }
        } }
    }
    Row(Modifier.at(44, 872).height(50.dp), verticalAlignment = Alignment.CenterVertically) {
        KeyCap("OK"); T("Listen", 23, Modifier.padding(start = 14.dp, end = 42.dp)); T("Hold", 23, Modifier.padding(end = 9.dp)); KeyCap("OK"); T("Full screen", 23, Modifier.padding(start = 14.dp))
    }
    Btn("change", "Change channel", Icons.Swap, small = true, modifier = Modifier.at(700, 874), scroll = false) { swap = sound }
    Btn("layout", "Layout: $layout", Icons.Quad, small = true, modifier = Modifier.at(1010, 874), scroll = false) { layout = if (layout == 4) 2 else layout + 1; if (sound >= layout) sound = 0 }
    Btn("exit", "Exit", Icons.Back, small = true, modifier = Modifier.at(1500, 874), scroll = false) { app.back() }
    if (swap >= 0) ChannelPicker(app, s, onPick = { ids[swap] = it; sound = swap }, onClose = { app.spatial.current = "mv$swap"; swap = -1 })
}

@Composable
private fun BoxScope.ChannelPicker(app: App, s: LiveSnapshot, onPick: (String) -> Unit, onClose: () -> Unit) {
    Spacer(Modifier.fillMaxSize().background(Color(0xB3000510)))
    LaunchedEffect(Unit) { app.spatial.current = "pick0" }
    Column(Modifier.align(Alignment.Center).size(640.dp, 760.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF07152F)).border(2.dp, Color(0xFF26437A), RoundedCornerShape(18.dp)).padding(30.dp)) {
        T("Change channel", 32, Modifier.padding(bottom = 18.dp), weight = FontWeight.Bold)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            s.channels.take(24).forEachIndexed { i, c -> Spot("pick$i", Modifier.padding(6.dp).fillMaxWidth(), c.name, 1, onOk = { onPick(c.id); onClose() }) { on -> ListButton("${c.number ?: ""}   ${c.name}", on) } }
        }
        Spot("pickClose", Modifier.padding(6.dp).fillMaxWidth(), "Close", 1, onOk = onClose) { on -> ListButton("Close", on) }
    }
}

@Composable
fun BoxScope.NetworkPage(app: App, r: Route.Network, s: LiveSnapshot) {
    val c = s.byId[r.id] ?: return
    val p = s.current(c.id)
    val list = s.programs(c.id).filter { it.end > s.now }.take(8)
    var look by remember { mutableStateOf<Program?>(null) }
    Hero((look ?: p).let { if (it.title.startsWith("Dune")) DemoData.art("dune_hero") else it.art ?: it.thumb }, 700, 480)
    Head("Live TV", "Networks", s); Start(app, "watch")
    Logo(c, Modifier.at(136, 82, 150, 66), Alignment.CenterStart, 30); Spacer(Modifier.at(306, 96, 2, 38).background(Color(0x99FFFFFF)))
    Row(Modifier.at(326, 98).height(36.dp), verticalAlignment = Alignment.CenterVertically) { if (!p.placeholder) { Chip("LIVE", 36, 22, dot = true); Spacer(Modifier.width(14.dp)) }; StreamChips(s.formats[c.id], 36, 22, 14) }
    TC(p.title, 136, 205, 58, FontWeight.Bold, width = 760)
    if (!p.placeholder) { TC("${span(p.start, p.end, s.zone)}     •     ${left(p.end - s.now)}", 138, 280, 24); Bar(p.progress(s.now), Modifier.at(138, 310, 458, 12)) } else TC("No guide data for this channel right now", 138, 280, 24, color = Ink.Soft)
    Row(Modifier.at(136, 342), Arrangement.spacedBy(18.dp)) {
        Btn("watch", "Watch live", Icons.Play, true, true) { app.watch(c.id) }
        if (c.canStartOver) Btn("over", "Start over", Icons.Restart) { app.watch(c.id); app.live.startOver(c.id) }
        Btn("fav", "", Icons.Star, fillIcon = c.id in s.favorites) { app.live.toggleFavorite(c.id) }
    }
    TC("Tonight on ${c.name}", 125, 456, 32, FontWeight.SemiBold)
    if (list.isEmpty()) TC("No schedule available", 125, 540, 25, color = Ink.Soft)
    Row(Modifier.at(114, 480, 1550, 232).horizontalScroll(rememberScrollState()).padding(12.dp), Arrangement.spacedBy(18.dp)) {
        list.forEachIndexed { i, x ->
            val future = x.start > s.now
            Card("t$i", "${x.title}, ${clock(x.start, s.zone)}", 494, 204, x.tile ?: x.art ?: x.thumb, moved = { look = x }, onOk = { if (future) { app.live.toggleReminder(c.id, x); app.toast = if (reminderKey(c.id, x) in s.reminders) "Reminder removed" else "Reminder set for ${clock(x.start, s.zone)}" } else app.watch(c.id) }) {
                Box(Modifier.padding(14.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xD9040A16)).padding(horizontal = 14.dp, vertical = 3.dp)) { T(clock(x.start, s.zone), 21, weight = FontWeight.SemiBold) }
                T(x.title, 27, Modifier.align(Alignment.BottomStart).padding(20.dp), weight = FontWeight.SemiBold)
                if (reminderKey(c.id, x) in s.reminders) Glyph(Icons.Bell, 32, Modifier.align(Alignment.TopEnd).padding(14.dp), Ink.Gold, fill = true)
            }
        }
    }
    TC("Available to replay", 125, 732, 30, FontWeight.SemiBold)
    if (c.canStartOver) Row(Modifier.at(114, 748, 1550, 186).padding(12.dp), Arrangement.spacedBy(16.dp)) {
        listOf("The Last of Us" to "tonight_lastofus", "The Penguin" to "penguin_hero", "Dune: Part Two" to "dune_coll", "Interstellar" to "interstellar_wave").forEachIndexed { i, (t, a) ->
            Card("rp$i", "Replay $t", 366, 160, DemoData.art(a), onOk = { app.go(Route.Film(DemoFilms.all.firstOrNull { it.title == t }?.id ?: "penguin", 0)) }) { T(t, 25, Modifier.align(Alignment.BottomStart).padding(16.dp), weight = FontWeight.SemiBold); Glyph(Icons.Restart, 26, Modifier.align(Alignment.TopEnd).padding(12.dp)) }
        }
    } else TC("This channel doesn't offer replays.", 125, 790, 24, color = Ink.Soft)
}
