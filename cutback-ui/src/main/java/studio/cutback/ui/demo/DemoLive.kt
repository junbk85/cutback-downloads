package studio.cutback.ui.demo

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import studio.cutback.ui.*
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/** Invented lineup and times for the approved screens. Nothing here comes from a provider. */
object DemoData {
    val zone: TimeZone = TimeZone.getTimeZone("America/New_York")
    val evening: Long = GregorianCalendar(zone).apply { clear(); set(2026, Calendar.DECEMBER, 24, 20, 15, 0) }.timeInMillis
    fun art(n: String) = "asset:demo/art/$n.jpg"
    fun logo(n: String) = "asset:demo/logo/$n.png"
    val categories = listOf("Sports", "Movies", "News", "Kids", "Español")

    private val core = listOf(
        Channel("demo-201", 201, "YES Network", logo("yes"), setOf("Sports")),
        Channel("demo-202", 202, "ESPN", logo("espn"), setOf("Sports")),
        Channel("demo-301", 301, "HBO", logo("hbo"), setOf("Movies"), canStartOver = true),
        Channel("demo-401", 401, "CNN", logo("cnn"), setOf("News")),
        Channel("demo-501", 501, "National Geographic", logo("natgeo"), setOf("Kids")),
        Channel("demo-502", 502, "MSG", logo("msg"), setOf("Sports")),
    )
    val channels = core + (0 until 122).map { i ->
        val c = categories[i % 5]
        Channel("demo-${600 + i}", 600 + i, "${listOf("Arena", "Reel", "Daybreak", "Treehouse", "Plaza")[i % 5]} ${i / 5 + 1}", null, setOf(c))
    }
    val clips = mapOf("demo-201" to "yes", "demo-202" to "espn", "demo-301" to "hbo", "demo-401" to "cnn", "demo-501" to "natgeo", "demo-502" to "msg")
    fun clip(id: String) = clips[id] ?: listOf("msg", "natgeo", "cnn")[Math.floorMod(id.hashCode(), 3)]

    private fun h(hh: Int, mm: Int = 0) = evening + ((hh - 20) * 60 + mm - 15) * 60_000L

    val guide: Map<String, List<Program>> = buildMap {
        fun put(id: String, vararg p: Program) = put(id, p.map { it.copy(id = "$id|${it.start}") })
        fun p(t: String, a: Long, b: Long, art: String? = null, thumb: String? = art, league: String? = null, place: String? = null, live: Boolean = false, tile: String? = null) =
            Program("", t, a, b, league, place, art?.let(::art), thumb?.let(::art), tile?.let(::art), live)
        put("demo-201", p("Yankees vs Red Sox", h(19), h(22), "yankees_hero", "yankees_thumb", "MLB", "Yankee Stadium", true, "tile_yankees"), p("Yankees Postgame", h(22), h(22, 30), "studio"), p("Yankees Classics", h(22, 30), h(25), "yankees"), p("Yankees Vault", h(25), h(28), "g_mlb"))
        put("demo-202", p("SportsCenter", h(20), h(21), "tile_sportscenter", tile = "tile_sportscenter"), p("NFL Live", h(21), h(22), "g_nfl"), p("Formula 1", h(22), h(24), "f1", league = "F1"), p("SportsCenter", h(24), h(26), "tile_sportscenter"))
        put("demo-301", p("Dune: Part Two", h(19, 45), h(22, 30), "dune_mini", "dune_small", tile = "tile_dune"), p("The Last of Us", h(22, 30), h(23, 30), "tonight_lastofus"), p("The Penguin", h(23, 30), h(24, 30), "tonight_penguin"), p("Dune: Part Two", h(24, 30), h(27, 15), "dune_hero"))
        put("demo-401", p("Anderson Cooper 360°", h(20), h(21), "tile_news"), p("The Source", h(21), h(22), "tile_news"), p("NewsNight", h(22), h(23)), p("Overnight News", h(23), h(28)))
        put("demo-501", p("OceanXplorers", h(20), h(21), "tile_whale"), p("The Deep", h(21), h(22), "tile_whale"), p("Secrets of the Whales", h(22), h(24), "whale"))
        put("demo-502", p("Knicks vs Celtics", h(19, 30), h(22), "knicks", league = "NBA", place = "Madison Square Garden", live = true), p("Knicks Night Live", h(22), h(22, 30), "g_nba"), p("Rangers Rewind", h(22, 30), h(24), "g_nhl"))
        val names = listOf(listOf("Match Night", "The Locker Room", "Replay Hour"), listOf("Late Feature", "Double Bill", "After Dark Cinema"), listOf("Evening Report", "World Tonight", "The Briefing"), listOf("Story Time", "Cartoon Club", "Puppet Parade"), listOf("Noticias", "La Novela", "Cine de Noche"))
        channels.drop(6).forEachIndexed { i, c ->
            if (i % 13 == 7) return@forEachIndexed // some channels have no guide on purpose
            var t = h(18) + (i % 4) * 15 * 60_000L
            val list = ArrayList<Program>()
            var k = i
            while (t < h(32)) { val len = listOf(30, 60, 90, 45)[k % 4] * 60_000L; list += Program("${c.id}|$t", names[i % 5][k % 3], t, t + len); t += len; k++ }
            put(c.id, list)
        }
    }
}

/** Runs the approved screens on local clips with a steady sample clock. */
class DemoLive(private val context: Context, private val owner: PictureOwner, private val scope: CoroutineScope, startClock: Long = DemoData.evening, private val clipFolder: String = "demo/clip") : LiveHost {
    private val born = SystemClock.elapsedRealtime()
    private val prefs = context.getSharedPreferences("cutback_demo", Context.MODE_PRIVATE)
    private val clockStart = startClock
    fun now() = clockStart + (SystemClock.elapsedRealtime() - born)
    private val st = MutableStateFlow(
        LiveSnapshot(
            now(), DemoData.channels, listOf(Category(LiveSnapshot.ALL, "All channels"), Category(LiveSnapshot.FAVORITES, "Favorites")) + DemoData.categories.map { Category(it, it) }, DemoData.guide,
            favorites = prefs.getStringSet("favorites", setOf("demo-201"))!!.toSet(), reminders = prefs.getStringSet("reminders", emptySet())!!.toSet(),
            recents = prefs.getString("recents", "demo-202,demo-301,demo-401,demo-501")!!.split(',').filter { it.isNotEmpty() }, demo = true, zone = DemoData.zone,
        ),
    )
    override val state: StateFlow<LiveSnapshot> = st

    init {
        scope.launch { while (true) { delay(1000); st.update { it.copy(now = now()) } } }
        scope.launch { owner.state.collect { p -> st.update { s -> if (s.playback.channelId == null) s else s.copy(playback = s.playback.copy(status = p.status, info = p.info ?: s.playback.info, error = p.error, audioTracks = p.tracks, audioTrack = p.track), formats = p.info?.takeIf { it.height != null }?.let { i -> s.formats + (s.playback.channelId!! to i) } ?: s.formats) } } }
        // Reads each clip's own header, so guide badges are facts about the file and not typed-in labels.
        scope.launch(Dispatchers.IO) { DemoData.clips.forEach { (id, c) -> probe("demo/clip/$c.mp4")?.let { i -> st.update { it.copy(formats = mapOf(id to i) + it.formats) } } } }
    }

    private fun probe(asset: String): StreamInfo? = runCatching {
        val x = MediaExtractor()
        try {
            context.assets.openFd(asset).use { x.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            var i = StreamInfo()
            for (t in 0 until x.trackCount) {
                val f = x.getTrackFormat(t)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) i = i.copy(width = f.getInteger(MediaFormat.KEY_WIDTH), height = f.getInteger(MediaFormat.KEY_HEIGHT), fps = if (f.containsKey(MediaFormat.KEY_FRAME_RATE)) runCatching { f.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.getOrElse { runCatching { f.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrNull() } else null)
                if (mime.startsWith("audio/")) i = i.copy(audioChannels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT))
            }
            i
        } finally { x.release() }
    }.getOrNull()

    override fun tune(channelId: String) {
        val s = st.value
        val old = s.playback.channelId
        val rec = (listOfNotNull(old) + s.recents).distinct().filter { it != channelId }.take(8)
        st.value = s.copy(playback = Playback(channelId, PlayStatus.BUFFERING), recents = rec)
        prefs.edit().putString("recents", (listOf(channelId) + rec).distinct().take(8).joinToString(",")).apply()
        // Channel 612 is a deliberately broken stream, to check the error card.
        owner.play(Uri.parse(if (channelId == "demo-612") "asset:///$clipFolder/missing.mp4" else "asset:///$clipFolder/${DemoData.clip(channelId)}.mp4"), true)
    }

    override fun stop() {
        owner.stop()
        st.update { s -> s.copy(playback = Playback(), recents = (listOfNotNull(s.playback.channelId) + s.recents).distinct().take(8)) }
    }
    override fun retry() { st.value.playback.channelId?.let { id -> st.update { it.copy(playback = Playback(id, PlayStatus.BUFFERING)) }; owner.play(Uri.parse("asset:///$clipFolder/${DemoData.clip(id)}.mp4"), true) } }
    override fun toggleFavorite(channelId: String) = st.update { s -> s.copy(favorites = s.favorites.flip(channelId).also { prefs.edit().putStringSet("favorites", it).apply() }) }
    override fun toggleReminder(channelId: String, program: Program) = st.update { s -> s.copy(reminders = s.reminders.flip(reminderKey(channelId, program)).also { prefs.edit().putStringSet("reminders", it).apply() }) }
    override fun pickAudio(index: Int) = owner.pickAudio(index)
    override fun startOver(channelId: String) { if (st.value.playback.channelId != channelId) tune(channelId) else owner.player.seekTo(0) }
}

fun <T> Set<T>.flip(x: T) = if (x in this) this - x else this + x
