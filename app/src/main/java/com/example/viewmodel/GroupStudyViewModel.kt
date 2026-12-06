package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Announcement
import com.example.data.model.BlockedUser
import com.example.data.model.StudyMessage
import com.example.data.model.StudyMessageType
import com.example.data.model.StudyRoom
import com.example.data.repository.GroupStudyRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FirestoreUiState<out T> {
    data object Loading : FirestoreUiState<Nothing>
    data class Success<T>(val data: T) : FirestoreUiState<T>
    data class Error(val message: String) : FirestoreUiState<Nothing>
}

class GroupStudyViewModel(
    private val repository: GroupStudyRepository,
    private val currentUserId: String,
) : ViewModel() {

    companion object {
        private const val TAG = "GroupStudyVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    private val _selectedRoomId = MutableStateFlow<String?>(null)
    val selectedRoomId: StateFlow<String?> = _selectedRoomId.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    private val _isAdminVerified = MutableStateFlow(false)
    val isAdminVerified: StateFlow<Boolean> = _isAdminVerified.asStateFlow()

    init {
        viewModelScope.launch {
            repository.verifyServerAdminStatus().onSuccess { verified ->
                _isAdminVerified.value = verified
            }
        }
    }

    val roomsState: StateFlow<FirestoreUiState<List<StudyRoom>>> = repository.observeActiveRooms()
        .map<List<StudyRoom>, FirestoreUiState<List<StudyRoom>>> { FirestoreUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing study rooms", root)
            emit(FirestoreUiState.Error(root.localizedMessage ?: "Failed to load study rooms"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FirestoreUiState.Loading)

    val blockedUsersState: StateFlow<FirestoreUiState<List<BlockedUser>>> = repository.observeBlockedUsers(currentUserId)
        .map<List<BlockedUser>, FirestoreUiState<List<BlockedUser>>> { FirestoreUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(FirestoreUiState.Error((fsErr ?: error).localizedMessage ?: "Failed to load blocked users"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FirestoreUiState.Loading)

    val announcementsState: StateFlow<FirestoreUiState<List<Announcement>>> = repository.observePublishedAnnouncements()
        .map<List<Announcement>, FirestoreUiState<List<Announcement>>> { FirestoreUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(FirestoreUiState.Error((fsErr ?: error).localizedMessage ?: "Failed to load announcements"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FirestoreUiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRoomMessagesState: StateFlow<FirestoreUiState<List<StudyMessage>>> = _selectedRoomId
        .flatMapLatest { roomId ->
            if (roomId == null) {
                flowOf(FirestoreUiState.Success(emptyList()))
            } else {
                repository.observeRoomMessages(roomId)
                    .map<List<StudyMessage>, FirestoreUiState<List<StudyMessage>>> { FirestoreUiState.Success(it) }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(FirestoreUiState.Error((fsErr ?: error).localizedMessage ?: "Failed to observe messages"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FirestoreUiState.Loading)

    fun selectRoom(roomId: String?) {
        _selectedRoomId.value = roomId
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    fun createRoom(
        title: String,
        branchCode: String,
        curriculumCode: String,
        semester: Int,
        subjectCode: String,
        description: String,
    ) {
        viewModelScope.launch {
            repository.createRoom(title, branchCode, curriculumCode, semester, subjectCode, description)
                .onSuccess { newId ->
                    _selectedRoomId.value = newId
                    _actionBanner.value = "Study room created."
                }
                .onFailure { e ->
                    _actionBanner.value = e.localizedMessage ?: "Could not create room."
                }
        }
    }

    fun sendMessage(roomId: String, branchCode: String, type: StudyMessageType, body: String) {
        viewModelScope.launch {
            repository.sendMessage(roomId, branchCode, type, body)
                .onFailure { e ->
                    _actionBanner.value = e.localizedMessage ?: "Could not send message."
                }
        }
    }

    fun reportMessage(roomId: String, messageId: String, targetUserId: String, reason: String) {
        viewModelScope.launch {
            repository.reportMessage(roomId, messageId, targetUserId, reason)
                .onSuccess { _actionBanner.value = "Message reported & hidden for review." }
                .onFailure { e -> _actionBanner.value = e.localizedMessage ?: "Failed to report message." }
        }
    }

    fun blockUser(targetUserId: String) {
        viewModelScope.launch {
            repository.blockUser(targetUserId)
                .onSuccess { _actionBanner.value = "User blocked. Their messages are now hidden." }
                .onFailure { e -> _actionBanner.value = e.localizedMessage ?: "Failed to block user." }
        }
    }

    fun unblockUser(targetUserId: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUserId)
                .onSuccess { _actionBanner.value = "User unblocked." }
                .onFailure { e -> _actionBanner.value = e.localizedMessage ?: "Failed to unblock user." }
        }
    }

    fun publishAnnouncement(title: String, body: String, branchCode: String, curriculumCode: String) {
        viewModelScope.launch {
            repository.publishAnnouncement(title, body, branchCode, curriculumCode, true)
                .onSuccess { _actionBanner.value = "Official announcement published." }
                .onFailure { e -> _actionBanner.value = e.localizedMessage ?: "Admin authorization required." }
        }
    }
}
