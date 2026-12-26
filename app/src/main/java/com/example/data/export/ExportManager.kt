package com.example.data.export

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.InterviewSessionEntity
import com.example.data.local.JobApplicationEntity
import com.example.data.local.ResumeProfileEntity
import com.example.widget.CareerPilotWidgetProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RestoredBackupData(
    val profile: ResumeProfileEntity?,
    val applications: List<JobApplicationEntity>,
    val interviews: List<InterviewSessionEntity>
)

object ExportManager {

    fun buildResumeMarkdown(
        profile: ResumeProfileEntity,
        targetApp: JobApplicationEntity? = null
    ): String = buildString {
        appendLine("# ${profile.fullName.ifBlank { "Your Name" }}")
        val contactParts = listOf(profile.headline, profile.location, profile.email, profile.phone, profile.portfolioUrl)
            .filter { it.isNotBlank() }
        if (contactParts.isNotEmpty()) {
            appendLine(contactParts.joinToString(" | "))
        }
        appendLine()
        if (targetApp != null) {
            appendLine("> Tailored for **${targetApp.roleTitle}** at **${targetApp.company}** (Match: ${targetApp.matchScore}%)")
            appendLine()
        }
        appendLine("## Professional Summary")
        appendLine(targetApp?.tailoredSummary?.ifBlank { profile.summary } ?: profile.summary)
        appendLine()
        if (profile.skillsCsv.isNotBlank()) {
            appendLine("## Core Skills")
            appendLine(profile.skillsCsv)
            appendLine()
        }
        if (targetApp != null && targetApp.tailoredBullets.isNotBlank()) {
            appendLine("## Tailored Key Achievements")
            appendLine(targetApp.tailoredBullets)
            appendLine()
        }
        if (profile.experienceText.isNotBlank()) {
            appendLine("## Experience")
            appendLine(profile.experienceText)
            appendLine()
        }
        if (profile.projectsText.isNotBlank()) {
            appendLine("## Projects")
            appendLine(profile.projectsText)
            appendLine()
        }
        if (profile.educationText.isNotBlank()) {
            appendLine("## Education")
            appendLine(profile.educationText)
        }
        if (targetApp != null && targetApp.coverLetter.isNotBlank()) {
            appendLine()
            appendLine("---")
            appendLine("## Cover Letter")
            appendLine(targetApp.coverLetter)
        }
    }

    fun buildResumeHtml(
        profile: ResumeProfileEntity,
        targetApp: JobApplicationEntity? = null
    ): String {
        val summary = escapeHtml(targetApp?.tailoredSummary?.ifBlank { profile.summary } ?: profile.summary)
        val bulletsHtml = targetApp?.tailoredBullets
            ?.split("\n")
            ?.filter { it.isNotBlank() }
            ?.joinToString("") { "<li>${escapeHtml(it.trimStart('-', '*', '•', ' '))}</li>" }
            .orEmpty()

        val contact = listOf(profile.location, profile.email, profile.phone, profile.portfolioUrl)
            .filter { it.isNotBlank() }
            .joinToString(" &bull; ") { escapeHtml(it) }

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="UTF-8" />
            <title>${escapeHtml(profile.fullName.ifBlank { "Resume" })}</title>
            <style>
              body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; color: #0f172a; max-width: 780px; margin: 36px auto; padding: 0 24px; line-height: 1.55; }
              h1 { margin: 0 0 4px 0; font-size: 28px; color: #0f2942; }
              .headline { color: #0d9488; font-weight: 600; font-size: 16px; margin-bottom: 6px; }
              .contact { color: #475569; font-size: 13px; margin-bottom: 20px; border-bottom: 2px solid #e2e8f0; padding-bottom: 12px; }
              h2 { font-size: 14px; text-transform: uppercase; letter-spacing: 0.08em; color: #0f2942; border-bottom: 1px solid #cbd5e1; padding-bottom: 4px; margin-top: 22px; }
              p, li { font-size: 14px; color: #1e293b; }
              pre { white-space: pre-wrap; font-family: inherit; font-size: 14px; margin: 6px 0; }
            </style>
            </head>
            <body>
              <h1>${escapeHtml(profile.fullName.ifBlank { "Candidate Resume" })}</h1>
              <div class="headline">${escapeHtml(profile.headline)}</div>
              <div class="contact">$contact</div>
              <h2>Summary</h2>
              <p>$summary</p>
              ${if (profile.skillsCsv.isNotBlank()) "<h2>Skills</h2><p>${escapeHtml(profile.skillsCsv)}</p>" else ""}
              ${if (bulletsHtml.isNotBlank()) "<h2>Tailored Impact (${escapeHtml(targetApp?.roleTitle.orEmpty())})</h2><ul>$bulletsHtml</ul>" else ""}
              ${if (profile.experienceText.isNotBlank()) "<h2>Experience</h2><pre>${escapeHtml(profile.experienceText)}</pre>" else ""}
              ${if (profile.projectsText.isNotBlank()) "<h2>Projects</h2><pre>${escapeHtml(profile.projectsText)}</pre>" else ""}
              ${if (profile.educationText.isNotBlank()) "<h2>Education</h2><pre>${escapeHtml(profile.educationText)}</pre>" else ""}
            </body>
            </html>
        """.trimIndent()
    }

    fun buildApplicationsCsv(apps: List<JobApplicationEntity>): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return buildString {
            appendLine("Company,Role,Status,WorkMode,Location,Salary,MatchScore,NextStepDate,JobUrl,UpdatedAt,Notes")
            apps.forEach { app ->
                val row = listOf(
                    app.company,
                    app.roleTitle,
                    app.status,
                    app.workMode,
                    app.location,
                    app.salaryRange,
                    "${app.matchScore}%",
                    app.nextStepDate,
                    app.jobUrl,
                    dateFormat.format(Date(app.updatedAt)),
                    app.notes
                ).joinToString(",") { csvEscape(it) }
                appendLine(row)
            }
        }
    }

    fun buildInterviewGuideMarkdown(sessions: List<InterviewSessionEntity>): String = buildString {
        appendLine("# CareerPilot Offline Interview Study Guide")
        appendLine()
        sessions.forEachIndexed { idx, s ->
            appendLine("## ${idx + 1}. [${s.category}] ${s.question}")
            if (s.company.isNotBlank() || s.roleTitle.isNotBlank()) {
                appendLine("*Target:* ${s.roleTitle} ${if (s.company.isNotBlank()) "at ${s.company}" else ""}")
            }
            if (s.sampleStarOutline.isNotBlank()) {
                appendLine("- **STAR Outline:** ${s.sampleStarOutline}")
            }
            if (s.userAnswer.isNotBlank()) {
                appendLine("- **My Practice Answer:** ${s.userAnswer}")
            }
            if (s.aiFeedback.isNotBlank()) {
                appendLine("- **Coach Feedback (Score ${s.score}/100):** ${s.aiFeedback}")
            }
            appendLine()
        }
    }

    fun buildBackupJson(
        profile: ResumeProfileEntity?,
        apps: List<JobApplicationEntity>,
        interviews: List<InterviewSessionEntity>
    ): String {
        val root = JSONObject()
        root.put("app", "CareerPilot")
        root.put("exportedAt", System.currentTimeMillis())

        if (profile != null) {
            root.put("profile", JSONObject().apply {
                put("fullName", profile.fullName)
                put("headline", profile.headline)
                put("email", profile.email)
                put("phone", profile.phone)
                put("location", profile.location)
                put("portfolioUrl", profile.portfolioUrl)
                put("summary", profile.summary)
                put("skillsCsv", profile.skillsCsv)
                put("experienceText", profile.experienceText)
                put("educationText", profile.educationText)
                put("projectsText", profile.projectsText)
            })
        }

        val appsArr = JSONArray()
        apps.forEach { app ->
            appsArr.put(JSONObject().apply {
                put("company", app.company)
                put("roleTitle", app.roleTitle)
                put("location", app.location)
                put("workMode", app.workMode)
                put("salaryRange", app.salaryRange)
                put("status", app.status)
                put("jobUrl", app.jobUrl)
                put("jobDescription", app.jobDescription)
                put("tailoredSummary", app.tailoredSummary)
                put("tailoredBullets", app.tailoredBullets)
                put("coverLetter", app.coverLetter)
                put("matchScore", app.matchScore)
                put("notes", app.notes)
                put("nextStepDate", app.nextStepDate)
                put("appliedAt", app.appliedAt)
                put("updatedAt", app.updatedAt)
            })
        }
        root.put("applications", appsArr)

        val ivArr = JSONArray()
        interviews.forEach { s ->
            ivArr.put(JSONObject().apply {
                put("roleTitle", s.roleTitle)
                put("company", s.company)
                put("category", s.category)
                put("question", s.question)
                put("sampleStarOutline", s.sampleStarOutline)
                put("userAnswer", s.userAnswer)
                put("aiFeedback", s.aiFeedback)
                put("score", s.score)
                put("isCompleted", s.isCompleted)
                put("createdAt", s.createdAt)
            })
        }
        root.put("interviews", ivArr)
        return root.toString(2)
    }

    fun parseBackupJson(jsonText: String): RestoredBackupData? = runCatching {
        val root = JSONObject(jsonText)
        val profileObj = root.optJSONObject("profile")
        val profile = profileObj?.let {
            ResumeProfileEntity(
                id = 1,
                fullName = it.optString("fullName"),
                headline = it.optString("headline"),
                email = it.optString("email"),
                phone = it.optString("phone"),
                location = it.optString("location"),
                portfolioUrl = it.optString("portfolioUrl"),
                summary = it.optString("summary"),
                skillsCsv = it.optString("skillsCsv"),
                experienceText = it.optString("experienceText"),
                educationText = it.optString("educationText"),
                projectsText = it.optString("projectsText"),
                updatedAt = System.currentTimeMillis()
            )
        }

        val appsArr = root.optJSONArray("applications") ?: JSONArray()
        val apps = buildList {
            for (i in 0 until appsArr.length()) {
                val o = appsArr.getJSONObject(i)
                add(
                    JobApplicationEntity(
                        company = o.optString("company"),
                        roleTitle = o.optString("roleTitle"),
                        location = o.optString("location", "Remote"),
                        workMode = o.optString("workMode", "Remote"),
                        salaryRange = o.optString("salaryRange"),
                        status = o.optString("status", "SAVED"),
                        jobUrl = o.optString("jobUrl"),
                        jobDescription = o.optString("jobDescription"),
                        tailoredSummary = o.optString("tailoredSummary"),
                        tailoredBullets = o.optString("tailoredBullets"),
                        coverLetter = o.optString("coverLetter"),
                        matchScore = o.optInt("matchScore", 0),
                        notes = o.optString("notes"),
                        nextStepDate = o.optString("nextStepDate"),
                        appliedAt = o.optLong("appliedAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val ivArr = root.optJSONArray("interviews") ?: JSONArray()
        val interviews = buildList {
            for (i in 0 until ivArr.length()) {
                val o = ivArr.getJSONObject(i)
                add(
                    InterviewSessionEntity(
                        roleTitle = o.optString("roleTitle"),
                        company = o.optString("company"),
                        category = o.optString("category", "Behavioral"),
                        question = o.optString("question"),
                        sampleStarOutline = o.optString("sampleStarOutline"),
                        userAnswer = o.optString("userAnswer"),
                        aiFeedback = o.optString("aiFeedback"),
                        score = o.optInt("score", 0),
                        isCompleted = o.optBoolean("isCompleted", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }
        RestoredBackupData(profile, apps, interviews)
    }.getOrNull()

    fun saveDirectlyToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/CareerPilot")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create download entry")
            resolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Could not open output stream")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/CareerPilot/$fileName"
        } else {
            val docsDir = File(context.filesDir, "docs").apply { mkdirs() }
            val outFile = File(docsDir, fileName)
            outFile.writeText(content, Charsets.UTF_8)
            outFile.absolutePath
        }
    }

    fun shareFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share or Save $fileName"))
    }

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$cleaned\""
    }

    private fun escapeHtml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }
}

object HomeScreenHelper {

    fun pinShortcutToHomeScreen(
        context: Context,
        shortcutId: String,
        shortLabel: String,
        longLabel: String,
        routeExtra: String
    ): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra("route", routeExtra)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(launchIntent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    fun requestPinWidgetToHomeScreen(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val appWidgetManager = context.getSystemService(AppWidgetManager::class.java) ?: return false
        if (!appWidgetManager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, CareerPilotWidgetProvider::class.java)
        return appWidgetManager.requestPinAppWidget(provider, null, null)
    }

    fun refreshWidgets(context: Context) {
        val intent = Intent(context, CareerPilotWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            val ids = AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, CareerPilotWidgetProvider::class.java))
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        context.sendBroadcast(intent)
    }
}
