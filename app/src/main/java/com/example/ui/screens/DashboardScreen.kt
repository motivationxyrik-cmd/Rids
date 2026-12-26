package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.links.FreeCareerLinks
import com.example.data.local.ApplicationStatus
import com.example.data.local.CachedJobListingEntity
import com.example.data.local.JobApplicationEntity
import com.example.data.local.ResumeProfileEntity
import com.example.data.local.ThemeMode
import com.example.data.local.UserSettings
import com.example.service.StreamRuntimeState
import com.example.ui.components.ConnectivityStatusPill
import com.example.ui.components.MatchScoreChip
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun DashboardScreen(
    applications: List<JobApplicationEntity>,
    profile: ResumeProfileEntity,
    cachedListings: List<CachedJobListingEntity>,
    settings: UserSettings,
    isOnline: Boolean,
    streamRuntime: StreamRuntimeState,
    onNavigateToJobs: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToResume: () -> Unit,
    onNavigateToInterview: () -> Unit,
    onNavigateToHub: () -> Unit,
    onToggleTheme: (ThemeMode) -> Unit,
    onToggleStream: (Boolean) -> Unit,
    onPulseStream: () -> Unit,
    onPinWidget: () -> Unit,
    onSaveStreamMatch: (CachedJobListingEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onToggleStream(true)
    }

    val totalActive = applications.count { it.status != ApplicationStatus.ARCHIVED.name }
    val appliedCount = applications.count { it.status == ApplicationStatus.APPLIED.name || it.status == ApplicationStatus.SCREENING.name }
    val interviewCount = applications.count { it.status == ApplicationStatus.INTERVIEW.name }
    val offerCount = applications.count { it.status == ApplicationStatus.OFFER.name }
    val streamMatches = cachedListings.filter { it.isStreamMatch }.take(5)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header with Theme Switcher & Connectivity Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (profile.fullName.isNotBlank()) "Hi, ${profile.fullName.substringBefore(" ")}" else "CareerPilot",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Free, offline-ready AI career command center",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    ConnectivityStatusPill(
                        isOnline = isOnline,
                        offlineOnlyMode = settings.offlineOnlyMode,
                        isStreaming = streamRuntime.isRunning
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val nextMode = when (settings.themeMode) {
                        ThemeMode.SYSTEM -> ThemeMode.DARK
                        ThemeMode.DARK -> ThemeMode.LIGHT
                        ThemeMode.LIGHT -> ThemeMode.SYSTEM
                    }
                    IconButton(
                        onClick = { onToggleTheme(nextMode) },
                        modifier = Modifier.testTag("theme_cycle_button")
                    ) {
                        Icon(
                            imageVector = when (settings.themeMode) {
                                ThemeMode.DARK -> Icons.Rounded.DarkMode
                                ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                            },
                            contentDescription = "Theme mode: ${settings.themeMode.label}. Tap to switch."
                        )
                    }
                }
            }
        }

        // Hero Banner Card
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_dashboard_hero_1798284745724)
            } else null

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2942))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.img_dashboard_hero_1798284745724,
                        contentDescription = "CareerPilot skyline banner",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xBB0F2942),
                                        Color(0xEE0B1220)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF2DD4BF).copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "100% FREE • NO SUBSCRIPTION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF5EEAD4),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "${cachedListings.size} cached jobs",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }

                        Column {
                            Text(
                                text = "Track, Tailor & Practice Anywhere",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "All resumes, trackers, and AI coaching work offline or online with free open-access job feeds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onNavigateToSearch,
                                    modifier = Modifier.testTag("hero_find_jobs_btn")
                                ) {
                                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Find Free Jobs")
                                }
                                OutlinedButton(
                                    onClick = onNavigateToResume,
                                    border = BorderStroke(1.dp, Color(0xFF5EEAD4)),
                                    modifier = Modifier.testTag("hero_tailor_btn")
                                ) {
                                    Text("Tailor Resume", color = Color(0xFF5EEAD4))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2x2 Pipeline Metrics Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "Total Tracked",
                        value = totalActive.toString(),
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Rounded.WorkOutline,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "In Review",
                        value = appliedCount.toString(),
                        accent = StatusInfo,
                        icon = Icons.Rounded.Description,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "Interviews",
                        value = interviewCount.toString(),
                        accent = StatusWarning,
                        icon = Icons.Rounded.RecordVoiceOver,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "Offers",
                        value = offerCount.toString(),
                        accent = StatusSuccess,
                        icon = Icons.Rounded.AutoFixHigh,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 24/7 Background Job Search Streaming Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = if (streamRuntime.isRunning) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (streamRuntime.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Podcasts,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "24/7 Live Job Stream",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Target: \"${settings.streamQuery}\" • Every ${settings.streamIntervalMinutes}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.isLiveStreamEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@Switch
                                    }
                                }
                                onToggleStream(enabled)
                            },
                            modifier = Modifier.testTag("dashboard_stream_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = streamRuntime.statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (streamRuntime.recentLog.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = streamRuntime.recentLog.first(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onPulseStream,
                            modifier = Modifier.testTag("dashboard_pulse_stream_btn")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Scan Now")
                        }
                        OutlinedButton(
                            onClick = onNavigateToSearch,
                            modifier = Modifier.testTag("dashboard_configure_stream_btn")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stream Feed (${streamMatches.size})")
                        }
                    }
                }
            }
        }

        // Quick Actions Strip (incl. Home Screen Widget + Offline Downloads)
        item {
            SectionHeader(
                title = "Quick Actions",
                subtitle = "Home screen tools, exports & AI workflows"
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionCard(
                        title = "Add Application",
                        subtitle = "Log offline",
                        icon = Icons.Rounded.AddCircleOutline,
                        onClick = onNavigateToJobs,
                        modifier = Modifier.testTag("quick_add_job")
                    )
                }
                item {
                    QuickActionCard(
                        title = "Mock Interview",
                        subtitle = "STAR coach",
                        icon = Icons.Rounded.RecordVoiceOver,
                        onClick = onNavigateToInterview,
                        modifier = Modifier.testTag("quick_interview")
                    )
                }
                item {
                    QuickActionCard(
                        title = "Home Widget",
                        subtitle = "Pin to screen",
                        icon = Icons.Rounded.Widgets,
                        onClick = onPinWidget,
                        modifier = Modifier.testTag("quick_pin_widget")
                    )
                }
                item {
                    QuickActionCard(
                        title = "Export & Links",
                        subtitle = "CSV / PDF / Free",
                        icon = Icons.Rounded.Download,
                        onClick = onNavigateToHub,
                        modifier = Modifier.testTag("quick_hub")
                    )
                }
            }
        }

        // Recent Streamed Matches Preview (if any)
        if (streamMatches.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Latest Stream Matches",
                    subtitle = "Auto-cached for offline viewing",
                    trailing = {
                        AssistChip(
                            onClick = onNavigateToSearch,
                            label = { Text("See all") }
                        )
                    }
                )
            }
            items(streamMatches.take(3), key = { it.externalId }) { job ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = job.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${job.company} • ${job.location}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MatchScoreChip(job.matchScore)
                                Text(
                                    text = job.source,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        FilledTonalButton(onClick = { onSaveStreamMatch(job) }) {
                            Text("Track")
                        }
                    }
                }
            }
        }

        // Recent Tracked Applications or Editorial Empty State
        item {
            SectionHeader(
                title = "Active Pipeline",
                subtitle = "${applications.size} stored locally on device",
                trailing = {
                    if (applications.isNotEmpty()) {
                        AssistChip(onClick = onNavigateToJobs, label = { Text("Manage") })
                    }
                }
            )
        }

        if (applications.isEmpty()) {
            item {
                val emptyPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_empty_state_1798284746811)
                } else null

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = R.drawable.img_empty_state_1798284746811,
                            contentDescription = "Empty job tracker illustration",
                            placeholder = emptyPainter,
                            error = emptyPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .aspectRatio(4f / 3f)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Start your free job tracker",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Log an application manually offline or pull live remote openings from free public job boards.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onNavigateToJobs) {
                                Text("Add First Job")
                            }
                            OutlinedButton(onClick = onNavigateToSearch) {
                                Text("Browse Free Jobs")
                            }
                        }
                    }
                }
            }
        } else {
            items(applications.take(4), key = { it.id }) { app ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToJobs() },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.roleTitle,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${app.company} • ${app.workMode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (app.nextStepDate.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Next: ${app.nextStepDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            StatusBadge(app.status)
                            if (app.matchScore > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                MatchScoreChip(app.matchScore)
                            }
                        }
                    }
                }
            }
        }

        // Featured Free Career Software Links Strip
        item {
            SectionHeader(
                title = "Free Open-Access Tools",
                subtitle = "No paywalls or subscriptions required",
                trailing = {
                    AssistChip(
                        onClick = onNavigateToHub,
                        label = { Text("All Links") }
                    )
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(FreeCareerLinks.allLinks.take(6), key = { it.id }) { link ->
                    Card(
                        modifier = Modifier
                            .width(210.dp)
                            .clickable { FreeCareerLinks.openUrl(context, link.url) },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = link.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Open ${link.title}",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = link.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = link.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .width(138.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
