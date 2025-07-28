package ai.kany.labs.usagetracker

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class UsageDataStorage(private val context: Context) {
    
    private val prefs: SharedPreferences = context.getSharedPreferences("usage_data", Context.MODE_PRIVATE)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    
    data class DailyUsageData(
        val instagram: Long = 0,
        val chrome: Long = 0,
        val netflix: Long = 0
    )
    
    fun storeDailyUsage(date: String, data: DailyUsageData) {
        val json = JSONObject().apply {
            put("instagram", data.instagram)
            put("chrome", data.chrome)
            put("netflix", data.netflix)
            put("timestamp", System.currentTimeMillis())
        }
        
        prefs.edit()
            .putString("usage_$date", json.toString())
            .apply()
    }
    
    fun getDailyUsage(date: String): DailyUsageData? {
        val jsonString = prefs.getString("usage_$date", null) ?: return null
        
        return try {
            val json = JSONObject(jsonString)
            DailyUsageData(
                instagram = json.getLong("instagram"),
                chrome = json.getLong("chrome"),
                netflix = json.getLong("netflix")
            )
        } catch (e: Exception) {
            null
        }
    }
    
    fun getStoredDates(): List<String> {
        return prefs.all.keys
            .filter { it.startsWith("usage_") }
            .map { it.removePrefix("usage_") }
            .sorted()
    }
    
    fun cleanupOldData(daysToKeep: Int = 30) {
        val cutoffDate = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysToKeep)
        }.time
        
        val cutoffDateString = dateFormat.format(cutoffDate)
        
        prefs.all.keys
            .filter { it.startsWith("usage_") }
            .map { it.removePrefix("usage_") }
            .filter { it < cutoffDateString }
            .forEach { date ->
                prefs.edit().remove("usage_$date").apply()
            }
    }
    
    fun getTodayDateString(): String {
        return dateFormat.format(Date())
    }
    
    fun getDateString(daysAgo: Int): String {
        val calendar = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return dateFormat.format(calendar.time)
    }
    
    fun formatDateForDisplay(dateString: String): String {
        return try {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(dateString)
            SimpleDateFormat("MMM dd", Locale.getDefault()).format(date!!)
        } catch (e: Exception) {
            dateString
        }
    }
    
    // New methods for storing individual app usage
    fun storeAppUsage(date: String, packageName: String, usage: Long) {
        val key = "app_usage_${date}_${packageName}"
        prefs.edit()
            .putLong(key, usage)
            .putLong("${key}_timestamp", System.currentTimeMillis())
            .apply()
    }
    
    fun getAppUsage(date: String, packageName: String): Long {
        val key = "app_usage_${date}_${packageName}"
        return prefs.getLong(key, 0L)
    }
    
    fun getAllAppsUsage(date: String): Map<String, Long>? {
        val prefix = "app_usage_${date}_"
        val appUsage = mutableMapOf<String, Long>()
        
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(prefix) && !key.endsWith("_timestamp") && value is Long) {
                val packageName = key.removePrefix(prefix)
                if (value > 0) {
                    appUsage[packageName] = value
                }
            }
        }
        
        return if (appUsage.isNotEmpty()) appUsage else null
    }
    
    fun cleanupAppUsageData(daysToKeep: Int = 30) {
        val cutoffDate = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysToKeep)
        }.time
        
        val cutoffDateString = dateFormat.format(cutoffDate)
        
        prefs.all.keys
            .filter { it.startsWith("app_usage_") }
            .filter { key ->
                val dateInKey = key.split("_").getOrNull(2)
                dateInKey != null && dateInKey < cutoffDateString
            }
            .forEach { key ->
                prefs.edit().remove(key).apply()
            }
    }
}