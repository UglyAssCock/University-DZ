package com.universitydz.app

import android.app.Application
import com.universitydz.app.ads.AdManager
import com.universitydz.app.calc.CalculatorState
import com.universitydz.app.data.CatalogRepository
import com.universitydz.app.data.Library
import com.universitydz.app.data.PdfStore
import com.universitydz.app.data.Settings
import com.universitydz.app.data.jsonDataStore
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

class UniversityApp : Application() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val settings by lazy {
        jsonDataStore(this, "settings.json", Settings.serializer(), Settings())
    }
    val library by lazy {
        jsonDataStore(this, "library.json", Library.serializer(), Library())
    }
    val calculator by lazy {
        jsonDataStore(this, "calculator.json", CalculatorState.serializer(), CalculatorState())
    }
    val catalog by lazy { CatalogRepository(this, client) }
    val pdfs by lazy { PdfStore(this, client, library, scope) }
    val ads by lazy { AdManager(this) }

    override fun onCreate() {
        super.onCreate()
        ads.initialize()
    }
}
