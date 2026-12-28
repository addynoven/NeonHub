package tachiyomi.core.common.util.system

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Build
import com.hippo.unifile.UniFile
import logcat.LogPriority
import okio.Buffer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Cuts very tall page images into screen-sized parts named `<page>__001.jpg`, `<page>__002.jpg`, ...
 *
 * Adapted from ImageUtil.splitTallImage of Komikku (from Mihon), Apache License 2.0.
 */
object TallImageSplitter {

    private val optimalImageHeight =
        Resources.getSystem().displayMetrics.let { max(it.heightPixels, it.widthPixels) } * 2

    /** @return false if the image needed splitting and could not be; the original is kept in that case. */
    fun split(tmpDir: UniFile, imageFile: UniFile, filenamePrefix: String): Boolean {
        val imageSource = imageFile.openInputStream().use { Buffer().readFrom(it) }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(imageSource.peek().inputStream(), null, options)
        val isTall = options.outWidth > 0 && options.outHeight / options.outWidth > 3
        if (ImageUtil.isAnimatedAndSupported(imageSource) || !isTall) return true

        val decoder = regionDecoder(imageSource) ?: return false
        options.inJustDecodeBounds = false

        val parts = parts(options.outHeight)
        return try {
            parts.forEachIndexed { index, (top, bottom) ->
                val name = partName(filenamePrefix, index)
                tmpDir.findFile(name)?.delete()
                tmpDir.createFile(name)!!.openOutputStream().use { output ->
                    val bitmap = decoder.decodeRegion(Rect(0, top, options.outWidth, bottom), options)!!
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 100, output)
                    bitmap.recycle()
                }
            }
            imageFile.delete()
            true
        } catch (e: Exception) {
            parts.indices.forEach { tmpDir.findFile(partName(filenamePrefix, it))?.delete() }
            logcat(LogPriority.ERROR, e)
            false
        } finally {
            decoder.recycle()
        }
    }

    /** Top and bottom of each part; the last one takes the remainder. */
    private fun parts(imageHeight: Int): List<Pair<Int, Int>> {
        val count = (imageHeight - 1) / optimalImageHeight + 1
        val height = imageHeight / count
        return List(count) { index ->
            val top = index * height
            top to if (index == count - 1) imageHeight else min(top + height, imageHeight)
        }
    }

    private fun partName(filenamePrefix: String, index: Int) =
        "${filenamePrefix}__${"%03d".format(Locale.ENGLISH, index + 1)}.jpg"

    @Suppress("DEPRECATION")
    private fun regionDecoder(source: Buffer): BitmapRegionDecoder? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            BitmapRegionDecoder.newInstance(source.peek().inputStream())
        } else {
            BitmapRegionDecoder.newInstance(source.peek().inputStream(), false)
        }
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e)
        null
    }
}
