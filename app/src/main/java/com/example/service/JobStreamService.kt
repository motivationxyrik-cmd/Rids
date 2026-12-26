package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.export.HomeScreenHelper
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferences
import com.example.data.remote.FreeJobSource
import com.example.data.remote.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StreamRuntimeState(
    val isRunning: Boolean = false,
    val statusText: String = "Standby — toggle 24/7 stream to auto-discover roles",
    val lastSyncTime: Long = 0L,
    val totalSyncedCount: Int = 0,
    val recentLog: List<String> = emptyList()
)

class JobStreamService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var streamLoopJob: Job? = null

    private lateinit var db: AppDatabase
    private lateinit var prefs: UserPreferences
    private lateinit var networkMonitor: NetworkMonitor
    private val jobSource = FreeJobSource()

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.getInstance(applicationContext)
        prefs = UserPreferences(applicationContext)
        networkMonitor = NetworkMonitor(applicationContext)
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    prefs.setLiveStreamEnabled(false)
                }
                stopStreaming()
                return START_NOT_STICKY
            }
            ACTION_PULSE_NOW -> {
                startForegroundSafe("Polling free job feeds...")
                serviceScope.launch {
                    runSingleStreamCycle()
                }
                if (streamLoopJob == null || streamLoopJob?.isActive != true) {
                    startStreamLoop()
                }
            }
            else -> {
                startForegroundSafe("Monitoring free job feeds 24/7")
                startStreamLoop()
            }
        }
        return START_STICKY
    }

    private fun startForegroundSafe(contentText: String) {
        val notification = buildOngoingNotification(contentText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                ONGOING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(ONGOING_NOTIFICATION_ID, notification)
        }
    }

    private fun startStreamLoop() {
        streamLoopJob?.cancel()
        _runtimeState.value = _runtimeState.value.copy(
            isRunning = true,
            statusText = "24/7 Live Stream active"
        )
        HomeScreenHelper.refreshWidgets(applicationContext)

        streamLoopJob = serviceScope.launch {
            while (isActive) {
                val settings = prefs.getSettingsOnce()
                if (!settings.isLiveStreamEnabled) {
                    break
                }
                runSingleStreamCycle()
                val waitMs = settings.streamIntervalMinutes.coerceIn(1, 60) * 60_000L
                delay(waitMs)
            }
            stopStreaming()
        }
    }

    private suspend fun runSingleStreamCycle() {
        val settings = prefs.getSettingsOnce()
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val nowStr = timeFmt.format(Date())

        if (settings.offlineOnlyMode || !networkMonitor.isCurrentlyOnline()) {
            val reason = if (settings.offlineOnlyMode) "Offline-Only mode enabled" else "Waiting for internet connection"
            updateNotification("Paused — $reason")
            appendLog("[$nowStr] Paused ($reason)")
            _runtimeState.value = _runtimeState.value.copy(
                isRunning = true,
                statusText = "Standby: $reason"
            )
            return
        }

        _runtimeState.value = _runtimeState.value.copy(
            isRunning = true,
            statusText = "Streaming \"${settings.streamQuery}\"..."
        )
        updateNotification("Scanning Remotive, Arbeitnow & The Muse for \"${settings.streamQuery}\"")

        val profile = db.appDao().getResumeProfileOnce()
        val result = jobSource.fetchFreeJobs(
            query = settings.streamQuery,
            profile = profile,
            isStreamMatch = true
        )

        if (result.listings.isNotEmpty()) {
            val existingIds = db.appDao().getAllApplicationsOnce().map { it.jobUrl }.toSet()
            val topMatches = result.listings.take(25)
            db.appDao().upsertCachedListings(topMatches)

            val highMatchCount = topMatches.count { it.matchScore >= 65 && it.url !in existingIds }
            val now = System.currentTimeMillis()
            prefs.recordStreamSync(now, topMatches.size)

            val summary = "Found ${topMatches.size} roles (${highMatchCount} strong matches)"
            updateNotification("Live: $summary • Next in ${settings.streamIntervalMinutes}m")
            appendLog("[$nowStr] ${result.activeSources.joinToString("/")} -> $summary")

            _runtimeState.value = _runtimeState.value.copy(
                isRunning = true,
                statusText = "Active • $summary",
                lastSyncTime = now,
                totalSyncedCount = _runtimeState.value.totalSyncedCount + topMatches.size
            )

            if (highMatchCount > 0) {
                val topJob = topMatches.first()
                postNewMatchAlert(
                    title = "${topJob.title} (${topJob.matchScore}% match)",
                    body = "${topJob.company} • ${topJob.location} via ${topJob.source}"
                )
            }
            HomeScreenHelper.refreshWidgets(applicationContext)
        } else {
            val msg = "No new roles matched right now (${result.errors.firstOrNull() ?: "retrying next cycle"})"
            updateNotification("24/7 Stream active • Listening for \"${settings.streamQuery}\"")
            appendLog("[$nowStr] Checked feeds — $msg")
            _runtimeState.value = _runtimeState.value.copy(
                isRunning = true,
                statusText = "Listening • Checked at $nowStr",
                lastSyncTime = System.currentTimeMillis()
            )
        }
    }

    private fun appendLog(entry: String) {
        val current = _runtimeState.value.recentLog
        _runtimeState.value = _runtimeState.value.copy(
            recentLog = (listOf(entry) + current).take(12)
        )
    }

    private fun stopStreaming() {
        streamLoopJob?.cancel()
        streamLoopJob = null
        _runtimeState.value = _runtimeState.value.copy(
            isRunning = false,
            statusText = "Stream stopped — offline cache preserved"
        )
        HomeScreenHelper.refreshWidgets(applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "Foreground service dataSync OS timeout reached; pausing cleanly")
        appendLog("OS background window paused — tap Pulse or toggle Stream to resume")
        stopStreaming()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val streamChannel = NotificationChannel(
                CHANNEL_STREAM_ID,
                "24/7 Job Search Stream",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background monitoring of free open job boards"
            }
            val alertChannel = NotificationChannel(
                CHANNEL_ALERT_ID,
                "Matched Job Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when high-matching free job openings arrive"
            }
            nm.createNotificationChannel(streamChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }

    private fun buildOngoingNotification(text: String): android.app.Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("route", "jobs_search")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 101, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, JobStreamService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 102, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pulseIntent = Intent(this, JobStreamService::class.java).apply {
            action = ACTION_PULSE_NOW
        }
        val pulsePending = PendingIntent.getService(
            this, 103, pulseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_STREAM_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("CareerPilot 24/7 Job Stream")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, "Scan Now", pulsePending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun updateNotification(text: String) {
        if (!hasNotificationPermission()) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(ONGOING_NOTIFICATION_ID, buildOngoingNotification(text))
    }

    private fun postNewMatchAlert(title: String, body: String) {
        if (!hasNotificationPermission()) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val openIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("route", "jobs_search")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 104, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERT_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()
        nm.notify(ALERT_NOTIFICATION_ID, notification)
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    companion object {
        private const val TAG = "JobStreamService"
        private const val CHANNEL_STREAM_ID = "careerpilot_job_stream"
        private const val CHANNEL_ALERT_ID = "careerpilot_job_alerts"
        private const val ONGOING_NOTIFICATION_ID = 4201
        private const val ALERT_NOTIFICATION_ID = 4202

        const val ACTION_START = "com.example.action.START_STREAM"
        const val ACTION_STOP = "com.example.action.STOP_STREAM"
        const val ACTION_PULSE_NOW = "com.example.action.PULSE_STREAM"

        private val _runtimeState = MutableStateFlow(StreamRuntimeState())
        val runtimeState: StateFlow<StreamRuntimeState> = _runtimeState.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, JobStreamService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pulseNow(context: Context) {
            val intent = Intent(context, JobStreamService::class.java).apply {
                action = ACTION_PULSE_NOW
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, JobStreamService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
