package ai.kany.labs.usagetracker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.usage.UsageStatsManager
import java.util.*

class UsageBackupReceiver : BroadcastReceiver() {
    
    
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "ai.kany.labs.usagetracker.BACKUP_USAGE" -> {
                backupTodayUsage(context)
            }
        }
    }
    
    private fun backupTodayUsage(context: Context) {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return
        
        val storage = UsageDataStorage(context)
        val calendar = Calendar.getInstance()
        
        // Get today's data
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
        
        val todayDate = storage.getTodayDateString()
        
        // Store all apps with any usage
        for (stat in usageStats) {
            if (stat.totalTimeInForeground > 0) {
                storage.storeAppUsage(todayDate, stat.packageName, stat.totalTimeInForeground)
            }
        }
    }
}