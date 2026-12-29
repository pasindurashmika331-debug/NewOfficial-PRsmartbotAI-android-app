package com.example.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "LocalPersistence"
private const val DATA_FILE_NAME = "pr_smartbot_local_db.json"
private const val MAX_FAVORITES = 100
private const val RATE_LIMIT_MAX_SENDS = 20
private const val RATE_LIMIT_WINDOW_MS = 60_000L

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pr_smartbot_settings"
)

data class PersistedSettings(
    val darkTheme: Boolean = true,
    val language: AppLanguage = AppLanguage.EN,
    val activeChatId: String? = null,
    val sidebarTab: SidebarTab = SidebarTab.CHAT,
    val sidebarOpen: Boolean = false,
    val userMemory: UserMemory = UserMemory()
)

class LocalPersistenceStore(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val snapshotAdapter = moshi.adapter(LocalDatabaseSnapshot::class.java)

    private val keyDarkTheme = booleanPreferencesKey("dark_theme")
    private val keyLanguage = stringPreferencesKey("language")
    private val keyActiveChatId = stringPreferencesKey("active_chat_id")
    private val keySidebarTab = stringPreferencesKey("sidebar_tab")
    private val keySidebarOpen = booleanPreferencesKey("sidebar_open")
    private val keyUserName = stringPreferencesKey("memory_user_name")
    private val keyUserPrefLang = stringPreferencesKey("memory_pref_lang")
    private val keyRateTimestamps = stringPreferencesKey("rate_limit_timestamps")

    private val dbFile: File get() = File(context.filesDir, DATA_FILE_NAME)

    suspend fun loadSettings(): PersistedSettings = try {
        val prefs = context.settingsDataStore.data.first()
        PersistedSettings(
            darkTheme = prefs[keyDarkTheme] ?: true,
            language = AppLanguage.fromCode(prefs[keyLanguage]),
            activeChatId = prefs[keyActiveChatId]?.takeIf { it.isNotBlank() },
            sidebarTab = SidebarTab.entries.firstOrNull { it.name == prefs[keySidebarTab] } ?: SidebarTab.CHAT,
            // Explicitly respect saved preference; default is CLOSED on initial visit
            sidebarOpen = prefs[keySidebarOpen] ?: false,
            userMemory = UserMemory(
                name = prefs[keyUserName]?.takeIf { it.isNotBlank() },
                preferredLanguage = prefs[keyUserPrefLang]?.takeIf { it.isNotBlank() }
            )
        )
    } catch (e: Exception) {
        Log.w(TAG, "Failed to load settings, using defaults", e)
        PersistedSettings()
    }

    suspend fun saveDarkTheme(darkTheme: Boolean) = safeEdit {
        it[keyDarkTheme] = darkTheme
    }

    suspend fun saveLanguage(language: AppLanguage) = safeEdit {
        it[keyLanguage] = language.code
    }

    suspend fun saveActiveChatId(chatId: String?) = safeEdit {
        if (chatId.isNullOrBlank()) it.remove(keyActiveChatId)
        else it[keyActiveChatId] = chatId
    }

    suspend fun saveSidebarTab(tab: SidebarTab) = safeEdit {
        it[keySidebarTab] = tab.name
    }

    suspend fun saveSidebarOpen(open: Boolean) = safeEdit {
        it[keySidebarOpen] = open
    }

    suspend fun saveUserMemory(memory: UserMemory) = safeEdit {
        if (memory.name.isNullOrBlank()) it.remove(keyUserName)
        else it[keyUserName] = memory.name
        if (memory.preferredLanguage.isNullOrBlank()) it.remove(keyUserPrefLang)
        else it[keyUserPrefLang] = memory.preferredLanguage
    }

    suspend fun tryConsumeRateLimitSlot(): Boolean = try {
        val now = System.currentTimeMillis()
        var allowed = true
        context.settingsDataStore.edit { prefs ->
            val existing = prefs[keyRateTimestamps]
                ?.split(",")
                ?.mapNotNull { it.toLongOrNull() }
                ?.filter { now - it < RATE_LIMIT_WINDOW_MS }
                ?: emptyList()
            if (existing.size >= RATE_LIMIT_MAX_SENDS) {
                allowed = false
                prefs[keyRateTimestamps] = existing.joinToString(",")
            } else {
                prefs[keyRateTimestamps] = (existing + now).joinToString(",")
            }
        }
        allowed
    } catch (e: Exception) {
        Log.w(TAG, "Rate limit check failed open", e)
        true
    }

    suspend fun loadSnapshot(): LocalDatabaseSnapshot = withContext(Dispatchers.IO) {
        try {
            val file = dbFile
            if (!file.exists()) return@withContext LocalDatabaseSnapshot()
            val raw = file.readText()
            if (raw.isBlank()) return@withContext LocalDatabaseSnapshot()
            val parsed = snapshotAdapter.fromJson(raw) ?: LocalDatabaseSnapshot()
            parsed.copy(favorites = parsed.favorites.take(MAX_FAVORITES))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read local DB snapshot, returning empty state", e)
            LocalDatabaseSnapshot()
        }
    }

    suspend fun saveSnapshot(snapshot: LocalDatabaseSnapshot) = withContext(Dispatchers.IO) {
        try {
            val bounded = snapshot.copy(
                favorites = snapshot.favorites.take(MAX_FAVORITES),
                localImageHistory = snapshot.localImageHistory.take(120)
            )
            val json = snapshotAdapter.toJson(bounded)
            val tmpFile = File(context.filesDir, "$DATA_FILE_NAME.tmp")
            tmpFile.writeText(json)
            if (dbFile.exists()) {
                tmpFile.copyTo(dbFile, overwrite = true)
                tmpFile.delete()
            } else {
                if (!tmpFile.renameTo(dbFile)) {
                    tmpFile.copyTo(dbFile, overwrite = true)
                    tmpFile.delete()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist local DB snapshot", e)
        }
    }

    private suspend fun safeEdit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        try {
            context.settingsDataStore.edit(block)
        } catch (e: Exception) {
            Log.w(TAG, "DataStore edit failed safely", e)
        }
    }
}
