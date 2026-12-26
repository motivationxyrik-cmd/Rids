package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ApplicationStatus(val label: String) {
    SAVED("Saved"),
    APPLIED("Applied"),
    SCREENING("Screening"),
    INTERVIEW("Interview"),
    OFFER("Offer"),
    ARCHIVED("Archived")
}

enum class WorkMode(val label: String) {
    REMOTE("Remote"),
    HYBRID("Hybrid"),
    ONSITE("On-site")
}

@Entity(tableName = "job_applications")
data class JobApplicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val company: String,
    val roleTitle: String,
    val location: String = "Remote",
    val workMode: String = WorkMode.REMOTE.label,
    val salaryRange: String = "",
    val status: String = ApplicationStatus.SAVED.name,
    val jobUrl: String = "",
    val jobDescription: String = "",
    val tailoredSummary: String = "",
    val tailoredBullets: String = "",
    val coverLetter: String = "",
    val matchScore: Int = 0,
    val notes: String = "",
    val nextStepDate: String = "",
    val appliedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "resume_profile")
data class ResumeProfileEntity(
    @PrimaryKey val id: Int = 1,
    val fullName: String = "",
    val headline: String = "",
    val email: String = "",
    val phone: String = "",
    val location: String = "",
    val portfolioUrl: String = "",
    val summary: String = "",
    val skillsCsv: String = "",
    val experienceText: String = "",
    val educationText: String = "",
    val projectsText: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "interview_sessions")
data class InterviewSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val jobApplicationId: Long? = null,
    val roleTitle: String,
    val company: String = "",
    val category: String = "Behavioral",
    val question: String,
    val sampleStarOutline: String = "",
    val userAnswer: String = "",
    val aiFeedback: String = "",
    val score: Int = 0,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_job_listings")
data class CachedJobListingEntity(
    @PrimaryKey val externalId: String,
    val source: String,
    val title: String,
    val company: String,
    val location: String,
    val category: String,
    val salary: String,
    val jobType: String,
    val url: String,
    val descriptionSnippet: String,
    val tagsCsv: String,
    val matchScore: Int = 0,
    val isStreamMatch: Boolean = false,
    val publishedAt: String = "",
    val cachedAt: Long = System.currentTimeMillis()
)
