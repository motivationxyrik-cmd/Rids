package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiEngineResponse
import com.example.data.ai.TailoredResumeResult
import com.example.data.export.ExportManager
import com.example.data.local.JobApplicationEntity
import com.example.data.local.ResumeProfileEntity
import com.example.ui.AsyncState
import com.example.ui.components.EngineBadge
import com.example.ui.components.MatchScoreChip
import com.example.ui.components.SectionHeader
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResumeTailorScreen(
    profile: ResumeProfileEntity,
    applications: List<JobApplicationEntity>,
    prefillAppId: Long?,
    tailorState: AsyncState<AiEngineResponse<TailoredResumeResult>>,
    onSaveProfile: (ResumeProfileEntity) -> Unit,
    onTailor: (roleTitle: String, company: String, jobDescription: String, linkedAppId: Long?) -> Unit,
    onDownloadMarkdown: (JobApplicationEntity?) -> Unit,
    onDownloadHtml: (JobApplicationEntity?) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var profileExpanded by rememberSaveable { mutableStateOf(profile.fullName.isBlank() && profile.skillsCsv.isBlank()) }
    var fullName by remember(profile.updatedAt) { mutableStateOf(profile.fullName) }
    var headline by remember(profile.updatedAt) { mutableStateOf(profile.headline) }
    var email by remember(profile.updatedAt) { mutableStateOf(profile.email) }
    var phone by remember(profile.updatedAt) { mutableStateOf(profile.phone) }
    var location by remember(profile.updatedAt) { mutableStateOf(profile.location) }
    var skillsCsv by remember(profile.updatedAt) { mutableStateOf(profile.skillsCsv) }
    var summary by remember(profile.updatedAt) { mutableStateOf(profile.summary) }
    var experience by remember(profile.updatedAt) { mutableStateOf(profile.experienceText) }
    var education by remember(profile.updatedAt) { mutableStateOf(profile.educationText) }

    var selectedAppId by rememberSaveable { mutableStateOf<Long?>(prefillAppId) }
    var targetRole by rememberSaveable { mutableStateOf("") }
    var targetCompany by rememberSaveable { mutableStateOf("") }
    var targetJobDesc by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(prefillAppId, applications) {
        if (prefillAppId != null) {
            applications.firstOrNull { it.id == prefillAppId }?.let { app ->
                selectedAppId = app.id
                targetRole = app.roleTitle
                targetCompany = app.company
                targetJobDesc = app.jobDescription
            }
        }
    }

    val linkedApp = remember(selectedAppId, applications) {
        applications.firstOrNull { it.id == selectedAppId }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("resume_tailor_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Resume Tailor",
                subtitle = "Offline ATS matching & free cloud refinement",
                trailing = {
                    AssistChip(
                        onClick = { profileExpanded = !profileExpanded },
                        leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (profileExpanded) "Hide Profile" else "Edit Profile") }
                    )
                }
            )
        }

        // Master Resume Profile Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.fullName.ifBlank { "Master Resume Profile" },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = profile.headline.ifBlank { "Tap Edit Profile to store your skills & experience offline" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (profile.skillsCsv.isNotBlank()) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Profile saved", tint = StatusSuccess)
                        }
                    }

                    if (profileExpanded) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = headline,
                            onValueChange = { headline = it },
                            label = { Text("Headline (e.g. Android & Kotlin Engineer)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = location,
                                onValueChange = { location = it },
                                label = { Text("Location") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = skillsCsv,
                            onValueChange = { skillsCsv = it },
                            label = { Text("Core Skills (comma separated)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = summary,
                            onValueChange = { summary = it },
                            label = { Text("Professional Summary") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = experience,
                            onValueChange = { experience = it },
                            label = { Text("Experience Highlights (one bullet per line)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = education,
                            onValueChange = { education = it },
                            label = { Text("Education & Certifications") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onSaveProfile(
                                        profile.copy(
                                            fullName = fullName.trim(),
                                            headline = headline.trim(),
                                            email = email.trim(),
                                            phone = phone.trim(),
                                            location = location.trim(),
                                            skillsCsv = skillsCsv.trim(),
                                            summary = summary.trim(),
                                            experienceText = experience.trim(),
                                            educationText = education.trim()
                                        )
                                    )
                                    profileExpanded = false
                                },
                                modifier = Modifier.weight(1f).testTag("save_profile_btn")
                            ) {
                                Text("Save Master Resume")
                            }
                            OutlinedButton(
                                onClick = { onDownloadHtml(null) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export HTML")
                            }
                        }
                    }
                }
            }
        }

        // Pick a Tracked Job Shortcut Chips
        if (applications.isNotEmpty()) {
            item {
                Text("Prefill from Tracked Applications", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(applications, key = { it.id }) { app ->
                        FilterChip(
                            selected = selectedAppId == app.id,
                            onClick = {
                                selectedAppId = app.id
                                targetRole = app.roleTitle
                                targetCompany = app.company
                                targetJobDesc = app.jobDescription
                            },
                            label = { Text("${app.company}: ${app.roleTitle}") }
                        )
                    }
                }
            }
        }

        // Target Job Inputs
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetRole,
                            onValueChange = { targetRole = it },
                            label = { Text("Target Role") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("tailor_role_input")
                        )
                        OutlinedTextField(
                            value = targetCompany,
                            onValueChange = { targetCompany = it },
                            label = { Text("Company") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("tailor_company_input")
                        )
                    }
                    OutlinedTextField(
                        value = targetJobDesc,
                        onValueChange = { targetJobDesc = it },
                        label = { Text("Paste Job Description *") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("tailor_jd_input")
                    )
                    Button(
                        onClick = {
                            onTailor(targetRole, targetCompany, targetJobDesc, selectedAppId)
                        },
                        enabled = tailorState !is AsyncState.Loading,
                        modifier = Modifier.fillMaxWidth().testTag("run_tailor_btn")
                    ) {
                        if (tailorState is AsyncState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyzing ATS & Tailoring...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tailor Resume & Cover Letter")
                        }
                    }
                }
            }
        }

        // Result Display
        when (tailorState) {
            is AsyncState.Error -> {
                item {
                    Text(tailorState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is AsyncState.Success -> {
                val resp = tailorState.value
                val res = resp.data
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EngineBadge(resp.engineLabel, resp.isCloudAi)
                                MatchScoreChip(res.matchScore)
                            }

                            if (res.matchedKeywords.isNotEmpty()) {
                                Text("Matched Keywords", style = MaterialTheme.typography.labelLarge, color = StatusSuccess)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    res.matchedKeywords.forEach { kw ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = StatusSuccess.copy(alpha = 0.14f)
                                        ) {
                                            Text(kw, style = MaterialTheme.typography.labelMedium, color = StatusSuccess, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                            }

                            if (res.missingKeywords.isNotEmpty()) {
                                Text("Keywords to Add If Applicable", style = MaterialTheme.typography.labelLarge, color = StatusWarning)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    res.missingKeywords.forEach { kw ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = StatusWarning.copy(alpha = 0.14f)
                                        ) {
                                            Text(kw, style = MaterialTheme.typography.labelMedium, color = StatusWarning, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                            }

                            Text("Tailored Professional Summary", style = MaterialTheme.typography.titleSmall)
                            Text(res.tailoredSummary, style = MaterialTheme.typography.bodyMedium)

                            Text("Tailored Impact Bullets", style = MaterialTheme.typography.titleSmall)
                            res.tailoredBullets.forEach { bullet ->
                                Text("• $bullet", style = MaterialTheme.typography.bodySmall)
                            }

                            Text("Custom Cover Letter", style = MaterialTheme.typography.titleSmall)
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Text(
                                    text = res.coverLetter,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }

                            val previewApp = linkedApp ?: JobApplicationEntity(
                                company = targetCompany.ifBlank { "TargetCompany" },
                                roleTitle = targetRole.ifBlank { "TargetRole" },
                                tailoredSummary = res.tailoredSummary,
                                tailoredBullets = res.tailoredBullets.joinToString("\n") { "• $it" },
                                coverLetter = res.coverLetter,
                                matchScore = res.matchScore
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val md = ExportManager.buildResumeMarkdown(profile, previewApp)
                                        clipboard.setText(AnnotatedString(md))
                                        onNotify("Copied tailored resume to clipboard")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy")
                                }
                                Button(
                                    onClick = { onDownloadHtml(previewApp) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Save HTML")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onDownloadMarkdown(previewApp) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Save .MD")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val html = ExportManager.buildResumeHtml(profile, previewApp)
                                        ExportManager.shareFile(context, "Tailored_Resume.html", "text/html", html)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Share")
                                }
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}
