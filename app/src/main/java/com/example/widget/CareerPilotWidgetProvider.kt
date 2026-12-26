package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.ApplicationStatus
import com.example.service.JobStreamService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CareerPilotWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val apps = AppDatabase.getInstance(context).appDao().getAllApplicationsOnce()
                val total = apps.count { it.status != ApplicationStatus.ARCHIVED.name }
                val interviews = apps.count { it.status == ApplicationStatus.INTERVIEW.name }
                val offers = apps.count { it.status == ApplicationStatus.OFFER.name }
                val streaming = JobStreamService.runtimeState.value.isRunning

                for (appWidgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_careerpilot)
                    views.setTextViewText(R.id.widget_total_count, total.toString())
                    views.setTextViewText(R.id.widget_interview_count, interviews.toString())
                    views.setTextViewText(R.id.widget_offer_count, offers.toString())
                    views.setTextViewText(
                        R.id.widget_stream_badge,
                        if (streaming) "24/7 LIVE" else "OFFLINE READY"
                    )

                    views.setOnClickPendingIntent(
                        R.id.widget_root,
                        buildLaunchPendingIntent(context, "dashboard", 201)
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_jobs,
                        buildLaunchPendingIntent(context, "jobs_add", 202)
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_tailor,
                        buildLaunchPendingIntent(context, "resume", 203)
                    )

                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildLaunchPendingIntent(
        context: Context,
        route: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra("route", route)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
