package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // Job Applications
    @Query("SELECT * FROM job_applications ORDER BY updatedAt DESC")
    fun observeAllApplications(): Flow<List<JobApplicationEntity>>

    @Query("SELECT * FROM job_applications ORDER BY updatedAt DESC")
    suspend fun getAllApplicationsOnce(): List<JobApplicationEntity>

    @Query("SELECT * FROM job_applications WHERE id = :id LIMIT 1")
    suspend fun getApplicationById(id: Long): JobApplicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApplication(app: JobApplicationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApplications(apps: List<JobApplicationEntity>)

    @Update
    suspend fun updateApplication(app: JobApplicationEntity)

    @Query("DELETE FROM job_applications WHERE id = :id")
    suspend fun deleteApplicationById(id: Long)

    // Master Resume Profile
    @Query("SELECT * FROM resume_profile WHERE id = 1 LIMIT 1")
    fun observeResumeProfile(): Flow<ResumeProfileEntity?>

    @Query("SELECT * FROM resume_profile WHERE id = 1 LIMIT 1")
    suspend fun getResumeProfileOnce(): ResumeProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResumeProfile(profile: ResumeProfileEntity)

    // Interview Prep Sessions
    @Query("SELECT * FROM interview_sessions ORDER BY createdAt DESC")
    fun observeInterviewSessions(): Flow<List<InterviewSessionEntity>>

    @Query("SELECT * FROM interview_sessions ORDER BY createdAt DESC")
    suspend fun getInterviewSessionsOnce(): List<InterviewSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInterviewSession(session: InterviewSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInterviewSessions(sessions: List<InterviewSessionEntity>)

    @Query("DELETE FROM interview_sessions WHERE id = :id")
    suspend fun deleteInterviewSessionById(id: Long)

    // Cached & Streamed Free Job Listings
    @Query("SELECT * FROM cached_job_listings ORDER BY isStreamMatch DESC, matchScore DESC, cachedAt DESC")
    fun observeCachedListings(): Flow<List<CachedJobListingEntity>>

    @Query("SELECT * FROM cached_job_listings WHERE isStreamMatch = 1 ORDER BY cachedAt DESC")
    fun observeStreamMatches(): Flow<List<CachedJobListingEntity>>

    @Query("SELECT * FROM cached_job_listings WHERE externalId = :externalId LIMIT 1")
    suspend fun getCachedListingById(externalId: String): CachedJobListingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedListings(listings: List<CachedJobListingEntity>)

    @Query("DELETE FROM cached_job_listings WHERE isStreamMatch = 0")
    suspend fun clearNonStreamSearchCache()

    @Query("DELETE FROM cached_job_listings")
    suspend fun clearAllCachedListings()
}
