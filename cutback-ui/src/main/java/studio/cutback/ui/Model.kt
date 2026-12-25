package studio.cutback.ui

import kotlinx.coroutines.flow.StateFlow

/** A channel as the guide shows it. Logos and art are replaceable: an asset path ("asset:...") or a web address. */
data class Channel(
    val id: String,
    val number: Int?,
    val name: String,
    val logo: String? = null,
    val categories: Set<String> = emptySet(),
    val canStartOver: Boolean = false,
)

data class Program(
    val id: String,
    val title: String,
    val start: Long,
    val end: Long,
    val league: String? = null,
    val place: String? = null,
    val art: String? = null,
    val thumb: String? = null,
    /** A wide picture for small tiles. */
    val tile: String? = null,
    /** True only when the guide itself says this is a live event. */
    val liveEvent: Boolean = false,
    val placeholder: Boolean = false,
) {
    fun airing(now: Long) = now in start until end
    fun progress(now: Long) = if (end <= start) 0f else ((now - start).toFloat() / (end - start)).coerceIn(0f, 1f)
}

/** What was really found in a stream. Anything unknown stays null and gets no badge. */
data class StreamInfo(
    val width: Int? = null,
    val height: Int? = null,
    val fps: Float? = null,
    val audioChannels: Int? = null,
    val hdr: Hdr? = null,
) {
    enum class Hdr(val label: String) { HDR10("HDR10"), HDR10_PLUS("HDR10+"), HLG("HLG"), DOLBY_VISION("Dolby Vision") }

    val resolution: String?
        get() {
            val h = height ?: return null
            val w = width ?: 0
            return when {
                w >= 3200 || h >= 1800 -> "4K"
                w >= 2300 || h >= 1300 -> "1440p"
                w >= 1800 || h >= 1000 -> "1080p"
                w >= 1200 || h >= 700 -> "720p"
                h > 0 -> "SD"
                else -> null
            }
        }
    val frameRate: String? get() = fps?.takeIf { it >= 47f }?.let { "${Math.round(it)} FPS" }
    val audio: String?
        get() = when (audioChannels) { null, 0 -> null; 1 -> "Mono"; 2 -> "Stereo"; 6 -> "5.1"; 8 -> "7.1"; else -> "$audioChannels ch" }
}

enum class PlayStatus { IDLE, BUFFERING, PLAYING, ERROR }

data class Playback(
    val channelId: String? = null,
    val status: PlayStatus = PlayStatus.IDLE,
    val info: StreamInfo? = null,
    val error: String? = null,
    val audioTracks: List<String> = emptyList(),
    val audioTrack: Int = 0,
)

data class Category(val id: String, val title: String)

data class LiveSnapshot(
    val now: Long,
    val channels: List<Channel> = emptyList(),
    val categories: List<Category> = listOf(Category(ALL, "All channels")),
    val guide: Map<String, List<Program>> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val reminders: Set<String> = emptySet(),
    val recents: List<String> = emptyList(),
    val formats: Map<String, StreamInfo> = emptyMap(),
    val playback: Playback = Playback(),
    val loading: Boolean = false,
    val notice: String? = null,
    val demo: Boolean = false,
    val zone: java.util.TimeZone = java.util.TimeZone.getDefault(),
) {
    val byId: Map<String, Channel> get() = Lists.byId(channels)

    fun inCategory(id: String): List<Channel> = when (id) {
        ALL -> channels
        FAVORITES -> Lists.of(channels, favorites, id) { it.id in favorites }
        else -> Lists.of(channels, null, id) { id in it.categories }
    }

    fun programs(channelId: String): List<Program> = guide[channelId].orEmpty()

    /** The program at [t]. A gap in the guide becomes one honest "No guide data" block, never an invented show. */
    fun programAt(channelId: String, t: Long): Program {
        val list = programs(channelId)
        list.firstOrNull { t in it.start until it.end }?.let { return it }
        val from = list.filter { it.end <= t }.maxOfOrNull { it.end }
        val to = list.filter { it.start > t }.minOfOrNull { it.start }
        // Fixed two hour blocks, so stepping left and right over missing data lands on the same blocks.
        val anchor = from ?: (floorSlot(t, zone) - Math.floorMod(floorSlot(t, zone), 2 * HOUR))
        val s = anchor + Math.floorDiv(t - anchor, 2 * HOUR) * 2 * HOUR
        val e = minOf(to ?: Long.MAX_VALUE, s + 2 * HOUR)
        return Program("gap:$channelId:$s", "No guide data", s, maxOf(e, s + 1), placeholder = true)
    }

    fun current(channelId: String) = programAt(channelId, now)
    fun next(channelId: String): Program? {
        val c = current(channelId)
        return programs(channelId).firstOrNull { it.start >= c.end }
    }

    companion object {
        const val ALL = "all"
        const val FAVORITES = "favorites"
        const val HOUR = 3_600_000L
        const val SLOT = 1_800_000L
        fun floorSlot(t: Long, zone: java.util.TimeZone): Long {
            val off = zone.getOffset(t)
            return Math.floorDiv(t + off, SLOT) * SLOT - off
        }
    }
}

/** Remembers the last few filtered lists. Playlists can hold tens of thousands of channels, and every key press asks. */
private object Lists {
    private class Kept(val list: Any, val extra: Any?, val id: String, val value: List<Channel>)
    private val kept = ArrayDeque<Kept>()
    private var mapFor: Any? = null
    private var map: Map<String, Channel> = emptyMap()
    @Synchronized fun byId(l: List<Channel>): Map<String, Channel> { if (mapFor !== l) { map = l.associateBy { it.id }; mapFor = l }; return map }
    @Synchronized fun of(l: List<Channel>, extra: Any?, id: String, test: (Channel) -> Boolean): List<Channel> {
        kept.firstOrNull { it.list === l && it.extra === extra && it.id == id }?.let { return it.value }
        return l.filter(test).also { kept.addFirst(Kept(l, extra, id, it)); while (kept.size > 6) kept.removeLast() }
    }
}

/**
 * Guide listings made only for the channels being drawn. Two of these are never equal: a plain map compares by its
 * contents, which are not made yet, so a newly loaded guide would look "unchanged" and never reach the screen.
 */
class LazyGuide(private val make: (String) -> List<Program>?) : AbstractMap<String, List<Program>>() {
    private val made = HashMap<String, List<Program>>()
    override val entries: Set<Map.Entry<String, List<Program>>> get() = emptySet()
    override fun containsKey(key: String) = get(key) != null
    @Synchronized override fun get(key: String): List<Program>? = made[key] ?: make(key)?.also { made[key] = it }
    // An ordinary empty map asks the other side "are you empty?", so this has to answer no.
    override val size get() = 1
    override fun isEmpty() = false
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

/** A channel with no listing is shown by its own name. */
fun heading(p: Program?, ch: Channel?): String = if (p == null || p.placeholder) ch?.name.orEmpty() else p.title

fun reminderKey(channelId: String, p: Program) = "$channelId@${p.start}"

/** Everything the screens may ask for. The Nuvio engine and the local demo each implement it. */
interface LiveHost {
    val state: StateFlow<LiveSnapshot>
    fun tune(channelId: String)
    fun stop()
    fun retry()
    fun toggleFavorite(channelId: String)
    fun toggleReminder(channelId: String, program: Program)
    fun pickAudio(index: Int)
    fun startOver(channelId: String) {}
    /** The guide shows these channels and times; load them if they are missing. */
    fun showing(from: Long, to: Long, channelIds: List<String>) {}
}
