package com.universitydz.app

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.universitydz.app.ads.AdConfig
import com.universitydz.app.data.Library
import com.universitydz.app.data.PdfItem
import com.universitydz.app.data.SearchIndex
import com.universitydz.app.data.Settings
import com.universitydz.app.data.ThemeMode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Catalog, saved documents and settings, shared by every screen. */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as UniversityApp

    /** Null until the local copy has been read. */
    val items: StateFlow<List<PdfItem>?> = app.catalog.catalog
        .map { it.items }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val searchIndex: StateFlow<SearchIndex> = app.catalog.catalog
        .map { SearchIndex(it.items) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchIndex(emptyList()))

    val library: StateFlow<Library> = app.library.data
        .map { saved -> saved.copy(downloads = saved.downloads.filter { app.pdfs.file(it).exists() }) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, Library())

    /** Null until read, so the first frame already has the right theme. */
    val settings: StateFlow<Settings?> = app.settings.data
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val downloads: StateFlow<Map<String, Float>> = app.pdfs.progress

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline.asStateFlow()

    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        sync()
    }

    fun sync() {
        if (_syncing.value) return
        _syncing.value = true
        viewModelScope.launch {
            _offline.value = !app.catalog.sync()
            _syncing.value = false
        }
    }

    /** Finds a document in the catalog, or among the saved ones if it has left the catalog. */
    suspend fun find(id: String): PdfItem? {
        val saved = app.library.data.first()
        return items.first { it != null }!!.find { it.id == id }
            ?: (saved.downloads + saved.favorites).find { it.id == id }
    }

    suspend fun open(item: PdfItem): File? = app.pdfs.get(item)

    fun download(items: List<PdfItem>) {
        viewModelScope.launch {
            for (item in items) {
                if (app.pdfs.get(item) == null) {
                    show(R.string.download_failed)
                    break
                }
            }
        }
    }

    fun delete(item: PdfItem) {
        viewModelScope.launch { app.pdfs.delete(item) }
    }

    fun toggleFavorite(item: PdfItem) {
        viewModelScope.launch {
            app.library.updateData { saved ->
                val others = saved.favorites.filterNot { it.id == item.id }
                saved.copy(
                    favorites = if (others.size < saved.favorites.size) others else listOf(item) + others,
                )
            }
        }
    }

    fun setTheme(theme: ThemeMode) {
        viewModelScope.launch { app.settings.updateData { it.copy(theme = theme) } }
    }

    fun unlockPredictor() {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + AdConfig.PREDICTOR_UNLOCK_MILLIS
            app.settings.updateData { it.copy(predictorUnlockedUntil = until) }
        }
    }

    private fun show(@StringRes message: Int) {
        _messages.trySend(message)
    }
}
