package com.example.skupsie.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.skupsie.BuildConfig
import java.io.File

class AppDependencies(context: Context, authSource: AuthSource? = null,
    databaseOverride: com.example.skupsie.data.local.FocusDatabase? = null) {
    private val appContext = context.applicationContext
    val auth: AuthSource = authSource ?: AuthRepository(appContext)
    val network = NetworkMonitor(appContext)
    val settings = SettingsRepository(appContext)
    internal val database by lazy {
        databaseOverride ?: androidx.room.Room.databaseBuilder(appContext, com.example.skupsie.data.local.FocusDatabase::class.java,
            "skupsie.db").addMigrations(com.example.skupsie.data.local.FocusDatabase.MIGRATION_1_2).build()
    }
    val sessions by lazy { com.example.skupsie.session.SessionController(appContext, this, database.dao()) }
    fun account(uid: String) = LocalRepository(database.dao(), uid) { auth.account.value?.uid }
    val demo = DemoRepository { name -> appContext.assets.open(name).bufferedReader().use { it.readText() } }
    val quotes: QuoteSource by lazy {
        val configured = BuildConfig.DEEPL_BASE_URL
        // Tylko oficjalne hosty Free/Pro; literówka nie może wysłać klucza do innej usługi.
        val deepL = if (configured in setOf("https://api-free.deepl.com/", "https://api.deepl.com/"))
            QuoteApis.deepL(configured) else null
        QuoteRepository(QuoteApis.zen(), deepL, BuildConfig.DEEPL_API_KEY,
            online = {
                val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val caps = manager.getNetworkCapabilities(manager.activeNetwork)
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            },
            cache = FileQuoteCache(File(appContext.filesDir, "last_quote.json")))
    }
}
