package com.group10.vocabulary.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.group10.vocabulary.BuildConfig
import com.group10.vocabulary.dictionary.SearchDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.vocabularyPreferences by preferencesDataStore(name = "vocabulary")
private val SEARCH_DIRECTION = stringPreferencesKey("dictionary_search_direction")
private val DEMO_DAY_OFFSET = intPreferencesKey("demo_day_offset")

class UserPreferencesStore internal constructor(private val preferences: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.vocabularyPreferences)

    val searchDirection: Flow<SearchDirection> = preferences.data.map { values ->
        SearchDirection.entries.find { it.name == values[SEARCH_DIRECTION] } ?: SearchDirection.EN_TO_VI
    }.distinctUntilChanged()

    suspend fun setSearchDirection(direction: SearchDirection) {
        preferences.edit { it[SEARCH_DIRECTION] = direction.name }
    }

    val debugDayOffset: Flow<Int> = preferences.data.map { values ->
        if (BuildConfig.DEBUG) values[DEMO_DAY_OFFSET] ?: 0 else 0
    }.distinctUntilChanged()

    suspend fun setDebugDayOffset(days: Int) {
        check(BuildConfig.DEBUG) { "Demo clock is only available in Debug builds" }
        require(days >= 0) { "Demo clock offset cannot be negative" }
        preferences.edit { it[DEMO_DAY_OFFSET] = days }
    }
}
