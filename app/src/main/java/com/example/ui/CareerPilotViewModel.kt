package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CareerRepository
import com.example.data.ai.AiEngineResponse
import com.example.data.ai.InterviewEvaluationResult
import com.example.data.ai.JobSearchStrategyResult
import com.example.data.ai.TailoredResumeResult
import com.example.data.export.ExportManager
import com.example.data.export.HomeScreenHelper
import com.example.data.local.ApplicationStatus
import com.example.data.local.CachedJobListingEntity
import com.example.data.local.InterviewSessionEntity
import com.example.data.local.JobApplicationEntity
import com.example.data.local.ResumeProfileEntity
import com.example.data.local.ThemeMode
import com.example.data.local.UserSettings
import com.example.service.JobStreamService
import com.example.service.StreamRuntimeState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AsyncState<out T> {
    data object Idle : AsyncState<Nothing>
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val value: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}

class CareerPilotViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = CareerRepository(application.applicationContext)
    private val appContext = application.applicationContext

    val applications: StateFlow<List<JobApplicationEntity>> = repo.applicationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val resumeProfile: StateFlow<ResumeProfileEntity> = repo.resumeProfileFlow
        .map { it ?: ResumeProfileEntity(id = 1) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ResumeProfileEntity(id = 1))

    val interviewSessions: StateFlow<List<InterviewSessionEntity>> = repo.interviewSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cachedListings: StateFlow<List<CachedJobListingEntity>> = repo.cachedListingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val isDeviceOnline: StateFlow<Boolean> = repo.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val canUseNetwork: StateFlow<Boolean> = combine(isDeviceOnline, settings) { online, s ->
        online && !s.offlineOnlyMode
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val streamRuntime: StateFlow<StreamRuntimeState> = JobStreamService.runtimeState

    private val _searchLoading = MutableStateFlow(false)
    val searchLoading: StateFlow<Boolean> = _searchLoading.asStateFlow()

    private val _searchSourceStatus = MutableStateFlow("Cached offline & ready for free live search")
    val searchSourceStatus: StateFlow<String> = _searchSourceStatus.asStateFlow()

    private val _strategyState = MutableStateFlow<AsyncState<AiEngineResponse<JobSearchStrategyResult>>>(AsyncState.Idle)
    val strategyState: StateFlow<AsyncState<AiEngineResponse<JobSearchStrategyResult>>> = _strategyState.asStateFlow()

    private val _tailorState = MutableStateFlow<AsyncState<AiEngineResponse<TailoredResumeResult>>>(AsyncState.Idle)
    val tailorState: StateFlow<AsyncState<AiEngineResponse<TailoredResumeResult>>> = _tailorState.asStateFlow()

    private val _interviewGenState = MutableStateFlow<AsyncState<String>>(AsyncState.Idle)
    val interviewGenState: StateFlow<AsyncState<String>> = _interviewGenState.asStateFlow()

    private val _evalState = MutableStateFlow<AsyncState<AiEngineResponse<InterviewEvaluationResult>>>(AsyncState.Idle)
    val evalState: StateFlow<AsyncState<AiEngineResponse<InterviewEvaluationResult>>> = _evalState.asStateFlow()

    private val _prefillTailorAppId = MutableStateFlow<Long?>(null)
    val prefillTailorAppId: StateFlow<Long?> = _prefillTailorAppId.asStateFlow()

    private val _prefillInterviewAppId = MutableStateFlow<Long?>(null)
    val prefillInterviewAppId: StateFlow<Long?> = _prefillInterviewAppId.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    fun emitMessage(msg: String) {
        _snackbar.tryEmit(msg)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repo.setThemeMode(mode)
        }
    }

    fun setOfflineOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            repo.setOfflineOnlyMode(enabled)
            emitMessage(if (enabled) "Offline-Only mode enabled" else "Online features re-enabled")
        }
    }

    fun toggleLiveStream(enabled: Boolean, query: String? = null, intervalMinutes: Int? = null) {
        viewModelScope.launch {
            if (query != null || intervalMinutes != null) {
                val cur = settings.value
                repo.setStreamConfig(
                    query = query ?: cur.streamQuery,
                    intervalMinutes = intervalMinutes ?: cur.streamIntervalMinutes
                )
            }
            repo.setLiveStreamEnabled(enabled)
            if (enabled) {
                JobStreamService.start(appContext)
                emitMessage("24/7 Background Job Stream started")
            } else {
                JobStreamService.stop(appContext)
                emitMessage("Background Job Stream paused")
            }
        }
    }

    fun updateStreamConfig(query: String, intervalMinutes: Int) {
        viewModelScope.launch {
            repo.setStreamConfig(query, intervalMinutes)
            emitMessage("Stream target updated: $query every ${intervalMinutes}m")
            if (settings.value.isLiveStreamEnabled) {
                JobStreamService.pulseNow(appContext)
            }
        }
    }

    fun pulseStreamNow() {
        viewModelScope.launch {
            if (!canUseNetwork.value) {
                emitMessage("Device is offline — showing cached matches")
                return@launch
            }
            repo.setLiveStreamEnabled(true)
            JobStreamService.pulseNow(appContext)
            emitMessage("Scanning free job feeds now...")
        }
    }

    fun saveApplication(app: JobApplicationEntity) {
        viewModelScope.launch {
            repo.upsertApplication(app)
            emitMessage("Saved ${app.roleTitle} at ${app.company}")
        }
    }

    fun updateApplicationStatus(app: JobApplicationEntity, status: ApplicationStatus) {
        viewModelScope.launch {
            repo.upsertApplication(app.copy(status = status.name))
            emitMessage("Moved ${app.company} to ${status.label}")
        }
    }

    fun deleteApplication(id: Long) {
        viewModelScope.launch {
            repo.deleteApplication(id)
            emitMessage("Application removed")
        }
    }

    fun saveListingToTracker(listing: CachedJobListingEntity) {
        viewModelScope.launch {
            val newApp = JobApplicationEntity(
                company = listing.company,
                roleTitle = listing.title,
                location = listing.location,
                workMode = if (listing.location.contains("remote", ignoreCase = true)) "Remote" else "Hybrid",
                salaryRange = listing.salary,
                status = ApplicationStatus.SAVED.name,
                jobUrl = listing.url,
                jobDescription = listing.descriptionSnippet,
                matchScore = listing.matchScore,
                notes = "Discovered via ${listing.source}. Tags: ${listing.tagsCsv}"
            )
            repo.upsertApplication(newApp)
            emitMessage("Saved ${listing.title} to Tracker")
        }
    }

    fun saveResumeProfile(profile: ResumeProfileEntity) {
        viewModelScope.launch {
            repo.saveResumeProfile(profile)
            emitMessage("Master resume saved offline")
        }
    }

    fun searchFreeJobs(query: String) {
        viewModelScope.launch {
            _searchLoading.value = true
            val result = repo.searchLiveJobs(query, canUseNetwork.value)
            _searchLoading.value = false
            result.fold(
                onSuccess = { fetched ->
                    _searchSourceStatus.value = if (fetched.activeSources.isNotEmpty()) {
                        "Live from ${fetched.activeSources.joinToString(", ")} • Cached offline"
                    } else {
                        "No matching live results — try broader keywords"
                    }
                },
                onFailure = { err ->
                    _searchSourceStatus.value = err.message ?: "Offline — displaying cached jobs"
                    emitMessage(_searchSourceStatus.value)
                }
            )
        }
    }

    fun generateSearchStrategy(roleQuery: String) {
        viewModelScope.launch {
            _strategyState.value = AsyncState.Loading
            runCatching {
                repo.buildJobSearchStrategy(roleQuery, resumeProfile.value, canUseNetwork.value)
            }.onSuccess {
                _strategyState.value = AsyncState.Success(it)
            }.onFailure {
                _strategyState.value = AsyncState.Error(it.message ?: "Strategy generation failed")
            }
        }
    }

    fun prepareTailorForApp(appId: Long) {
        _prefillTailorAppId.value = appId
    }

    fun prepareInterviewForApp(appId: Long) {
        _prefillInterviewAppId.value = appId
    }

    fun tailorResumeForRole(
        roleTitle: String,
        company: String,
        jobDescription: String,
        linkedAppId: Long?
    ) {
        viewModelScope.launch {
            if (jobDescription.isBlank()) {
                _tailorState.value = AsyncState.Error("Paste a job description or pick a tracked job first.")
                return@launch
            }
            _tailorState.value = AsyncState.Loading
            runCatching {
                val profile = repo.getOrDefaultProfile()
                val res = repo.tailorResume(
                    profile = profile,
                    roleTitle = roleTitle.ifBlank { "Target Role" },
                    company = company,
                    jobDescription = jobDescription,
                    allowNetwork = canUseNetwork.value
                )
                if (linkedAppId != null) {
                    applications.value.firstOrNull { it.id == linkedAppId }?.let { existing ->
                        repo.upsertApplication(
                            existing.copy(
                                matchScore = res.data.matchScore,
                                tailoredSummary = res.data.tailoredSummary,
                                tailoredBullets = res.data.tailoredBullets.joinToString("\n") { "• $it" },
                                coverLetter = res.data.coverLetter
                            )
                        )
                    }
                }
                res
            }.onSuccess {
                _tailorState.value = AsyncState.Success(it)
                emitMessage("Resume tailored via ${it.engineLabel}")
            }.onFailure {
                _tailorState.value = AsyncState.Error(it.message ?: "Tailoring failed")
            }
        }
    }

    fun generateInterviewDeck(
        roleTitle: String,
        company: String,
        category: String,
        jobDescription: String
    ) {
        viewModelScope.launch {
            _interviewGenState.value = AsyncState.Loading
            runCatching {
                repo.generateInterviewQuestions(
                    roleTitle = roleTitle.ifBlank { resumeProfile.value.headline.ifBlank { "Software Engineer" } },
                    company = company,
                    category = category,
                    jobDescription = jobDescription,
                    allowNetwork = canUseNetwork.value
                )
            }.onSuccess { res ->
                _interviewGenState.value = AsyncState.Success("Added ${res.data.size} questions via ${res.engineLabel}")
                emitMessage("Generated ${res.data.size} interview prompts")
            }.onFailure {
                _interviewGenState.value = AsyncState.Error(it.message ?: "Could not generate questions")
            }
        }
    }

    fun evaluatePracticeAnswer(session: InterviewSessionEntity, answer: String) {
        viewModelScope.launch {
            if (answer.isBlank()) {
                _evalState.value = AsyncState.Error("Write or draft your answer before requesting coaching.")
                return@launch
            }
            _evalState.value = AsyncState.Loading
            runCatching {
                repo.evaluateInterviewAnswer(session, answer, canUseNetwork.value)
            }.onSuccess {
                _evalState.value = AsyncState.Success(it)
                emitMessage("Scored ${it.data.score}/100 via ${it.engineLabel}")
            }.onFailure {
                _evalState.value = AsyncState.Error(it.message ?: "Evaluation failed")
            }
        }
    }

    fun deleteInterviewSession(id: Long) {
        viewModelScope.launch {
            repo.deleteInterviewSession(id)
        }
    }

    fun downloadResumeMarkdown(targetApp: JobApplicationEntity? = null) {
        val content = ExportManager.buildResumeMarkdown(resumeProfile.value, targetApp)
        val fileName = if (targetApp != null) {
            "Resume_${targetApp.company.replace(Regex("[^A-Za-z0-9]"), "_")}.md"
        } else {
            "CareerPilot_Master_Resume.md"
        }
        ExportManager.saveDirectlyToDownloads(appContext, fileName, "text/markdown", content)
            .onSuccess { emitMessage("Saved to $it") }
            .onFailure { emitMessage("Download failed: ${it.message}") }
    }

    fun downloadResumeHtml(targetApp: JobApplicationEntity? = null) {
        val content = ExportManager.buildResumeHtml(resumeProfile.value, targetApp)
        val fileName = if (targetApp != null) {
            "Resume_${targetApp.company.replace(Regex("[^A-Za-z0-9]"), "_")}.html"
        } else {
            "CareerPilot_Printable_Resume.html"
        }
        ExportManager.saveDirectlyToDownloads(appContext, fileName, "text/html", content)
            .onSuccess { emitMessage("Saved printable resume to $it") }
            .onFailure { emitMessage("Download failed: ${it.message}") }
    }

    fun downloadApplicationsCsv() {
        val csv = ExportManager.buildApplicationsCsv(applications.value)
        ExportManager.saveDirectlyToDownloads(
            appContext,
            "CareerPilot_Applications.csv",
            "text/csv",
            csv
        ).onSuccess { emitMessage("Saved CSV tracker to $it") }
            .onFailure { emitMessage("CSV download failed: ${it.message}") }
    }

    fun downloadInterviewGuide() {
        val md = ExportManager.buildInterviewGuideMarkdown(interviewSessions.value)
        ExportManager.saveDirectlyToDownloads(
            appContext,
            "CareerPilot_Interview_Guide.md",
            "text/markdown",
            md
        ).onSuccess { emitMessage("Saved study guide to $it") }
            .onFailure { emitMessage("Download failed: ${it.message}") }
    }

    fun buildBackupJson(): String {
        return ExportManager.buildBackupJson(
            profile = resumeProfile.value,
            apps = applications.value,
            interviews = interviewSessions.value
        )
    }

    fun restoreBackupFromJson(json: String) {
        viewModelScope.launch {
            repo.restoreBackup(json).fold(
                onSuccess = {
                    emitMessage("Restored ${it.applications.size} jobs & ${it.interviews.size} interview prompts")
                },
                onFailure = {
                    emitMessage(it.message ?: "Restore failed")
                }
            )
        }
    }

    fun pinWidgetToHomeScreen() {
        val ok = HomeScreenHelper.requestPinWidgetToHomeScreen(appContext)
        emitMessage(
            if (ok) "Home screen widget prompt opened"
            else "Long-press your Home Screen -> Widgets -> CareerPilot to add"
        )
    }

    fun pinShortcutToHomeScreen(id: String, shortLabel: String, longLabel: String, routeExtra: String) {
        val ok = HomeScreenHelper.pinShortcutToHomeScreen(
            appContext, id, shortLabel, longLabel, routeExtra
        )
        emitMessage(
            if (ok) "Shortcut \"$shortLabel\" pinned to Home Screen"
            else "Launcher doesn't support auto-pinning; long-press app icon instead"
        )
    }
}
