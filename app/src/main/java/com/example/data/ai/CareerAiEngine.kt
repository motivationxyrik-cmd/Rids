package com.example.data.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.ResumeProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiEngineResponse<T>(
    val data: T,
    val engineLabel: String,
    val isCloudAi: Boolean
)

data class TailoredResumeResult(
    val matchScore: Int,
    val matchedKeywords: List<String>,
    val missingKeywords: List<String>,
    val tailoredSummary: String,
    val tailoredBullets: List<String>,
    val coverLetter: String
)

data class JobSearchStrategyResult(
    val targetRoles: List<String>,
    val booleanSearchQuery: String,
    val topKeywords: List<String>,
    val actionChecklist: List<String>
)

data class GeneratedInterviewQuestion(
    val category: String,
    val question: String,
    val starOutline: String
)

data class InterviewEvaluationResult(
    val score: Int,
    val strengths: List<String>,
    val improvements: List<String>,
    val polishedAnswer: String
)

class CareerAiEngine {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun tailorResume(
        profile: ResumeProfileEntity,
        roleTitle: String,
        company: String,
        jobDescription: String,
        allowNetwork: Boolean
    ): AiEngineResponse<TailoredResumeResult> = withContext(Dispatchers.IO) {
        if (allowNetwork) {
            val prompt = buildString {
                appendLine("You are an expert ATS resume strategist. Return ONLY valid JSON with keys:")
                appendLine("matchScore (int 0-100), matchedKeywords (array of strings), missingKeywords (array of strings), tailoredSummary (string), tailoredBullets (array of 4-5 strong quantified bullet strings), coverLetter (concise 3-paragraph string).")
                appendLine("Candidate Name: ${profile.fullName.ifBlank { "Candidate" }}")
                appendLine("Candidate Headline: ${profile.headline}")
                appendLine("Candidate Summary: ${profile.summary}")
                appendLine("Candidate Skills: ${profile.skillsCsv}")
                appendLine("Candidate Experience: ${profile.experienceText}")
                appendLine("Target Role: $roleTitle at $company")
                appendLine("Job Description:\n${jobDescription.take(2400)}")
            }
            callFreeCloudAi(prompt)?.let { (rawJson, label) ->
                parseTailoredJson(rawJson)?.let { parsed ->
                    return@withContext AiEngineResponse(parsed, label, isCloudAi = true)
                }
            }
        }
        AiEngineResponse(
            data = offlineTailorResume(profile, roleTitle, company, jobDescription),
            engineLabel = "Offline ATS AI Engine (Free)",
            isCloudAi = false
        )
    }

    suspend fun buildJobSearchStrategy(
        roleQuery: String,
        profile: ResumeProfileEntity,
        allowNetwork: Boolean
    ): AiEngineResponse<JobSearchStrategyResult> = withContext(Dispatchers.IO) {
        if (allowNetwork) {
            val prompt = buildString {
                appendLine("You are a career search coach. Return ONLY valid JSON with keys:")
                appendLine("targetRoles (array of 4 job titles), booleanSearchQuery (string), topKeywords (array of 6 skills), actionChecklist (array of 4 actionable steps).")
                appendLine("Desired Role: $roleQuery")
                appendLine("Candidate Headline: ${profile.headline}")
                appendLine("Candidate Skills: ${profile.skillsCsv}")
            }
            callFreeCloudAi(prompt)?.let { (rawJson, label) ->
                parseStrategyJson(rawJson)?.let { parsed ->
                    return@withContext AiEngineResponse(parsed, label, isCloudAi = true)
                }
            }
        }
        AiEngineResponse(
            data = offlineJobSearchStrategy(roleQuery, profile),
            engineLabel = "Offline Search Strategist (Free)",
            isCloudAi = false
        )
    }

    suspend fun generateInterviewQuestions(
        roleTitle: String,
        company: String,
        category: String,
        jobDescription: String,
        allowNetwork: Boolean
    ): AiEngineResponse<List<GeneratedInterviewQuestion>> = withContext(Dispatchers.IO) {
        if (allowNetwork) {
            val prompt = buildString {
                appendLine("Generate 4 realistic interview questions for $roleTitle at ${company.ifBlank { "a modern company" }} focused on $category.")
                appendLine("Return ONLY a valid JSON object: {\"questions\": [{\"category\": \"...\", \"question\": \"...\", \"starOutline\": \"...\"}]}")
                if (jobDescription.isNotBlank()) {
                    appendLine("Job Context:\n${jobDescription.take(1500)}")
                }
            }
            callFreeCloudAi(prompt)?.let { (rawJson, label) ->
                parseInterviewQuestionsJson(rawJson)?.let { list ->
                    if (list.isNotEmpty()) {
                        return@withContext AiEngineResponse(list, label, isCloudAi = true)
                    }
                }
            }
        }
        AiEngineResponse(
            data = offlineInterviewQuestions(roleTitle, company, category),
            engineLabel = "Offline Interview Coach (Free)",
            isCloudAi = false
        )
    }

    suspend fun evaluateInterviewAnswer(
        roleTitle: String,
        question: String,
        userAnswer: String,
        allowNetwork: Boolean
    ): AiEngineResponse<InterviewEvaluationResult> = withContext(Dispatchers.IO) {
        if (allowNetwork) {
            val prompt = buildString {
                appendLine("Evaluate this interview answer for a $roleTitle candidate. Return ONLY valid JSON with keys:")
                appendLine("score (int 0-100), strengths (array of 2-3 strings), improvements (array of 2-3 strings), polishedAnswer (concise improved STAR answer string).")
                appendLine("Question: $question")
                appendLine("Candidate Answer: $userAnswer")
            }
            callFreeCloudAi(prompt)?.let { (rawJson, label) ->
                parseEvaluationJson(rawJson)?.let { eval ->
                    return@withContext AiEngineResponse(eval, label, isCloudAi = true)
                }
            }
        }
        AiEngineResponse(
            data = offlineEvaluateAnswer(roleTitle, question, userAnswer),
            engineLabel = "Offline STAR Evaluator (Free)",
            isCloudAi = false
        )
    }

    private fun callFreeCloudAi(prompt: String): Pair<String, String>? {
        val geminiKey = BuildConfig.GEMINI_API_KEY
        if (geminiKey.isNotBlank() && geminiKey != "MY_GEMINI_API_KEY") {
            callGeminiRest(geminiKey, "gemini-2.5-flash", prompt)?.let {
                return it to "Gemini Free API"
            }
            callGeminiRest(geminiKey, "gemini-2.5-flash-lite", prompt)?.let {
                return it to "Gemini Flash-Lite Free"
            }
        }

        callPollinationsFree(prompt)?.let {
            return it to "Pollinations Open AI (Free)"
        }
        return null
    }

    private fun callGeminiRest(apiKey: String, model: String, prompt: String): String? {
        return runCatching {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val payload = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", prompt)
                    ))
                ))
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.4)
                })
            }
            val body = payload.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url(url).post(body).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                val json = JSONObject(res.body?.string().orEmpty())
                val candidates = json.optJSONArray("candidates") ?: return@runCatching null
                if (candidates.length() == 0) return@runCatching null
                val parts = candidates.getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                parts.getJSONObject(0).optString("text")
            }
        }.onFailure { Log.w("CareerAiEngine", "Gemini REST ($model) skipped", it) }.getOrNull()
    }

    private fun callPollinationsFree(prompt: String): String? {
        return runCatching {
            val payload = JSONObject().apply {
                put("messages", JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    }
                ))
                put("model", "openai")
                put("jsonMode", true)
            }
            val body = payload.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("https://text.pollinations.ai/")
                .post(body)
                .header("User-Agent", "CareerPilot-Android/1.0")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                val raw = res.body?.string().orEmpty().trim()
                if (raw.isBlank()) null else extractJsonBlock(raw)
            }
        }.onFailure { Log.w("CareerAiEngine", "Pollinations fallback skipped", it) }.getOrNull()
    }

    private fun extractJsonBlock(raw: String): String {
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val firstBrace = cleaned.indexOf('{')
        val lastBrace = cleaned.lastIndexOf('}')
        return if (firstBrace >= 0 && lastBrace > firstBrace) {
            cleaned.substring(firstBrace, lastBrace + 1)
        } else {
            cleaned
        }
    }

    private fun parseTailoredJson(raw: String): TailoredResumeResult? = runCatching {
        val obj = JSONObject(extractJsonBlock(raw))
        TailoredResumeResult(
            matchScore = obj.optInt("matchScore", 75).coerceIn(0, 100),
            matchedKeywords = jsonArrayToList(obj.optJSONArray("matchedKeywords")),
            missingKeywords = jsonArrayToList(obj.optJSONArray("missingKeywords")),
            tailoredSummary = obj.optString("tailoredSummary"),
            tailoredBullets = jsonArrayToList(obj.optJSONArray("tailoredBullets")),
            coverLetter = obj.optString("coverLetter")
        )
    }.getOrNull()

    private fun parseStrategyJson(raw: String): JobSearchStrategyResult? = runCatching {
        val obj = JSONObject(extractJsonBlock(raw))
        JobSearchStrategyResult(
            targetRoles = jsonArrayToList(obj.optJSONArray("targetRoles")),
            booleanSearchQuery = obj.optString("booleanSearchQuery"),
            topKeywords = jsonArrayToList(obj.optJSONArray("topKeywords")),
            actionChecklist = jsonArrayToList(obj.optJSONArray("actionChecklist"))
        )
    }.getOrNull()

    private fun parseInterviewQuestionsJson(raw: String): List<GeneratedInterviewQuestion>? = runCatching {
        val obj = JSONObject(extractJsonBlock(raw))
        val arr = obj.optJSONArray("questions") ?: return@runCatching null
        buildList<GeneratedInterviewQuestion> {
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val q = item.optString("question")
                if (q.isNotBlank()) {
                    add(
                        GeneratedInterviewQuestion(
                            category = item.optString("category", "Behavioral"),
                            question = q,
                            starOutline = item.optString("starOutline")
                        )
                    )
                }
            }
        }
    }.getOrNull()

    private fun parseEvaluationJson(raw: String): InterviewEvaluationResult? = runCatching {
        val obj = JSONObject(extractJsonBlock(raw))
        InterviewEvaluationResult(
            score = obj.optInt("score", 72).coerceIn(0, 100),
            strengths = jsonArrayToList(obj.optJSONArray("strengths")),
            improvements = jsonArrayToList(obj.optJSONArray("improvements")),
            polishedAnswer = obj.optString("polishedAnswer")
        )
    }.getOrNull()

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) add(s)
            }
        }
    }

    // ---- Deterministic On-Device Offline AI Implementations ----

    private fun offlineTailorResume(
        profile: ResumeProfileEntity,
        roleTitle: String,
        company: String,
        jobDescription: String
    ): TailoredResumeResult {
        val jdLower = jobDescription.lowercase()
        val candidateText = "${profile.headline} ${profile.summary} ${profile.skillsCsv} ${profile.experienceText}".lowercase()

        val domainVocab = listOf(
            "kotlin", "java", "android", "jetpack compose", "coroutines", "flow", "room", "retrofit",
            "python", "typescript", "javascript", "react", "node.js", "sql", "postgresql", "graphql",
            "rest api", "docker", "kubernetes", "aws", "ci/cd", "git", "agile", "scrum", "unit testing",
            "architecture", "mvvm", "clean architecture", "performance", "accessibility", "ui/ux",
            "product management", "data analysis", "machine learning", "leadership", "mentoring",
            "communication", "system design", "security", "analytics", "automation", "cloud"
        )

        val userSkills = profile.skillsCsv.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.length >= 2 }

        val extractedJdTokens = jobDescription.lowercase()
            .split(Regex("[^a-z0-9+#.]+"))
            .filter { it.length >= 4 && it !in STOP_WORDS }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(16)

        val targetKeywords = (domainVocab.filter { it in jdLower } +
            userSkills.filter { it.lowercase() in jdLower } +
            extractedJdTokens)
            .map { it.trim() }
            .distinctBy { it.lowercase() }
            .take(12)
            .ifEmpty { listOf(roleTitle, "Problem Solving", "Collaboration", "Delivery", "Quality") }

        val matched = targetKeywords.filter { kw ->
            kw.lowercase() in candidateText
        }
        val missing = targetKeywords.filterNot { kw ->
            kw.lowercase() in candidateText
        }

        val coverage = if (targetKeywords.isEmpty()) 70 else {
            ((matched.size.toFloat() / targetKeywords.size) * 70f + 25f).toInt().coerceIn(28, 96)
        }

        val displayName = profile.fullName.ifBlank { "Candidate" }
        val topSkillsStr = (matched.ifEmpty { userSkills.take(4) })
            .take(5)
            .joinToString(", ")
            .ifBlank { roleTitle }

        val summary = buildString {
            append("Results-driven ${profile.headline.ifBlank { roleTitle }} targeting the $roleTitle role")
            if (company.isNotBlank()) append(" at $company")
            append(". Proven hands-on expertise in $topSkillsStr, delivering accessible, high-reliability solutions with measurable business impact.")
        }

        val baseExperienceLines = profile.experienceText
            .split("\n")
            .map { it.trim().trimStart('-', '*', '•').trim() }
            .filter { it.length > 10 }

        val bullets = buildList {
            baseExperienceLines.take(3).forEachIndexed { idx, line ->
                val kw = targetKeywords.getOrElse(idx) { roleTitle }
                add("Delivered $line — directly applying $kw principles to elevate reliability and user outcomes.")
            }
            if (size < 4) {
                add("Engineered end-to-end workflows tailored for $roleTitle needs using ${matched.take(3).joinToString(", ").ifBlank { topSkillsStr }}, reducing manual overhead and accelerating release cadence.")
                add("Collaborated cross-functionally on architecture, code quality, and automated verification to maintain high performance and accessibility standards.")
            }
            if (missing.isNotEmpty()) {
                add("Actively aligning project documentation and portfolio metrics around ${missing.take(2).joinToString(" & ")} for ${company.ifBlank { "target team" }} readiness.")
            }
        }.take(5)

        val coverLetter = buildString {
            appendLine("Dear ${company.ifBlank { "Hiring" }} Team,")
            appendLine()
            appendLine("I am excited to apply for the $roleTitle position${if (company.isNotBlank()) " at $company" else ""}. With a strong foundation in $topSkillsStr, I thrive on turning complex requirements into dependable, user-centered outcomes.")
            appendLine()
            appendLine("In my recent work, I focused on ${baseExperienceLines.firstOrNull() ?: "building scalable systems, streamlining workflows, and maintaining rigorous engineering standards"}. I am particularly drawn to this opportunity because it aligns closely with my strength in ${matched.firstOrNull() ?: roleTitle} and continuous improvement.")
            appendLine()
            appendLine("Thank you for your time and consideration. I would welcome the opportunity to discuss how my background can contribute immediately to your team.")
            appendLine()
            appendLine("Sincerely,")
            append(displayName)
        }

        return TailoredResumeResult(
            matchScore = coverage,
            matchedKeywords = matched,
            missingKeywords = missing,
            tailoredSummary = summary,
            tailoredBullets = bullets,
            coverLetter = coverLetter
        )
    }

    private fun offlineJobSearchStrategy(
        roleQuery: String,
        profile: ResumeProfileEntity
    ): JobSearchStrategyResult {
        val role = roleQuery.ifBlank { profile.headline.ifBlank { "Software Engineer" } }
        val skills = profile.skillsCsv.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("Kotlin", "Android", "REST API", "SQL", "Git", "Testing") }

        val targetRoles = listOf(
            role,
            "Senior $role",
            "Remote $role",
            "Product-Focused $role"
        )
        val topSkillClause = skills.take(3).joinToString(" OR ") { "\"$it\"" }
        val booleanQuery = "(\"$role\") AND ($topSkillClause) AND (\"remote\" OR \"hybrid\")"
        val checklist = listOf(
            "Refresh your master summary with ${skills.take(3).joinToString(", ")} near the top third of your resume.",
            "Set CareerPilot's 24/7 Live Job Stream to \"$role\" so fresh Remotive & Arbeitnow matches queue automatically.",
            "Tailor bullets with quantified outcomes (%, ms, hours saved) before applying to priority roles.",
            "Log every submission in Tracker and schedule a 5-day follow-up reminder."
        )
        return JobSearchStrategyResult(
            targetRoles = targetRoles,
            booleanSearchQuery = booleanQuery,
            topKeywords = skills.take(6),
            actionChecklist = checklist
        )
    }

    private fun offlineInterviewQuestions(
        roleTitle: String,
        company: String,
        category: String
    ): List<GeneratedInterviewQuestion> {
        val compName = company.ifBlank { "this team" }
        val role = roleTitle.ifBlank { "this role" }
        val bank = when (category.lowercase()) {
            "technical" -> listOf(
                GeneratedInterviewQuestion(
                    "Technical",
                    "Walk through a challenging technical bottleneck you diagnosed and resolved in a $role project.",
                    "Situation: Describe system constraint • Task: Your diagnostic goal • Action: Profiling, root-cause fix, and safeguards • Result: Quantified latency/stability gain."
                ),
                GeneratedInterviewQuestion(
                    "Technical",
                    "How do you design offline-first or fault-tolerant workflows when network connectivity is unreliable?",
                    "Situation: Unreliable network constraint • Task: Preserve user work • Action: Local persistence, queuing, idempotent sync • Result: Zero data loss and smooth UX."
                ),
                GeneratedInterviewQuestion(
                    "Technical",
                    "What testing and code-review practices do you enforce before shipping production features for $role?",
                    "Situation: Release quality bar • Task: Prevent regressions • Action: Unit/UI tests, edge-case coverage, clear contracts • Result: Faster, safer deployments."
                ),
                GeneratedInterviewQuestion(
                    "Technical",
                    "Tell me about a technical trade-off where you chose simplicity over over-engineering.",
                    "Situation: Tight timeline or evolving spec • Task: Deliver maintainable value • Action: Evaluated 2 options, picked clean modular path • Result: Delivered on time with easy iteration."
                )
            )
            "system design" -> listOf(
                GeneratedInterviewQuestion(
                    "System Design",
                    "Design a scalable, resilient notification and job-matching pipeline for $compName.",
                    "Clarify scale & SLAs • High-level ingestion -> matching -> storage -> delivery • Highlight caching, deduplication, and failure recovery."
                ),
                GeneratedInterviewQuestion(
                    "System Design",
                    "How would you architect a read-heavy search & filtering service with offline mobile caching?",
                    "Discuss indexing, pagination, local SQLite cache invalidation, and graceful degradation when offline."
                ),
                GeneratedInterviewQuestion(
                    "System Design",
                    "Explain how you handle schema evolution and backward compatibility across client versions.",
                    "Cover additive fields, versioned endpoints, feature flags, and safe database migrations."
                ),
                GeneratedInterviewQuestion(
                    "System Design",
                    "How do you monitor, observe, and debug latency spikes across distributed services?",
                    "Discuss structured logging, p95/p99 latency budgets, circuit breakers, and retry-with-backoff."
                )
            )
            else -> listOf(
                GeneratedInterviewQuestion(
                    "Behavioral",
                    "Tell me about a time you took ownership of an ambiguous problem as a $role and drove it to completion.",
                    "Situation: Unclear requirements • Task: Define scope & align stakeholders • Action: Broke down milestones & shipped iteratively • Result: Measurable impact."
                ),
                GeneratedInterviewQuestion(
                    "Behavioral",
                    "Describe a disagreement with a teammate or stakeholder and how you reached alignment.",
                    "Situation: Conflicting priorities • Task: Preserve trust & pick best path • Action: Listened actively, shared data/prototype • Result: Agreed solution & strong relationship."
                ),
                GeneratedInterviewQuestion(
                    "Behavioral",
                    "Tell me about a time a project missed an expectation or failed, and what changed afterward.",
                    "Situation: Setback/bug • Task: Recover quickly & learn • Action: Transparent communication, root-cause fix, process guardrail • Result: Prevented recurrence."
                ),
                GeneratedInterviewQuestion(
                    "Culture",
                    "Why $compName, and how does the $role mission fit your next career step?",
                    "Connect $compName's product/mission + specific skills you bring + how you want to grow and contribute in the first 90 days."
                )
            )
        }
        return bank
    }

    private fun offlineEvaluateAnswer(
        roleTitle: String,
        question: String,
        userAnswer: String
    ): InterviewEvaluationResult {
        val text = userAnswer.trim()
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val lower = text.lowercase()
        val hasMetrics = Regex("\\d+%?|seconds|minutes|hours|users|team|revenue|cost|faster|reduced|increased").containsMatchIn(lower)
        val hasActionVerbs = listOf("built", "led", "designed", "resolved", "implemented", "improved", "launched", "reduced", "created", "analyzed").any { it in lower }
        val hasResult = listOf("result", "impact", "outcome", "saved", "improved", "reduced", "increased", "achieved", "delivered").any { it in lower }

        var score = 45
        if (words.size >= 35) score += 15 else if (words.size >= 15) score += 8
        if (hasActionVerbs) score += 14
        if (hasResult) score += 13
        if (hasMetrics) score += 13
        score = score.coerceIn(25, 96)

        val strengths = buildList {
            if (words.size >= 30) add("Good depth and context (${words.size} words) keeping the story concrete.")
            if (hasActionVerbs) add("Clear personal ownership using active verbs instead of vague 'we' statements.")
            if (hasMetrics) add("Strong quantification with concrete numbers or measurable impact.")
            if (isEmpty()) add("Clear starting thought that directly addresses the prompt.")
        }

        val improvements = buildList {
            if (words.size < 35) add("Expand your Situation and Action steps to 60–120 words so the interviewer sees your exact decisions.")
            if (!hasMetrics) add("Add at least one measurable outcome (e.g., '% faster', 'hours saved', or 'users impacted').")
            if (!hasResult) add("End with an explicit Result sentence summarizing what changed because of your work.")
            if (isEmpty()) add("Keep pacing crisp—aim for a 60–90 second spoken delivery.")
        }

        val polished = buildString {
            append("In a recent $roleTitle initiative, we faced the challenge referenced in \"$question\". ")
            append("My responsibility was to diagnose the bottleneck and lead a reliable fix. ")
            append("Building on my approach (${text.take(140).trimEnd('.')}), I broke the work into measurable milestones, collaborated across stakeholders, and validated edge cases early. ")
            append("As a result, we shipped on schedule with measurable improvements in reliability and team velocity.")
        }

        return InterviewEvaluationResult(
            score = score,
            strengths = strengths,
            improvements = improvements,
            polishedAnswer = polished
        )
    }

    companion object {
        private val STOP_WORDS = setOf(
            "with", "that", "this", "from", "your", "will", "have", "more", "about", "team",
            "work", "role", "they", "their", "into", "what", "when", "where", "which", "would",
            "should", "could", "there", "these", "those", "years", "experience", "ability", "strong"
        )
    }
}
