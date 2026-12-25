package com.nuvio.tv.livetv.cutback

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.nuvio.tv.livetv.model.ChannelGroup
import com.nuvio.tv.livetv.model.ChannelPlacement
import com.nuvio.tv.livetv.model.EpgProgram
import com.nuvio.tv.livetv.model.LiveChannel
import com.nuvio.tv.livetv.model.LiveUserState
import com.nuvio.tv.livetv.model.subTitle
import com.nuvio.tv.livetv.ui.KeepScreenAwake
import com.nuvio.tv.livetv.ui.LivePlayerSurface
import com.nuvio.tv.livetv.ui.LiveTvFullscreen
import com.nuvio.tv.livetv.ui.LiveTvViewModel
import com.nuvio.tv.livetv.ui.PauseLiveTvInBackground
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import studio.cutback.ui.Act
import studio.cutback.ui.ArtLoader
import studio.cutback.ui.Category
import studio.cutback.ui.Channel
import studio.cutback.ui.LazyGuide
import studio.cutback.ui.LiveControl
import studio.cutback.ui.LiveHost
import studio.cutback.ui.LiveScreen
import studio.cutback.ui.LiveSnapshot
import studio.cutback.ui.LocalArt
import studio.cutback.ui.Page
import studio.cutback.ui.PlayStatus
import studio.cutback.ui.Playback
import studio.cutback.ui.Program
import studio.cutback.ui.StreamInfo

/** True while CUTBACK's own Live TV pages are on screen: they bring their own menu, so Nuvio's steps aside. */
object CutbackOnScreen { val now = MutableStateFlow(false) }

/** Where you were in the guide, for coming back from another section. */
private var place = studio.cutback.ui.LiveNav()

internal fun cutbackProgram(channelKey: String, p: EpgProgram, poster: String?) = Program(
    id = "$channelKey|${p.startMs}", title = p.englishTitle ?: p.title, start = p.startMs, end = p.stopMs,
    league = p.category?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() && it.length <= 24 }, place = p.subTitle?.takeIf { it.length <= 44 },
    art = p.icon ?: poster, thumb = p.icon ?: poster,
    // The guide itself has to call it live; CUTBACK never guesses.
    liveEvent = p.category?.contains("live", true) == true || p.title.startsWith("Live:", true) || p.title.endsWith("(Live)", true),
)

internal fun cutbackChannels(channels: List<LiveChannel>, groups: List<ChannelGroup>, user: LiveUserState, canRestart: (LiveChannel) -> Boolean): Pair<List<Channel>, List<Category>> {
    val own = user.customGroups.associate { g -> g.id to g.channelKeys.map { ChannelPlacement.baseKeyOf(it) }.toHashSet() }
    val open = groups.filter { !it.locked && !it.special && it.id != ChannelGroup.SEARCH && it.id != ChannelGroup.RECENT }
    val list = channels.map { c -> Channel(c.key, c.number.takeIf { it > 0 }, c.name, c.logo ?: c.logoBackup, buildSet { add(c.groupId); own.forEach { (id, keys) -> if (c.key in keys) add(id) } }, canStartOver = c.catchup != null && canRestart(c)) }
    val used = list.flatMapTo(HashSet()) { it.categories }
    return list to listOf(Category(LiveSnapshot.ALL, "All channels"), Category(LiveSnapshot.FAVORITES, "Favorites")) + open.filter { it.id in used }.map { Category(it.id, it.title) }
}

/** Lets CUTBACK's screens drive Nuvio's Live TV engine. No playlist address, login or stream link ever passes through here. */
internal class NuvioLive(private val vm: LiveTvViewModel, private val scope: CoroutineScope) : LiveHost {
    private val out = MutableStateFlow(LiveSnapshot(System.currentTimeMillis(), loading = true))
    override val state: StateFlow<LiveSnapshot> = out
    private val posters = MutableStateFlow<Map<String, String>>(emptyMap())
    private val asked = HashSet<String>()
    private var byKey: Map<String, LiveChannel> = emptyMap()
    private var infos: Map<String, StreamInfo> = emptyMap()

    init {
        scope.launch {
            // Channels, groups and your choices: rebuilt only when one of them really changes.
            combine(vm.uiState, vm.userState) { ui, user -> ui to user }.collectLatest { (ui, user) ->
                val base = ui.allVisibleChannels
                // Playlists can hold tens of thousands of channels: sort them out away from the screen's thread.
                val (keys, made) = withContext(Dispatchers.Default) { base.associateBy { it.key } to cutbackChannels(base, ui.groups, user, vm::canWatchFromStart) }
                byKey = keys
                val (channels, categories) = made
                val seen = user.channelQuality.mapNotNull { (k, q) -> when (q) { "4K" -> 2160; "FHD" -> 1080; "HD" -> 720; else -> null }?.let { k to StreamInfo(height = it) } }.toMap()
                out.value = out.value.copy(
                    channels = channels, categories = categories, favorites = user.favorites.map { ChannelPlacement.baseKeyOf(it) }.toSet(), recents = user.recent.map { ChannelPlacement.baseKeyOf(it) },
                    reminders = user.reminders.map { "${it.channelKey}@${it.startMs}" }.toSet(), formats = seen + infos,
                    loading = channels.isEmpty() && ui.hasSources && vm.status.value.let { it.loading || !it.loadedOnce },
                    notice = if (!ui.hasSources) "Open Settings on the left to add your playlist and guide." else vm.status.value.error,
                )
            }
        }
        scope.launch { combine(vm.programs, posters) { p, a -> LazyGuide { key -> p[key]?.map { cutbackProgram(key, it, a["$key|${it.startMs}"]) } } }.collect { g -> out.value = out.value.copy(guide = g) } }
        scope.launch { vm.now.collect { t -> out.value = out.value.copy(now = t) } }
        scope.launch { vm.status.collect { st -> out.value = out.value.copy(loading = out.value.channels.isEmpty() && vm.uiState.value.hasSources && (st.loading || !st.loadedOnce), notice = if (!vm.uiState.value.hasSources) out.value.notice else st.error) } }
        scope.launch { vm.playbackState.collect { publish() } }
        // Frame rate is measured while playing, so look again a few times after a channel starts.
        scope.launch { while (true) { kotlinx.coroutines.delay(3_000); if (vm.playbackState.value.channelKey != null) publish() } }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun publish() {
        val p = vm.playbackState.value
        val key = p.channelKey?.let { ChannelPlacement.baseKeyOf(it) }
        val player = vm.playback.player
        val tracks = if (key == null) emptyList() else vm.playback.audioTracks()
        val info = if (key == null || !p.hasRenderedVideoFrame) null else {
            val i = studio.cutback.ui.demo.streamInfo(player?.videoFormat, player?.videoSize, player?.audioFormat)
            i.copy(fps = i.fps ?: vm.playback.measuredFps.takeIf { it > 1f })
        }
        if (key != null && info?.height != null) { infos = infos + (key to info); vm.recordQuality(key, info.height!!) }
        out.value = out.value.copy(
            playback = Playback(
                key,
                when { key == null -> PlayStatus.IDLE; p.error != null -> PlayStatus.ERROR; p.isBuffering || !p.hasRenderedVideoFrame && !p.isPlaying -> PlayStatus.BUFFERING; else -> PlayStatus.PLAYING },
                info, p.error, tracks.map { it.label }, maxOf(0, tracks.indexOfFirst { it.selected }),
            ),
            formats = if (key != null && info?.height != null) out.value.formats + (key to info) else out.value.formats,
        )
    }

    override fun tune(channelId: String) { byKey[channelId]?.let { vm.preview(it, startFullscreen = true) } }
    override fun stop() = vm.playback.stop()
    override fun retry() = vm.playback.retry()
    override fun toggleFavorite(channelId: String) { byKey[channelId]?.let { vm.toggleFavorite(it) } }
    override fun toggleReminder(channelId: String, program: Program) { val c = byKey[channelId] ?: return; vm.programs.value[channelId]?.firstOrNull { it.startMs == program.start }?.let { vm.toggleReminder(c, it) } }
    override fun pickAudio(index: Int) { vm.playback.audioTracks().getOrNull(index)?.let { vm.playback.pickAudio(it); publish() } }
    override fun startOver(channelId: String) { byKey[channelId]?.let { if (!vm.watchFromStart(it)) tune(channelId) } }
    override fun showing(from: Long, to: Long, channelIds: List<String>) {
        vm.ensureGuideRange(from, to, channelIds)
        scope.launch {
            val now = System.currentTimeMillis()
            for (k in channelIds) {
                val c = byKey[k] ?: continue
                val p = vm.programs.value[k]?.firstOrNull { it.isLive(now) } ?: continue
                val id = "$k|${p.startMs}"
                if (p.icon != null || !asked.add(id)) continue
                runCatching { vm.posterFor(p.title, p, c, urgent = false) }.getOrNull()?.let { posters.value = posters.value + (id to it) }
            }
        }
    }
}

private val Coil: ArtLoader = { model, modifier, scale, align -> AsyncImage(model = model, contentDescription = null, modifier = modifier, contentScale = scale, alignment = align) }

@Composable
fun CutbackLiveTvRoute(onRail: (Int) -> Unit, onAddPlaylist: () -> Unit, onMultiview: () -> Unit, onLeave: () -> Unit, viewModel: LiveTvViewModel = hiltViewModel()) {
    val vm = viewModel
    val scope = rememberCoroutineScope()
    val host = remember(vm) { NuvioLive(vm, scope) }
    val control = remember(host) {
        LiveControl(host, { a -> when (a) { is Act.Rail -> if (a.index == 6 && !vm.uiState.value.hasSources) onAddPlaylist() else onRail(a.index); Act.Multiview -> onMultiview(); Act.Leave -> onLeave(); else -> Unit } },
            start = place.copy(page = Page.GUIDE, zone = studio.cutback.ui.Zone.GRID, panel = studio.cutback.ui.Panel.NONE, sheet = null, cursor = 0, windowStart = 0, baseSlot = 0, rail = studio.cutback.ui.LiveNav.RAIL_LIVE))
    }
    val settings by vm.settings.collectAsState()
    val pb by vm.playbackState.collectAsState()
    DisposableEffect(vm) {
        CutbackOnScreen.now.value = true
        vm.playback.attach()
        onDispose { place = control.nav; LiveTvFullscreen.active.value = false; CutbackOnScreen.now.value = false; vm.playback.detach() }
    }
    PauseLiveTvInBackground(vm.playback)
    KeepScreenAwake(pb.channelKey != null)
    LaunchedEffect(control.nav.page) { LiveTvFullscreen.active.value = control.nav.page == Page.PLAYER }
    CompositionLocalProvider(LocalArt provides Coil) {
        LiveScreen(host, control) { m -> LivePlayerSurface(vm.playback.player, settings.subtitleAppearance, m, useSurfaceView = true, onAttached = { vm.playback.onSurfaceAttached() }) }
    }
}
