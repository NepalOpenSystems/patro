package io.github.nepalopensystems.patro.pages

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.settings.Segments
import io.github.nepalopensystems.patro.settings.Switch
import io.github.nepalopensystems.patro.settings.ring
import io.github.nepalopensystems.patro.theme.PictureWidths
import io.github.nepalopensystems.patro.theme.Starter
import io.github.nepalopensystems.patro.theme.ThemeMaker
import io.github.nepalopensystems.patro.theme.ThemeMaker.Tab
import io.github.nepalopensystems.patro.theme.hueGap
import io.github.nepalopensystems.patro.theme.importPicture
import io.github.nepalopensystems.patro.theme.palette
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.LocalTheme
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Where a theme is made: the sky above, always as it will look, and what to change about it below. */
@Composable
internal fun ThemeEditor(state: PatroState) {
    val maker = state.maker
    val theme = maker.worn
    val pick = rememberPicker(state)
    CompositionLocalProvider(
        LocalTheme provides theme,
        LocalColors provides theme.colors(LocalColors.current.isDark),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(LocalColors.current.background)
                .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ThemeStage(state, pick, Modifier.weight(1f).fillMaxWidth())
            Panel(state, pick)
        }
    }
}

/** Opens the phone's own picture picker, which needs no permission. */
@Composable
private fun rememberPicker(state: PatroState): () -> Unit {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    val maker = state.maker
    val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        maker.isReading = true
        scope.launch {
            val picture = withContext(Dispatchers.Default) { resolver.importPicture(uri) }
            maker.isReading = false
            if (picture == null) {
                state.say(state.text("यो तस्बिर खुलेन। अर्को छान्नुहोस्।", "That picture did not open. Try another."))
            } else {
                maker.use(picture)
            }
        }
    }
    return remember(launcher) { { launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) } }
}

@Composable
private fun Panel(state: PatroState, pick: () -> Unit) {
    val maker = state.maker
    val colors = LocalColors.current
    val metrics = LocalMetrics.current
    Column(
        Modifier
            .width(390.dp)
            .background(colors.background)
            .padding(start = 19.dp, end = 19.dp, bottom = metrics.bottom + 14.dp),
    ) {
        Segments(
            state.text("चरण", "Steps"),
            listOf(
                state.text("तस्बिर", "Picture"),
                state.text("रङ", "Colours"),
                state.text("नाम", "Name"),
            ),
            maker.tab.ordinal,
            Modifier.fillMaxWidth(),
            height = 48.dp,
            background = colors.bar,
        ) { maker.tab = Tab.entries[it] }
        // On a short phone, and over a keyboard, the sky keeps its room and this part gives way.
        val isTyping = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val room = metrics.height - metrics.top - metrics.bottom - 470.dp
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (isTyping) 122.dp else room.coerceIn(150.dp, 286.dp))
                .verticalScroll(rememberScrollState())
                .padding(top = 14.dp),
        ) {
            when (maker.tab) {
                Tab.PICTURE -> if (maker.image == null) Starters(state) else PictureControls(state, pick)
                Tab.COLOURS -> Colours(state)
                Tab.NAME -> Name(state)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Times(state)
            Next(state)
        }
    }
}

@Composable
private fun RowScope.Next(state: PatroState) {
    val maker = state.maker
    val colors = LocalColors.current
    val isLast = maker.tab == Tab.NAME
    val isOff = isLast && !maker.canSave
    val text = when (maker.tab) {
        Tab.PICTURE -> state.text("अब रङ", "Next: colours")
        Tab.COLOURS -> state.text("अब नाम", "Next: name")
        Tab.NAME -> state.text("थिम राख्नुहोस्", "Save theme")
    }
    MainButton(
        text,
        Modifier.weight(1f),
        size = 17.5.sp,
        background = if (isOff) colors.selected else colors.button,
        color = if (isOff) colors.mute else Color.White,
    ) {
        when {
            !isLast -> maker.tab = Tab.entries[maker.tab.ordinal + 1]
            isOff -> state.say(state.text("पहिले नाम दिनुहोस्", "Give it a name first"))
            else -> maker.save()
        }
    }
}

private class Time(val ne: String, val en: String, val minute: Double, val icon: String)

private val Times = listOf(
    Time(
        "बिहान",
        "Morning",
        435.0,
        "M12 5v3M4 17h16M7.5 17a4.5 4.5 0 0 1 9 0M5.5 10.5L7 12M18.5 10.5L17 12M9.8 6.8L12 4.6l2.2 2.2",
    ),
    Time(
        "दिउँसो",
        "Midday",
        700.0,
        "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8M12 3v1.5M12 19.5V21M3 12h1.5M19.5 12H21M5.6 5.6l1.1 1.1M17.3 17.3l1.1 1.1" +
            "M18.4 5.6l-1.1 1.1M6.7 17.3l-1.1 1.1",
    ),
    Time(
        "साँझ",
        "Evening",
        1018.0,
        "M12 4.5v3.5M4 17h16M7.5 17a4.5 4.5 0 0 1 9 0M5.5 10.5L7 12M18.5 10.5L17 12M9.8 6.2L12 8.4l2.2-2.2",
    ),
    Time("राति", "Night", 1260.0, "M19.5 14.5A8 8 0 1 1 9.5 4.5a6.5 6.5 0 0 0 10 10z"),
)

/** The sky at four times of day, so that a theme is not only judged at noon. */
@Composable
private fun Times(state: PatroState) {
    val maker = state.maker
    val colors = LocalColors.current
    val nearest = Times.minBy { abs(it.minute - maker.minute) }
    Row(Modifier.width(168.dp).height(48.dp).background(colors.bar, RoundedCornerShape(16.dp)).padding(4.dp)) {
        for (time in Times) {
            val chosen = time == nearest
            val label = state.text(time.ne, time.en)
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .pressable { maker.minute = time.minute }
                    .semantics {
                        contentDescription = label
                        selected = chosen
                    }
                    .background(if (chosen) colors.thumb else Color.Transparent, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) { LineIcon(time.icon, if (chosen) colors.ink else colors.mute, size = 22.dp) }
        }
    }
}

/** Drawings to begin with, for anyone without a picture at hand. */
@Composable
private fun Starters(state: PatroState) {
    val colors = LocalColors.current
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    Column {
        Label(
            state.text("वा यीमध्ये एउटाबाट सुरु गर्नुहोस्", "Or start with one of these"),
            Modifier.padding(start = 4.dp, top = 4.dp, bottom = 10.dp),
            lineHeight = 22.sp,
            weight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (starter in Starter.entries) {
                Column(
                    Modifier.weight(1f).pressable {
                        scope.launch {
                            val picture = withContext(Dispatchers.Default) {
                                importPicture(BitmapFactory.decodeResource(resources, starter.drawable))
                            }
                            state.maker.use(picture, starter.at, starter.hues)
                        }
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(92.dp).background(colors.bar, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(starter.drawable), null, Modifier.size(72.dp)) }
                    Label(
                        state.text(starter.ne, starter.en),
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        size = 14.sp,
                        lineHeight = 18.sp,
                        align = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
        Label(
            state.text(
                "पृष्ठभूमि नभएको तस्बिर आकाशमा उभिन्छ। फोटोका किनार आफैँ आकाशमा मिल्छन्।",
                "A cut-out picture stands in the sky. A photo melts into it with soft edges.",
            ),
            Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
            size = 14.5.sp,
            lineHeight = 20.sp,
            color = colors.mute,
            maxLines = 3,
        )
    }
}

private const val SMALL_PICTURE = "M8 15l3-3.5 2.5 2.5 2-2 3 3M7 7h10a1.5 1.5 0 0 1 1.5 1.5v7A1.5 1.5 0 0 1 17 17H7" +
    "a1.5 1.5 0 0 1-1.5-1.5v-7A1.5 1.5 0 0 1 7 7z"
private const val BIG_PICTURE = "M7 16l4-5 3 3.5 2.5-2.5 3 4M5 4.5h14A2.5 2.5 0 0 1 21.5 7v10a2.5 2.5 0 0 1-2.5 2.5H5" +
    "A2.5 2.5 0 0 1 2.5 17V7A2.5 2.5 0 0 1 5 4.5z"

@Composable
private fun PictureControls(state: PatroState, pick: () -> Unit) {
    val maker = state.maker
    val colors = LocalColors.current
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LineIcon(SMALL_PICTURE, colors.mute, size = 18.dp)
            Slider(
                state.text("तस्बिरको आकार", "Picture size"),
                { maker.draft.width },
                PictureWidths,
                SolidColor(colors.selected),
                Modifier.weight(1f),
            ) { width -> maker.place { it.copy(width = width) } }
            LineIcon(BIG_PICTURE, colors.mute, size = 28.dp)
        }
        Segments(
            state.text("कहाँ राख्ने", "Where it stands"),
            listOf(state.text("अगाडि", "In front"), state.text("डाँडापछाडि", "Behind the hills")),
            if (maker.draft.inFront) 0 else 1,
            Modifier.fillMaxWidth().padding(top = 8.dp),
            height = 48.dp,
            background = colors.bar,
        ) { index -> maker.place { it.copy(inFront = index == 0) } }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallSwitch(state.text("नरम किनार", "Soft edges"), maker.draft.softEdges, Modifier.weight(1f)) {
                maker.place { it.copy(softEdges = !it.softEdges) }
            }
            SmallSwitch(state.text("ठाउँको दृश्य", "Skyline"), maker.draft.skyline, Modifier.weight(1f)) {
                maker.showSkyline(!maker.draft.skyline)
            }
        }
        Row(Modifier.padding(top = 6.dp)) {
            val third = Modifier.weight(1f)
            TextButton(state.text("अर्को राख्ने", "Replace"), colors.icon, third, pick)
            TextButton(state.text("बीचमा", "Centre"), colors.icon, third) { maker.centre() }
            TextButton(state.text("हटाउने", "Remove"), colors.red, third) { maker.removePicture() }
        }
    }
}

@Composable
private fun SmallSwitch(title: String, on: Boolean, modifier: Modifier = Modifier, onFlip: () -> Unit) {
    Row(
        modifier
            .height(48.dp)
            .pressable(role = Role.Switch, onClick = onFlip)
            .semantics { toggleableState = ToggleableState(on) }
            .background(LocalColors.current.bar, RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(title, Modifier.weight(1f), size = 15.5.sp, weight = FontWeight.SemiBold)
        Switch(on)
    }
}

private val ReadyHues = listOf(212, 268, 330, 12, 34, 150, 184)

private val Rainbow = Brush.horizontalGradient(
    listOf(0xFFD64545, 0xFFC99A2E, 0xFF5FA838, 0xFF2FA38C, 0xFF2F7FC9, 0xFF6A51C9, 0xFFC044A0, 0xFFD64545).map(::Color),
)

@Composable
private fun Colours(state: PatroState) {
    val maker = state.maker
    Column {
        if (maker.hues.isNotEmpty()) {
            Row(Modifier.height(62.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(
                    state.text("तस्बिरकै रङ", "From your picture"),
                    Modifier.weight(1f),
                    weight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (hue in maker.hues) HueDot(state, hue, Modifier.size(52.dp))
                }
            }
        }
        Label(
            state.text("तयार रङ", "Ready colours"),
            Modifier.padding(vertical = 8.dp),
            lineHeight = 22.sp,
            weight = FontWeight.SemiBold,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (hue in ReadyHues) HueDot(state, hue, Modifier.size(48.dp))
        }
        Label(
            state.text("वा आफ्नै रङ", "Or any colour"),
            Modifier.padding(top = 14.dp),
            lineHeight = 22.sp,
            weight = FontWeight.SemiBold,
        )
        Slider(
            state.text("वा आफ्नै रङ", "Or any colour"),
            { maker.draft.hue.toFloat() },
            0f..359f,
            Rainbow,
            Modifier.fillMaxWidth(),
        ) { maker.paint(it.toInt()) }
    }
}

/** A colour as the sky it makes. */
@Composable
private fun HueDot(state: PatroState, hue: Int, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val chosen = hueGap(hue, state.maker.draft.hue) < 3
    val noon = remember(hue) { palette(hue).sky.day }
    val sky = remember(noon) {
        Brush.verticalGradient(0.28f to opaque(noon.top), 1f to opaque(noon.low))
    }
    val label = "${state.text("रङ", "Colour")} $hue"
    val edge = rememberUpdatedState(if (chosen) colors.accent else Color.Transparent)
    Box(
        modifier
            .pressable { state.maker.paint(hue) }
            .semantics {
                contentDescription = label
                selected = chosen
            }
            .ring(edge, 3.dp, 26.dp)
            .padding(5.dp)
            .background(sky, CircleShape),
    )
}

private fun opaque(rgb: Int) = Color(rgb or (0xFF shl 24))

private const val LONGEST_NAME = 24

@Composable
private fun Name(state: PatroState) {
    val maker = state.maker
    val colors = LocalColors.current
    val field = rememberTextFieldState(maker.draft.name)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(maker::call) }
    val family = LocalFonts.current.text
    val style = remember(colors.ink, family) {
        BaseText.merge(
            TextStyle(color = colors.ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, fontFamily = family),
        )
    }
    val label = state.text("थिमको नाम", "Theme name")
    Column {
        BasicTextField(
            state = field,
            modifier = Modifier.fillMaxWidth().height(54.dp).semantics { contentDescription = label },
            inputTransformation = InputTransformation.maxLengthTrim(LONGEST_NAME),
            textStyle = style,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.accent),
            decorator = { inner ->
                Box(
                    Modifier.background(colors.bar, RoundedCornerShape(17.dp)).padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (field.text.isEmpty()) {
                        Label(
                            state.text("नाम, जस्तै मेरो गाउँ", "Name, such as My village"),
                            size = 19.sp,
                            color = colors.mute,
                        )
                    }
                    inner()
                }
            },
        )
        Row(
            Modifier.padding(start = 4.dp, top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineIcon(LOCK, colors.icon, size = 24.dp)
            Label(
                state.text("तपाईं मात्र। अरूले देख्दैनन्।", "Only you. Nobody else sees it."),
                size = 15.5.sp,
                lineHeight = 20.sp,
                color = colors.mute,
                maxLines = 2,
            )
        }
    }
}
