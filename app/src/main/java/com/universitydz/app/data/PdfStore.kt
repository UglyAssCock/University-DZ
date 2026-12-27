package com.universitydz.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** PDFs saved on the phone. Downloads outlive the screen that started them. */
class PdfStore(
    context: Context,
    private val client: OkHttpClient,
    private val library: DataStore<Library>,
    private val scope: CoroutineScope,
) {
    private val folder = File(context.filesDir, "pdfs")
    private val running = HashMap<String, Deferred<File?>>()

    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())

    /** Downloads in progress, from 0 to 1, by document id. */
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    fun file(item: PdfItem) = File(folder, "${item.id}.pdf")

    /** The local file, downloaded first if needed. Null when the download failed. */
    suspend fun get(item: PdfItem): File? {
        val job = synchronized(running) {
            running.getOrPut(item.id) {
                scope.async(Dispatchers.IO) {
                    try {
                        fetch(item)
                    } catch (_: IOException) {
                        null
                    } finally {
                        _progress.update { it - item.id }
                        synchronized(running) { running.remove(item.id) }
                    }
                }
            }
        }
        return job.await()
    }

    private suspend fun fetch(item: PdfItem): File {
        val target = file(item)
        if (!target.exists()) download(item, target)
        library.updateData { saved ->
            if (saved.downloads.any { it.id == item.id }) saved
            else saved.copy(downloads = listOf(item) + saved.downloads)
        }
        return target
    }

    private fun download(item: PdfItem, target: File) {
        _progress.update { it + (item.id to 0f) }
        folder.mkdirs()
        val partial = File(folder, "${item.id}.part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            client.newCall(Request.Builder().url(item.url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body!!
                val total = body.contentLength().takeIf { it > 0 } ?: item.size.coerceAtLeast(1)
                partial.outputStream().use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        var shown = 0
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            done += count
                            val percent = (done * 100 / total).toInt().coerceAtMost(100)
                            if (percent != shown) {
                                shown = percent
                                _progress.update { it + (item.id to percent / 100f) }
                            }
                        }
                    }
                }
            }
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (!sha256.equals(item.sha256, ignoreCase = true)) throw IOException("Damaged file")
            if (!partial.renameTo(target)) throw IOException("Could not save the file")
        } finally {
            partial.delete()
        }
    }

    suspend fun delete(item: PdfItem) = withContext(Dispatchers.IO) {
        library.updateData { saved ->
            saved.copy(downloads = saved.downloads.filterNot { it.id == item.id })
        }
        file(item).delete()
    }
}
