package eu.kanade.tachiyomi.ui.reader.viewer

import android.graphics.BitmapFactory
import okio.BufferedSource

// KMK --> Komikku's custom hardware bitmap limit
val HARDWARE_BITMAP_LIMITS = listOf(0, 16384, 8192, 6144, 4096, 3072, 2048)

/**
 * Whether an image this size is decoded into hardware bitmaps. A [limit] of 0 means no limit.
 */
fun fitsHardwareBitmapLimit(width: Int, height: Int, limit: Int): Boolean =
    limit <= 0 || maxOf(width, height) <= limit

/**
 * The same for an image still to be decoded. Only its header is read, and [source] is left whole.
 */
fun fitsHardwareBitmapLimit(source: BufferedSource, limit: Int): Boolean {
    if (limit <= 0) return true
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeStream(source.peek().inputStream(), null, options)
    return fitsHardwareBitmapLimit(options.outWidth, options.outHeight, limit)
}
// KMK <--
