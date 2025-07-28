package ai.kany.labs.usagetracker

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class UsageStatsHelper(private val context: Context) {
    
    data class AppUsageData(
        val todayUsage: Long = 0,
        val availableDays: List<Long> = emptyList(),
        val availableDates: List<String> = emptyList(),
        val highestUsage: UsageRecord = UsageRecord(),
        val lowestUsage: UsageRecord = UsageRecord(),
        val dataStartDate: String = ""
    )
    
    data class UsageRecord(
        val date: String = "",
        val usage: Long = 0
    )
    
    data class AppInfo(
        val packageName: String,
        val appName: String,
        val usageData: AppUsageData
    )
    
    data class AllAppsUsageData(
        val topApps: List<AppInfo> = emptyList(),
        val predefinedApps: List<AppInfo> = emptyList(),
        val selectedApps: List<AppInfo> = emptyList(),
        val isDynamicMode: Boolean = false
    )
    
    companion object {
        // Predefined apps to always check for
        val PREDEFINED_APPS = mapOf(
            "com.instagram.android" to "Instagram",
            "com.whatsapp" to "WhatsApp", 
            "com.netflix.mediaclient" to "Netflix",
            "com.android.chrome" to "Chrome",
            "com.nis.app" to "Inshorts",
            "com.google.android.apps.searchlite" to "Google Go", // Google Discover/Go
            "com.google.android.googlequicksearchbox" to "Google" // Main Google app with Discover
        )
    }
    
    fun getAllUsageData(): AllAppsUsageData {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return AllAppsUsageData()
        
        val storage = UsageDataStorage(context)
        val calendar = Calendar.getInstance()
        
        // Collect all app usage across all days
        val allAppUsage = mutableMapOf<String, MutableMap<String, Long>>()
        var foundAnyData = false
        
        for (daysAgo in 0..13) {
            calendar.time = Date()
            calendar.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val dateString = storage.getDateString(daysAgo)
            val displayDate = storage.formatDateForDisplay(dateString)
            
            // Try to get from system first
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startTime = calendar.timeInMillis
            
            calendar.set(Calendar.HOUR_OF_DAY, 23)
            calendar.set(Calendar.MINUTE, 59)
            calendar.set(Calendar.SECOND, 59)
            val endTime = calendar.timeInMillis
            
            val usageStats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            )
            
            val dayUsage = mutableMapOf<String, Long>()
            var hasSystemData = false
            
            // Get system data for all apps (no minimum threshold)
            for (stat in usageStats) {
                if (stat.totalTimeInForeground > 0) {
                    dayUsage[stat.packageName] = stat.totalTimeInForeground
                    hasSystemData = true
                    
                    // Debug: Log apps with high usage
                  //  if (stat.totalTimeInForeground > 300000) { // More than 5 minutes
                    //    android.util.Log.d("UsageTracker", "Day $daysAgo - Found app: ${stat.packageName} (${formatTime(stat.totalTimeInForeground)})")
                   // }
                }
            }
            
            // If we got system data, store it
            if (hasSystemData) {
                storeAllAppsUsage(storage, dateString, dayUsage)
            } else {
                // If no system data, try to get from storage
                getStoredAllAppsUsage(storage, dateString)?.let { storedData ->
                    dayUsage.putAll(storedData)
                }
                
                // Also check for legacy data format (Instagram, Chrome, Netflix)
                storage.getDailyUsage(dateString)?.let { legacyData ->
                    if (legacyData.instagram > 0) {
                        dayUsage["com.instagram.android"] = legacyData.instagram
                    }
                    if (legacyData.chrome > 0) {
                        dayUsage["com.android.chrome"] = legacyData.chrome
                    }
                    if (legacyData.netflix > 0) {
                        dayUsage["com.netflix.mediaclient"] = legacyData.netflix
                    }
                }
            }
            
            // Add to overall usage tracking
            if (dayUsage.isNotEmpty()) {
                foundAnyData = true
                dayUsage.forEach { (packageName, usage) ->
                    if (!allAppUsage.containsKey(packageName)) {
                        allAppUsage[packageName] = mutableMapOf()
                    }
                    allAppUsage[packageName]!![displayDate] = usage
                }
                
                // Log what we found for this day
                android.util.Log.d("UsageTracker", "Day $daysAgo ($displayDate): ${dayUsage.size} apps")
                dayUsage.entries.sortedByDescending { it.value }.take(3).forEach { (pkg, usage) ->
                    android.util.Log.d("UsageTracker", "  $pkg: ${formatTime(usage)}")
                }
            }
        }
        
        // Find top 5 apps by total usage (no filtering - pure ranking)
        val appTotals = mutableMapOf<String, Long>()
        allAppUsage.forEach { (packageName, dailyData) ->
            val totalUsage = dailyData.values.sum()
            if (totalUsage > 0) {
                appTotals[packageName] = totalUsage
            }
        }
        
        val top5Packages = appTotals.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }
            
        // Debug logging
        android.util.Log.d("UsageTracker", "Found ${appTotals.size} apps with usage")
        appTotals.entries.sortedByDescending { it.value }.take(10).forEach { (pkg, usage) ->
            val appName = getAppName(pkg)
            android.util.Log.d("UsageTracker", "$pkg ($appName): ${formatTime(usage)}")
        }
        
        // Create AppInfo objects for top 5 apps
        val topApps = top5Packages.mapNotNull { packageName ->
            val dailyData = allAppUsage[packageName] ?: return@mapNotNull null
            val appName = getAppName(packageName)
            val usageData = processAppData(packageName, mapOf(packageName to dailyData))
            
            android.util.Log.d("UsageTracker", "Creating top app: $packageName -> $appName")
            AppInfo(packageName, appName, usageData)
        }
        
        // Cleanup old data (keep 30 days)
        storage.cleanupOldData(30)
        storage.cleanupAppUsageData(30)
        
        // Get user preferences
        val prefs = context.getSharedPreferences("usage_tracker_prefs", Context.MODE_PRIVATE)
        val useDefaultApps = prefs.getBoolean("use_default_apps", true)
        val selectedPackages = prefs.getStringSet("selected_apps", emptySet()) ?: emptySet()
        
        // Get selected apps based on user preferences
        val selectedApps = if (useDefaultApps || selectedPackages.isEmpty()) {
            // Use predefined apps (fallback behavior)
            getPredefinedApps(allAppUsage)
        } else {
            // Use user-selected apps
            getUserSelectedApps(allAppUsage, selectedPackages)
        }
        
        // Try predefined apps for backward compatibility
        val predefinedApps = getPredefinedApps(allAppUsage)
        
        // Decide which mode to use
        val appsToShow = if (selectedApps.isNotEmpty()) {
            android.util.Log.d("UsageTracker", "Using user-selected apps mode: ${selectedApps.size} apps found")
            selectedApps
        } else if (predefinedApps.isNotEmpty()) {
            android.util.Log.d("UsageTracker", "Using predefined apps mode: ${predefinedApps.size} apps found")
            predefinedApps
        } else {
            android.util.Log.d("UsageTracker", "Falling back to dynamic mode: ${topApps.size} apps found")
            topApps
        }
        
        return AllAppsUsageData(
            topApps = topApps,
            predefinedApps = predefinedApps,
            selectedApps = selectedApps,
            isDynamicMode = selectedApps.isEmpty() && predefinedApps.isEmpty()
        )
    }
    
    private fun getPredefinedApps(allAppUsage: Map<String, Map<String, Long>>): List<AppInfo> {
        val predefinedApps = mutableListOf<AppInfo>()
        
        android.util.Log.d("UsageTracker", "Checking predefined apps...")
        
        PREDEFINED_APPS.forEach { (packageName, displayName) ->
            val dailyData = allAppUsage[packageName]
            if (dailyData != null && dailyData.values.sum() > 0) {
                val usageData = processAppData(packageName, mapOf(packageName to dailyData))
                predefinedApps.add(AppInfo(packageName, displayName, usageData))
                android.util.Log.d("UsageTracker", "Found predefined app: $displayName (${formatTime(dailyData.values.sum())})")
            } else {
                android.util.Log.d("UsageTracker", "Predefined app not found: $displayName ($packageName)")
            }
        }
        
        // Sort predefined apps by total usage (across all available days)
        return predefinedApps.sortedByDescending { appInfo ->
            // Calculate total usage across all days for this app
            allAppUsage[appInfo.packageName]?.values?.sum() ?: 0L
        }
    }
    
    private fun getUserSelectedApps(allAppUsage: Map<String, Map<String, Long>>, selectedPackages: Set<String>): List<AppInfo> {
        val selectedApps = mutableListOf<AppInfo>()
        
        android.util.Log.d("UsageTracker", "Getting user-selected apps: ${selectedPackages.size} selected")
        
        selectedPackages.forEach { packageName ->
            val dailyData = allAppUsage[packageName]
            val appName = getAppName(packageName)
            
            if (dailyData != null && dailyData.values.sum() > 0) {
                val usageData = processAppData(packageName, mapOf(packageName to dailyData))
                selectedApps.add(AppInfo(packageName, appName, usageData))
                android.util.Log.d("UsageTracker", "Found selected app: $appName (${formatTime(dailyData.values.sum())})")
            } else {
                // App is selected but has no usage data - still include it with empty data
                val usageData = AppUsageData()
                selectedApps.add(AppInfo(packageName, appName, usageData))
                android.util.Log.d("UsageTracker", "Selected app with no usage data: $appName ($packageName)")
            }
        }
        
        // Sort by total usage, but maintain selection order for apps with no usage
        return selectedApps.sortedByDescending { appInfo ->
            allAppUsage[appInfo.packageName]?.values?.sum() ?: 0L
        }.take(5) // Limit to 5 apps for widget display
    }
    
    private fun processAppData(packageName: String, appUsageMap: Map<String, Map<String, Long>>): AppUsageData {
        val dailyUsage = appUsageMap[packageName] ?: return AppUsageData()
        
        if (dailyUsage.isEmpty()) {
            return AppUsageData()
        }
        
        val sortedDates = dailyUsage.keys.sortedByDescending { 
            SimpleDateFormat("MMM dd", Locale.getDefault()).parse(it)?.time ?: 0 
        }
        
        // Today's usage (first entry if available, which should be most recent)
        val todayUsage = if (sortedDates.isNotEmpty()) {
            dailyUsage[sortedDates.first()] ?: 0L
        } else 0L
        
        android.util.Log.d("UsageTracker", "App $packageName today usage: ${formatTime(todayUsage)}")
        
        // Get all available days for this app (only days where we have data)
        val availableDays = mutableListOf<Long>()
        val availableDates = mutableListOf<String>()
        
        sortedDates.forEach { date ->
            val usage = dailyUsage[date] ?: 0L
            availableDays.add(usage)
            availableDates.add(date)
        }
        
        // Take only up to 7 most recent days for timeline
        val timelineDays = availableDays.take(7)
        val timelineDates = availableDates.take(7)
        
        // Find highest and lowest usage in available data only
        var highestUsage = UsageRecord()
        var lowestUsage = UsageRecord("", Long.MAX_VALUE)
        
        availableDates.forEachIndexed { index, date ->
            val usage = availableDays[index]
            if (usage > highestUsage.usage) {
                highestUsage = UsageRecord(date, usage)
            }
            if (usage < lowestUsage.usage) {
                lowestUsage = UsageRecord(date, usage)
            }
        }
        
        // If no data found, return empty
        if (lowestUsage.usage == Long.MAX_VALUE) {
            lowestUsage = UsageRecord("", 0L)
        }
        
        val dataStartDate = if (availableDates.isNotEmpty()) {
            availableDates.last() // Last date is the oldest
        } else ""
        
        return AppUsageData(
            todayUsage = todayUsage,
            availableDays = timelineDays,
            availableDates = timelineDates,
            highestUsage = highestUsage,
            lowestUsage = lowestUsage,
            dataStartDate = dataStartDate
        )
    }
    
    private fun storeAllAppsUsage(storage: UsageDataStorage, dateString: String, dayUsage: Map<String, Long>) {
        // For now, we'll extend the storage to handle multiple apps
        // This is a simplified approach - in production you might want a more robust storage system
        dayUsage.forEach { (packageName, usage) ->
            storage.storeAppUsage(dateString, packageName, usage)
        }
    }
    
    private fun getStoredAllAppsUsage(storage: UsageDataStorage, dateString: String): Map<String, Long>? {
        return storage.getAllAppsUsage(dateString)
    }
    
    private fun getAppName(packageName: String): String {
        // First check if this is a predefined app - use predefined name
        PREDEFINED_APPS[packageName]?.let { predefinedName ->
            android.util.Log.d("UsageTracker", "Using predefined name for $packageName: $predefinedName")
            return predefinedName
        }
        
        // Try to get app name from system
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            val systemName = pm.getApplicationLabel(appInfo).toString()
            android.util.Log.d("UsageTracker", "System name for $packageName: $systemName")
            systemName
        } catch (e: Exception) {
            android.util.Log.d("UsageTracker", "Failed to get system name for $packageName: ${e.message}")
            // Fallback to clean package name
            val fallbackName = packageName.split(".").lastOrNull()?.replaceFirstChar { 
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() 
            } ?: packageName
            android.util.Log.d("UsageTracker", "Using fallback name for $packageName: $fallbackName")
            fallbackName
        }
    }
    
    fun formatTime(milliseconds: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(milliseconds)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(milliseconds) % 60
        
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m"
            else -> "0m"
        }
    }
}