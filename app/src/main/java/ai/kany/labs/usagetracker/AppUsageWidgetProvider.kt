package ai.kany.labs.usagetracker

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class AppUsageWidgetProvider : AppWidgetProvider() {
    
    companion object {
        private const val ACTION_UPDATE = "ai.kany.labs.usagetracker.UPDATE"
        
        // Color scheme
        private const val GREEN = "#4CAF50"   // 0-1 hour
        private const val YELLOW = "#FF9800"  // 1-3 hours
        private const val RED = "#F44336"     // 3+ hours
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
        // Trigger daily backup
        val backupIntent = Intent("ai.kany.labs.usagetracker.BACKUP_USAGE")
        context.sendBroadcast(backupIntent)
        
        val views = RemoteViews(context.packageName, R.layout.widget_layout)
        val usageHelper = UsageStatsHelper(context)
        val allUsageData = usageHelper.getAllUsageData()
        
        // Update top 5 apps dynamically
        val appSections = listOf(
            Triple(R.id.app1_section, R.id.app1_usage, Triple(R.id.app1_bars, R.id.app1_stats, 0)),
            Triple(R.id.app2_section, R.id.app2_usage, Triple(R.id.app2_bars, R.id.app2_stats, 1)),
            Triple(R.id.app3_section, R.id.app3_usage, Triple(R.id.app3_bars, R.id.app3_stats, 2)),
            Triple(R.id.app4_section, R.id.app4_usage, Triple(R.id.app4_bars, R.id.app4_stats, 3)),
            Triple(R.id.app5_section, R.id.app5_usage, Triple(R.id.app5_bars, R.id.app5_stats, 4))
        )
        
        // Hide all sections first
        appSections.forEach { (sectionId, _, _) ->
            views.setViewVisibility(sectionId, android.view.View.GONE)
        }
        
        // Use selected apps first, then predefined, then dynamic top apps
        val appsToShow = when {
            allUsageData.selectedApps.isNotEmpty() -> allUsageData.selectedApps
            allUsageData.predefinedApps.isNotEmpty() -> allUsageData.predefinedApps
            else -> allUsageData.topApps
        }
        
        // Update visible sections with selected apps
        appsToShow.forEachIndexed { index, appInfo ->
            if (index < appSections.size) {
                val (sectionId, usageId, barsStatsInfo) = appSections[index]
                val (barsId, statsId, _) = barsStatsInfo
                
                // Show section
                views.setViewVisibility(sectionId, android.view.View.VISIBLE)
                
                // Update app section
                updateAppSection(
                    views,
                    appInfo.usageData,
                    appInfo.appName,
                    usageId,
                    barsId,
                    statsId,
                    usageHelper
                )
            }
        }
        
        // Set up refresh button
        val updateIntent = Intent(context, AppUsageWidgetProvider::class.java).apply {
            action = ACTION_UPDATE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, updateIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.refresh_button, pendingIntent)
        
        // Set up widget click to open main app
        val mainAppIntent = Intent(context, MainActivity::class.java)
        val mainAppPendingIntent = PendingIntent.getActivity(
            context, 0, mainAppIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Make the entire widget clickable to open the app
        appSections.forEach { (sectionId, _, _) ->
            views.setOnClickPendingIntent(sectionId, mainAppPendingIntent)
        }
        
        // Also make the header clickable
        views.setOnClickPendingIntent(R.id.last_updated, mainAppPendingIntent)
        
        // Update last updated time
        val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        views.setTextViewText(R.id.last_updated, "Updated: $currentTime")
        
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
    
    private fun updateAppSection(
        views: RemoteViews,
        appData: UsageStatsHelper.AppUsageData,
        appName: String,
        usageTextId: Int,
        barsTextId: Int,
        statsTextId: Int,
        usageHelper: UsageStatsHelper
    ) {
        // 1. Today's Usage with color coding
        val todayUsageText = "$appName: ${usageHelper.formatTime(appData.todayUsage)}"
        views.setTextViewText(usageTextId, todayUsageText)
        
        val color = getUsageColor(appData.todayUsage)
        views.setTextColor(usageTextId, Color.parseColor(color))
        
        // 2. Timeline bars for last 6 days only, structured view
        val bars = createTimelineBars(appData.availableDays, appData.availableDates)
        views.setTextViewText(barsTextId, bars)
        
        // 3. High/Low statistics (only if we have data)
        val statsText = if (appData.availableDays.isNotEmpty()) {
            "High: ${appData.highestUsage.date} (${usageHelper.formatTime(appData.highestUsage.usage)}) " +
            "Low: ${appData.lowestUsage.date} (${usageHelper.formatTime(appData.lowestUsage.usage)})"
        } else {
            "No usage data available yet"
        }
        views.setTextViewText(statsTextId, statsText)
    }
    
    private fun getUsageColor(usage: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(usage)
        return when {
            hours >= 3 -> RED      // 3+ hours = red
            hours >= 1 -> YELLOW   // 1-3 hours = yellow
            else -> GREEN          // 0-1 hour = green
        }
    }
    
    private fun createTimelineBars(availableDays: List<Long>, availableDates: List<String> = emptyList()): String {
        if (availableDays.isEmpty()) {
            return "No data yet"
        }
        
        // Take only last 6 days for cleaner view
        val last6Days = availableDays.takeLast(6)
        val last6Dates = if (availableDates.isNotEmpty()) {
            availableDates.takeLast(6)
        } else {
            emptyList()
        }
        
        val maxUsage = last6Days.maxOrNull() ?: 0L
        if (maxUsage == 0L) return "No usage recorded"
        
        val result = StringBuilder()
        val maxBarLength = 6 // Shorter bars for 3-per-line layout
        val daysPerLine = 3
        
        // Process days in groups of 3 for structured layout
        last6Days.chunked(daysPerLine).forEachIndexed { lineIndex, daysChunk ->
            daysChunk.forEachIndexed { indexInChunk, usage ->
                val globalIndex = lineIndex * daysPerLine + indexInChunk
                
                val dateLabel = if (last6Dates.isNotEmpty() && globalIndex < last6Dates.size) {
                    // Convert "Jul 25" to "25" for widget space
                    last6Dates[globalIndex].split(" ").getOrNull(1) ?: "${globalIndex + 1}"
                } else {
                    "${globalIndex + 1}"
                }
                
                val intensity = (usage.toDouble() / maxUsage.toDouble())
                val barLength = (intensity * maxBarLength).toInt().coerceAtLeast(if (usage > 0) 1 else 0)
                
                // Choose bar character based on usage level (color coding via different Unicode blocks)
                val hours = TimeUnit.MILLISECONDS.toHours(usage)
                val barChar = when {
                    hours >= 3 -> "🟥"  // Red for high usage (3+ hours)
                    hours >= 1 -> "🟨"  // Yellow for medium usage (1-3 hours)  
                    usage > 0 -> "🟩"   // Green for low usage (0-1 hour)
                    else -> "⬜"        // White/empty for no usage
                }
                
                val bar = barChar.repeat(barLength)
                val padding = "⬜".repeat((maxBarLength - barLength).coerceAtLeast(0))
                
                result.append("${dateLabel.padEnd(2)}|$bar$padding")
                
                // Add space between days on same line, newline after 3 days
                if (indexInChunk < daysChunk.size - 1) {
                    result.append(" ")
                }
            }
            
            // Add newline after each group of 3 days (except the last line)
            if (lineIndex < (last6Days.size - 1) / daysPerLine) {
                result.append("\n")
            }
        }
        
        return result.toString()
    }
}