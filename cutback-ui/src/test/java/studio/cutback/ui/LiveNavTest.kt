package studio.cutback.ui

import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class LiveNavTest {
    private val tz = TimeZone.getTimeZone("America/New_York")
    private val t0 = LiveSnapshot.floorSlot(1_798_161_300_000L, tz) // a half hour
    private val min = 60_000L
    private val now = t0 + 15 * min
    private fun p(ch: String, t: String, a: Long, b: Long) = Program("$ch|$a", t, t0 + a * min, t0 + b * min)
    private val ids = (1..9).map { "c$it" }
    private val snap = LiveSnapshot(
        now, ids.mapIndexed { i, c -> Channel(c, 200 + i, c, categories = if (i % 2 == 0) setOf("Sports") else setOf("News"), canStartOver = i == 2) },
        listOf(Category("all", "All"), Category("favorites", "Favorites"), Category("Sports", "Sports")),
        mapOf("c1" to listOf(p("c1", "Game", -60, 120), p("c1", "Post", 120, 150), p("c1", "Late", 150, 300)),
            "c2" to listOf(p("c2", "A", 0, 60), p("c2", "B", 60, 120), p("c2", "C", 120, 600)),
            "c3" to listOf(p("c3", "Film", -15, 150)), "c4" to emptyList(), "c5" to listOf(p("c5", "X", 0, 30), p("c5", "Y", 60, 90))),
        recents = listOf("c2", "c3"), zone = tz,
    )
    private var s = snap
    private var n = LiveNav()
    private val acts = ArrayList<Act>()
    private fun go(vararg k: Key) { acts.clear(); k.forEach { val r = reduce(n, it, s); n = r.nav; acts += r.acts; r.acts.forEach { a -> if (a is Act.Tune) s = s.copy(playback = Playback(a.id, PlayStatus.PLAYING), recents = (listOfNotNull(s.playback.channelId) + s.recents).distinct().filter { x -> x != a.id }) else if (a == Act.Stop) s = s.copy(playback = Playback()) } } }

    @Test fun okOnAiringTunesOnce() { go(Key.OK); assertEquals(Page.PLAYER, n.page); assertEquals(listOf<Act>(Act.Tune("c1")), acts) }
    @Test fun okOnFutureOpensReminderAndNeverTunes() {
        go(Key.DOWN, Key.RIGHT, Key.OK)
        assertEquals("B", n.sheet!!.program.title); assertEquals(Opt.REMIND, n.sheet!!.options[0]); assertTrue(acts.isEmpty()); assertEquals(Page.GUIDE, n.page)
        go(Key.OK); assertTrue(acts.single() is Act.Remind); assertNull(n.sheet)
    }
    @Test fun longOkOpensOptionsWithoutTuning() { go(Key.LONG_OK); assertNotNull(n.sheet); assertTrue(acts.isEmpty()); assertTrue(Opt.FAVORITE in n.sheet!!.options); go(Key.BACK); assertNull(n.sheet); assertEquals(Page.GUIDE, n.page) }
    @Test fun startOverOnlyWhenOffered() { go(Key.LONG_OK); assertFalse(Opt.START_OVER in n.sheet!!.options); go(Key.BACK, Key.DOWN, Key.DOWN, Key.LONG_OK); assertTrue(Opt.START_OVER in n.sheet!!.options) }
    @Test fun leftFromNowGoesToRailAndBackRightReturns() { go(Key.LEFT); assertEquals(Zone.RAIL, n.zone); assertEquals(LiveNav.RAIL_LIVE, n.rail); go(Key.RIGHT); assertEquals(Zone.GRID, n.zone) }
    @Test fun rightThenLeftComesHome() {
        go(Key.DOWN, Key.RIGHT, Key.RIGHT); assertEquals("C", n.focusedProgram(s)!!.title); assertTrue(n.windowStart > t0)
        go(Key.LEFT, Key.LEFT); assertEquals("A", n.focusedProgram(s)!!.title); assertEquals(t0, n.windowStart); go(Key.LEFT); assertEquals(Zone.RAIL, n.zone)
    }
    @Test fun focusedShowIsAlwaysVisible() {
        repeat(40) { go(Key.RIGHT); val f = n.focusedProgram(s)!!; assertTrue("${f.start} ${n.windowStart}", f.end > n.windowStart && f.start < n.windowStart + LiveNav.SPAN) }
        repeat(60) { if (n.zone == Zone.GRID) { go(Key.LEFT); val f = n.focusedProgram(s)!!; assertTrue(f.end > n.windowStart && f.start < n.windowStart + LiveNav.SPAN) } }
        assertEquals(Zone.RAIL, n.zone); assertEquals(t0, n.windowStart)
    }
    @Test fun rowsScrollFiveAtATime() { repeat(8) { go(Key.DOWN) }; assertEquals(8, n.row); assertEquals(4, n.top); go(Key.DOWN); assertEquals(8, n.row); repeat(8) { go(Key.UP) }; assertEquals(0, n.top); go(Key.UP); assertEquals(Zone.TABS, n.zone) }
    @Test fun missingGuideSaysSoAndStillPlays() { repeat(3) { go(Key.DOWN) }; assertTrue(n.focusedProgram(s)!!.placeholder); go(Key.OK); assertEquals(listOf<Act>(Act.Tune("c4")), acts) }
    @Test fun gapBetweenShowsIsAGap() { val g = s.programAt("c5", t0 + 40 * min); assertTrue(g.placeholder); assertEquals(t0 + 30 * min, g.start); assertEquals(t0 + 60 * min, g.end) }
    @Test fun clockRollsTheGuideForward() { go(Key.DOWN); s = s.copy(now = t0 + 61 * min); n = n.settle(s); assertEquals(t0 + 60 * min, n.windowStart); assertEquals("B", n.focusedProgram(s)!!.title) }
    @Test fun rolloverLeavesALookAheadAlone() { go(Key.DOWN, Key.RIGHT, Key.RIGHT); val w = n.windowStart; s = s.copy(now = t0 + 31 * min); n = n.settle(s); assertEquals(w, n.windowStart); assertEquals("C", n.focusedProgram(s)!!.title) }
    @Test fun midnightIsJustAnotherSlot() { val m = 1_798_174_800_000L; assertEquals("12:00 AM", clock(m, tz)); assertEquals(m, LiveSnapshot.floorSlot(m + 5 * min, tz)) }
    @Test fun halfHourTimeZones() { val india = TimeZone.getTimeZone("Asia/Kathmandu"); val f = LiveSnapshot.floorSlot(now, india); assertTrue(clock(f, india).contains(":00") || clock(f, india).contains(":30")) }
    @Test fun emptyFavoritesIsSafe() { go(Key.UP, Key.RIGHT); assertEquals("favorites", n.category(s)); assertNull(n.focusedChannel(s)); go(Key.DOWN, Key.OK, Key.UP); assertEquals(Zone.TABS, n.zone); assertTrue(acts.isEmpty()) }
    @Test fun nothingLoadedIsSafe() { s = LiveSnapshot(now, zone = tz); Key.entries.forEach { go(it) }; n = LiveNav(page = Page.PLAYER); Key.entries.forEach { go(it) } }
    @Test fun upNextTogglesReminder() { go(Key.UP, Key.UP); assertEquals(Zone.UP_NEXT, n.zone); go(Key.OK); assertEquals("Post", (acts.single() as Act.Remind).program.title) }

    @Test fun deckBrowsingNeverTunes() { go(Key.OK); go(Key.OK); assertEquals(Panel.DECK, n.panel); go(Key.RIGHT, Key.RIGHT, Key.LEFT, Key.UP, Key.RIGHT, Key.DOWN); assertTrue(acts.isEmpty()) }
    @Test fun deckTileTunes() { go(Key.OK); go(Key.OK, Key.OK); assertEquals(listOf<Act>(Act.Tune("c2")), acts); assertEquals(Panel.NONE, n.panel) }
    @Test fun currentTileDoesNotRestart() { go(Key.OK); go(Key.OK, Key.LEFT, Key.OK); assertTrue(acts.isEmpty()) }
    @Test fun backPeelsOneLayer() { go(Key.OK); go(Key.OK, Key.UP, Key.RIGHT, Key.OK); assertEquals(Panel.AUDIO, n.panel); go(Key.BACK); assertEquals(Panel.DECK, n.panel); go(Key.BACK); assertEquals(Panel.NONE, n.panel); assertTrue(acts.isEmpty()); go(Key.BACK); assertEquals(Page.GUIDE, n.page); assertEquals(listOf<Act>(Act.Stop), acts) }
    @Test fun guideReturnsToTheChannelYouWatched() { go(Key.OK); go(Key.RIGHT, Key.DOWN, Key.DOWN, Key.DOWN, Key.DOWN, Key.DOWN, Key.DOWN, Key.OK); assertEquals("c7", s.playback.channelId); go(Key.BACK); assertEquals("c7", n.focusedChannel(s)!!.id); assertTrue(6 in n.top until n.top + 5) }

    @Test fun miniGuideOpensOnCurrentAndBrowsesQuietly() { go(Key.DOWN, Key.OK); go(Key.RIGHT); assertEquals(Panel.MINI, n.panel); assertEquals(1, n.mini); go(Key.DOWN, Key.DOWN, Key.UP); assertTrue(acts.isEmpty()); assertEquals("c2", s.playback.channelId) }
    @Test fun miniGuideTunesOnce() { go(Key.OK); go(Key.RIGHT, Key.DOWN, Key.DOWN, Key.OK); assertEquals(listOf<Act>(Act.Tune("c3")), acts) }
    @Test fun miniGuideBackDoesNotRetune() { go(Key.OK); go(Key.RIGHT, Key.DOWN, Key.BACK); assertTrue(acts.isEmpty()); assertEquals("c1", s.playback.channelId); assertEquals(Panel.NONE, n.panel) }
    @Test fun lastChannelSwapsBothWays() { go(Key.OK); go(Key.RIGHT, Key.LEFT, Key.LEFT, Key.OK); assertEquals("c2", s.playback.channelId); go(Key.OK); assertEquals("c1", s.playback.channelId) }
    @Test fun rapidChannelChangesWrap() { go(Key.OK); repeat(50) { go(Key.CH_DOWN); assertEquals(1, acts.size) }; assertEquals(ids[50 % 9], s.playback.channelId); go(Key.CH_UP); assertEquals(ids[49 % 9], s.playback.channelId) }
    @Test fun errorOkRetriesAndBackLeaves() { go(Key.OK); s = s.copy(playback = s.playback.copy(status = PlayStatus.ERROR)); go(Key.OK); assertEquals(listOf<Act>(Act.Retry), acts); go(Key.BACK); assertEquals(Page.GUIDE, n.page) }
    @Test fun failedChannelCanBeChosenAgain() { go(Key.OK); s = s.copy(playback = s.playback.copy(status = PlayStatus.ERROR)); go(Key.RIGHT, Key.OK); assertEquals(listOf<Act>(Act.Tune("c1")), acts) }

    @Test fun aNewlyLoadedGuideAlwaysReachesTheScreen() {
        val starting = LiveSnapshot(now, zone = tz); val flow = kotlinx.coroutines.flow.MutableStateFlow(starting)
        flow.value = starting.copy(guide = LazyGuide { listOf(p("c1", "Game", 0, 60)) }); assertEquals("Game", flow.value.current("c1").title)
        val empty = LazyGuide { null }; val full = LazyGuide { listOf(p("c1", "Game", 0, 60)) }
        assertNotEquals(empty, full); assertNotEquals(snap.copy(guide = empty), snap.copy(guide = full)); assertEquals("Game", snap.copy(guide = full).current("c1").title)
    }
    @Test fun channelsWithoutListingsShowTheirName() { val c = s.byId["c4"]; assertEquals("c4", heading(s.current("c4"), c)); assertEquals("Game", heading(s.current("c1"), s.byId["c1"])) }
    @Test fun badgesOnlyForKnownFacts() {
        val u = StreamInfo(); assertNull(u.resolution); assertNull(u.frameRate); assertNull(u.audio)
        val a = StreamInfo(1920, 1080, 59.94f, 6); assertEquals("1080p", a.resolution); assertEquals("60 FPS", a.frameRate); assertEquals("5.1", a.audio)
        assertEquals("4K", StreamInfo(3840, 1600).resolution); assertNull(StreamInfo(fps = 29.97f).frameRate); assertEquals("50 FPS", StreamInfo(fps = 50f).frameRate); assertEquals("720p", StreamInfo(1280, 720).resolution)
    }
    @Test fun surfaceKeepsItsShape() { for (p in Panel.entries) { val b = videoBounds(p); assertEquals(16f / 9f, b[2] / b[3], .003f) } }
    @Test fun everyRandomPressKeepsOneFocusAndValidPlaces() {
        val r = java.util.Random(7)
        repeat(20_000) { go(Key.entries[r.nextInt(Key.entries.size)]); if (it % 97 == 0) s = s.copy(now = s.now + 3 * min); val m = n.settle(s); val rows = m.rows(s)
            assertTrue(rows.isEmpty() || m.row in rows.indices && m.row in m.top until m.top + 5); assertTrue(m.windowStart >= m.baseSlot); assertTrue(m.mini in s.channels.indices)
            m.focusedProgram(s)?.let { f -> assertTrue(f.end > s.now); assertTrue("${f.title}", f.start < m.windowStart + LiveNav.SPAN && f.end > m.windowStart) } }
    }
}
