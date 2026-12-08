package com.personal.expensetracker.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.appearanceStore by preferencesDataStore(name = "appearance")

class AppearancePreferences(context: Context) {
    private val store = context.applicationContext.appearanceStore
    private val darkKey = booleanPreferencesKey("dark_theme")

    val darkTheme = store.data.map { preferences -> preferences[darkKey] ?: true }

    suspend fun setDarkTheme(dark: Boolean) {
        store.edit { preferences -> preferences[darkKey] = dark }
    }
}
