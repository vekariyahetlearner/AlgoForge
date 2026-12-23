package android.graphics

import java.io.InputStream
import org.jetbrains.skia.Image as SkiaImage

class Bitmap internal constructor(val skiaImage: SkiaImage) {
    val width: Int get() = skiaImage.width
    val height: Int get() = skiaImage.height
}

object BitmapFactory {
    class Options {
        var inJustDecodeBounds: Boolean = false
        var inSampleSize: Int = 1
        var outWidth: Int = 0
        var outHeight: Int = 0
    }

    fun decodeStream(input: InputStream?): Bitmap {
        requireNotNull(input) { "Cannot decode null stream" }
        val bytes = input.readBytes()
        require(bytes.isNotEmpty()) { "Cannot decode empty image stream" }
        return Bitmap(SkiaImage.makeFromEncoded(bytes))
    }

    fun decodeByteArray(
        data: ByteArray,
        offset: Int,
        length: Int,
        opts: Options? = null,
    ): Bitmap? {
        if (length <= 0) return null
        val slice = if (offset == 0 && length == data.size) data else data.copyOfRange(offset, offset + length)
        val image = runCatching { SkiaImage.makeFromEncoded(slice) }.getOrNull() ?: return null
        if (opts != null) {
            opts.outWidth = image.width
            opts.outHeight = image.height
            if (opts.inJustDecodeBounds) return null
        }
        return Bitmap(image)
    }
}
