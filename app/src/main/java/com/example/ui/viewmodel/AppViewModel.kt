package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.example.GetRustyNowApp
import com.example.data.local.BookProgressEntity
import com.example.data.local.CachedVideoEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.local.LocalVideoEntity
import com.example.data.local.RustlingsProgressEntity
import com.example.data.local.UserPrefs
import com.example.data.local.VideoPlaybackEntity
import com.example.data.model.CondensedModule
import com.example.data.model.CourseCatalog
import com.example.data.model.FullModule
import com.example.data.model.RustlingsModule
import com.example.data.model.StreakSummary
import com.example.data.network.BatteryState
import com.example.data.repository.LearningRepository
import com.example.data.repository.OfflinePackProgress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogState(
    val loading: Boolean = true,
    val course: CourseCatalog = CourseCatalog(emptyList(), emptyList()),
    val condensedBook: List<CondensedModule> = emptyList(),
    val fullBook: List<FullModule> = emptyList(),
    val rustlings: List<RustlingsModule> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    val repository: LearningRepository,
) : BaseViewModel<CatalogState>(CatalogState()) {

    constructor(application: Application) : this((application as GetRustyNowApp).repository)

    val catalog: StateFlow<CatalogState> = uiState

    val deviceOnline: StateFlow<Boolean> = repository.isDeviceOnline

    val isOnline: StateFlow<Boolean> = repository.effectiveIsOnline
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.isDeviceOnline.value)

    val batteryState: StateFlow<BatteryState> = repository.batteryState

    val isSyncPausedForBattery: StateFlow<Boolean> = repository.isSyncPausedForBattery
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val userPrefs: StateFlow<UserPrefs> = repository.userPrefs
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPrefs())

    val onboardingCompleted: StateFlow<Boolean?> = repository.userPrefs
        .map<UserPrefs, Boolean?> { it.hasCompletedOnboarding }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val lessonProgress: StateFlow<Map<Int, LessonProgressEntity>> = repository.lessonProgressMap
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val readBookSlugs: StateFlow<Set<String>> = repository.readBookSlugs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val bookProgressList: StateFlow<List<BookProgressEntity>> = repository.bookProgressList
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val doneRustlingsSlugs: StateFlow<Set<String>> = repository.doneRustlingsSlugs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val rustlingsProgressList: StateFlow<List<RustlingsProgressEntity>> = repository.rustlingsProgressList
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val localVideos: StateFlow<Map<Int, LocalVideoEntity>> = repository.localVideosMap
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val cachedVideos: StateFlow<Map<Int, CachedVideoEntity>> = repository.cachedVideosMap
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _offlineSearchQuery = MutableStateFlow("")
    val offlineSearchQuery: StateFlow<String> = _offlineSearchQuery.asStateFlow()

    val filteredCachedVideos: StateFlow<List<CachedVideoEntity>> = _offlineSearchQuery
        .flatMapLatest { query -> repository.searchCachedVideos(query.trim()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val videoPlaybackMap: StateFlow<Map<Int, VideoPlaybackEntity>> = repository.videoPlaybackMap
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val cachedSnippetCount: StateFlow<Int> = repository.cachedSnippetCount
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val downloadWorkInfos: StateFlow<List<WorkInfo>> = repository.downloadWorkInfos
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val metadataRefreshWorkInfos: StateFlow<List<WorkInfo>> = repository.metadataRefreshWorkInfos
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val streakSummary: StateFlow<StreakSummary> = repository.streakSummary
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            StreakSummary(0, 0, false, 0, emptyList(), emptyList()),
        )

    private val _offlinePackProgress = MutableStateFlow(OfflinePackProgress())
    val offlinePackProgress: StateFlow<OfflinePackProgress> = _offlinePackProgress.asStateFlow()

    init {
        viewModelScope.launch {
            val course = repository.getCourseCatalog()
            val condensed = repository.getCondensedBook()
            val full = repository.getFullBook()
            val rustlings = repository.getRustlingsManifest()
            updateState {
                CatalogState(
                    loading = false,
                    course = course,
                    condensedBook = condensed,
                    fullBook = full,
                    rustlings = rustlings,
                )
            }
        }
        viewModelScope.launch {
            repository.isSyncPausedForBattery
                .distinctUntilChanged()
                .collect { paused ->
                    if (paused) {
                        repository.cancelAllOfflineDownloads()
                    }
                }
        }
    }

    fun setOfflineSearchQuery(query: String) {
        _offlineSearchQuery.value = query
    }

    fun saveVideoPlaybackProgress(
        position: Int,
        positionMs: Long,
        durationMs: Long,
        completed: Boolean = false,
    ) {
        viewModelScope.launch {
            repository.saveVideoPlaybackProgress(position, positionMs, durationMs, completed)
        }
    }

    fun refreshOfflineVideoMetadata() {
        viewModelScope.launch {
            repository.enqueueMetadataRefresh()
        }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch {
            repository.setOnboardingCompleted(completed)
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            repository.setDarkMode(!userPrefs.value.isDarkMode)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDarkMode(enabled)
        }
    }

    fun setOfflineOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setOfflineOnlyMode(enabled)
        }
    }

    fun setBatterySaverEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBatterySaverEnabled(enabled)
        }
    }

    fun setSyncOnWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSyncOnWifiOnly(enabled)
        }
    }

    fun setBookEdition(edition: String) {
        viewModelScope.launch {
            repository.setBookEdition(edition)
        }
    }

    fun setPlaygroundChannel(channel: String) {
        viewModelScope.launch {
            repository.setPlaygroundChannel(channel)
        }
    }

    fun setPlaygroundMode(mode: String) {
        viewModelScope.launch {
            repository.setPlaygroundMode(mode)
        }
    }

    fun setPlaygroundEdition(edition: String) {
        viewModelScope.launch {
            repository.setPlaygroundEdition(edition)
        }
    }

    fun enqueueLessonDownload(position: Int, directVideoUrl: String? = null) {
        viewModelScope.launch {
            repository.enqueueLessonOfflineDownload(position, directVideoUrl)
        }
    }

    fun enqueueBatchOfflineSync() {
        viewModelScope.launch {
            repository.enqueueBatchOfflineDownload()
        }
    }

    fun cancelOfflineDownloads() {
        repository.cancelAllOfflineDownloads()
    }

    fun deleteCachedVideo(position: Int) {
        viewModelScope.launch {
            repository.deleteCachedVideo(position)
        }
    }

    fun clearAllCachedVideos() {
        viewModelScope.launch {
            repository.clearAllCachedVideos()
        }
    }

    fun downloadOfflinePack() {
        if (_offlinePackProgress.value.running) return
        viewModelScope.launch {
            _offlinePackProgress.value = OfflinePackProgress(
                running = true,
                completed = 0,
                total = 1,
                message = "Preparing offline pack...",
            )
            val result = repository.downloadOfflineStudyPack { progress ->
                _offlinePackProgress.value = progress
            }
            _offlinePackProgress.value = result
        }
    }

    fun clearCachedSnippets() {
        viewModelScope.launch {
            repository.clearCachedSnippets()
            _offlinePackProgress.value = OfflinePackProgress(message = "Offline snippet cache cleared")
        }
    }

    fun removeLocalVideo(position: Int) {
        viewModelScope.launch {
            repository.removeLocalVideo(position)
        }
    }

    fun resetAllProgress() {
        viewModelScope.launch {
            repository.resetAllProgress()
        }
    }

    companion object {
        fun provideFactory(repository: LearningRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(AppViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return AppViewModel(repository) as T
                }
            }
    }
}
