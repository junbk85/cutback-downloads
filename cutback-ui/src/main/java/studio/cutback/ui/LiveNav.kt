package studio.cutback.ui

/** Remote control logic for Guide, Player and Mini Guide. Plain Kotlin with no Android in it, so every key path is tested. */
enum class Key { UP, DOWN, LEFT, RIGHT, OK, LONG_OK, BACK, CH_UP, CH_DOWN, GUIDE }

enum class Page { GUIDE, PLAYER }
enum class Zone { RAIL, TABS, UP_NEXT, GRID }
enum class Panel { NONE, DECK, MINI, AUDIO }

enum class Opt(val label: String) {
    WATCH("Watch now"), REMIND("Remind me"), UNREMIND("Remove reminder"),
    FAVORITE("Add to favorites"), UNFAVORITE("Remove from favorites"),
    START_OVER("Start over"), NETWORK("Channel page"), CLOSE("Close"),
}

data class Sheet(val channelId: String, val program: Program, val options: List<Opt>, val index: Int = 0)

data class LiveNav(
    val page: Page = Page.GUIDE,
    val zone: Zone = Zone.GRID,
    val rail: Int = RAIL_LIVE,
    val tab: Int = 0,
    val row: Int = 0,
    val top: Int = 0,
    val cursor: Long = 0,
    val windowStart: Long = 0,
    val panel: Panel = Panel.NONE,
    val deckTop: Boolean = false,
    val deckButton: Int = 0,
    val tile: Int = 1,
    val mini: Int = 0,
    val miniButtons: Boolean = false,
    val miniButton: Int = 0,
    val audio: Int = 0,
    val sheet: Sheet? = null,
    val baseSlot: Long = 0,
) {
    companion object {
        const val RAIL_SIZE = 7
        const val RAIL_LIVE = 3
        const val ROWS = 5
        /** 114.6 minutes fit between the first time and the right edge, as in the approved guide. */
        const val SPAN = 6_876_000L
        const val AHEAD = 48 * LiveSnapshot.HOUR
    }
}

sealed interface Act {
    data class Tune(val id: String) : Act
    data object Stop : Act
    data object Retry : Act
    data class Favorite(val id: String) : Act
    data class Remind(val id: String, val program: Program) : Act
    data class StartOver(val id: String) : Act
    data class Audio(val index: Int) : Act
    data class Rail(val index: Int) : Act
    data class Network(val id: String) : Act
    data object Multiview : Act
    data object Leave : Act
}

data class Step(val nav: LiveNav, val acts: List<Act> = emptyList())

fun LiveNav.category(s: LiveSnapshot) = s.categories.getOrElse(tab) { s.categories.first() }.id
fun LiveNav.rows(s: LiveSnapshot) = s.inCategory(category(s))
fun LiveNav.focusedChannel(s: LiveSnapshot) = rows(s).getOrNull(row)
fun LiveNav.focusedProgram(s: LiveSnapshot) = focusedChannel(s)?.let { s.programAt(it.id, cursor) }

/** Current channel first, then the ones watched before it, then the list, always five when there are five. */
fun recentTiles(s: LiveSnapshot): List<Channel> {
    val first = listOfNotNull(s.playback.channelId) + s.recents
    return (first.mapNotNull { s.byId[it] } + s.channels.take(12)).distinctBy { it.id }.take(5)
}

/** Keeps every position valid when the clock, the guide or the list changes underneath it. */
fun LiveNav.settle(s: LiveSnapshot): LiveNav {
    val base = LiveSnapshot.floorSlot(s.now, s.zone)
    var n = this
    if (n.baseSlot != base) {
        val follow = n.baseSlot == 0L || n.windowStart <= n.baseSlot
        n = n.copy(baseSlot = base, windowStart = if (follow) base else maxOf(n.windowStart, base))
    }
    if (n.cursor == 0L) n = n.copy(cursor = s.now)
    if (n.tab >= s.categories.size) n = n.copy(tab = 0)
    val rows = n.rows(s)
    val r = n.row.coerceIn(0, maxOf(0, rows.size - 1))
    n = n.copy(row = r, top = n.top.coerceIn(maxOf(0, r - LiveNav.ROWS + 1), r).coerceAtMost(maxOf(0, rows.size - LiveNav.ROWS)).coerceAtLeast(0))
    val p = n.focusedProgram(s)
    if (p != null && p.end <= s.now) n = n.copy(cursor = s.now)
    n = n.copy(mini = n.mini.coerceIn(0, maxOf(0, s.channels.size - 1)), tile = n.tile.coerceIn(0, maxOf(0, recentTiles(s).size - 1)))
    return n
}

private fun LiveNav.toRow(to: Int, s: LiveSnapshot): LiveNav {
    val size = rows(s).size
    if (size == 0) return this
    val r = to.coerceIn(0, size - 1)
    val t = when { r < top -> r; r >= top + LiveNav.ROWS -> r - LiveNav.ROWS + 1; else -> top }
    return copy(row = r, top = t)
}

private fun optionsFor(s: LiveSnapshot, ch: Channel, p: Program, future: Boolean) = buildList {
    if (future) add(if (reminderKey(ch.id, p) in s.reminders) Opt.UNREMIND else Opt.REMIND)
    else {
        add(Opt.WATCH)
        if (ch.canStartOver && !p.placeholder) add(Opt.START_OVER)
    }
    add(if (ch.id in s.favorites) Opt.UNFAVORITE else Opt.FAVORITE)
    if (s.demo) add(Opt.NETWORK)
    add(Opt.CLOSE)
}

private fun LiveNav.play(id: String, s: LiveSnapshot, more: LiveNav.() -> LiveNav = { this }): Step {
    val same = s.playback.channelId == id && s.playback.status != PlayStatus.ERROR
    val n = copy(page = Page.PLAYER, panel = Panel.NONE, sheet = null).more()
    return Step(n, if (same) emptyList() else listOf(Act.Tune(id)))
}

fun reduce(from: LiveNav, key: Key, s: LiveSnapshot): Step {
    val n = from.settle(s)
    n.sheet?.let { return sheetKey(n, it, key, s) }
    return if (n.page == Page.GUIDE) guideKey(n, key, s) else playerKey(n, key, s)
}

private fun sheetKey(n: LiveNav, sh: Sheet, key: Key, s: LiveSnapshot): Step = when (key) {
    Key.UP -> Step(n.copy(sheet = sh.copy(index = maxOf(0, sh.index - 1))))
    Key.DOWN -> Step(n.copy(sheet = sh.copy(index = minOf(sh.options.size - 1, sh.index + 1))))
    Key.BACK -> Step(n.copy(sheet = null))
    Key.OK -> {
        val shut = n.copy(sheet = null)
        when (sh.options[sh.index]) {
            Opt.WATCH -> shut.play(sh.channelId, s)
            Opt.REMIND, Opt.UNREMIND -> Step(shut, listOf(Act.Remind(sh.channelId, sh.program)))
            Opt.FAVORITE, Opt.UNFAVORITE -> Step(shut, listOf(Act.Favorite(sh.channelId)))
            Opt.START_OVER -> Step(shut.copy(page = Page.PLAYER, panel = Panel.NONE), listOf(Act.StartOver(sh.channelId)))
            Opt.NETWORK -> Step(shut, listOf(Act.Network(sh.channelId)))
            Opt.CLOSE -> Step(shut)
        }
    }
    else -> Step(n)
}

private fun guideKey(n: LiveNav, key: Key, s: LiveSnapshot): Step {
    val ch = n.focusedChannel(s)
    val p = n.focusedProgram(s)
    val hasNext = ch != null && s.next(ch.id) != null
    if (key == Key.CH_UP || key == Key.CH_DOWN) return Step(n.copy(zone = Zone.GRID).toRow(n.row + if (key == Key.CH_UP) -LiveNav.ROWS else LiveNav.ROWS, s))
    return when (n.zone) {
        Zone.RAIL -> when (key) {
            Key.UP -> Step(n.copy(rail = maxOf(0, n.rail - 1)))
            Key.DOWN -> Step(n.copy(rail = minOf(LiveNav.RAIL_SIZE - 1, n.rail + 1)))
            Key.RIGHT -> Step(n.copy(zone = if (ch == null) Zone.TABS else Zone.GRID, rail = LiveNav.RAIL_LIVE))
            Key.OK -> if (n.rail == LiveNav.RAIL_LIVE) Step(n.copy(zone = if (ch == null) Zone.TABS else Zone.GRID)) else Step(n, listOf(Act.Rail(n.rail)))
            Key.BACK -> Step(n, listOf(Act.Leave))
            else -> Step(n)
        }
        Zone.TABS -> when (key) {
            Key.LEFT -> if (n.tab == 0) Step(n.copy(zone = Zone.RAIL)) else Step(n.copy(tab = n.tab - 1, row = 0, top = 0, cursor = s.now, windowStart = n.baseSlot))
            Key.RIGHT -> if (n.tab == s.categories.size - 1) Step(if (hasNext) n.copy(zone = Zone.UP_NEXT) else n)
                else Step(n.copy(tab = n.tab + 1, row = 0, top = 0, cursor = s.now, windowStart = n.baseSlot))
            Key.UP -> Step(if (hasNext) n.copy(zone = Zone.UP_NEXT) else n)
            Key.DOWN, Key.OK -> Step(if (ch != null) n.copy(zone = Zone.GRID) else n)
            Key.BACK -> Step(if (ch != null) n.copy(zone = Zone.GRID) else n.copy(zone = Zone.RAIL))
            else -> Step(n)
        }
        Zone.UP_NEXT -> when (key) {
            Key.DOWN, Key.LEFT -> Step(n.copy(zone = Zone.TABS))
            Key.BACK -> Step(n.copy(zone = Zone.GRID))
            Key.OK -> {
                val nx = ch?.let { s.next(it.id) }
                if (ch != null && nx != null) Step(n, listOf(Act.Remind(ch.id, nx))) else Step(n)
            }
            else -> Step(n)
        }
        Zone.GRID -> {
            if (ch == null || p == null) return when (key) {
                Key.LEFT, Key.BACK -> Step(n.copy(zone = Zone.RAIL))
                else -> Step(n.copy(zone = Zone.TABS))
            }
            when (key) {
                Key.UP -> if (n.row == 0) Step(n.copy(zone = Zone.TABS)) else Step(n.toRow(n.row - 1, s))
                Key.DOWN -> Step(n.toRow(n.row + 1, s))
                Key.RIGHT -> {
                    if (p.end >= n.baseSlot + LiveNav.AHEAD) return Step(n)
                    val end = n.windowStart + LiveNav.SPAN
                    // Slide the times along when the next show would start too near the right edge to read.
                    val w = if (p.end > end - 1_200_000L) LiveSnapshot.floorSlot(p.end, s.zone) - LiveSnapshot.SLOT else n.windowStart
                    Step(n.copy(cursor = p.end, windowStart = maxOf(w, n.windowStart)))
                }
                Key.LEFT -> when {
                    p.start > maxOf(n.windowStart, s.now) -> {
                        val before = s.programAt(ch.id, p.start - 1)
                        val t = maxOf(before.start, if (before.airing(s.now)) s.now else 0)
                        Step(n.copy(cursor = t, windowStart = if (t < n.windowStart) maxOf(n.baseSlot, LiveSnapshot.floorSlot(t, s.zone)) else n.windowStart))
                    }
                    n.windowStart > n.baseSlot -> {
                        val before = s.programAt(ch.id, maxOf(p.start - 1, s.now))
                        val t = maxOf(before.start, if (before.airing(s.now)) s.now else 0)
                        Step(n.copy(cursor = t, windowStart = maxOf(n.baseSlot, minOf(n.windowStart - LiveSnapshot.SLOT, LiveSnapshot.floorSlot(t, s.zone)))))
                    }
                    else -> Step(n.copy(zone = Zone.RAIL))
                }
                Key.OK -> if (p.airing(s.now)) n.play(ch.id, s) else Step(n.copy(sheet = Sheet(ch.id, p, optionsFor(s, ch, p, true))))
                Key.LONG_OK -> Step(n.copy(sheet = Sheet(ch.id, p, optionsFor(s, ch, p, !p.airing(s.now)))))
                Key.BACK -> if (n.windowStart > n.baseSlot || n.cursor > s.now + 1000 && !p.airing(s.now)) Step(n.copy(cursor = s.now, windowStart = n.baseSlot)) else Step(n.copy(zone = Zone.RAIL))
                else -> Step(n)
            }
        }
    }
}

private fun toGuide(n: LiveNav, s: LiveSnapshot): Step {
    val rows = n.rows(s)
    val at = rows.indexOfFirst { it.id == s.playback.channelId }
    val back = n.copy(page = Page.GUIDE, zone = Zone.GRID, panel = Panel.NONE, cursor = s.now, windowStart = n.baseSlot)
    return Step(if (at >= 0) back.toRow(at, s) else back, listOf(Act.Stop))
}

private fun zap(n: LiveNav, by: Int, s: LiveSnapshot): Step {
    if (s.channels.isEmpty()) return Step(n)
    val at = s.channels.indexOfFirst { it.id == s.playback.channelId }
    val to = Math.floorMod(at + by, s.channels.size)
    return Step(n.copy(panel = Panel.NONE), listOf(Act.Tune(s.channels[to].id)))
}

fun lastChannel(s: LiveSnapshot) = s.recents.firstOrNull { it != s.playback.channelId && it in s.byId }

private fun playerKey(n: LiveNav, key: Key, s: LiveSnapshot): Step {
    val err = s.playback.status == PlayStatus.ERROR
    if (key == Key.CH_UP) return zap(n, -1, s)
    if (key == Key.CH_DOWN) return zap(n, 1, s)
    if (key == Key.GUIDE) return toGuide(n, s)
    return when (n.panel) {
        Panel.NONE -> when (key) {
            Key.OK -> if (err) Step(n, listOf(Act.Retry)) else Step(n.copy(panel = Panel.DECK, deckTop = false, tile = minOf(1, recentTiles(s).size - 1)))
            Key.UP, Key.DOWN -> Step(n.copy(panel = Panel.DECK, deckTop = false, tile = minOf(1, recentTiles(s).size - 1)))
            Key.RIGHT -> Step(n.copy(panel = Panel.MINI, miniButtons = false, mini = maxOf(0, s.channels.indexOfFirst { it.id == s.playback.channelId })))
            Key.BACK -> toGuide(n, s)
            else -> Step(n)
        }
        Panel.DECK -> when (key) {
            Key.BACK -> Step(n.copy(panel = Panel.NONE))
            Key.UP -> Step(n.copy(deckTop = true))
            Key.DOWN -> Step(n.copy(deckTop = false))
            Key.LEFT -> Step(if (n.deckTop) n.copy(deckButton = maxOf(0, n.deckButton - 1)) else n.copy(tile = maxOf(0, n.tile - 1)))
            Key.RIGHT -> Step(if (n.deckTop) n.copy(deckButton = minOf(2, n.deckButton + 1)) else n.copy(tile = minOf(recentTiles(s).size - 1, n.tile + 1)))
            Key.OK -> if (n.deckTop) when (n.deckButton) {
                0 -> toGuide(n, s)
                1 -> Step(n.copy(panel = Panel.AUDIO, audio = s.playback.audioTrack))
                else -> Step(n.copy(panel = Panel.NONE), listOf(Act.Multiview))
            } else recentTiles(s).getOrNull(n.tile)?.let { n.play(it.id, s) } ?: Step(n)
            else -> Step(n)
        }
        Panel.AUDIO -> when (key) {
            Key.UP -> Step(n.copy(audio = maxOf(0, n.audio - 1)))
            Key.DOWN -> Step(n.copy(audio = minOf(maxOf(0, s.playback.audioTracks.size - 1), n.audio + 1)))
            Key.OK -> Step(n.copy(panel = Panel.DECK), if (s.playback.audioTracks.isEmpty()) emptyList() else listOf(Act.Audio(n.audio)))
            Key.BACK, Key.LEFT -> Step(n.copy(panel = Panel.DECK))
            else -> Step(n)
        }
        Panel.MINI -> when (key) {
            Key.BACK -> Step(n.copy(panel = Panel.NONE))
            Key.UP -> Step(if (n.miniButtons) n else n.copy(mini = maxOf(0, n.mini - 1)))
            Key.DOWN -> Step(if (n.miniButtons) n else n.copy(mini = minOf(s.channels.size - 1, n.mini + 1)))
            Key.LEFT -> Step(if (n.miniButtons) n.copy(miniButton = 0) else n.copy(miniButtons = true, miniButton = 1))
            Key.RIGHT -> Step(if (n.miniButtons && n.miniButton == 0) n.copy(miniButton = 1) else n.copy(miniButtons = false))
            Key.OK -> if (n.miniButtons) {
                if (n.miniButton == 1) Step(n.copy(panel = Panel.NONE), listOf(Act.Multiview))
                else lastChannel(s)?.let { Step(n, listOf(Act.Tune(it))) } ?: Step(n)
            } else s.channels.getOrNull(n.mini)?.let { n.play(it.id, s) } ?: Step(n)
            else -> Step(n)
        }
    }
}
