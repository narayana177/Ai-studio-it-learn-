package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "it_learn_prefs")

data class StudentPreferences(
    val hasSeenIntro: Boolean = false,
    val selectedBranchCode: String? = null,
    val selectedCurriculumCode: String? = null,
    val selectedSemester: Int = 3,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val recentSearches: List<String> = emptyList(),
    val supabaseUrl: String = DEFAULT_SUPABASE_URL,
    val supabaseAnonKey: String = "",
) {
    companion object {
        const val DEFAULT_SUPABASE_URL = "https://ilbwuumtfcykzuywfdpj.supabase.co"
    }
}

class PreferencesManager(private val context: Context) {

    private object Keys {
        val HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")
        val BRANCH_CODE = stringPreferencesKey("selected_branch_code")
        val CURRICULUM_CODE = stringPreferencesKey("selected_curriculum_code")
        val SEMESTER = intPreferencesKey("selected_semester")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_delimited")
        val SUPABASE_URL = stringPreferencesKey("supabase_url")
        val SUPABASE_ANON_KEY = stringPreferencesKey("supabase_anon_key")
        val LEGACY_AI_GATEWAY_URL = stringPreferencesKey("ai_gateway_url")
    }

    val preferences: Flow<StudentPreferences> = context.dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        val themeMode = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.SYSTEM
        val recentRaw = prefs[Keys.RECENT_SEARCHES].orEmpty()
        val recents = if (recentRaw.isBlank()) emptyList() else recentRaw.split("||").filter { it.isNotBlank() }

        StudentPreferences(
            hasSeenIntro = prefs[Keys.HAS_SEEN_INTRO] ?: false,
            selectedBranchCode = prefs[Keys.BRANCH_CODE],
            selectedCurriculumCode = prefs[Keys.CURRICULUM_CODE],
            selectedSemester = prefs[Keys.SEMESTER] ?: 3,
            themeMode = themeMode,
            recentSearches = recents,
            supabaseUrl = prefs[Keys.SUPABASE_URL]?.takeIf { it.isNotBlank() }
                ?: StudentPreferences.DEFAULT_SUPABASE_URL,
            supabaseAnonKey = prefs[Keys.SUPABASE_ANON_KEY].orEmpty(),
        )
    }

    suspend fun markIntroSeen() {
        context.dataStore.edit { it[Keys.HAS_SEEN_INTRO] = true }
    }

    suspend fun saveBranch(branchCode: String) {
        context.dataStore.edit { it[Keys.BRANCH_CODE] = branchCode }
    }

    suspend fun saveCurriculum(curriculumCode: String) {
        context.dataStore.edit { it[Keys.CURRICULUM_CODE] = curriculumCode }
    }

    suspend fun saveSemester(semester: Int) {
        context.dataStore.edit { it[Keys.SEMESTER] = semester.coerceIn(1, 6) }
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES].orEmpty()
                .split("||")
                .filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
            val updated = (listOf(trimmed) + current).take(10)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("||")
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun saveBackendConfig(supabaseUrl: String, supabaseAnonKey: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SUPABASE_URL] = supabaseUrl.trim().ifBlank { StudentPreferences.DEFAULT_SUPABASE_URL }
            prefs[Keys.SUPABASE_ANON_KEY] = supabaseAnonKey.trim()
            prefs.remove(Keys.LEGACY_AI_GATEWAY_URL)
        }
    }
}
