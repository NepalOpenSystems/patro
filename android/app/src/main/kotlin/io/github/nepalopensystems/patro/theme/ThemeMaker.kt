package io.github.nepalopensystems.patro.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import io.github.nepalopensystems.patro.R
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A drawing that comes with Patro to start a theme from, already placed well. */
enum class Starter(
    val ne: String,
    val en: String,
    @param:DrawableRes val drawable: Int,
    val at: Placement,
    val hues: List<Int>,
) {
    STUPA("स्तुप", "Stupa", R.drawable.start_stupa, Placement(206f, 262f, 224f), listOf(44, 268, 212)),
    KITE("चङ्गा", "Kite", R.drawable.start_changa, Placement(128f, 232f, 104f), listOf(196, 352, 44)),
    SWING("पिङ", "Swing", R.drawable.start_ping, Placement(196f, 264f, 168f), listOf(150, 78, 352)),
    VILLAGE(
        "गाउँको तस्बिर",
        "Village photo",
        R.drawable.start_gaun,
        Placement(195f, 284f, 400f, softEdges = true),
        listOf(22, 58, 100),
    ),
}

/** The middle of the design's 390 wide sky. A picture snaps to it. */
private const val MIDDLE = 195f
val PictureWidths = 40f..620f
private const val FIRST_HUE = 212

/** The page where themes are made. It outlives the page, so that a look at the real calendar loses nothing. */
@Stable
class ThemeMaker(private val shelf: ThemeShelf) {
    enum class View { LIST, EDIT, CARD }

    enum class Tab { PICTURE, COLOURS, NAME }

    var view by mutableStateOf(View.LIST)
    var tab by mutableStateOf(Tab.PICTURE)

    var draft by mutableStateOf(blank())
        private set
    var image by mutableStateOf<ImageBitmap?>(null)
        private set

    /** The colours of the picture, best first. */
    var hues by mutableStateOf(emptyList<Int>())
        private set

    /** Which time of day the sky shows, in minutes. */
    var minute by mutableDoubleStateOf(MORNING)

    /** False until the picture has been touched, while the page explains how. */
    var moved by mutableStateOf(false)
        private set

    /** The picture stands exactly in the middle while it is dragged. */
    var onMiddle by mutableStateOf(false)
    var isReading by mutableStateOf(false)

    /** The theme whose card is open. */
    var shown by mutableStateOf<String?>(null)
        private set

    /** A new picture that no file holds yet. */
    private var fresh: ImportedPicture? = null

    /** The draft's colours and sky. It does not change while the picture is dragged. */
    val worn: PatroTheme by derivedStateOf {
        val (hue, skyline) = draft.hue to draft.skyline
        OwnTheme(DRAFT, "", hue, skyline).toTheme(null)
    }

    val picture: ThemePicture? get() = image?.let { ThemePicture(it, draft.placement) }

    /** The whole draft, to be tried out on the real calendar. */
    fun preview(): PatroTheme = draft.copy(id = DRAFT).toTheme(picture)

    fun start() {
        draft = blank()
        hues = emptyList()
        image = null
        fresh = null
        moved = false
        open()
    }

    fun edit(theme: OwnTheme, picture: ImageBitmap?) {
        draft = theme
        hues = emptyList()
        image = picture
        fresh = null
        moved = true
        open()
    }

    private fun open() {
        tab = Tab.PICTURE
        minute = MORNING
        view = View.EDIT
    }

    fun show(id: String) {
        shown = id
        view = View.CARD
    }

    /** A photo fills the width with soft edges. A cut-out stands on the ground. */
    fun use(picture: ImportedPicture) {
        val ratio = picture.image.width.toFloat() / picture.image.height
        val at = if (picture.isCutOut) {
            val width = min(220f, 200 * ratio)
            Placement(MIDDLE, 336 - width / ratio / 2, width)
        } else {
            val width = max(390f, 230 * ratio)
            Placement(MIDDLE, max(408 - width / ratio / 2, 200f), width, softEdges = true)
        }
        use(picture, at, picture.hues)
    }

    fun use(picture: ImportedPicture, at: Placement, colours: List<Int>) {
        fresh = picture
        image = picture.image
        hues = colours
        moved = false
        draft = draft.at(at).copy(
            picture = picture.version,
            hue = colours.firstOrNull() ?: draft.hue,
            skyline = !at.softEdges,
        )
    }

    fun removePicture() {
        fresh = null
        image = null
        hues = emptyList()
        draft = draft.copy(picture = null, skyline = true)
    }

    /** Keeps some of the picture within reach, wherever it is dragged. */
    fun place(change: (Placement) -> Placement) {
        val image = image ?: return
        val to = change(draft.placement)
        val width = to.width.coerceIn(PictureWidths)
        val height = width / image.width * image.height
        moved = true
        draft = draft.at(
            to.copy(
                x = to.x.coerceIn(30 - width / 2, 360 + width / 2),
                y = to.y.coerceIn(40 - height / 2, 380 + height / 2),
                width = width,
            ),
        )
    }

    fun drag(x: Float, y: Float) {
        onMiddle = abs(x - MIDDLE) < 6
        place { it.copy(x = if (onMiddle) MIDDLE else x, y = y) }
    }

    fun centre() = place { it.copy(x = MIDDLE) }

    fun paint(hue: Int) {
        draft = draft.copy(hue = hue)
    }

    fun showSkyline(on: Boolean) {
        draft = draft.copy(skyline = on)
    }

    fun call(name: String) {
        draft = draft.copy(name = name)
    }

    /** Whether leaving now would lose anything. */
    val isChanged: Boolean get() = if (draft.id.isEmpty()) {
        image != null || draft.name.isNotBlank()
    } else {
        draft !=
            shelf.find(draft.id)
    }

    val canSave: Boolean get() = draft.name.isNotBlank()

    fun save() {
        val id = draft.id.ifEmpty { UUID.randomUUID().toString() }
        val picture = fresh
        shelf.put(draft.copy(id = id, name = draft.name.trim()), picture)
        fresh = null
        show(id)
    }

    companion object {
        const val MORNING = 545.0
        private const val DRAFT = "draft"

        private fun blank() = OwnTheme("", "", FIRST_HUE)
    }
}

private fun OwnTheme.at(place: Placement) = copy(
    x = place.x,
    y = place.y,
    width = place.width,
    inFront = place.inFront,
    softEdges = place.softEdges,
)
