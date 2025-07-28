// 1. AppUsageWidgetProvider.kt
package com.yourpackage.usagewidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.app.usage.UsageStatsManager
import android.app.usage.UsageStats
import java.util.*
import java.text.SimpleDateFormat
import java.util.concurrent.TimeUnit

class AppUsageWidgetProvider : AppWidgetProvider() {
    
    companion object {
        private const val ACTION_UPDATE = "com.yourpackage.usagewidget.UPDATE"
        
        // Package names for the apps we want to track
        private const val INSTAGRAM_PACKAGE = "com.instagram.android"
        private const val CHROME_PACKAGE = "com.android.chrome"
        private const val NETFLIX_PACKAGE = "com.netflix.mediaclient"
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (ACTION_UPDATE == intent.action) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(
                android.content.ComponentName(context, AppUsageWidgetProvider::class.java)
            )
            onUpdate(context, appWidgetManager, appWidgetIds)
        }
    }

    private fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_layout)
        
        // Get usage stats
        val usageHelper = UsageStatsHelper(context)
        val usageData = usageHelper.getTodayUsage()
        
        // Update the widget with usage data
        views.setTextViewText(R.id.instagram_usage, "Instagram: ${formatTime(usageData.instagram)}")
        views.setTextViewText(R.id.chrome_usage, "Chrome: ${formatTime(usageData.chrome)}")
        views.setTextViewText(R.id.netflix_usage, "Netflix: ${formatTime(usageData.netflix)}")
        
        // Set up refresh button
        val updateIntent = Intent(context, AppUsageWidgetProvider::class.java).apply {
            action = ACTION_UPDATE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, updateIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.refresh_button, pendingIntent)
        
        // Update last updated time
        val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        views.setTextViewText(R.id.last_updated, "Updated: $currentTime")
        
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
    
    private fun formatTime(milliseconds: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(milliseconds)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(milliseconds) % 60
        
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m"
            else -> "0m"
        }
    }
}

// 2. UsageStatsHelper.kt
class UsageStatsHelper(private val context: Context) {
    
    data class AppUsageData(
        val instagram: Long = 0,
        val chrome: Long = 0,
        val netflix: Long = 0
    )
    
    fun getTodayUsage(): AppUsageData {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return AppUsageData()
        
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startTime = calendar.timeInMillis
        val endTime = System.currentTimeMillis()
        
        val usageStats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startTime,
            endTime
        )
        
        var instagramUsage = 0L
        var chromeUsage = 0L
        var netflixUsage = 0L
        
        for (stat in usageStats) {
            when (stat.packageName) {
                AppUsageWidgetProvider.INSTAGRAM_PACKAGE -> instagramUsage += stat.totalTimeInForeground
                AppUsageWidgetProvider.CHROME_PACKAGE -> chromeUsage += stat.totalTimeInForeground
                AppUsageWidgetProvider.NETFLIX_PACKAGE -> netflixUsage += stat.totalTimeInForeground
            }
        }
        
        return AppUsageData(instagramUsage, chromeUsage, netflixUsage)
    }
}