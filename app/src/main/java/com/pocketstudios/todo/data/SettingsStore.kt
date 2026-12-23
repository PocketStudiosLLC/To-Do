package com.pocketstudios.todo.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pocketstudios.todo.ui.theme.ThemeColor
import com.pocketstudios.todo.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val themeColor: ThemeColor = ThemeColor.LAVENDER,
    val defaultDelivery: Delivery = Delivery.AUTO,
    val signature: String = "",
    val completedExpanded: Boolean = false,
    val sortByDue: Boolean = false,
    val lastListId: Long? = null,
    val summaryEnabled: Boolean = false,
    val summaryMinute: Int = 7 * 60,
    val notesGrid: Boolean = false,
    /** Show the phone's wallpaper behind the app (as in Gym). On by default. */
    val wallpaper: Boolean = true,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private object K {
        val themeMode = stringPreferencesKey("themeMode")
        val themeColor = stringPreferencesKey("themeColor")
        val delivery = stringPreferencesKey("defaultDelivery")
        val signature = stringPreferencesKey("signature")
        val completedExpanded = booleanPreferencesKey("completedExpanded")
        val sortByDue = booleanPreferencesKey("sortByDue")
        val lastListId = longPreferencesKey("lastListId")
        val summaryEnabled = booleanPreferencesKey("summaryEnabled")
        val summaryMinute = intPreferencesKey("summaryMinute")
        val notesGrid = booleanPreferencesKey("notesGrid")
        // New key (was "wallpaper", default off) so existing installs pick up the new default once.
        val wallpaper = booleanPreferencesKey("wallpaper_default_on")
    }

    private inline fun <reified E : Enum<E>> parse(value: String?, default: E): E =
        value?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            themeMode = parse(p[K.themeMode], d.themeMode),
            themeColor = parse(p[K.themeColor], d.themeColor),
            defaultDelivery = parse(p[K.delivery], d.defaultDelivery),
            signature = p[K.signature] ?: d.signature,
            completedExpanded = p[K.completedExpanded] ?: d.completedExpanded,
            sortByDue = p[K.sortByDue] ?: d.sortByDue,
            lastListId = p[K.lastListId]?.takeIf { it > 0 },
            summaryEnabled = p[K.summaryEnabled] ?: d.summaryEnabled,
            summaryMinute = p[K.summaryMinute] ?: d.summaryMinute,
            notesGrid = p[K.notesGrid] ?: d.notesGrid,
            wallpaper = p[K.wallpaper] ?: d.wallpaper,
        )
    }

    suspend fun current(): AppSettings = flow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        var result = AppSettings()
        context.dataStore.edit { p ->
            val s = transform(current())
            result = s
            p[K.themeMode] = s.themeMode.name
            p[K.themeColor] = s.themeColor.name
            p[K.delivery] = s.defaultDelivery.name
            p[K.signature] = s.signature
            p[K.completedExpanded] = s.completedExpanded
            p[K.sortByDue] = s.sortByDue
            p[K.lastListId] = s.lastListId ?: -1L
            p[K.summaryEnabled] = s.summaryEnabled
            p[K.summaryMinute] = s.summaryMinute
            p[K.notesGrid] = s.notesGrid
            p[K.wallpaper] = s.wallpaper
        }
        return result
    }
}
