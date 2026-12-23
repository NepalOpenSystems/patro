package io.github.nepalopensystems.patro.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.BuildConfig
import io.github.nepalopensystems.patro.R
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.SettleEasing
import io.github.nepalopensystems.patro.ui.svgPath
import kotlin.math.abs

/** Today, as the little calendars on the screens show it. [firstWeekday] is that of the month's first day. */
@Immutable
internal data class ScreenDate(
    val big: String,
    val month: String,
    /** The Nepali day and month for the bar of the Mac. */
    val bar: String,
    val day: Int,
    val monthLength: Int,
    val firstWeekday: Int,
)

/** What all screens need besides their own device. */
internal class ScreenWords(val app: String, val soon: String)

/**
 * The glass of one device: today's date on the shared sky, and over it the picture of the running step. The rows of
 * buttons below carry the same choices with their names, so screen readers skip it.
 */
@Composable
internal fun DeviceScreen(
    device: Device,
    chosen: Boolean,
    step: Int,
    date: ScreenDate,
    words: ScreenWords,
    sky: DeviceSky,
    motion: DeviceMotion,
    still: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
) {
    val colors = LocalColors.current
    val pop = {
        1f + 0.09f * sky.warmth(device, motion.goal(device.ordinal))
    }
    Box(
        modifier
            .deviceAt(motion, device)
            .clip(RoundedCornerShape(device.corner.dp))
            .pointerInput(device, onTap) { detectTapGestures { onTap() } }
            .clearAndSetSemantics { },
    ) {
        if (device.isPhone) PhoneFace(device, date, pop) else WideFace(device, date, pop)
        if (device.soon) SoonCover(words.soon, if (chosen) 24.sp else 44.sp)
        val showing = chosen && !device.soon
        Overlay(showing && step == 0, if (device.isPhone) Color(0xFF0B1022) else colors.background) {
            when {
                !showing -> Unit
                device.isPhone -> CameraView(sky, still)
                else -> WaitingApp(words.soon)
            }
        }
        Overlay(showing && device != Device.WEB && step == 1, colors.background) {
            when {
                !showing -> Unit
                device.isPhone -> StorePage(words)
                device == Device.MAC -> DragToApplications(step == 1, still)
            }
        }
        if (showing && device == Device.WEB && step == 2) Dock(still)
    }
}

/** Fades in and out over what is under it. */
@Composable
private fun Overlay(shown: Boolean, background: Color, content: @Composable BoxScope.() -> Unit) {
    val alpha = animateFloatAsState(if (shown) 1f else 0f, tween(400, easing = CssEase), label = "overlay")
    Box(
        Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }.drawBehind { drawRect(background) },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** White text that stays readable on any sky. */
@Composable
private fun OnSky(text: String, size: TextUnit, lineHeight: TextUnit, weight: FontWeight) {
    val family = LocalFonts.current.text
    val style = remember(size, lineHeight, weight, family) {
        BaseText.merge(
            TextStyle(
                color = Color.White,
                fontSize = size,
                lineHeight = lineHeight,
                fontWeight = weight,
                fontFamily = family,
                textAlign = TextAlign.Center,
                shadow = Shadow(Color(0x800A1024), Offset(0f, 2f), 14f),
            ),
        )
    }
    BasicText(text, style = style, maxLines = 1, softWrap = false)
}

/** The month as dots, days off red and today filled. Paths are built once for a date. */
@Composable
private fun DotMonth(
    date: ScreenDate,
    first: Offset,
    gap: Offset,
    radius: Float,
    todayRadius: Float,
    rows: Int,
    extra: Pair<Offset, Size>,
    extraColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalColors.current
    Spacer(
        modifier.drawWithCache {
            val plain = Path()
            val red = Path()
            var today = Offset.Zero
            for (i in 0 until date.monthLength) {
                val weekday = (date.firstWeekday + i) % 7
                val week = (date.firstWeekday + i) / 7
                val at = Offset(first.x + weekday * gap.x, first.y + week * gap.y)
                if (i == date.day - 1) {
                    today = at
                } else if (week < rows) {
                    val dot = if (weekday == 6) red else plain
                    dot.addOval(Rect(at, radius))
                }
            }
            onDrawBehind {
                scale(density, Offset.Zero) {
                    val (corner, size) = extra
                    drawRoundRect(extraColor, corner, size, CornerRadius(size.height / 2))
                    drawPath(plain, colors.grab)
                    drawPath(red, colors.red)
                    drawCircle(colors.button, todayRadius, today)
                }
            }
        },
    )
}

@Composable
private fun BoxScope.PhoneFace(device: Device, date: ScreenDate, pop: () -> Float) {
    val colors = LocalColors.current
    val island = device == Device.IPHONE
    Spacer(
        Modifier
            .offset(if (island) 47.dp else 61.5.dp, 7.dp)
            .size(if (island) 38.dp else 9.dp, if (island) 11.dp else 9.dp)
            .background(Color(0xFF0A0F22), RoundedCornerShape(6.dp)),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 40.dp)
            .graphicsLayer {
                scaleX = pop()
                scaleY = scaleX
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OnSky(date.big, 58.sp, 58.sp, FontWeight.Bold)
        OnSky(date.month, 17.sp, 20.sp, FontWeight.SemiBold)
    }
    DotMonth(
        date,
        first = Offset(18f, 25f),
        gap = Offset(16f, 15f),
        radius = 3.6f,
        todayRadius = 7.5f,
        rows = 5,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(96.dp)
            .background(colors.background, RoundedCornerShape(18.dp, 18.dp)),
        extra = Offset(56f, 7f) to Size(20f, 3f),
        extraColor = colors.grab,
    )
}

@Composable
private fun BoxScope.WideFace(device: Device, date: ScreenDate, pop: () -> Float) {
    val colors = LocalColors.current
    val mac = device == Device.MAC
    Column(
        Modifier
            .offset(26.dp, 46.dp)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.3f, 0.5f)
                scaleX = pop()
                scaleY = scaleX
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OnSky(date.big, 62.sp, 62.sp, FontWeight.Bold)
        OnSky(date.month, 19.sp, 22.sp, FontWeight.SemiBold)
    }
    DotMonth(
        date,
        first = Offset(16f, 36f),
        gap = Offset(15f, 14f),
        radius = 3.2f,
        todayRadius = 7f,
        rows = 6,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(end = if (mac) 10.dp else 14.dp, top = if (mac) 25.dp else 32.dp)
            .size(122.dp, 116.dp)
            .background(colors.background, RoundedCornerShape(if (mac) 12.dp else 14.dp)),
        extra = Offset(12f, 12f) to Size(44f, 7f),
        extraColor = colors.accent,
    )
    when {
        mac -> Box(
            Modifier.fillMaxWidth().height(18.dp).background(Color(0x570A1024)).padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Label(date.bar, size = 11.sp, lineHeight = 17.sp, weight = FontWeight.SemiBold, color = Color.White)
        }

        device == Device.WINDOWS -> Spacer(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(20.dp).background(Color(0x800A1024)),
        )

        device.soon -> Spacer(Modifier.fillMaxWidth().height(18.dp).background(Color(0x800A1024)))
    }
}

@Composable
private fun SoonCover(soon: String, size: TextUnit) {
    Box(Modifier.fillMaxSize().background(Color(0xE60C122A)), contentAlignment = Alignment.Center) {
        SoonPill(soon, size, Color.White)
    }
}

/** A dashed outline, the page's mark for what is not there yet. */
@Composable
private fun SoonPill(text: String, size: TextUnit, color: Color) {
    Box(
        Modifier
            .drawBehind {
                val line = 2.dp.toPx()
                drawRoundRect(
                    color.copy(alpha = 0.6f),
                    Offset(line / 2, line / 2),
                    Size(this.size.width - line, this.size.height - line),
                    CornerRadius(22.dp.toPx()),
                    Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * line, 2 * line))),
                )
            }
            .padding(horizontal = 18.dp, vertical = 5.dp),
    ) {
        Label(text, size = size, weight = FontWeight.SemiBold, color = color)
    }
}

/** The app's launcher icon, cut as a phone would show it. */
@Composable
private fun AppIcon(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.23f))) {
        // The middle two thirds of an adaptive layer are what shows.
        val layer = Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1.5f
            scaleY = 1.5f
        }
        Image(painterResource(R.drawable.ic_launcher_background), null, layer)
        Image(painterResource(R.drawable.ic_launcher_foreground), null, layer)
    }
}

/** The other phone's camera, looking at the code. */
@Composable
private fun CameraView(sky: DeviceSky, still: Boolean) {
    val code = remember { svgPath(BuildConfig.INVITE_CODE_PATH) }
    val corners = remember {
        svgPath("M2 20V9a7 7 0 0 1 7-7h11M64 2h11a7 7 0 0 1 7 7v11M82 64v11a7 7 0 0 1-7 7H64M20 82H9a7 7 0 0 1-7-7V64")
    }
    Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(84.dp)) {
            scale(density, Offset.Zero) {
                drawRoundRect(Color.White, Offset(12f, 12f), Size(60f, 60f), CornerRadius(7f))
                val canvas = drawContext.canvas
                canvas.save()
                canvas.translate(18f, 18f)
                canvas.scale(48f / BuildConfig.INVITE_CODE_SIZE, 48f / BuildConfig.INVITE_CODE_SIZE)
                drawPath(code, QrInk)
                canvas.restore()
                drawPath(corners, ScanGold, style = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Spacer(
            Modifier
                .size(68.dp, 2.dp)
                .graphicsLayer {
                    // Down in 1.3 seconds and back up in as long.
                    val phase = sky.elapsed.longValue % 2600 / 1300f
                    val swing = FastOutSlowInEasing.transform(1f - abs(1f - phase))
                    translationY = if (still) 0f else (swing * 52f - 26f) * density
                }
                .background(ScanGold, RoundedCornerShape(1.dp)),
        )
    }
}

/** An app that cannot be downloaded or opened yet. */
@Composable
private fun WaitingApp(soon: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppIcon(58.dp)
        SoonPill(soon, 15.sp, LocalColors.current.ink)
    }
}

/** The page a store will have, marked as not there yet. */
@Composable
private fun StorePage(words: ScreenWords) {
    val colors = LocalColors.current
    Column(Modifier.fillMaxSize().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AppIcon(64.dp)
        Label(words.app, Modifier.padding(top = 10.dp), size = 18.sp, lineHeight = 24.sp, weight = FontWeight.Bold)
        Box(Modifier.padding(top = 8.dp)) { SoonPill(words.soon, 14.sp, colors.ink) }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { Spacer(Modifier.size(34.dp, 60.dp).background(colors.bar, RoundedCornerShape(7.dp))) }
        }
    }
}

/** The Mac's way of installing: the icon is dragged onto the folder. */
@Composable
private fun DragToApplications(playing: Boolean, still: Boolean) {
    val colors = LocalColors.current
    val time = remember { Animatable(0f) }
    LaunchedEffect(playing, still) {
        time.snapTo(0f)
        if (playing && !still) time.animateTo(1f, tween(2800, easing = LinearEasing))
    }
    val arrow = remember { svgPath("M124 88h30M146 80l8 8-8 8") }
    val folder = remember {
        svgPath("M168 66a7 7 0 0 1 7-7h17l7 8h27a7 7 0 0 1 7 7v34a7 7 0 0 1-7 7h-51a7 7 0 0 1-7-7z")
    }
    val front = remember { svgPath("M168 78h65v30a7 7 0 0 1-7 7h-51a7 7 0 0 1-7-7z") }
    val letter = remember { svgPath("M192 107l8.500-20 8.500 20M195 101h11") }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            scale(density, Offset.Zero) {
                drawPath(arrow, colors.grab, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(folder, Color(0xFF5FA8EC))
                drawPath(front, Color(0xFF86C2F7))
                drawPath(letter, Color.White, style = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        AppIcon(
            66.dp,
            Modifier.offset(50.dp, 55.dp).graphicsLayer {
                // Waits, slides to the folder growing a little, then drops into it.
                val t = time.value
                val slide = DragEasing.transform(((t - 0.12f) / 0.5f).coerceIn(0f, 1f))
                val drop = DragEasing.transform(((t - 0.62f) / 0.16f).coerceIn(0f, 1f))
                translationX = 118f * slide * density
                scaleX = 1f + 0.06f * slide - 0.71f * drop
                scaleY = scaleX
                alpha = 1f - drop
            },
        )
    }
}

private val DragEasing = CubicBezierEasing(0.5f, 0.05f, 0.2f, 1f)

/** The web app kept in the dock, its icon hopping into place. */
@Composable
private fun BoxScope.Dock(still: Boolean) {
    val rise = remember { Animatable(if (still) 0f else 44f) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        rise.animateTo(
            0f,
            keyframes {
                durationMillis = 900
                delayMillis = 300
                44f at 0 using SettleEasing
                -7f at 540 using SettleEasing
            },
        )
    }
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 6.dp)
            .graphicsLayer { translationY = rise.value * density }
            .background(Color(0xD1FFFFFF), RoundedCornerShape(13.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Spacer(Modifier.size(26.dp).background(Color(0xFFA9B8D6), RoundedCornerShape(7.dp)))
        Spacer(Modifier.width(26.dp).height(26.dp).background(Color(0xFFC9B4D8), RoundedCornerShape(7.dp)))
        AppIcon(26.dp)
    }
}

internal val QrInk = Color(0xFF101B40)
private val ScanGold = Color(0xFFFFD25E)

/** The date line of the Mac bar is Nepali in both languages, as in the design. */
internal fun barDate(day: Int, month: Int): String =
    "${Names.digits(day.toString())} ${Names.month(month, Language.NEPALI)}"
