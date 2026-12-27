package com.universitydz.app.ui.reader

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import java.io.File
import java.io.IOException
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A PDF opened with Android's own renderer, which adds nothing to the size of the app.
 * PdfRenderer handles one page at a time, so all work goes through a single-threaded dispatcher.
 */
class PdfDocument private constructor(
    private val renderer: PdfRenderer,
    /** Height divided by width, for every page. */
    val ratios: FloatArray,
) {
    val pageCount: Int get() = ratios.size

    private var closed = false
    private val cache = object : LruCache<Pair<Int, Int>, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: Pair<Int, Int>, value: Bitmap) = value.byteCount
    }

    fun cached(page: Int, width: Int): Bitmap? = cache.get(page to width)

    /** Renders [page] at [width] pixels, or less if the bitmap would be too large. */
    suspend fun render(page: Int, width: Int): Bitmap? = withContext(dispatcher) {
        cached(page, width)?.let { return@withContext it }
        // A page scrolled away while it waited in the queue is not worth rendering.
        ensureActive()
        if (closed) return@withContext null
        val ratio = ratios[page]
        val bitmapWidth = min(width.toFloat(), sqrt(MAX_PIXELS / ratio)).roundToInt().coerceAtLeast(1)
        val bitmapHeight = (bitmapWidth * ratio).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        renderer.openPage(page).use {
            it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
        cache.put(page to width, bitmap)
        bitmap
    }

    fun close() {
        CoroutineScope(dispatcher).launch {
            if (!closed) {
                closed = true
                renderer.close()
                cache.evictAll()
            }
        }
    }

    companion object {
        private const val CACHE_BYTES = 96 * 1024 * 1024
        private const val MAX_PIXELS = 7_000_000f

        @OptIn(ExperimentalCoroutinesApi::class)
        private val dispatcher = Dispatchers.IO.limitedParallelism(1)

        /** Null when the file is damaged or protected by a password. */
        suspend fun open(file: File): PdfDocument? = withContext(dispatcher) {
            var descriptor: ParcelFileDescriptor? = null
            try {
                descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(descriptor)
                val ratios = FloatArray(renderer.pageCount) { index ->
                    renderer.openPage(index).use { it.height.toFloat() / it.width.coerceAtLeast(1) }
                }
                PdfDocument(renderer, ratios)
            } catch (_: IOException) {
                descriptor?.close()
                null
            } catch (_: SecurityException) {
                descriptor?.close()
                null
            }
        }
    }
}
