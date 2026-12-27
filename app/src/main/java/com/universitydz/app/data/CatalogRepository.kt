package com.universitydz.app.data

import android.content.Context
import com.universitydz.app.BuildConfig
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.OkHttpClient
import okhttp3.Request

/** The catalog on GitHub, with a local copy that is always shown first. */
class CatalogRepository(context: Context, private val client: OkHttpClient) {

    private val store = jsonDataStore(
        context, "catalog.json", CachedCatalog.serializer(), CachedCatalog(),
    )

    val catalog: Flow<Catalog> = store.data.map { it.catalog }

    /** Returns false when GitHub could not be reached. The local copy is then kept. */
    suspend fun sync(): Boolean = withContext(Dispatchers.IO) {
        val etag = store.data.first().etag
        val request = Request.Builder()
            .url(BuildConfig.CATALOG_URL)
            .apply { if (etag != null) header("If-None-Match", etag) }
            .build()
        try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 304 -> true
                    !response.isSuccessful -> false
                    else -> {
                        val catalog = AppJson.decodeFromString(
                            Catalog.serializer(), response.body!!.string(),
                        )
                        store.updateData { CachedCatalog(response.header("ETag"), catalog) }
                        true
                    }
                }
            }
        } catch (_: IOException) {
            false
        } catch (_: SerializationException) {
            false
        }
    }
}
