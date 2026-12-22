package io.github.nepalopensystems.patro.theme

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The longer side of a kept picture, and the size of its file: what firebase/CONTRACT.md allows. */
private const val MAX_SIDE = 1200
private const val MAX_BYTES = 700_000

/** A picture made ready for a theme, with the colours found in it. */
class ImportedPicture(val image: ImageBitmap, val bytes: ByteArray, val hues: List<Int>, val isCutOut: Boolean) {
    val version: String = UUID.randomUUID().toString()
}

/**
 * Reads a picture and encodes it afresh, which makes it small and removes the place and camera details that photos
 * carry. Null when it does not open. Slow: call it away from the main thread.
 */
internal fun ContentResolver.importPicture(source: Uri): ImportedPicture? = try {
    decode(source)?.let(::importPicture)
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

internal fun importPicture(bitmap: Bitmap): ImportedPicture {
    val probe = bitmap.scale(PROBE, PROBE)
    val pixels = IntArray(PROBE * PROBE)
    probe.getPixels(pixels, 0, PROBE, 0, 0, PROBE, PROBE)
    val isCutOut = clearShare(pixels) > 0.03f
    var kept = bitmap.shrunkTo(MAX_SIDE)
    var bytes = kept.encode(isCutOut)
    while (bytes.size > MAX_BYTES) {
        kept = kept.shrunkTo((max(kept.width, kept.height) * 0.8f).roundToInt())
        bytes = kept.encode(isCutOut)
    }
    return ImportedPicture(kept.asImageBitmap(), bytes, strongestHues(pixels), isCutOut)
}

private fun ContentResolver.decode(source: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(this, source)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = max(info.size.width, info.size.height)
            if (side > MAX_SIDE) {
                val k = MAX_SIDE.toFloat() / side
                decoder.setTargetSize(atLeastOne(info.size.width * k), atLeastOne(info.size.height * k))
            }
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val options = BitmapFactory.Options().apply {
        inSampleSize = max(1, max(bounds.outWidth, bounds.outHeight) / MAX_SIDE)
    }
    val bitmap = openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    return bitmap.turned(openInputStream(source)?.use { ExifInterface(it).rotation() } ?: 0f)
}

private fun ExifInterface.rotation(): Float =
    when (getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }

private fun Bitmap.turned(degrees: Float): Bitmap = if (degrees == 0f) {
    this
} else {
    Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(degrees) }, true)
}

private fun Bitmap.shrunkTo(side: Int): Bitmap {
    val k = side.toFloat() / max(width, height)
    return if (k >= 1f) this else scale(atLeastOne(width * k), atLeastOne(height * k))
}

private fun atLeastOne(size: Float) = size.roundToInt().coerceAtLeast(1)

private fun Bitmap.encode(isCutOut: Boolean): ByteArray {
    val format = when {
        !isCutOut -> Bitmap.CompressFormat.JPEG

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Bitmap.CompressFormat.WEBP_LOSSY

        else -> {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    }
    return ByteArrayOutputStream().also { compress(format, if (isCutOut) 90 else 86, it) }.toByteArray()
}

/** Colours are read from a copy this many pixels wide and high. */
private const val PROBE = 48
private const val BINS = 24

internal fun clearShare(pixels: IntArray): Float = pixels.count { it ushr 24 < 40 }.toFloat() / pixels.size

/** Up to three of the strongest colours in a picture, as hues well apart from each other. */
internal fun strongestHues(pixels: IntArray): List<Int> {
    val weights = FloatArray(BINS)
    for (pixel in pixels) {
        if (pixel ushr 24 < 40) continue
        val r = (pixel shr 16 and 0xFF) / 255f
        val g = (pixel shr 8 and 0xFF) / 255f
        val b = (pixel and 0xFF) / 255f
        val high = maxOf(r, g, b)
        val chroma = high - min(r, min(g, b))
        if (chroma < 0.12f) continue
        val sixth = when (high) {
            r -> ((g - b) / chroma).mod(6f)
            g -> (b - r) / chroma + 2
            else -> (r - g) / chroma + 4
        }
        weights[(sixth * 4).toInt() % BINS] += chroma
    }
    val found = mutableListOf<Int>()
    for (bin in weights.indices.sortedByDescending { weights[it] }) {
        val hue = bin * 360 / BINS + 7
        if (found.size == 3 || weights[bin] == 0f) break
        if (found.all { hueGap(it, hue) >= 30 }) found += hue
    }
    return found
}

/** How far apart two hues are, the short way round. */
internal fun hueGap(a: Int, b: Int): Int = abs((a - b + 540).mod(360) - 180)
