package com.example.data.links

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

enum class LinkCategory(val label: String) {
    JOB_BOARDS("Free Job Boards"),
    RESUME_TOOLS("Open Resume Tools"),
    INTERVIEW_PREP("Free Interview Prep"),
    SALARY_RESEARCH("Salary & Company Data")
}

data class FreeSoftwareLink(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val category: LinkCategory,
    val badge: String
)

object FreeCareerLinks {

    val allLinks: List<FreeSoftwareLink> = listOf(
        // Free Job Boards
        FreeSoftwareLink(
            id = "remotive",
            title = "Remotive",
            subtitle = "Curated remote tech, product, and support jobs — zero paywall",
            url = "https://remotive.com/remote-jobs",
            category = LinkCategory.JOB_BOARDS,
            badge = "100% Free"
        ),
        FreeSoftwareLink(
            id = "arbeitnow",
            title = "Arbeitnow",
            subtitle = "Open remote & European/global tech job board without registration",
            url = "https://www.arbeitnow.com/",
            category = LinkCategory.JOB_BOARDS,
            badge = "No Login"
        ),
        FreeSoftwareLink(
            id = "weworkremotely",
            title = "We Work Remotely",
            subtitle = "Large free remote job community across engineering, design, and ops",
            url = "https://weworkremotely.com/",
            category = LinkCategory.JOB_BOARDS,
            badge = "Free Board"
        ),
        FreeSoftwareLink(
            id = "usajobs",
            title = "USAJOBS / Public Service",
            subtitle = "Official free government & public sector career portal",
            url = "https://www.usajobs.gov/",
            category = LinkCategory.JOB_BOARDS,
            badge = "Public"
        ),
        FreeSoftwareLink(
            id = "ycombinator",
            title = "Work at a Startup (YC)",
            subtitle = "Direct applications to startups with transparent equity & salary",
            url = "https://www.workatastartup.com/",
            category = LinkCategory.JOB_BOARDS,
            badge = "Direct Apply"
        ),

        // Open Resume Tools
        FreeSoftwareLink(
            id = "rxresume",
            title = "Reactive Resume",
            subtitle = "Free, open-source, privacy-first resume builder with PDF export",
            url = "https://rxresu.me/",
            category = LinkCategory.RESUME_TOOLS,
            badge = "Open Source"
        ),
        FreeSoftwareLink(
            id = "jsonresume",
            title = "JSON Resume",
            subtitle = "Open standard schema for portable, ATS-clean resumes",
            url = "https://jsonresume.org/",
            category = LinkCategory.RESUME_TOOLS,
            badge = "Open Standard"
        ),
        FreeSoftwareLink(
            id = "overleaf",
            title = "Overleaf Resume Templates",
            subtitle = "Free LaTeX ATS-friendly resume templates (Jake's Resume, Deedy)",
            url = "https://www.overleaf.com/latex/templates/tagged/cv",
            category = LinkCategory.RESUME_TOOLS,
            badge = "Free Tier"
        ),
        FreeSoftwareLink(
            id = "typst",
            title = "Typst Universe CV",
            subtitle = "Modern open-source typesetting templates for clean PDF resumes",
            url = "https://typst.app/universe/search/?kind=templates",
            category = LinkCategory.RESUME_TOOLS,
            badge = "Open Source"
        ),

        // Free Interview Prep
        FreeSoftwareLink(
            id = "techinterview",
            title = "Tech Interview Handbook",
            subtitle = "Free open-source guide covering algorithms, behavioral & negotiation",
            url = "https://www.techinterviewhandbook.org/",
            category = LinkCategory.INTERVIEW_PREP,
            badge = "Open Source"
        ),
        FreeSoftwareLink(
            id = "neetcode",
            title = "NeetCode Roadmap",
            subtitle = "Free structured coding interview roadmap & pattern explanations",
            url = "https://neetcode.io/roadmap",
            category = LinkCategory.INTERVIEW_PREP,
            badge = "Free Tier"
        ),
        FreeSoftwareLink(
            id = "sysdesign",
            title = "System Design Primer",
            subtitle = "Community open-source GitHub guide for scalable architecture interviews",
            url = "https://github.com/donnemartin/system-design-primer",
            category = LinkCategory.INTERVIEW_PREP,
            badge = "GitHub Free"
        ),
        FreeSoftwareLink(
            id = "pramp",
            title = "Exponent / Pramp Peer Prep",
            subtitle = "Free peer-to-peer mock interview practice sessions",
            url = "https://www.tryexponent.com/practice",
            category = LinkCategory.INTERVIEW_PREP,
            badge = "Free Mock"
        ),

        // Salary & Company Data
        FreeSoftwareLink(
            id = "levelsfyi",
            title = "Levels.fyi Compensation",
            subtitle = "Free verified tech & product salary bands by level and location",
            url = "https://www.levels.fyi/",
            category = LinkCategory.SALARY_RESEARCH,
            badge = "Free Data"
        ),
        FreeSoftwareLink(
            id = "bls",
            title = "U.S. BLS Occupational Outlook",
            subtitle = "Free public median pay, job growth outlook & role descriptions",
            url = "https://www.bls.gov/ooh/",
            category = LinkCategory.SALARY_RESEARCH,
            badge = "Public Data"
        )
    )

    fun buildDynamicSearchLinks(query: String): List<Pair<String, String>> {
        val q = URLEncoder.encode(query.ifBlank { "software engineer" }, "UTF-8")
        return listOf(
            "Indeed Search" to "https://www.indeed.com/jobs?q=$q",
            "LinkedIn Jobs" to "https://www.linkedin.com/jobs/search/?keywords=$q",
            "Remotive Live" to "https://remotive.com/remote-jobs?search=$q",
            "Wellfound" to "https://wellfound.com/jobs?q=$q",
            "Glassdoor" to "https://www.glassdoor.com/Job/jobs.htm?sc.keyword=$q"
        )
    }

    fun openUrl(context: Context, url: String): Boolean {
        if (url.isBlank()) return false
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
