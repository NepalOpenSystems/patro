package io.github.nepalopensystems.patro.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import io.github.nepalopensystems.patro.BuildConfig
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.sky.SkyDay
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.SettleEasing
import io.github.nepalopensystems.patro.ui.blend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

private const val PLANE = "M20.5 3.5L10 14M20.5 3.5L14 20.5L10 14L3.5 10z"
private const val CHAIN = "M9.5 13.5l3-3M10 8l1.5-1.5A3.2 3.2 0 0 1 16 11l-1.5 1.5" +
    "M12 16l-1.5 1.5A3.2 3.2 0 0 1 6 13l1.5-1.5"

/** The picture that is sent, three pixels to a unit of the page. */
private const val PICTURE_DENSITY = 3
private const val TEAR_MILLIS = 1_100
private const val SWING_MILLIS = 1_900
private val SwingEasing = CubicBezierEasing(0.35f, 0f, 0.3f, 1f)
private val TearEasing = CubicBezierEasing(0.5f, 0f, 0.7f, 0.4f)

/** Today's page to show or send to a friend. It hangs from two clips, and tears off once it has gone. */
@Composable
fun SharePage(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val metrics = LocalMetrics.current
    val home = state.home
    val now = home.local(state.now)
    val serial = now.serial.coerceIn(
        PatroCalendar.monthStart(0),
        PatroCalendar.monthStart(PatroCalendar.monthCount) - 1,
    )
    val words = remember(serial, state.language) {
        leafWords(checkNotNull(PatroCalendar.day(serial)), state.language)
    }
    val day = remember(serial, home) { SkyDay(serial, home) }
    val leaf = rememberLeaf(words, day, now.minute)
    var tears by remember { mutableIntStateOf(0) }
    val send = rememberSend(state, leaf) { tears++ }
    val top = blend(colors.background, colors.accent, 0.16)

    Column(
        modifier.drawBehind {
            drawRect(colors.background)
            drawRect(Brush.verticalGradient(listOf(top, colors.background), endY = 480.dp.toPx()))
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(start = 4.dp, top = metrics.top + 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(state, Color.Transparent) { state.closeShare() }
            Words(
                AnnotatedString(state.text("साथीलाई पठाउनुहोस्", "Share with a friend")),
                Modifier.padding(end = 12.dp).semantics { heading() },
                size = 22.sp,
                weight = FontWeight.Bold,
                align = TextAlign.Start,
            )
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Stage(
                state.text(
                    "आजको पाना: ${words.weekday}, ${words.day} ${words.month}, ${words.tithi}, र पात्रोको QR कोड",
                    "Today’s page: ${words.weekday}, ${words.day} ${words.month}, ${words.tithi}, " +
                        "with Patro’s QR code",
                ),
                leaf = { leaf() },
                tears = tears,
            )
            Invitation(
                state,
                onShare = send,
                onCopy = {
                    tears++
                    state.copyLink(it)
                },
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = metrics.bottom + 24.dp),
            )
        }
    }
}

/** Android 13 and later says by itself that something was copied. */
private fun PatroState.copyLink(context: Context) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText("Patro", BuildConfig.INVITE_LINK))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) say(text("लिङ्क कपी भयो", "Link copied"))
}

/** Opens the system's share sheet with the words and the picture, and calls [onBack] once the person returns. */
@Composable
private fun rememberSend(state: PatroState, leaf: DrawScope.() -> Unit, onBack: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val sheet = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onBack() }
    return {
        if (!busy) {
            busy = true
            scope.launch {
                val picture = context.picture(layer, leaf)
                sheet.launch(chooser(shareText(state.language), picture))
                busy = false
            }
        }
    }
}

/** The page as a PNG that another app may read, or null if it could not be made. The words then go alone. */
private suspend fun Context.picture(layer: GraphicsLayer, leaf: DrawScope.() -> Unit): Uri? = try {
    val size = IntSize(LEAF_WIDTH.toInt() * PICTURE_DENSITY, LEAF_HEIGHT.toInt() * PICTURE_DENSITY)
    layer.record(Density(1f), LayoutDirection.Ltr, size, leaf)
    save(layer.toImageBitmap())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: IOException) {
    null
} catch (_: RuntimeException) {
    null
}

private suspend fun Context.save(picture: ImageBitmap): Uri = withContext(Dispatchers.IO) {
    val file = File(File(cacheDir, "share").apply { mkdirs() }, "patro.png")
    file.outputStream().use { picture.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    FileProvider.getUriForFile(this@save, "$packageName.shared", file)
}

private fun chooser(words: String, picture: Uri?): Intent {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, words)
    if (picture != null) {
        send.setType("image/png").putExtra(Intent.EXTRA_STREAM, picture)
        // The clip is what the sheet shows as a preview, and what the permission to read goes with.
        send.clipData = ClipData.newRawUri(null, picture)
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, null)
}

/** The page on its clips, with the next one beneath. It swings as it arrives and leans after the finger. */
@Composable
private fun Stage(description: String, leaf: DrawScope.() -> Unit, tears: Int, modifier: Modifier = Modifier) {
    val still = LocalReduceMotion.current
    val swing = remember { Animatable(if (still) 0f else -62f) }
    val leanX = remember { Animatable(0f) }
    val leanY = remember { Animatable(0f) }
    val tear = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // Once a clip has let go, the page passes in front of the other.
    val isLoose by remember { derivedStateOf { tear.value > 0.28f } }

    LaunchedEffect(still) {
        if (still) {
            swing.snapTo(0f)
            return@LaunchedEffect
        }
        swing.animateTo(
            0f,
            keyframes {
                durationMillis = SWING_MILLIS
                -62f at 0 using SwingEasing
                22f at SWING_MILLIS * 30 / 100 using SwingEasing
                -11f at SWING_MILLIS * 55 / 100 using SwingEasing
                4f at SWING_MILLIS * 78 / 100 using SwingEasing
            },
        )
    }
    LaunchedEffect(tears) {
        if (tears == 0 || still) return@LaunchedEffect
        tear.snapTo(0f)
        tear.animateTo(1f, tween(TEAR_MILLIS, easing = LinearEasing))
        tear.snapTo(0f)
    }

    fun lean(x: Float, y: Float) {
        scope.launch { leanX.animateTo(x, tween(500, easing = SettleEasing)) }
        scope.launch { leanY.animateTo(y, tween(500, easing = SettleEasing)) }
    }

    Box(
        modifier
            .fillMaxWidth()
            .pointerInput(still) {
                if (still) return@pointerInput
                awaitEachGesture {
                    var change = awaitFirstDown(requireUnconsumed = false)
                    // The last pass sees whether the page took the finger to scroll. Then the leaf rests.
                    while (change.pressed && !change.isConsumed) {
                        lean(change.position.x / size.width * 2 - 1, change.position.y / size.height * 2 - 1)
                        change = awaitPointerEvent(PointerEventPass.Final).changes.first()
                    }
                    lean(0f, 0f)
                }
            }
            .padding(top = 26.dp, bottom = 30.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .width(260.dp)
                .aspectRatio(LEAF_WIDTH / LEAF_HEIGHT)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    cameraDistance = 15f * density
                    rotationX = swing.value - 7 * leanY.value
                    rotationY = 11 * leanX.value
                },
        ) {
            Page(
                leaf,
                Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    translationX = 3.dp.toPx()
                    translationY = 5.dp.toPx()
                    rotationZ = 1.2f
                },
            )
            Page(
                leaf,
                Modifier
                    .zIndex(if (isLoose) 1f else 0f)
                    .graphicsLayer { torn(tear.value) }
                    .semantics {
                        contentDescription = description
                        role = Role.Image
                    },
            )
            val width = 260.dp
            Clip(Modifier.offset(width * 0.25f - 6.5.dp, (-13).dp))
            Clip(Modifier.offset(width * 0.75f - 6.5.dp, (-13).dp))
        }
    }
}

/** One clip lets go first, then the page is carried off. [t] runs from 0 to 1. */
private fun GraphicsLayerScope.torn(t: Float) {
    if (t == 0f) return
    transformOrigin = TransformOrigin(0.74f, 0.04f)
    cameraDistance = 15f * density
    val off = TearEasing.transform(((t - 0.28f) / 0.72f).coerceIn(0f, 1f))
    rotationZ = -13f * TearEasing.transform((t / 0.28f).coerceAtMost(1f)) * (1 - off) + 30f * off
    rotationX = 25f * off
    rotationY = 60f * off
    translationX = size.width * 1.1f * off
    translationY = -size.height * 1.9f * off
    scaleX = 1 - 0.34f * off
    scaleY = scaleX
}

@Composable
private fun Page(leaf: DrawScope.() -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .fillMaxSize()
            .dropShadow(shape, Shadow(2.dp, Color(0xFF0A1024), offset = DpOffset(0.dp, 1.dp), alpha = 0.18f))
            .dropShadow(shape, Shadow(40.dp, Color(0xFF0A1024), offset = DpOffset(0.dp, 18.dp), alpha = 0.26f))
            .clip(shape)
            .drawBehind(leaf),
    )
}

@Composable
private fun Clip(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier
            .size(13.dp, 36.dp)
            .dropShadow(shape, Shadow(5.dp, Color(0xFF0A1024), offset = DpOffset(0.dp, 2.dp), alpha = 0.35f))
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFCBD8F2))), shape),
    )
}

/** What the page is for, what will be said with it, and the two ways to send it. */
@Composable
private fun Invitation(
    state: PatroState,
    onShare: () -> Unit,
    onCopy: (Context) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalColors.current
    val context = LocalContext.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Words(
            AnnotatedString(state.text("आजको पाना साथीलाई", "Give a friend today’s page")),
            Modifier.semantics { heading() },
            size = 24.sp,
            weight = FontWeight.Bold,
        )
        Words(
            AnnotatedString(
                state.text(
                    "साथी छेउमै छ? उसको फोनको क्यामेराले कोड हेर्न दिनुहोस्।",
                    "Right beside you? Let them point their camera at the code.",
                ),
            ),
            color = colors.mute,
        )
        Words(
            buildAnnotatedString {
                // The link gets a line of its own, so that it is not cut at a slash.
                append(invitation(state.language) + "\n")
                withStyle(SpanStyle(color = colors.icon, fontWeight = FontWeight.SemiBold)) {
                    append(BuildConfig.INVITE_LINK.removePrefix("https://"))
                }
            },
            Modifier
                .padding(top = 16.dp, bottom = 14.dp)
                .fillMaxWidth()
                .background(colors.bar, RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            align = TextAlign.Start,
            lineBreak = LineBreak.Paragraph,
        )
        MainButton(state.text("पठाउनुहोस्", "Share"), Modifier.fillMaxWidth(), icon = PLANE, onClick = onShare)
        MainButton(
            state.text("लिङ्क कपी गर्नुहोस्", "Copy link"),
            Modifier.padding(top = 10.dp).fillMaxWidth(),
            background = colors.bar,
            color = colors.ink,
            icon = CHAIN,
        ) { onCopy(context) }
        Words(
            AnnotatedString(
                state.text(
                    "अहिले लिङ्कले GitHub मा रहेको पात्रोको पाना खोल्छ। एप स्टोरमा आउन बाँकी छ।",
                    "For now the link opens Patro’s page on GitHub. The app is not in any store yet.",
                ),
            ),
            Modifier.padding(top = 14.dp),
            size = 14.sp,
            color = colors.mute,
        )
    }
}

/** Text that wraps as far as it needs, in lines of about the same length. */
@Composable
private fun Words(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = LocalColors.current.ink,
    align: TextAlign = TextAlign.Center,
    lineBreak: LineBreak = LineBreak.Heading,
) {
    val style = TextStyle(
        color = color,
        fontSize = size,
        lineHeight = size * 1.32f,
        fontWeight = weight,
        fontFamily = LocalFonts.current.text,
        textAlign = align,
        lineBreak = lineBreak,
    )
    BasicText(text, modifier, BaseText.merge(style))
}
