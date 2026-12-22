package io.github.nepalopensystems.patro.data

import android.content.Context
import android.graphics.BitmapFactory
import android.util.AtomicFile
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.util.writeBytes
import androidx.core.util.writeText
import io.github.nepalopensystems.patro.theme.ImportedPicture
import io.github.nepalopensystems.patro.theme.OwnTheme
import io.github.nepalopensystems.patro.theme.PictureFile
import io.github.nepalopensystems.patro.theme.ThemeFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import kotlin.math.max

/** The person's own themes: one file for the list, and one for each picture, named after its version. */
class ThemeStore(context: Context, private val scope: CoroutineScope) : ThemeFiles {
    private val folder = File(context.filesDir, "themes")
    private val pictures = File(folder, "pictures")
    private val list = AtomicFile(File(folder, "themes.json"))

    /** One at a time, so that saves keep their order. */
    private val disk = Dispatchers.IO.limitedParallelism(1)

    suspend fun load(): List<OwnTheme> = withContext(disk) {
        pictures.mkdirs()
        val themes = try {
            ThemeJson.decodeFromString<List<OwnTheme>>(list.readFully().decodeToString())
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
        themes
    }

    /** Removes pictures that no theme uses. Not while the app is in use, since a deleted theme can be brought back. */
    suspend fun tidy(themes: List<OwnTheme>) = withContext(disk) {
        val used = themes.mapNotNullTo(HashSet()) { it.picture }
        pictures.listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }

    override fun save(themes: List<OwnTheme>) {
        scope.launch(disk) { list.writeText(ThemeJson.encodeToString(themes)) }
    }

    override fun save(picture: ImportedPicture) = save(picture.version, picture.bytes)

    override fun save(version: String, bytes: ByteArray) {
        scope.launch(disk) { AtomicFile(File(pictures, version)).writeBytes(bytes) }
    }

    override suspend fun has(version: String): Boolean = withContext(disk) { File(pictures, version).exists() }

    override suspend fun file(version: String): PictureFile? = withContext(disk) {
        val file = File(pictures, version)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val type = bounds.outMimeType ?: return@withContext null
        PictureFile(version, type, bounds.outWidth, bounds.outHeight, file.readBytes())
    }

    override suspend fun read(version: String, side: Int): ImageBitmap? = withContext(disk) {
        val path = File(pictures, version).path
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        options.inSampleSize = max(1, max(options.outWidth, options.outHeight) / side)
        options.inJustDecodeBounds = false
        BitmapFactory.decodeFile(path, options)?.asImageBitmap()
    }
}

private val ThemeJson = Json { ignoreUnknownKeys = true }
