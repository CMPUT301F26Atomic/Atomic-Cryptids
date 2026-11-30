package com.example.myapplication

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Provides image validation, resizing, compression and decoding
 * for images stored in Firestore.
 *
 * The following code was written with assistance from OpenAI ChatGPT when prompted with:
 *
 * "Please assist in creating functions for handling images once uploaded"
 */
object ImageUtils {

    const val MAX_DIMENSION = 512
    const val MAX_IMAGE_BYTES = 500_000

    /**
     * Calculates new image dimensions while preserving
     * the original aspect ratio.
     *
     * @param width Original image width.
     * @param height Original image height.
     * @return The resized width and height.
     */
    fun calculateDimensions(
        width: Int,
        height: Int
    ): Pair<Int, Int> {
        require(width > 0 && height > 0)

        if (width <= MAX_DIMENSION &&
            height <= MAX_DIMENSION
        ) {
            return Pair(width, height)
        }

        val scale = MAX_DIMENSION.toDouble() /
                maxOf(width, height)

        return Pair(
            (width * scale).roundToInt().coerceAtLeast(1),
            (height * scale).roundToInt().coerceAtLeast(1)
        )
    }

    /**
     * Reads an image selected from the device, resizes it
     * and compresses it into JPEG binary data.
     * Returns null if the image cannot be processed.
     *
     * @param context Application context.
     * @param uri URI of the selected image.
     * @return Compressed image bytes or null.
     */
    fun prepareImage(
        context: Context,
        uri: Uri
    ): ByteArray? {
        return try {
            val resolver = context.contentResolver

            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }

            resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }

            if (options.outWidth <= 0 ||
                options.outHeight <= 0
            ) {
                return null
            }

            val (width, height) = calculateDimensions(
                options.outWidth,
                options.outHeight
            )

            var sampleSize = 1

            while (
                maxOf(options.outWidth, options.outHeight) /
                (sampleSize * 2) >= MAX_DIMENSION
            ) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }

            val original = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(
                    it, null, decodeOptions
                )
            } ?: return null

            val resized = Bitmap.createScaledBitmap(
                original,
                width,
                height,
                true
            )

            try {
                compressImage(resized)
            } finally {
                if (resized !== original) {
                    resized.recycle()
                }
                original.recycle()
            }

        } catch (e: Exception) {
            null
        }
    }

    /**
     * Compresses a bitmap into JPEG data, reducing quality
     * until the image satisfies the storage size limit.
     *
     * @param bitmap Image to compress.
     * @return Compressed image bytes or null.
     */
    private fun compressImage(bitmap: Bitmap): ByteArray? {
        var quality = 90

        while (quality >= 30) {
            val bytes = ByteArrayOutputStream().use { stream ->
                if (!bitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        quality,
                        stream
                    )
                ) {
                    return null
                }

                stream.toByteArray()
            }

            if (isValidImageSize(bytes.size)) {
                return bytes
            }

            quality -= 10
        }

        return null
    }

    /**
     * Determines whether an image satisfies the storage
     * size restrictions.
     *
     * @param size Image size in bytes.
     * @return Whether the size is valid.
     */
    fun isValidImageSize(size: Int): Boolean {
        return size in 1..MAX_IMAGE_BYTES
    }

    /**
     * Converts stored binary image data into a displayable bitmap.
     *
     * @param bytes Stored image data.
     * @return Decoded bitmap or null if decoding fails.
     */
    fun decodeImage(bytes: ByteArray): Bitmap? {
        return try {
            BitmapFactory.decodeByteArray(
                bytes, 0, bytes.size
            )
        } catch (e: Exception) {
            null
        }
    }
}