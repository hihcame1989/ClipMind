package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiVideoAnalysis
import com.example.data.AppLanguage
import com.example.data.ClipMindAiRepository
import com.example.data.ClipMindRepository
import com.example.data.GeneratedClip
import com.example.data.PaymentMethodType
import com.example.data.PaymentRecord
import com.example.data.PreferencesRepository
import com.example.data.UiState
import android.net.Uri
import com.example.data.UserProfile
import com.example.data.VideoProject
import com.example.media.LocalVideoInfo
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Holds app-wide preferences (language, dark mode) and public unauthenticated Demo state.
 */
class AppStateViewModel(
    private val prefsRepo: PreferencesRepository,
    private val aiRepo: ClipMindAiRepository
) : ViewModel() {

    val language: StateFlow<AppLanguage> = prefsRepo.languageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AppLanguage.AR
        )

    val darkMode: StateFlow<Boolean> = prefsRepo.darkModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = true
        )

    private val _demoState = MutableStateFlow<UiState<AiVideoAnalysis>>(UiState.Idle)
    val demoState: StateFlow<UiState<AiVideoAnalysis>> = _demoState.asStateFlow()

    private val _demoLocalVideo = MutableStateFlow<LocalVideoInfo?>(null)
    val demoLocalVideo: StateFlow<LocalVideoInfo?> = _demoLocalVideo.asStateFlow()

    fun setDemoLocalVideo(info: LocalVideoInfo?) {
        _demoLocalVideo.value = info
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.setLanguage(lang)
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            prefsRepo.setDarkMode(!darkMode.value)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDarkMode(enabled)
        }
    }

    fun runDemoAnalysis(sourceUrl: String, topicHint: String, lang: AppLanguage) {
        val localVideo = _demoLocalVideo.value
        viewModelScope.launch {
            _demoState.value = UiState.Loading
            val result = aiRepo.analyzeVideoForClips(
                sourceUrl = sourceUrl.trim().ifBlank { localVideo?.displayName.orEmpty() },
                topicHint = topicHint.trim().ifBlank { localVideo?.displayName.orEmpty() },
                clipCount = 3,
                targetDurationSec = if (localVideo != null) {
                    (localVideo.durationSec / 3L).coerceIn(5L, 45L).toInt()
                } else {
                    45
                },
                language = lang,
                sourceDurationSec = localVideo?.durationSec,
                sourceFileName = localVideo?.displayName
            )
            result.fold(
                onSuccess = { analysis -> _demoState.value = UiState.Success(analysis) },
                onFailure = { err ->
                    _demoState.value = UiState.Error(
                        err.localizedMessage ?: "Failed to analyze video URL."
                    )
                }
            )
        }
    }

    fun resetDemo() {
        _demoState.value = UiState.Idle
    }
}

/**
 * Auth-scoped ViewModel keyed strictly by authenticated Firebase UID.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UserSessionViewModel(
    private val uid: String,
    private val repo: ClipMindRepository,
    private val aiRepo: ClipMindAiRepository
) : ViewModel() {

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _workspaceActionState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val workspaceActionState: StateFlow<UiState<String>> = _workspaceActionState.asStateFlow()

    private val _settingsActionState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val settingsActionState: StateFlow<UiState<String>> = _settingsActionState.asStateFlow()

    private val _paymentActionState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val paymentActionState: StateFlow<UiState<String>> = _paymentActionState.asStateFlow()

    // In-memory map associating project IDs with the user's picked real local video Uri
    private val _projectSourceUris = MutableStateFlow<Map<String, Uri>>(emptyMap())
    val projectSourceUris: StateFlow<Map<String, Uri>> = _projectSourceUris.asStateFlow()

    fun attachSourceVideoToProject(projectId: String, uri: Uri) {
        _projectSourceUris.value = _projectSourceUris.value + (projectId to uri)
    }

    // Cursor-based pagination state for projects older than the realtime head page
    private val _olderProjects = MutableStateFlow<List<VideoProject>>(emptyList())
    private val _olderCursor = MutableStateFlow<DocumentSnapshot?>(null)
    private val _headCursor = MutableStateFlow<DocumentSnapshot?>(null)
    private val _headHasMore = MutableStateFlow(false)
    private val _olderHasMore = MutableStateFlow(false)
    private val _hasLoadedOlderPage = MutableStateFlow(false)

    private val _isLoadingMoreProjects = MutableStateFlow(false)
    val isLoadingMoreProjects: StateFlow<Boolean> = _isLoadingMoreProjects.asStateFlow()

    val hasMoreProjects: StateFlow<Boolean> = combine(
        _hasLoadedOlderPage,
        _headHasMore,
        _olderHasMore
    ) { loadedOlder, headMore, olderMore ->
        if (loadedOlder) olderMore else headMore
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = false
    )

    val profileState: StateFlow<UiState<UserProfile?>> = repo.observeProfile(uid)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Failed to observe user profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val projectsHeadFlow = repo.observeProjectsHead(uid)
        .onEach { page ->
            _headCursor.value = page.lastSnapshot
            _headHasMore.value = page.hasMore
        }
        .map<_, UiState<List<VideoProject>>> { UiState.Success(it.projects) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Failed to load projects"))
        }

    val projectsState: StateFlow<UiState<List<VideoProject>>> = combine(
        projectsHeadFlow,
        _olderProjects
    ) { headState, older ->
        when (headState) {
            is UiState.Success -> {
                if (older.isEmpty()) {
                    headState
                } else {
                    val seen = HashSet<String>(headState.data.size + older.size)
                    val merged = ArrayList<VideoProject>(headState.data.size + older.size)
                    headState.data.forEach { if (seen.add(it.id)) merged.add(it) }
                    older.forEach { if (seen.add(it.id)) merged.add(it) }
                    UiState.Success(merged)
                }
            }
            else -> headState
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> = repo.observePayments(uid)
        .map<List<PaymentRecord>, UiState<List<PaymentRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Failed to load payments"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val selectedClipsState: StateFlow<UiState<List<GeneratedClip>>> = _selectedProjectId
        .flatMapLatest { projId ->
            if (projId.isNullOrBlank()) {
                flowOf(UiState.Idle)
            } else {
                repo.observeClips(uid, projId)
                    .map<List<GeneratedClip>, UiState<List<GeneratedClip>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        emit(UiState.Error(root.message ?: "Failed to load clips"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Idle
        )

    fun bootstrapProfile(defaultLanguage: AppLanguage, defaultDarkMode: Boolean) {
        viewModelScope.launch {
            repo.ensureUserProfile(defaultLanguage, defaultDarkMode)
        }
    }

    fun selectProject(projectId: String?) {
        _selectedProjectId.value = projectId
    }

    fun loadMoreProjects() {
        if (_isLoadingMoreProjects.value) return
        val cursor = if (_hasLoadedOlderPage.value) _olderCursor.value else _headCursor.value
        val canLoad = if (_hasLoadedOlderPage.value) _olderHasMore.value else _headHasMore.value
        if (!canLoad || cursor == null) return

        viewModelScope.launch {
            _isLoadingMoreProjects.value = true
            val res = repo.fetchProjectsPageAfter(uid, cursor)
            res.onSuccess { page ->
                _hasLoadedOlderPage.value = true
                _olderCursor.value = page.lastSnapshot
                _olderHasMore.value = page.hasMore
                val existingIds = _olderProjects.value.mapTo(HashSet()) { it.id }
                val newItems = page.projects.filter { existingIds.add(it.id) }
                _olderProjects.value = _olderProjects.value + newItems
            }
            _isLoadingMoreProjects.value = false
        }
    }

    fun createProjectFromWorkspace(
        sourceUrl: String,
        topicHint: String,
        clipCount: Int,
        targetDurationSec: Int,
        language: AppLanguage,
        localVideoInfo: LocalVideoInfo? = null
    ) {
        viewModelScope.launch {
            _workspaceActionState.value = UiState.Loading
            val effectiveUrl = sourceUrl.trim().ifBlank {
                localVideoInfo?.let { "local://video/${it.displayName.take(120)}" }.orEmpty()
            }
            val effectiveHint = topicHint.trim().ifBlank {
                localVideoInfo?.displayName.orEmpty()
            }
            val analysisResult = aiRepo.analyzeVideoForClips(
                sourceUrl = effectiveUrl,
                topicHint = effectiveHint,
                clipCount = clipCount,
                targetDurationSec = targetDurationSec,
                language = language,
                sourceDurationSec = localVideoInfo?.durationSec,
                sourceFileName = localVideoInfo?.displayName
            )
            analysisResult.fold(
                onSuccess = { analysis ->
                    val saveResult = repo.createProjectWithClips(
                        sourceUrl = effectiveUrl,
                        analysis = analysis,
                        clipCount = clipCount,
                        targetDurationSec = targetDurationSec,
                        language = language
                    )
                    saveResult.fold(
                        onSuccess = { projectId ->
                            if (localVideoInfo != null) {
                                _projectSourceUris.value =
                                    _projectSourceUris.value + (projectId to localVideoInfo.uri)
                            }
                            _selectedProjectId.value = projectId
                            _workspaceActionState.value = UiState.Success(projectId)
                        },
                        onFailure = { err ->
                            _workspaceActionState.value = UiState.Error(
                                err.message ?: "Failed to save project."
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _workspaceActionState.value = UiState.Error(
                        err.localizedMessage ?: "AI analysis failed."
                    )
                }
            )
        }
    }

    fun clearWorkspaceAction() {
        _workspaceActionState.value = UiState.Idle
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val res = repo.deleteProject(projectId)
            if (res.isSuccess) {
                _olderProjects.value = _olderProjects.value.filterNot { it.id == projectId }
                if (_selectedProjectId.value == projectId) {
                    _selectedProjectId.value = null
                }
            }
        }
    }

    fun saveSettings(
        displayName: String,
        language: AppLanguage,
        darkModeEnabled: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _settingsActionState.value = UiState.Loading
            val res = repo.updateProfilePreferences(displayName, language, darkModeEnabled)
            res.fold(
                onSuccess = {
                    _settingsActionState.value = UiState.Success("OK")
                    onDone()
                },
                onFailure = { err ->
                    _settingsActionState.value = UiState.Error(
                        err.localizedMessage ?: "Failed to update profile."
                    )
                }
            )
        }
    }

    fun clearSettingsAction() {
        _settingsActionState.value = UiState.Idle
    }

    fun initiateChargilyCheckout(
        method: PaymentMethodType,
        referenceCode: String
    ) {
        viewModelScope.launch {
            _paymentActionState.value = UiState.Loading
            val res = repo.recordChargilyCheckoutIntent(
                method = method,
                referenceCode = referenceCode
            )
            res.fold(
                onSuccess = { paymentId ->
                    _paymentActionState.value = UiState.Success(paymentId)
                },
                onFailure = { err ->
                    _paymentActionState.value = UiState.Error(
                        err.localizedMessage ?: "Failed to create checkout intent."
                    )
                }
            )
        }
    }

    fun submitBaridiMobProof(
        referenceCode: String,
        transactionReference: String,
        receiptNote: String
    ) {
        viewModelScope.launch {
            _paymentActionState.value = UiState.Loading
            val res = repo.submitBaridiMobPayment(
                referenceCode = referenceCode,
                transactionReference = transactionReference,
                receiptNote = receiptNote
            )
            res.fold(
                onSuccess = { paymentId ->
                    _paymentActionState.value = UiState.Success(paymentId)
                },
                onFailure = { err ->
                    _paymentActionState.value = UiState.Error(
                        err.localizedMessage ?: "Failed to submit BaridiMob transfer proof."
                    )
                }
            )
        }
    }

    fun clearPaymentAction() {
        _paymentActionState.value = UiState.Idle
    }
}
