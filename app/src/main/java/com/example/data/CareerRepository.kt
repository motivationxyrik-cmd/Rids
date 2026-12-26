package com.example.data

import android.content.Context
import com.example.data.ai.AiEngineResponse
import com.example.data.ai.CareerAiEngine
import com.example.data.ai.GeneratedInterviewQuestion
import com.example.data.ai.InterviewEvaluationResult
import com.example.data.ai.JobSearchStrategyResult
import com.example.data.ai.TailoredResumeResult
import com.example.data.export.ExportManager
import com.example.data.export.HomeScreenHelper
import com.example.data.export.RestoredBackupData
import com.example.data.local.AppDatabase
import com.example.data.local.CachedJobListingEntity
import com.example.data.local.InterviewSessionEntity
import com.example.data.local.JobApplicationEntity
import com.example.data.local.ResumeProfileEntity
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.UserSettings
import com.example.data.remote.FreeJobSource
import com.example.data.remote.LiveSearchFetchResult
import com.example.data.remote.NetworkMonitor
import kotlinx.coroutines.flow.Flow

class CareerRepository(private val appContext: Context) {

    private val dao = AppDatabase.getInstance(appContext).appDao()
    private val prefs = UserPreferences(appContext)
    private val networkMonitor = NetworkMonitor(appContext)
    private val freeJobSource = FreeJobSource()
    private val aiEngine = CareerAiEngine()

    val applicationsFlow: Flow<List<JobApplicationEntity>> = dao.observeAllApplications()
    val resumeProfileFlow: Flow<ResumeProfileEntity?> = dao.observeResumeProfile()
    val interviewSessionsFlow: Flow<List<InterviewSessionEntity>> = dao.observeInterviewSessions()
    val cachedListingsFlow: Flow<List<CachedJobListingEntity>> = dao.observeCachedListings()
    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow
    val isOnlineFlow: Flow<Boolean> = networkMonitor.isOnlineFlow

    suspend fun getOrDefaultProfile(): ResumeProfileEntity {
        return dao.getResumeProfileOnce() ?: ResumeProfileEntity(id = 1)
    }

    suspend fun saveResumeProfile(profile: ResumeProfileEntity) {
        dao.upsertResumeProfile(profile.copy(id = 1, updatedAt = System.currentTimeMillis()))
    }

    suspend fun upsertApplication(app: JobApplicationEntity): Long {
        val id = dao.upsertApplication(app.copy(updatedAt = System.currentTimeMillis()))
        HomeScreenHelper.refreshWidgets(appContext)
        return id
    }

    suspend fun deleteApplication(id: Long) {
        dao.deleteApplicationById(id)
        HomeScreenHelper.refreshWidgets(appContext)
    }

    suspend fun saveInterviewSession(session: InterviewSessionEntity): Long {
        return dao.upsertInterviewSession(session)
    }

    suspend fun deleteInterviewSession(id: Long) {
        dao.deleteInterviewSessionById(id)
    }

    suspend fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)

    suspend fun setOfflineOnlyMode(enabled: Boolean) = prefs.setOfflineOnlyMode(enabled)

    suspend fun setLiveStreamEnabled(enabled: Boolean) = prefs.setLiveStreamEnabled(enabled)

    suspend fun setStreamConfig(query: String, intervalMinutes: Int) =
        prefs.setStreamConfig(query, intervalMinutes)

    suspend fun searchLiveJobs(query: String, allowNetwork: Boolean): Result<LiveSearchFetchResult> {
        if (!allowNetwork) {
            return Result.failure(IllegalStateException("Offline mode active — showing saved & cached jobs."))
        }
        val profile = dao.getResumeProfileOnce()
        val res = freeJobSource.fetchFreeJobs(query = query, profile = profile, isStreamMatch = false)
        if (res.listings.isNotEmpty()) {
            dao.clearNonStreamSearchCache()
            dao.upsertCachedListings(res.listings)
            HomeScreenHelper.refreshWidgets(appContext)
            return Result.success(res)
        }
        return if (res.errors.isNotEmpty()) {
            Result.failure(IllegalStateException(res.errors.first()))
        } else {
            Result.success(res)
        }
    }

    suspend fun tailorResume(
        profile: ResumeProfileEntity,
        roleTitle: String,
        company: String,
        jobDescription: String,
        allowNetwork: Boolean
    ): AiEngineResponse<TailoredResumeResult> {
        return aiEngine.tailorResume(profile, roleTitle, company, jobDescription, allowNetwork)
    }

    suspend fun buildJobSearchStrategy(
        roleQuery: String,
        profile: ResumeProfileEntity,
        allowNetwork: Boolean
    ): AiEngineResponse<JobSearchStrategyResult> {
        return aiEngine.buildJobSearchStrategy(roleQuery, profile, allowNetwork)
    }

    suspend fun generateInterviewQuestions(
        roleTitle: String,
        company: String,
        category: String,
        jobDescription: String,
        allowNetwork: Boolean
    ): AiEngineResponse<List<GeneratedInterviewQuestion>> {
        val response = aiEngine.generateInterviewQuestions(
            roleTitle, company, category, jobDescription, allowNetwork
        )
        val entities = response.data.map { q ->
            InterviewSessionEntity(
                roleTitle = roleTitle.ifBlank { "Target Role" },
                company = company,
                category = q.category,
                question = q.question,
                sampleStarOutline = q.starOutline
            )
        }
        dao.insertInterviewSessions(entities)
        return response
    }

    suspend fun evaluateInterviewAnswer(
        session: InterviewSessionEntity,
        userAnswer: String,
        allowNetwork: Boolean
    ): AiEngineResponse<InterviewEvaluationResult> {
        val result = aiEngine.evaluateInterviewAnswer(
            roleTitle = session.roleTitle,
            question = session.question,
            userAnswer = userAnswer,
            allowNetwork = allowNetwork
        )
        val eval = result.data
        val feedbackText = buildString {
            appendLine("Strengths: ${eval.strengths.joinToString(" • ")}")
            appendLine("Improve: ${eval.improvements.joinToString(" • ")}")
            append("Polished STAR: ${eval.polishedAnswer}")
        }
        dao.upsertInterviewSession(
            session.copy(
                userAnswer = userAnswer,
                aiFeedback = feedbackText,
                score = eval.score,
                isCompleted = true
            )
        )
        return result
    }

    suspend fun restoreBackup(jsonText: String): Result<RestoredBackupData> {
        val parsed = ExportManager.parseBackupJson(jsonText)
            ?: return Result.failure(IllegalArgumentException("Invalid CareerPilot backup JSON file."))
        parsed.profile?.let { dao.upsertResumeProfile(it) }
        if (parsed.applications.isNotEmpty()) {
            dao.insertApplications(parsed.applications)
        }
        if (parsed.interviews.isNotEmpty()) {
            dao.insertInterviewSessions(parsed.interviews)
        }
        HomeScreenHelper.refreshWidgets(appContext)
        return Result.success(parsed)
    }
}
