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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiEngineResponse
import com.example.data.ai.InterviewEvaluationResult
import com.example.data.local.InterviewSessionEntity
import com.example.data.local.JobApplicationEntity
import com.example.ui.AsyncState
import com.example.ui.components.EngineBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.StatusSuccess

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterviewPrepScreen(
    applications: List<JobApplicationEntity>,
    sessions: List<InterviewSessionEntity>,
    prefillAppId: Long?,
    genState: AsyncState<String>,
    evalState: AsyncState<AiEngineResponse<InterviewEvaluationResult>>,
    onGenerateQuestions: (role: String, company: String, category: String, jd: String) -> Unit,
    onEvaluateAnswer: (InterviewSessionEntity, String) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDownloadStudyGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    var roleTitle by rememberSaveable { mutableStateOf("") }
    var company by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("Behavioral") }
    var jobDesc by rememberSaveable { mutableStateOf("") }
    var activePracticeId by rememberSaveable { mutableStateOf<Long?>(null) }
    var draftAnswer by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(prefillAppId, applications) {
        if (prefillAppId != null) {
            applications.firstOrNull { it.id == prefillAppId }?.let { app ->
                roleTitle = app.roleTitle
                company = app.company
                jobDesc = app.jobDescription
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("interview_prep_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Interview Coach",
                subtitle = "Offline STAR practice bank & answer feedback",
                trailing = {
                    if (sessions.isNotEmpty()) {
                        AssistChip(
                            onClick = onDownloadStudyGuide,
                            leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Guide .MD") }
                        )
                    }
                }
            )
        }

        if (applications.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(applications, key = { it.id }) { app ->
                        FilterChip(
                            selected = company == app.company && roleTitle == app.roleTitle,
                            onClick = {
                                roleTitle = app.roleTitle
                                company = app.company
                                jobDesc = app.jobDescription
                            },
                            label = { Text("${app.company} • ${app.roleTitle}") }
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = roleTitle,
                            onValueChange = { roleTitle = it },
                            label = { Text("Role Title") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("interview_role_input")
                        )
                        OutlinedTextField(
                            value = company,
                            onValueChange = { company = it },
                            label = { Text("Company") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Behavioral", "Technical", "System Design").forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    Button(
                        onClick = { onGenerateQuestions(roleTitle, company, selectedCategory, jobDesc) },
                        enabled = genState !is AsyncState.Loading,
                        modifier = Modifier.fillMaxWidth().testTag("generate_questions_btn")
                    ) {
                        if (genState is AsyncState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating Questions...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Practice Deck")
                        }
                    }

                    if (genState is AsyncState.Success) {
                        Text(genState.value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    } else if (genState is AsyncState.Error) {
                        Text(genState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (sessions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Ready for mock interview coaching", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Enter any role above and tap Generate Practice Deck. Questions and STAR coaching work both online and completely offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                val isEditing = activePracticeId == session.id
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (session.isCompleted) StatusSuccess.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = session.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                if (session.isCompleted) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("${session.score}/100", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                                    }
                                }
                            }
                            IconButton(onClick = { onDeleteSession(session.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete question", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Text(session.question, style = MaterialTheme.typography.titleMedium)

                        if (session.sampleStarOutline.isNotBlank()) {
                            Text(
                                text = "STAR Hint: ${session.sampleStarOutline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isEditing) {
                            OutlinedTextField(
                                value = draftAnswer,
                                onValueChange = { draftAnswer = it },
                                label = { Text("Draft your STAR response (Situation, Task, Action, Result)") },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth().testTag("practice_answer_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onEvaluateAnswer(session, draftAnswer) },
                                    enabled = evalState !is AsyncState.Loading,
                                    modifier = Modifier.weight(1f).testTag("evaluate_answer_btn")
                                ) {
                                    if (evalState is AsyncState.Loading) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Coaching...")
                                    } else {
                                        Text("Get STAR Feedback")
                                    }
                                }
                                OutlinedButton(onClick = { activePracticeId = null }) {
                                    Text("Close")
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    activePracticeId = session.id
                                    draftAnswer = session.userAnswer
                                }
                            ) {
                                Text(if (session.userAnswer.isBlank()) "Practice Answer" else "Edit Practice Answer")
                            }
                        }

                        if (session.aiFeedback.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Saved Coach Feedback (${session.score}/100)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(session.aiFeedback, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        if (isEditing && evalState is AsyncState.Success) {
                            EngineBadge(evalState.value.engineLabel, evalState.value.isCloudAi)
                        }
                    }
                }
            }
        }
    }
}
