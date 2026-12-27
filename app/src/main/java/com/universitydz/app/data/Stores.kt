package com.universitydz.app.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val predictorUnlockedUntil: Long = 0,
)

/** Whole items are stored, so a saved PDF stays listed even if it leaves the catalog. */
@Serializable
data class Library(
    val favorites: List<PdfItem> = emptyList(),
    val downloads: List<PdfItem> = emptyList(),
)

@Serializable
data class CachedCatalog(val etag: String? = null, val catalog: Catalog = Catalog())

/** A DataStore that keeps [T] in one JSON file, starting again from [default] if it is damaged. */
fun <T> jsonDataStore(
    context: Context,
    fileName: String,
    serializer: KSerializer<T>,
    default: T,
): DataStore<T> = DataStoreFactory.create(
    serializer = JsonFileSerializer(serializer, default),
    corruptionHandler = ReplaceFileCorruptionHandler { default },
    produceFile = { context.dataStoreFile(fileName) },
)

private class JsonFileSerializer<T>(
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T = try {
        AppJson.decodeFromString(serializer, input.readBytes().decodeToString())
    } catch (error: SerializationException) {
        throw CorruptionException("Unreadable JSON", error)
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(AppJson.encodeToString(serializer, t).encodeToByteArray())
    }
}
