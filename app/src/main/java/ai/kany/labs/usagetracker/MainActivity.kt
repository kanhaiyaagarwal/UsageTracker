package ai.kany.labs.usagetracker

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import ai.kany.labs.usagetracker.network.VisionApiClient
import android.util.Log
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {
    
    // Permission views
    private lateinit var permissionLayout: androidx.cardview.widget.CardView
    private lateinit var statusText: TextView
    private lateinit var permissionButton: Button
    
    // Usage views
    private lateinit var refreshButton: Button
    private lateinit var detectObjectButton: Button
    private lateinit var viewCollectionButton: Button
    private lateinit var testConnectionButton: Button
    private lateinit var lastUpdatedText: TextView
    private lateinit var appsContainer: LinearLayout
    
    companion object {
        // Color scheme
        private const val GREEN = "#4CAF50"   // 0-1 hour
        private const val YELLOW = "#FF9800"  // 1-3 hours
        private const val RED = "#F44336"     // 3+ hours
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Check if onboarding is completed
        val prefs = getSharedPreferences("usage_tracker_prefs", Context.MODE_PRIVATE)
        val onboardingCompleted = prefs.getBoolean("onboarding_completed", false)
        
        if (!onboardingCompleted) {
            // Start onboarding activity
            val onboardingIntent = Intent(this, OnboardingActivity::class.java)
            startActivity(onboardingIntent)
            finish()
            return
        }
        
        setContentView(R.layout.activity_main)
        
        initializeViews()
        setupClickListeners()
        updateUI()
    }
    
    override fun onResume() {
        super.onResume()
        updateUI()
    }
    
    private fun initializeViews() {
        // Permission views
        permissionLayout = findViewById(R.id.permission_layout)
        statusText = findViewById(R.id.status_text)
        permissionButton = findViewById(R.id.permission_button)
        
        // Main views
        refreshButton = findViewById(R.id.refresh_button)
        detectObjectButton = findViewById(R.id.detect_object_button)
        viewCollectionButton = findViewById(R.id.view_collection_button)
        testConnectionButton = findViewById(R.id.test_connection_button)
        lastUpdatedText = findViewById(R.id.last_updated)
        appsContainer = findViewById(R.id.apps_container)
    }
    
    private fun setupClickListeners() {
        permissionButton.setOnClickListener {
            openUsageAccessSettings()
        }
        
        refreshButton.setOnClickListener {
            updateUsageData()
        }
        
        detectObjectButton.setOnClickListener {
            val intent = Intent(this, ObjectDetectionActivity::class.java)
            startActivity(intent)
        }
        
        viewCollectionButton.setOnClickListener {
            val intent = Intent(this, CollectionActivity::class.java)
            startActivity(intent)
        }

        testConnectionButton.setOnClickListener {
            testBackendConnection()
        }
    }
    
    private fun updateUI() {
        if (hasUsageStatsPermission()) {
            permissionLayout.visibility = View.GONE
            updateUsageData()
        } else {
            permissionLayout.visibility = View.VISIBLE
            statusText.text = "Usage access permission is required to track app usage.\n\nTap the button below to grant permission."
            permissionButton.text = "Grant Permission"
            
            // Show placeholder data
            showPlaceholderData()
        }
    }
    
    private fun updateUsageData() {
        // Trigger backup
        val backupIntent = Intent("ai.kany.labs.usagetracker.BACKUP_USAGE")
        sendBroadcast(backupIntent)
        
        val usageHelper = UsageStatsHelper(this)
        val allUsageData = usageHelper.getAllUsageData()
        
        // Clear existing views
        appsContainer.removeAllViews()
        
        // Use selected apps first, then predefined, then dynamic top apps
        val appsToShow = when {
            allUsageData.selectedApps.isNotEmpty() -> allUsageData.selectedApps
            allUsageData.predefinedApps.isNotEmpty() -> allUsageData.predefinedApps
            else -> allUsageData.topApps
        }
        
        if (appsToShow.isEmpty()) {
            // Show debug message
            val noDataView = TextView(this).apply {
                text = "No usage data found.\n\nTroubleshooting:\n• Make sure you've used Instagram, WhatsApp, Netflix, Chrome, or Inshorts recently\n• Check Usage Access is granted\n• Try refreshing after using some apps\n\nCheck Android logs for 'UsageTracker' to see what apps were detected."
                setTextColor(Color.parseColor("#CCCCCC"))
                textSize = 14f
                gravity = android.view.Gravity.CENTER
                setPadding(32, 32, 32, 32)
                setLineSpacing(8f, 1.0f)
            }
            appsContainer.addView(noDataView)
        } else {
            // Add sections for each app
            appsToShow.forEach { appInfo ->
                val appView = createAppSectionView(appInfo, usageHelper)
                appsContainer.addView(appView)
            }
        }
        
        // Update last updated time
        val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        lastUpdatedText.text = "Last updated: $currentTime"
    }
    
    private fun createAppSectionView(appInfo: UsageStatsHelper.AppInfo, usageHelper: UsageStatsHelper): View {
        val sectionView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.parseColor("#11FFFFFF"))
            
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 48)
            layoutParams = params
        }
        
        // Usage TextView
        val usageView = TextView(this).apply {
            text = "${appInfo.appName}: ${usageHelper.formatTime(appInfo.usageData.todayUsage)}"
            setTextColor(Color.parseColor(getUsageColor(appInfo.usageData.todayUsage)))
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 24)
            layoutParams = params
        }
        
        // Timeline bars GraphView
        val barsView = createBarChart(appInfo.usageData.availableDays, appInfo.usageData.availableDates, usageHelper)
        
        // Stats TextView
        val statsView = TextView(this).apply {
            text = if (appInfo.usageData.availableDays.isNotEmpty()) {
                "High: ${appInfo.usageData.highestUsage.date} (${usageHelper.formatTime(appInfo.usageData.highestUsage.usage)}) " +
                "Low: ${appInfo.usageData.lowestUsage.date} (${usageHelper.formatTime(appInfo.usageData.lowestUsage.usage)})"
            } else {
                "No usage data available yet"
            }
            setTextColor(Color.parseColor("#CCCCCC"))
            textSize = 12f
        }
        
        sectionView.addView(usageView)
        sectionView.addView(barsView)
        sectionView.addView(statsView)
        
        return sectionView
    }
    
    private fun getUsageColor(usage: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(usage)
        return when {
            hours >= 3 -> RED      // 3+ hours = red
            hours >= 1 -> YELLOW   // 1-3 hours = yellow
            else -> GREEN          // 0-1 hour = green
        }
    }
    
    private fun createBarChart(availableDays: List<Long>, availableDates: List<String>, usageHelper: UsageStatsHelper): BarChart {
        val chart = BarChart(this)
        
        // Set layout parameters
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            300 // Fixed height in pixels
        )
        params.setMargins(0, 0, 0, 16)
        chart.layoutParams = params
        
        if (availableDays.isEmpty()) {
            chart.setNoDataText("No usage data available yet")
            chart.setNoDataTextColor(Color.WHITE)
            return chart
        }
        
        // Create bar entries
        val entries = ArrayList<BarEntry>()
        availableDays.forEachIndexed { index, usage ->
            val hours = TimeUnit.MILLISECONDS.toHours(usage).toFloat() + 
                       (TimeUnit.MILLISECONDS.toMinutes(usage) % 60).toFloat() / 60f
            entries.add(BarEntry(index.toFloat(), hours))
        }
        
        // Create dataset
        val dataSet = BarDataSet(entries, "Usage Hours")
        dataSet.color = Color.parseColor("#4CAF50")
        dataSet.valueTextColor = Color.WHITE
        dataSet.valueTextSize = 10f
        
        // Create bar data
        val barData = BarData(dataSet)
        barData.barWidth = 0.8f
        
        // Apply data to chart
        chart.data = barData
        
        // Customize chart appearance
        chart.description.isEnabled = false
        chart.legend.isEnabled = false
        chart.setBackgroundColor(Color.TRANSPARENT)
        chart.setGridBackgroundColor(Color.TRANSPARENT)
        
        // Customize X-axis
        val xAxis = chart.xAxis
        xAxis.position = XAxis.XAxisPosition.BOTTOM
        xAxis.textColor = Color.WHITE
        xAxis.textSize = 10f
        xAxis.setDrawGridLines(false)
        xAxis.granularity = 1f
        
        // Set custom labels for dates
        val dateLabels = availableDates.map { date ->
            val parts = date.split(" ")
            if (parts.size >= 2) {
                val month = when(parts[0]) {
                    "Jan" -> "1"
                    "Feb" -> "2"
                    "Mar" -> "3"
                    "Apr" -> "4"
                    "May" -> "5"
                    "Jun" -> "6"
                    "Jul" -> "7"
                    "Aug" -> "8"
                    "Sep" -> "9"
                    "Oct" -> "10"
                    "Nov" -> "11"
                    "Dec" -> "12"
                    else -> parts[0]
                }
                "$month/${parts[1]}"
            } else date
        }
        xAxis.valueFormatter = IndexAxisValueFormatter(dateLabels)
        
        // Customize Y-axis (left)
        val yAxisLeft = chart.axisLeft
        yAxisLeft.textColor = Color.WHITE
        yAxisLeft.textSize = 10f
        yAxisLeft.axisMinimum = 0f
        yAxisLeft.setDrawGridLines(true)
        yAxisLeft.gridColor = Color.parseColor("#333333")
        
        // Disable right Y-axis
        chart.axisRight.isEnabled = false
        
        // Animation
        chart.animateY(500)
        
        // Refresh chart
        chart.invalidate()
        
        return chart
    }
    
    private fun showPlaceholderData() {
        appsContainer.removeAllViews()
        
        val placeholderView = TextView(this).apply {
            text = "Grant usage access permission to see your app usage data"
            setTextColor(Color.parseColor("#CCCCCC"))
            textSize = 16f
            gravity = android.view.Gravity.CENTER
            setPadding(32, 64, 32, 64)
        }
        
        appsContainer.addView(placeholderView)
        lastUpdatedText.text = "Grant permission to start tracking"
    }
    
    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }
    
    private fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        startActivity(intent)
    }

    private fun testBackendConnection() {
        // Disable button during test
        testConnectionButton.isEnabled = false
        testConnectionButton.text = "🔗 Testing..."

        lifecycleScope.launch {
            try {
                // Get the same fixed user ID that the app uses
                val prefs = getSharedPreferences("app_user_prefs", MODE_PRIVATE)
                var userId = prefs.getString("fixed_user_id", null)
                if (userId == null) {
                    // Generate a unique but fixed user ID for this installation
                    userId = "user_${System.currentTimeMillis()}_${(Math.random() * 1000).toInt()}"
                    prefs.edit().putString("fixed_user_id", userId).apply()
                    Log.d("MainActivity", "Generated fixed user ID for this installation: $userId")
                }

                Log.d("MainActivity", "Testing backend connection with user ID: $userId")

                // Create API client and test connection
                val apiClient = VisionApiClient(this@MainActivity)
                val result = apiClient.getActiveSessions(userId)

                result.fold(
                    onSuccess = { sessions ->
                        Log.d("MainActivity", "Backend connection successful: ${sessions.size} active sessions")
                        Toast.makeText(
                            this@MainActivity,
                            "✅ Backend connection successful!\n" +
                            "User ID: $userId\n" +
                            "Active sessions: ${sessions.size}",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onFailure = { error ->
                        Log.e("MainActivity", "Backend connection failed", error)
                        Toast.makeText(
                            this@MainActivity,
                            "❌ Backend connection failed:\n${error.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            } catch (e: Exception) {
                Log.e("MainActivity", "Exception during connection test", e)
                Toast.makeText(
                    this@MainActivity,
                    "❌ Connection test error: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                // Re-enable button
                testConnectionButton.isEnabled = true
                testConnectionButton.text = "🔗 Test Backend Connection"
            }
        }
    }
}