package io.github.nepalopensystems.patro.theme

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

/** An account keeps at most this many. */
const val MAX_OWN_THEMES = 50

/** The file of a picture as it is stored. */
class PictureFile(val version: String, val type: String, val width: Int, val height: Int, val bytes: ByteArray)

/** Where the shelf is kept. Saving returns at once and happens in order; reading a picture takes a moment. */
interface ThemeFiles {
    fun save(themes: List<OwnTheme>)

    fun save(picture: ImportedPicture)

    /** The picture, about [side] pixels on its longer side, or null if it is not there. */
    suspend fun read(version: String, side: Int): ImageBitmap?

    /** Saves a picture that came from the account as it is. */
    fun save(version: String, bytes: ByteArray) = Unit

    suspend fun has(version: String): Boolean = false

    suspend fun file(version: String): PictureFile? = null

    /** Keeps nothing. */
    object None : ThemeFiles {
        override fun save(themes: List<OwnTheme>) = Unit

        override fun save(picture: ImportedPicture) = Unit

        override suspend fun read(version: String, side: Int): ImageBitmap? = null
    }
}

/** The themes the person made, newest first. */
@Stable
class ThemeShelf(own: List<OwnTheme> = emptyList(), private val files: ThemeFiles = ThemeFiles.None) {
    var own by mutableStateOf(own)
        private set

    /** The one picture kept in memory at full size: that of the theme being worn, or about to be. */
    private var held by mutableStateOf<Pair<String, ImageBitmap>?>(null)

    /** The account that new themes belong to. Null without one. */
    var owner: String? = null

    /** Told of what the person does, but not of what comes from the account. */
    var onChange: (before: OwnTheme?, after: OwnTheme?) -> Unit = { _, _ -> }

    /** Goes up when a picture has come from the account, so that whoever missed it looks again. */
    var arrivals by mutableIntStateOf(0)
        private set

    val isFull: Boolean get() = own.size >= MAX_OWN_THEMES

    fun find(id: String): OwnTheme? = own.find { it.id == id }

    /** A theme of either kind. Null when there is none with that id, or not yet. */
    fun theme(id: String): PatroTheme? = Themes.byId(id) ?: find(id)?.let { theme(it) }

    fun theme(own: OwnTheme, image: ImageBitmap? = held?.takeIf { it.first == own.picture }?.second): PatroTheme =
        own.toTheme(image?.let { ThemePicture(it, own.placement) })

    suspend fun read(version: String, side: Int): ImageBitmap? = files.read(version, side)

    fun hold(version: String, image: ImageBitmap) {
        held = version to image
    }

    /** Reads the picture of theme [id] so that it can be worn. */
    suspend fun prepare(id: String) {
        val version = find(id)?.picture ?: return
        if (held?.first == version) return
        files.read(version, FULL_SIDE)?.let { hold(version, it) }
    }

    /** Adds a theme, or replaces the one with its id where it stands. */
    fun put(theme: OwnTheme, picture: ImportedPicture? = null) {
        if (picture != null) {
            files.save(picture)
            hold(picture.version, picture.image)
        }
        val before = find(theme.id)
        val after = theme.copy(owner = if (before == null) owner else before.owner)
        change(if (before == null) listOf(after) + own else own.map { if (it.id == theme.id) after else it })
        onChange(before, after)
    }

    /** Puts back a theme that was removed. */
    fun insert(theme: OwnTheme, index: Int) {
        change(own.toMutableList().apply { add(index.coerceIn(0, size), theme) })
        onChange(null, theme)
    }

    fun remove(id: String) {
        val before = find(id) ?: return
        change(own - before)
        onChange(before, null)
    }

    /** Takes the whole list as the account has it. */
    fun receive(themes: List<OwnTheme>) {
        if (themes != own) change(themes)
    }

    suspend fun hasFile(version: String): Boolean = files.has(version)

    suspend fun file(version: String): PictureFile? = files.file(version)

    fun arrived(version: String, bytes: ByteArray) {
        files.save(version, bytes)
        arrivals++
    }

    private fun change(to: List<OwnTheme>) {
        own = to
        files.save(to)
    }

    companion object {
        const val FULL_SIDE = 1200
    }
}
