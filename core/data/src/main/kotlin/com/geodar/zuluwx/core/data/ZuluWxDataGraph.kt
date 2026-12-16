package com.geodar.zuluwx.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.geodar.zuluwx.core.data.db.ZuluWxDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

private val Context.zuluWxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zuluwx_preferences"
)

object ZuluWxDataGraph {
    @Volatile
    private var repositoryInstance: ZuluWxRepository? = null

    @Volatile
    private var okHttpInstance: OkHttpClient? = null

    fun okHttpClient(): OkHttpClient {
        return okHttpInstance ?: synchronized(this) {
            okHttpInstance ?: OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .callTimeout(20, TimeUnit.SECONDS)
                .build()
                .also { okHttpInstance = it }
        }
    }

    fun repository(
        context: Context,
        userAgent: String = "ZuluWx/1.0.0 (+https://github.com/TeraHz/zuluwx)",
    ): ZuluWxRepository {
        return repositoryInstance ?: synchronized(this) {
            repositoryInstance ?: run {
                val appContext = context.applicationContext ?: context
                val db = Room.databaseBuilder(
                    appContext,
                    ZuluWxDatabase::class.java,
                    "zuluwx.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                val prefs = UserPreferencesRepository(appContext.zuluWxDataStore)
                val client = NoaaAwcClient(
                    okHttpClient = okHttpClient(),
                    userAgent = userAgent,
                )
                ZuluWxRepository(
                    dao = db.dao(),
                    noaaClient = client,
                    preferences = prefs,
                ).also { repositoryInstance = it }
            }
        }
    }

    fun createIsolatedRepository(context: Context): ZuluWxRepository {
        val db = Room.inMemoryDatabaseBuilder(context, ZuluWxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tempFile = File(context.cacheDir, "zuluwx-isolated-${System.nanoTime()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val ds = PreferenceDataStoreFactory.create(scope = scope) { tempFile }
        return ZuluWxRepository(
            dao = db.dao(),
            noaaClient = NoaaAwcClient(okHttpClient()),
            preferences = UserPreferencesRepository(ds),
        )
    }
}
