package studio.cutback.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Ink {
    val Night = Color(0xFF020714)
    val Rail = Color(0xFF020B1B)
    val Cell = Color(0xFF0B2250)
    val CellDeep = Color(0xFF081A3E)
    val Slot = Color(0xFF071225)
    val Blue = Color(0xFF0B4CF5)
    val Electric = Color(0xFF0A43E8)
    val Cyan = Color(0xFF14DFF8)
    val Ring = Color(0xFF12C8FF)
    val Track = Color(0xFF33456F)
    val Soft = Color(0xFFC3CCDC)
    val Dim = Color(0xFF8FA0BC)
    val Line = Color(0xFF26375A)
    val Gold = Color(0xFFFFC928)
    val Red = Color(0xFFE0182D)
    val Card = Color(0xF207142E)
}

val Sans = FontFamily(Font(R.font.cb_400, FontWeight.Normal), Font(R.font.cb_500, FontWeight.Medium), Font(R.font.cb_600, FontWeight.SemiBold), Font(R.font.cb_700, FontWeight.Bold))
val Poster = FontFamily(Font(R.font.cb_anton))

/** The approved frames are 1672 x 941. Inside this, 1.dp is one pixel of that frame on any 16:9 screen. */
@Composable
fun Frame(content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val px = minOf(constraints.maxWidth / 1672f, constraints.maxHeight / 940.5f)
        CompositionLocalProvider(LocalDensity provides Density(px, 1f)) {
            Box(Modifier.requiredSize(1672.dp, 940.5.dp).clip(RectangleShape), content = content)
        }
    }
}

fun Modifier.at(x: Number, y: Number) = this.offset(x.toFloat().dp, y.toFloat().dp)
fun Modifier.at(x: Number, y: Number, w: Number, h: Number) = this.offset(x.toFloat().dp, y.toFloat().dp).size(w.toFloat().dp, h.toFloat().dp)

@Composable
fun T(
    text: String, size: Number, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Medium, color: Color = Color.White,
    lines: Int = 1, align: TextAlign = TextAlign.Start, family: FontFamily = Sans, spacing: Number = 0, height: Number? = null,
) = BasicText(
    text, modifier,
    TextStyle(
        color = color, fontSize = size.toFloat().sp, fontWeight = weight, fontFamily = family, textAlign = align,
        letterSpacing = spacing.toFloat().sp, lineHeight = (height?.toFloat() ?: (size.toFloat() * 1.25f)).sp,
    ),
    overflow = TextOverflow.Ellipsis, maxLines = lines, softWrap = lines > 1,
)

/** Text whose vertical middle sits on [cy], like the labels in the approved frames. */
@Composable
fun BoxScope.TC(text: String, x: Number, cy: Number, size: Number, weight: FontWeight = FontWeight.Medium, color: Color = Color.White, width: Number? = null, right: Boolean = false, family: FontFamily = Sans, spacing: Number = 0) {
    val h = size.toFloat() * 1.5f
    val m = if (right) Modifier.offset((x.toFloat() - minOf(900f, x.toFloat())).dp, (cy.toFloat() - h / 2).dp).size(minOf(900f, x.toFloat()).dp, h.dp)
    else Modifier.offset(x.toFloat().dp, (cy.toFloat() - h / 2).dp).height(h.dp).widthIn(max = (width?.toFloat() ?: 1500f).dp)
    Box(m, contentAlignment = if (right) Alignment.CenterEnd else Alignment.CenterStart) { T(text, size, weight = weight, color = color, family = family, spacing = spacing) }
}

object Icons {
    const val Search = "M10.5 3.5a7 7 0 1 1 0 14a7 7 0 1 1 0-14z M15.8 15.8L21 21"
    const val Home = "M3 11.5L12 3.5l9 8 M5 10v10.5h4.8v-6h4.4v6H19V10"
    const val Film = "M3 4h18v16H3z M7.5 4v16 M16.5 4v16 M3 9.3h4.5 M3 14.7h4.5 M16.5 9.3H21 M16.5 14.7H21 M7.5 12h9"
    const val Tv = "M3 8h18v13H3z M7.5 2.5L12 7.6l4.5-5.1"
    const val Waves = "M12 11.4a.8.8 0 1 1 0 1.6a.8.8 0 1 1 0-1.6z M8.4 8.6a5 5 0 0 0 0 7.2 M15.6 8.6a5 5 0 0 1 0 7.2 M5.4 5.6a9.2 9.2 0 0 0 0 13.2 M18.6 5.6a9.2 9.2 0 0 1 0 13.2"
    const val Star = "M12 2.8l2.8 6 6.5.8-4.8 4.5 1.3 6.5L12 17.4l-5.8 3.2 1.3-6.5L2.7 9.6l6.5-.8z"
    const val Sliders = "M2.5 5.5h19 M2.5 12h19 M2.5 18.5h19 M8 3.2v4.6 M15.5 9.7v4.6 M10 16.2v4.6"
    const val Bell = "M12 3a6 6 0 0 1 6 6v5l2 3.5H4L6 14V9a6 6 0 0 1 6-6z M9.8 20.5a2.4 2.4 0 0 0 4.4 0"
    const val Guide = "M2.5 4.5h19v15h-19z M6 9h.6 M9.5 9H18 M6 12h.6 M9.5 12H18 M6 15h.6 M9.5 15H18"
    const val Speaker = "M3 9v6h4l5 4.5v-15L7 9z M15.5 8.7a4.6 4.6 0 0 1 0 6.6 M18.3 5.8a8.8 8.8 0 0 1 0 12.4"
    const val Quad = "M2.5 4h19v16h-19z M12 4v16 M2.5 12H12 M12 9.5h9.5 M12 15h9.5"
    const val Swap = "M7 5.5L2.5 10 7 14.5 M2.5 10H20 M17 9.5l4.5 4.5-4.5 4.5 M21.5 14H9"
    const val Play = "M7 4.5l13 7.5-13 7.5z"
    const val Back = "M9 5L4 10l5 5 M4 10h11a5 5 0 0 1 0 10H9"
    const val Restart = "M4 12a8 8 0 1 0 2.6-5.9 M4 4v5h5"
    const val Calendar = "M3.5 5h17v15.5h-17z M3.5 9.5h17 M8 2.8v4.4 M16 2.8v4.4 M8 13.5h.5 M12 13.5h.5 M16 13.5h.5 M8 17h.5 M12 17h.5"
    const val Plus = "M12 4v16 M4 12h16"
    const val Check = "M4 12.5l5.5 5.5L20.5 6"
    const val Eye = "M2 12Q12 1 22 12Q12 23 2 12z M9 12a3 3 0 1 1 6 0a3 3 0 1 1-6 0"
    const val Bars = "M4 20V10 M11 20V4 M18 20v-7"
    const val Pulse = "M1 12h5l3-9 5 18 4-9h5"
    const val Captions = "M2.5 5h19v14h-19z M10.5 10.2a2.4 2.4 0 1 0 0 3.6 M17.5 10.2a2.4 2.4 0 1 0 0 3.6"
    const val Pause = "M7.5 4.5v15 M16.5 4.5v15"
    const val People = "M9 4.5a3.5 3.5 0 1 1 0 7a3.5 3.5 0 1 1 0-7z M2.5 20a6.5 6.5 0 0 1 13 0 M16 5a3.4 3.4 0 0 1 0 6.4 M18 14a6 6 0 0 1 3.5 6"
    const val Layers = "M12 3l9 5-9 5-9-5z M3 12.5l9 5 9-5 M3 16.5l9 5 9-5"
    const val Down = "M5 9l7 7 7-7"
}

private val paths = HashMap<String, Path>()

@Composable
fun Glyph(d: String, size: Number, modifier: Modifier = Modifier, color: Color = Color.White, stroke: Number = 1.7, fill: Boolean = false) {
    val path = remember(d) { paths.getOrPut(d) { PathParser().parsePathString(d).toPath() } }
    Spacer(modifier.size(size.toFloat().dp).drawBehind {
        scale(this.size.width / 24f, Offset.Zero) {
            if (fill) drawPath(path, color)
            drawPath(path, color, style = Stroke(stroke.toFloat(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    })
}

/** Small colored labels. Drawn, not pictures, so they scale to 4K and only ever show detected facts. */
@Composable
fun Chip(text: String, h: Number = 34, size: Number = 22, dot: Boolean = false, modifier: Modifier = Modifier) {
    data class Look(val a: Color, val b: Color, val edge: Color, val ink: Color = Color.White)
    val l = when {
        text == "LIVE" -> Look(Color(0xFFB40F20), Color(0xFFE01E33), Color(0xFFF0394B))
        text == "4K" -> Look(Color(0xFF15130B), Color(0xFF241D08), Color(0xFFF2C230), Color(0xFFFFD84A))
        text.endsWith("FPS") -> Look(Color(0xFF8A4B06), Color(0xFFB86B08), Color(0xFFF6A41C))
        text.startsWith("Dolby") -> Look(Color(0xFF2B1350), Color(0xFF42207A), Color(0xFF8E62E0))
        text.startsWith("HDR") || text == "HLG" -> Look(Color(0xFF7A3206), Color(0xFFA9490A), Color(0xFFF08A33))
        text in setOf("5.1", "7.1", "Stereo", "Mono") -> Look(Color(0xFF0A4A26), Color(0xFF0E6A33), Color(0xFF28C267))
        text == "DEMO" || text == "SIMULATED" -> Look(Color(0xFF1A2438), Color(0xFF1A2438), Color(0xFF7E92B8))
        else -> Look(Color(0xFF07507E), Color(0xFF0B74A8), Color(0xFF28B9F2))
    }
    val r = RoundedCornerShape((h.toFloat() * .23f).dp)
    Row(
        modifier.height(h.toFloat().dp).clip(r).background(Brush.horizontalGradient(listOf(l.a, l.b))).border((h.toFloat() * .055f).dp, l.edge, r).padding(horizontal = (h.toFloat() * .3f).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) { Box(Modifier.size((size.toFloat() * .64f).dp).background(Color(0xFFFFC7CC), CircleShape)); Spacer(Modifier.width((size.toFloat() * .32f).dp)) }
        T(text, size, weight = FontWeight.SemiBold, color = l.ink)
    }
}

@Composable
fun StreamChips(info: StreamInfo?, h: Number = 34, size: Number = 22, gap: Number = 15) {
    val labels = listOfNotNull(info?.resolution, info?.frameRate, info?.hdr?.label, info?.audio)
    if (labels.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(gap.toFloat().dp), verticalAlignment = Alignment.CenterVertically) { labels.forEach { Chip(it, h, size) } }
}

@Composable
fun Bar(progress: Float, modifier: Modifier, track: Color = Ink.Track, color: Color = Ink.Cyan) = Spacer(modifier.drawBehind {
    val r = CornerRadius(size.height / 2)
    drawRoundRect(track, cornerRadius = r)
    if (progress > 0f) drawRoundRect(color, size = Size(maxOf(size.height, size.width * progress.coerceIn(0f, 1f)), size.height), cornerRadius = r)
})

/** A thin ring with a cheap soft edge: three strokes, no blur, so the Shield never repaints a blurred layer. */
fun Modifier.ring(on: Boolean, radius: Number, color: Color = Ink.Ring, width: Number = 4) = drawBehind { }.then(
    if (!on) Modifier else Modifier.drawBehind {
        for ((grow, a) in listOf(9f to .10f, 5f to .22f)) drawRoundRect(color.copy(alpha = a), Offset(-grow.dp.toPx(), -grow.dp.toPx()), Size(size.width + 2 * grow.dp.toPx(), size.height + 2 * grow.dp.toPx()), CornerRadius((radius.toFloat() + grow).dp.toPx()))
    }.border(width.toFloat().dp, color, RoundedCornerShape(radius.toFloat().dp))
)

/** Loads art. The full app swaps in its own image loader; the demo reads files packed in the app. */
typealias ArtLoader = @Composable (model: String, modifier: Modifier, scale: ContentScale, align: Alignment) -> Unit

private val cache = object : LruCache<String, ImageBitmap>(48 * 1024) { override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024 }

val AssetArt: ArtLoader = { model, modifier, scale, align ->
    val ctx = LocalContext.current
    val name = model.removePrefix("asset:")
    val bmp by produceState(cache.get(name), name) {
        value = cache.get(name) ?: withContext(Dispatchers.IO) {
            runCatching { ctx.assets.open(name).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }) } }.getOrNull()?.asImageBitmap()?.also { cache.put(name, it) }
        }
    }
    bmp?.let { Image(it, null, modifier, align, scale) } ?: Spacer(modifier)
}
val LocalArt = staticCompositionLocalOf { AssetArt }

@Composable
fun Art(model: String?, modifier: Modifier, scale: ContentScale = ContentScale.Crop, align: Alignment = Alignment.Center) {
    if (model == null) Spacer(modifier.background(Brush.linearGradient(listOf(Color(0xFF12305F), Color(0xFF07142B)))))
    else (if (model.startsWith("asset:")) AssetArt else LocalArt.current)(model, modifier, scale, align)
}

/** The channel's own logo, or its name in plain type when it has none. */
@Composable
fun Logo(ch: Channel?, modifier: Modifier, align: Alignment = Alignment.Center, size: Number = 24) = Box(modifier, contentAlignment = align) {
    if (ch?.logo != null) Art(ch.logo, Modifier.fillMaxSize(), ContentScale.Fit, align)
    else T(ch?.name.orEmpty(), size, weight = FontWeight.SemiBold, lines = 2, align = TextAlign.Center)
}

fun clock(t: Long, zone: java.util.TimeZone, suffix: Boolean = true): String =
    java.text.SimpleDateFormat(if (suffix) "h:mm a" else "h:mm", java.util.Locale.US).apply { timeZone = zone }.format(java.util.Date(t))

fun span(a: Long, b: Long, zone: java.util.TimeZone): String {
    val same = clock(a, zone).takeLast(2) == clock(b, zone).takeLast(2)
    return "${clock(a, zone, !same)} – ${clock(b, zone)}"
}

fun left(ms: Long): String {
    val m = ((ms + 59_999) / 60_000).coerceAtLeast(0)
    return if (m >= 60) "${m / 60}h ${if (m % 60 > 0) "${m % 60}m " else ""}left" else "${m}m left"
}
