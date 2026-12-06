package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DownloadedMaterialEntity
import com.example.data.local.NotificationItemEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.SearchIndexChunkEntity
import com.example.data.local.StudentPreferences
import com.example.data.model.AcademicSubject
import com.example.data.model.AcademicUnit
import com.example.data.model.ContentType
import com.example.data.model.DiplomaBranch
import com.example.data.model.LearningMaterial
import com.example.data.repository.AcademicRepository
import com.example.data.repository.CloudSyncState
import com.example.data.search.GlobalSearchEngine
import com.example.data.search.SearchFilters
import com.example.data.search.SearchHit
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel @JvmOverloads constructor(
    application: Application,
) : AndroidViewModel(application) {

    val preferencesManager = PreferencesManager(application)
    val academicRepository = AcademicRepository(application)

    private val _isPreferencesLoaded = MutableStateFlow(false)
    val isPreferencesLoaded: StateFlow<Boolean> = _isPreferencesLoaded.asStateFlow()

    val preferences: StateFlow<StudentPreferences> = preferencesManager.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudentPreferences())

    val branches: StateFlow<List<DiplomaBranch>> = academicRepository.branches
    val allSubjects: StateFlow<List<AcademicSubject>> = academicRepository.allSubjects
    val allUnits: StateFlow<List<AcademicUnit>> = academicRepository.allUnits
    val cloudMaterials: StateFlow<List<LearningMaterial>> = academicRepository.cloudMaterials
    val syncState: StateFlow<CloudSyncState> = academicRepository.syncState

    val downloads: StateFlow<List<DownloadedMaterialEntity>> = academicRepository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<NotificationItemEntity>> = academicRepository.notifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val searchChunks: StateFlow<List<SearchIndexChunkEntity>> = academicRepository.searchChunks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilters = MutableStateFlow(SearchFilters())
    val searchFilters: StateFlow<SearchFilters> = _searchFilters.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    @OptIn(FlowPreview::class)
    val searchResults: StateFlow<List<SearchHit>> = combine(
        _searchQuery.debounce(120),
        _searchFilters,
        allSubjects,
        searchChunks,
    ) { query, filters, subjects, chunks ->
        GlobalSearchEngine.search(
            rawQuery = query,
            subjects = subjects,
            chunks = chunks,
            filters = filters,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            preferencesManager.preferences.collect {
                _isPreferencesLoaded.value = true
            }
        }
        refreshFromCloud()
    }

    fun refreshFromCloud() {
        viewModelScope.launch {
            academicRepository.syncFromSupabase()
        }
    }

    fun markIntroSeen() {
        viewModelScope.launch { preferencesManager.markIntroSeen() }
    }

    fun selectBranch(code: String) {
        viewModelScope.launch { preferencesManager.saveBranch(code) }
    }

    fun selectCurriculum(code: String) {
        viewModelScope.launch { preferencesManager.saveCurriculum(code) }
    }

    fun selectSemester(semester: Int) {
        viewModelScope.launch { preferencesManager.saveSemester(semester) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.saveThemeMode(mode) }
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun commitSearchQuery(q: String) {
        _searchQuery.value = q
        viewModelScope.launch { preferencesManager.addRecentSearch(q) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferencesManager.clearRecentSearches() }
    }

    fun updateSearchFilters(filters: SearchFilters) {
        _searchFilters.value = filters
    }

    fun saveBackendConfig(supabaseUrl: String, supabaseAnonKey: String) {
        viewModelScope.launch {
            preferencesManager.saveBackendConfig(supabaseUrl, supabaseAnonKey)
            academicRepository.syncFromSupabase()
            _statusMessage.value = "Backend configuration saved."
        }
    }

    fun downloadMaterial(material: LearningMaterial) {
        viewModelScope.launch {
            academicRepository.downloadMaterial(material)
                .onSuccess { _statusMessage.value = "Downloaded ${material.title} for offline reading." }
                .onFailure { e -> _statusMessage.value = e.localizedMessage ?: "Download failed." }
        }
    }

    fun importLocalPdf(
        uri: Uri,
        subjectCode: String,
        branchCode: String,
        curriculumCode: String,
        semester: Int,
        contentType: ContentType,
    ) {
        viewModelScope.launch {
            academicRepository.importLocalPdf(uri, subjectCode, branchCode, curriculumCode, semester, contentType)
                .onSuccess { entity ->
                    _statusMessage.value = "Imported '${entity.title}' (${entity.pageCount} pages) into offline library."
                }
                .onFailure { e ->
                    _statusMessage.value = e.localizedMessage ?: "Failed to import PDF."
                }
        }
    }

    fun deleteDownload(contentId: String) {
        viewModelScope.launch {
            academicRepository.deleteDownload(contentId)
            _statusMessage.value = "Removed offline file."
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { academicRepository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { academicRepository.markAllNotificationsRead() }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
