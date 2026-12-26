package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiEngineResponse
import com.example.data.ai.JobSearchStrategyResult
import com.example.data.links.FreeCareerLinks
import com.example.data.local.ApplicationStatus
import com.example.data.local.CachedJobListingEntity
import com.example.data.local.JobApplicationEntity
import com.example.data.local.UserSettings
import com.example.data.local.WorkMode
import com.example.service.StreamRuntimeState
import com.example.ui.AsyncState
import com.example.ui.components.EngineBadge
import com.example.ui.components.MatchScoreChip
import com.example.ui.components.StatusBadge

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JobsScreen(
    initialTab: Int,
    openAddDialogInitially: Boolean,
    applications: List<JobApplicationEntity>,
    cachedListings: List<CachedJobListingEntity>,
    settings: UserSettings,
    isOnline: Boolean,
    searchLoading: Boolean,
    searchSourceStatus: String,
    strategyState: AsyncState<AiEngineResponse<JobSearchStrategyResult>>,
    streamRuntime: StreamRuntimeState,
    onSaveApplication: (JobApplicationEntity) -> Unit,
    onUpdateStatus: (JobApplicationEntity, ApplicationStatus) -> Unit,
    onDeleteApplication: (Long) -> Unit,
    onSearchFreeJobs: (String) -> Unit,
    onGenerateStrategy: (String) -> Unit,
    onSaveListingToTracker: (CachedJobListingEntity) -> Unit,
    onToggleStream: (Boolean, String?, Int?) -> Unit,
    onUpdateStreamConfig: (String, Int) -> Unit,
    onPulseStream: () -> Unit,
    onTailorForApp: (Long) -> Unit,
    onInterviewForApp: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    var statusFilter by rememberSaveable { mutableStateOf("ALL") }
    var trackerQuery by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf(settings.streamQuery) }
    var editingApp by remember { mutableStateOf<JobApplicationEntity?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var detailApp by remember { mutableStateOf<JobApplicationEntity?>(null) }

    LaunchedEffect(initialTab) {
        selectedTab = initialTab
    }
    LaunchedEffect(openAddDialogInitially) {
        if (openAddDialogInitially) {
            selectedTab = 0
            editingApp = null
            showEditDialog = true
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingApp = null
                        showEditDialog = true
                    },
                    modifier = Modifier.testTag("add_application_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Job Application")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tab_tracker")
                ) {
                    Text("Tracker (${applications.size})")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tab_free_search")
                ) {
                    Text("Free Search & Stream")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedTab == 0) {
                // TRACKER TAB
                OutlinedTextField(
                    value = trackerQuery,
                    onValueChange = { trackerQuery = it },
                    label = { Text("Filter tracked roles or companies") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracker_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = statusFilter == "ALL",
                            onClick = { statusFilter = "ALL" },
                            label = { Text("All") }
                        )
                    }
                    items(ApplicationStatus.entries) { st ->
                        FilterChip(
                            selected = statusFilter == st.name,
                            onClick = { statusFilter = st.name },
                            label = { Text(st.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                val filteredApps = remember(applications, statusFilter, trackerQuery) {
                    applications.filter { app ->
                        val matchesStatus = statusFilter == "ALL" || app.status == statusFilter
                        val q = trackerQuery.trim().lowercase()
                        val matchesQuery = q.isEmpty() ||
                            app.roleTitle.lowercase().contains(q) ||
                            app.company.lowercase().contains(q) ||
                            app.location.lowercase().contains(q)
                        matchesStatus && matchesQuery
                    }
                }

                if (filteredApps.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No matching applications",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap + to log an application offline, or switch to Free Search & Stream to discover openings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredApps, key = { it.id }) { app ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { detailApp = app },
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = app.roleTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${app.company} • ${app.location} (${app.workMode})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusBadge(app.status)
                                    }

                                    if (app.salaryRange.isNotBlank() || app.matchScore > 0 || app.nextStepDate.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (app.matchScore > 0) MatchScoreChip(app.matchScore)
                                            if (app.salaryRange.isNotBlank()) {
                                                Text(
                                                    text = app.salaryRange,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (app.nextStepDate.isNotBlank()) {
                                                Text(
                                                    text = "Next: ${app.nextStepDate}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FilledTonalButton(
                                            onClick = { onTailorForApp(app.id) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Tailor")
                                        }
                                        OutlinedButton(
                                            onClick = { onInterviewForApp(app.id) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Prep")
                                        }
                                        IconButton(onClick = {
                                            editingApp = app
                                            showEditDialog = true
                                        }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${app.company}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // FREE JOB SEARCH & 24/7 STREAMING TAB
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search roles or keywords (e.g. Kotlin, Product, Data)") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_job_search_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onSearchFreeJobs(searchQuery) },
                                enabled = !searchLoading,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("search_free_jobs_btn")
                            ) {
                                if (searchLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("Search Free APIs")
                            }
                            FilledTonalButton(
                                onClick = { onGenerateStrategy(searchQuery) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_strategy_btn")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AI Strategy")
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isOnline && !settings.offlineOnlyMode) searchSourceStatus else "Offline — browsing ${cachedListings.size} cached free job listings",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // 24/7 Background Streaming Config Panel
                    item {
                        var streamInterval by remember(settings.streamIntervalMinutes) {
                            mutableStateOf(settings.streamIntervalMinutes)
                        }
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Podcasts,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text("24/7 Background Streaming", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = streamRuntime.statusText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = settings.isLiveStreamEnabled,
                                        onCheckedChange = { enabled ->
                                            onToggleStream(enabled, searchQuery, streamInterval)
                                        },
                                        modifier = Modifier.testTag("search_stream_switch")
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Poll Interval",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1, 5, 15, 30).forEach { mins ->
                                        FilterChip(
                                            selected = streamInterval == mins,
                                            onClick = {
                                                streamInterval = mins
                                                onUpdateStreamConfig(searchQuery, mins)
                                            },
                                            label = { Text("${mins}m") }
                                        )
                                    }
                                    AssistChip(
                                        onClick = onPulseStream,
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Pulse Now") }
                                    )
                                }

                                if (streamRuntime.recentLog.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    streamRuntime.recentLog.take(3).forEach { logLine ->
                                        Text(
                                            text = logLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Dynamic Free Job Board Web Launchers
                    item {
                        Text(
                            text = "Open Free Search Directly On",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(FreeCareerLinks.buildDynamicSearchLinks(searchQuery)) { (label, url) ->
                                AssistChip(
                                    onClick = { FreeCareerLinks.openUrl(context, url) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    // AI Search Strategy Output
                    if (strategyState !is AsyncState.Idle) {
                        item {
                            when (strategyState) {
                                is AsyncState.Loading -> {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("Building AI search strategy & Boolean query...")
                                        }
                                    }
                                }
                                is AsyncState.Error -> {
                                    Text(strategyState.message, color = MaterialTheme.colorScheme.error)
                                }
                                is AsyncState.Success -> {
                                    val resp = strategyState.value
                                    val s = resp.data
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            EngineBadge(resp.engineLabel, resp.isCloudAi)
                                            Text("Target Titles: ${s.targetRoles.joinToString(", ")}", style = MaterialTheme.typography.titleSmall)
                                            Text("Boolean Query: ${s.booleanSearchQuery}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            Text("Priority Keywords: ${s.topKeywords.joinToString(" • ")}", style = MaterialTheme.typography.bodySmall)
                                            s.actionChecklist.forEach { step ->
                                                Text("• $step", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                                AsyncState.Idle -> Unit
                            }
                        }
                    }

                    // Cached & Live Listings
                    if (cachedListings.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("No cached jobs yet", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Tap \"Search Free APIs\" or enable \"24/7 Background Streaming\" to pull free remote/tech jobs from Remotive, Arbeitnow, and The Muse and cache them offline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(cachedListings, key = { it.externalId }) { listing ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = listing.title,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "${listing.company} • ${listing.location}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        MatchScoreChip(listing.matchScore)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${listing.source} • ${listing.salary.ifBlank { listing.jobType }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (listing.descriptionSnippet.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = listing.descriptionSnippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onSaveListingToTracker(listing) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Save Offline")
                                        }
                                        OutlinedButton(
                                            onClick = { FreeCareerLinks.openUrl(context, listing.url) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Apply Free")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Application Dialog
    if (showEditDialog) {
        JobApplicationEditDialog(
            initial = editingApp,
            onDismiss = { showEditDialog = false },
            onSave = { saved ->
                onSaveApplication(saved)
                showEditDialog = false
            }
        )
    }

    // Application Detail Bottom Sheet
    detailApp?.let { app ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { detailApp = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.roleTitle, style = MaterialTheme.typography.headlineSmall)
                        Text("${app.company} • ${app.location} (${app.workMode})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        onDeleteApplication(app.id)
                        detailApp = null
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete application", tint = MaterialTheme.colorScheme.error)
                    }
                }

                Text("Update Stage", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApplicationStatus.entries.forEach { st ->
                        FilterChip(
                            selected = app.status == st.name,
                            onClick = {
                                onUpdateStatus(app, st)
                                detailApp = app.copy(status = st.name)
                            },
                            label = { Text(st.label) }
                        )
                    }
                }

                if (app.notes.isNotBlank()) {
                    Text("Notes: ${app.notes}", style = MaterialTheme.typography.bodySmall)
                }
                if (app.jobDescription.isNotBlank()) {
                    Text("Job Description Snapshot:", style = MaterialTheme.typography.labelMedium)
                    Text(
                        app.jobDescription.take(450),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            detailApp = null
                            onTailorForApp(app.id)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Tailor Resume")
                    }
                    FilledTonalButton(
                        onClick = {
                            detailApp = null
                            onInterviewForApp(app.id)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Interview Prep")
                    }
                }
                if (app.jobUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { FreeCareerLinks.openUrl(context, app.jobUrl) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Job Posting")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JobApplicationEditDialog(
    initial: JobApplicationEntity?,
    onDismiss: () -> Unit,
    onSave: (JobApplicationEntity) -> Unit
) {
    var company by remember { mutableStateOf(initial?.company ?: "") }
    var role by remember { mutableStateOf(initial?.roleTitle ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "Remote") }
    var workMode by remember { mutableStateOf(initial?.workMode ?: WorkMode.REMOTE.label) }
    var salary by remember { mutableStateOf(initial?.salaryRange ?: "") }
    var status by remember {
        mutableStateOf(
            ApplicationStatus.entries.firstOrNull { it.name == initial?.status } ?: ApplicationStatus.APPLIED
        )
    }
    var jobUrl by remember { mutableStateOf(initial?.jobUrl ?: "") }
    var nextDate by remember { mutableStateOf(initial?.nextStepDate ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var jobDescription by remember { mutableStateOf(initial?.jobDescription ?: "") }
    var statusDropdownOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Log Job Application" else "Edit Application") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    OutlinedTextField(
                        value = company,
                        onValueChange = { company = it },
                        label = { Text("Company *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("dialog_company_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = { Text("Role Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("dialog_role_input")
                    )
                }
                item {
                    ExposedDropdownMenuBox(
                        expanded = statusDropdownOpen,
                        onExpandedChange = { statusDropdownOpen = it }
                    ) {
                        OutlinedTextField(
                            value = status.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Stage") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusDropdownOpen) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = statusDropdownOpen,
                            onDismissRequest = { statusDropdownOpen = false }
                        ) {
                            ApplicationStatus.entries.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.label) },
                                    onClick = {
                                        status = st
                                        statusDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it },
                            label = { Text("Location") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = salary,
                            onValueChange = { salary = it },
                            label = { Text("Salary") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkMode.entries.forEach { wm ->
                            FilterChip(
                                selected = workMode == wm.label,
                                onClick = { workMode = wm.label },
                                label = { Text(wm.label) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = nextDate,
                        onValueChange = { nextDate = it },
                        label = { Text("Follow-up / Interview Date") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = jobUrl,
                        onValueChange = { jobUrl = it },
                        label = { Text("Job Posting URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = jobDescription,
                        onValueChange = { jobDescription = it },
                        label = { Text("Job Description (for ATS tailoring)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Contacts") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entity = (initial ?: JobApplicationEntity(company = company, roleTitle = role)).copy(
                        company = company.trim(),
                        roleTitle = role.trim(),
                        location = location.trim().ifBlank { "Remote" },
                        workMode = workMode,
                        salaryRange = salary.trim(),
                        status = status.name,
                        jobUrl = jobUrl.trim(),
                        jobDescription = jobDescription.trim(),
                        notes = notes.trim(),
                        nextStepDate = nextDate.trim()
                    )
                    onSave(entity)
                },
                enabled = company.isNotBlank() && role.isNotBlank(),
                modifier = Modifier.testTag("dialog_save_job_btn")
            ) {
                Text("Save Offline")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
