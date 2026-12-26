package com.example.data.remote

import android.text.Html
import android.util.Log
import com.example.data.local.CachedJobListingEntity
import com.example.data.local.ResumeProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LiveSearchFetchResult(
    val listings: List<CachedJobListingEntity>,
    val activeSources: List<String>,
    val errors: List<String>
)

class FreeJobSource {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchFreeJobs(
        query: String,
        profile: ResumeProfileEntity?,
        isStreamMatch: Boolean = false
    ): LiveSearchFetchResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        val encoded = URLEncoder.encode(cleanQuery.ifEmpty { "software" }, "UTF-8")

        coroutineScope {
            val remotiveDeferred = async { fetchRemotive(encoded, cleanQuery, profile, isStreamMatch) }
            val arbeitnowDeferred = async { fetchArbeitnow(cleanQuery, profile, isStreamMatch) }
            val museDeferred = async { fetchTheMuse(encoded, cleanQuery, profile, isStreamMatch) }

            val combined = mutableListOf<CachedJobListingEntity>()
            val sources = mutableListOf<String>()
            val errors = mutableListOf<String>()

            remotiveDeferred.await().fold(
                onSuccess = {
                    if (it.isNotEmpty()) sources += "Remotive"
                    combined += it
                },
                onFailure = { errors += "Remotive: ${it.message}" }
            )
            arbeitnowDeferred.await().fold(
                onSuccess = {
                    if (it.isNotEmpty()) sources += "Arbeitnow"
                    combined += it
                },
                onFailure = { errors += "Arbeitnow: ${it.message}" }
            )
            museDeferred.await().fold(
                onSuccess = {
                    if (it.isNotEmpty()) sources += "The Muse"
                    combined += it
                },
                onFailure = { errors += "The Muse: ${it.message}" }
            )

            val deduplicated = combined
                .distinctBy { it.externalId }
                .sortedByDescending { it.matchScore }

            LiveSearchFetchResult(
                listings = deduplicated,
                activeSources = sources,
                errors = errors
            )
        }
    }

    private fun fetchRemotive(
        encodedQuery: String,
        rawQuery: String,
        profile: ResumeProfileEntity?,
        isStreamMatch: Boolean
    ): Result<List<CachedJobListingEntity>> = runCatching {
        val url = "https://remotive.com/api/remote-jobs?search=$encodedQuery&limit=20"
        val body = executeGet(url)
        val root = JSONObject(body)
        val jobs = root.optJSONArray("jobs") ?: return@runCatching emptyList()
        val now = System.currentTimeMillis()
        val results = mutableListOf<CachedJobListingEntity>()
        for (i in 0 until jobs.length()) {
            val item = jobs.getJSONObject(i)
            val title = item.optString("title")
            val company = item.optString("company_name")
            val location = item.optString("candidate_required_location").ifBlank { "Worldwide Remote" }
            val category = item.optString("category").ifBlank { "Tech & Remote" }
            val salary = item.optString("salary").ifBlank { "Not listed" }
            val jobType = item.optString("job_type").ifBlank { "full_time" }.replace("_", " ")
            val jobUrl = item.optString("url")
            val rawDesc = stripHtml(item.optString("description")).take(800)
            val tagsArray = item.optJSONArray("tags")
            val tags = buildList {
                if (tagsArray != null) {
                    for (t in 0 until tagsArray.length()) {
                        add(tagsArray.optString(t))
                    }
                }
            }.filter { it.isNotBlank() }.joinToString(", ")

            val score = computeMatchScore(
                title = title,
                description = "$rawDesc $tags $category",
                query = rawQuery,
                profile = profile
            )

            results += CachedJobListingEntity(
                externalId = "remotive_${item.optLong("id")}",
                source = "Remotive (Free)",
                title = title,
                company = company,
                location = location,
                category = category,
                salary = salary,
                jobType = jobType,
                url = jobUrl,
                descriptionSnippet = rawDesc,
                tagsCsv = tags,
                matchScore = score,
                isStreamMatch = isStreamMatch,
                publishedAt = item.optString("publication_date").take(10),
                cachedAt = now
            )
        }
        results
    }.onFailure { Log.w("FreeJobSource", "Remotive fetch failed", it) }

    private fun fetchArbeitnow(
        rawQuery: String,
        profile: ResumeProfileEntity?,
        isStreamMatch: Boolean
    ): Result<List<CachedJobListingEntity>> = runCatching {
        val url = "https://www.arbeitnow.com/api/job-board-api"
        val body = executeGet(url)
        val root = JSONObject(body)
        val data = root.optJSONArray("data") ?: return@runCatching emptyList()
        val now = System.currentTimeMillis()
        val queryTokens = rawQuery.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }

        val results = mutableListOf<CachedJobListingEntity>()
        for (i in 0 until data.length()) {
            val item = data.getJSONObject(i)
            val title = item.optString("title")
            val company = item.optString("company_name")
            val location = item.optString("location").ifBlank { if (item.optBoolean("remote")) "Remote" else "Global" }
            val desc = stripHtml(item.optString("description")).take(800)
            val tagsArray = item.optJSONArray("tags")
            val tags = buildList {
                if (tagsArray != null) {
                    for (t in 0 until tagsArray.length()) add(tagsArray.optString(t))
                }
            }.filter { it.isNotBlank() }.joinToString(", ")

            val searchable = "$title $company $desc $tags".lowercase()
            if (queryTokens.isNotEmpty() && queryTokens.none { it in searchable }) {
                continue
            }

            val score = computeMatchScore(
                title = title,
                description = "$desc $tags",
                query = rawQuery,
                profile = profile
            )

            results += CachedJobListingEntity(
                externalId = "arbeitnow_${item.optString("slug")}",
                source = "Arbeitnow (Free)",
                title = title,
                company = company,
                location = if (item.optBoolean("remote")) "$location (Remote)" else location,
                category = "Open Tech & Business",
                salary = "See listing",
                jobType = "Full-time",
                url = item.optString("url"),
                descriptionSnippet = desc,
                tagsCsv = tags,
                matchScore = score,
                isStreamMatch = isStreamMatch,
                publishedAt = "",
                cachedAt = now
            )
            if (results.size >= 15) break
        }
        results
    }.onFailure { Log.w("FreeJobSource", "Arbeitnow fetch failed", it) }

    private fun fetchTheMuse(
        encodedQuery: String,
        rawQuery: String,
        profile: ResumeProfileEntity?,
        isStreamMatch: Boolean
    ): Result<List<CachedJobListingEntity>> = runCatching {
        val url = "https://www.themuse.com/api/public/jobs?page=1"
        val body = executeGet(url)
        val root = JSONObject(body)
        val items = root.optJSONArray("results") ?: return@runCatching emptyList()
        val now = System.currentTimeMillis()
        val queryTokens = rawQuery.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }

        val results = mutableListOf<CachedJobListingEntity>()
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            val title = item.optString("name")
            val companyObj = item.optJSONObject("company")
            val company = companyObj?.optString("name").orEmpty().ifBlank { "Company" }
            val locs = item.optJSONArray("locations")
            val location = if (locs != null && locs.length() > 0) {
                locs.getJSONObject(0).optString("name")
            } else {
                "Flexible"
            }
            val cats = item.optJSONArray("categories")
            val category = if (cats != null && cats.length() > 0) {
                cats.getJSONObject(0).optString("name")
            } else {
                "General"
            }
            val contents = stripHtml(item.optString("contents")).take(800)
            val refs = item.optJSONObject("refs")
            val jobUrl = refs?.optString("landing_page").orEmpty()

            val searchable = "$title $company $category $contents".lowercase()
            if (queryTokens.isNotEmpty() && queryTokens.none { it in searchable }) {
                continue
            }

            val score = computeMatchScore(
                title = title,
                description = "$contents $category",
                query = rawQuery,
                profile = profile
            )

            results += CachedJobListingEntity(
                externalId = "muse_${item.optLong("id")}",
                source = "The Muse (Free)",
                title = title,
                company = company,
                location = location,
                category = category,
                salary = "See listing",
                jobType = "Full-time",
                url = jobUrl,
                descriptionSnippet = contents,
                tagsCsv = category,
                matchScore = score,
                isStreamMatch = isStreamMatch,
                publishedAt = item.optString("publication_date").take(10),
                cachedAt = now
            )
            if (results.size >= 12) break
        }
        results
    }.onFailure { Log.w("FreeJobSource", "The Muse fetch failed", it) }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CareerPilot-Android/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun stripHtml(html: String): String {
        if (html.isBlank()) return ""
        return Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    companion object {
        fun computeMatchScore(
            title: String,
            description: String,
            query: String,
            profile: ResumeProfileEntity?
        ): Int {
            val hay = "$title $description".lowercase()
            val queryTokens = query.lowercase().split(Regex("[^a-z0-9+#.]+")).filter { it.length >= 2 }
            val skills = profile?.skillsCsv.orEmpty()
                .lowercase()
                .split(",", ";", "\n")
                .map { it.trim() }
                .filter { it.length >= 2 }

            var points = 35
            if (queryTokens.isNotEmpty()) {
                val queryHits = queryTokens.count { token ->
                    if (token in title.lowercase()) true else token in hay
                }
                points += (queryHits.toFloat() / queryTokens.size * 35f).toInt()
            } else {
                points += 15
            }

            if (skills.isNotEmpty()) {
                val skillHits = skills.count { it in hay }
                points += (skillHits.toFloat() / skills.size.coerceAtMost(8) * 30f).toInt().coerceAtMost(30)
            } else {
                points += 12
            }

            return points.coerceIn(20, 99)
        }
    }
}
