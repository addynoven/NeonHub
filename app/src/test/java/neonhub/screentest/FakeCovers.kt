package neonhub.screentest

import android.content.Context
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult

/** Every image request answers with a plain cover whose colour comes from what was asked for. Nothing is loaded. */
object FakeCovers : Interceptor {

    private val colors = longArrayOf(
        0xFF5C6BC0,
        0xFF26A69A,
        0xFFEF6C00,
        0xFFAB47BC,
        0xFF689F38,
        0xFF8D6E63,
        0xFF0288D1,
        0xFFC62828,
    )

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val color = colors[chain.request.data.toString().hashCode().mod(colors.size)].toInt()
        return SuccessResult(
            image = ColorImage(color, width = 200, height = 300),
            request = chain.request,
            // As from the memory cache, so no cross-fade is running when a picture is taken
            dataSource = DataSource.MEMORY_CACHE,
        )
    }

    @OptIn(DelicateCoilApi::class)
    fun install(context: Context) {
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components { add(FakeCovers) }.build())
    }
}
