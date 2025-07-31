package ai.kany.labs.usagetracker

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {
    
    // Permission views
    private lateinit var permissionLayout: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var permissionButton: Button
    
    // Usage views
    private lateinit var refreshButton: Button
    private lateinit var lastUpdatedText: TextView
    private lateinit var appsContainer: LinearLayout
    
    // SMS functionality
    private lateinit var smsCollectionService: SMSCollectionService
    private lateinit var smsStatusText: TextView
    private lateinit var smsToggleButton: Button
    private lateinit var smsSyncButton: Button
    
    // Permission launchers
    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            // Restart the SMS SDK to properly initialize with new permissions
            restartSMSSDKWithPermissions()
        } else {
            showSMSPermissionDeniedDialog()
        }
    }
    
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
        checkAndAutoStartSMS()
    }
    
    private fun initializeViews() {
        // Permission views
        permissionLayout = findViewById(R.id.permission_layout)
        statusText = findViewById(R.id.status_text)
        permissionButton = findViewById(R.id.permission_button)
        
        // Main views
        refreshButton = findViewById(R.id.refresh_button)
        lastUpdatedText = findViewById(R.id.last_updated)
        appsContainer = findViewById(R.id.apps_container)
        
        // Initialize SMS service
        smsCollectionService = SMSCollectionService(this)
        setupSMSCallbacks()
        
        // Add SMS UI elements programmatically
        addSMSUIElements()
    }
    
    private fun setupClickListeners() {
        permissionButton.setOnClickListener {
            openUsageAccessSettings()
        }
        
        refreshButton.setOnClickListener {
            updateUsageData()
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
    
    // SMS-related methods
    private fun addSMSUIElements() {
        // Find the main container (assuming it's the parent of appsContainer)
        val mainContainer = appsContainer.parent as LinearLayout
        
        // Create SMS section
        val smsSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.parseColor("#11FFFFFF"))
            
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 24)
            layoutParams = params
        }
        
        // SMS Title
        val smsTitle = TextView(this).apply {
            text = "SMS Collection"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }
        
        // SMS Status Text
        smsStatusText = TextView(this).apply {
            text = "SMS collection not started"
            setTextColor(Color.parseColor("#CCCCCC"))
            textSize = 14f
            setPadding(0, 0, 0, 16)
        }
        
        // Button container
        val buttonContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            layoutParams = params
        }
        
        // SMS Toggle Button
        smsToggleButton = Button(this).apply {
            text = "Start SMS Collection"
            setBackgroundColor(Color.parseColor("#4CAF50"))
            setTextColor(Color.WHITE)
            val params = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            params.setMargins(0, 0, 8, 0)
            layoutParams = params
            
            setOnClickListener {
                toggleSMSCollection()
            }
        }
        
        // SMS Sync Button
        smsSyncButton = Button(this).apply {
            text = "Manual Sync"
            setBackgroundColor(Color.parseColor("#FF9800"))
            setTextColor(Color.WHITE)
            val params = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            params.setMargins(8, 0, 0, 0)
            layoutParams = params
            
            setOnClickListener {
                smsCollectionService.performManualSync()
            }
        }
        
        // Debug Button
        val debugButton = Button(this).apply {
            text = "Debug Info"
            setBackgroundColor(Color.parseColor("#9C27B0"))
            setTextColor(Color.WHITE)
            val params = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            params.setMargins(8, 0, 0, 0)
            layoutParams = params
            
            setOnClickListener {
                showDebugInfo()
            }
        }
        
        buttonContainer.addView(smsToggleButton)
        buttonContainer.addView(smsSyncButton)
        buttonContainer.addView(debugButton)
        
        smsSection.addView(smsTitle)
        smsSection.addView(smsStatusText)
        smsSection.addView(buttonContainer)
        
        // Add SMS section before the apps container
        val appsContainerIndex = mainContainer.indexOfChild(appsContainer)
        mainContainer.addView(smsSection, appsContainerIndex)
    }
    
    private fun setupSMSCallbacks() {
        smsCollectionService.setStatusCallback { status ->
            runOnUiThread {
                smsStatusText.text = status
            }
        }
        
        smsCollectionService.setErrorCallback { error ->
            runOnUiThread {
                smsStatusText.text = "Error: $error"
                Toast.makeText(this, error, Toast.LENGTH_LONG).show()
            }
        }
    }
    
    private fun toggleSMSCollection() {
        if (smsCollectionService.isCollectionActive()) {
            smsCollectionService.stopCollection()
            smsToggleButton.text = "Start SMS Collection"
            smsToggleButton.setBackgroundColor(Color.parseColor("#4CAF50"))
        } else {
            checkAndRequestSMSPermissions()
        }
    }
    
    private fun checkAndRequestSMSPermissions() {
        val requiredPermissions = arrayOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS
        )
        
        val missingPermissions = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        
        if (missingPermissions.isEmpty()) {
            startSMSCollection()
        } else {
            smsPermissionLauncher.launch(missingPermissions.toTypedArray())
        }
    }
    
    private fun startSMSCollection() {
        smsCollectionService.startCollection()
        smsToggleButton.text = "Stop SMS Collection"
        smsToggleButton.setBackgroundColor(Color.parseColor("#F44336"))
    }
    
    private fun showSMSPermissionDeniedDialog() {
        AlertDialog.Builder(this)
            .setTitle("SMS Permissions Required")
            .setMessage("SMS permissions are required to collect and sync SMS messages for financial tracking.")
            .setPositiveButton("Grant") { _, _ ->
                checkAndRequestSMSPermissions()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
                Toast.makeText(this, "SMS collection requires permissions", Toast.LENGTH_SHORT).show()
            }
            .show()
    }
    
    private fun checkAndAutoStartSMS() {
        // Check if this is the first time after onboarding completed
        val prefs = getSharedPreferences("usage_tracker_prefs", Context.MODE_PRIVATE)
        val onboardingCompleted = prefs.getBoolean("onboarding_completed", false)
        val autoStartTriggered = prefs.getBoolean("auto_start_sms_triggered", false)
        
        // Only auto-start if onboarding is completed and we haven't auto-started before
        if (onboardingCompleted && !autoStartTriggered && hasSMSPermissions() && !smsCollectionService.isCollectionActive()) {
            // Mark that we've triggered auto-start
            prefs.edit().putBoolean("auto_start_sms_triggered", true).apply()
            
            // Auto-start SMS collection
            startSMSCollection()
            smsStatusText.text = "SMS collection started automatically"
            Toast.makeText(this, "SMS collection started automatically", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun hasSMSPermissions(): Boolean {
        val requiredPermissions = arrayOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS
        )
        
        return requiredPermissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    private fun restartSMSSDKWithPermissions() {
        try {
            smsStatusText.text = "Restarting SMS SDK with new permissions..."
            
            // Stop current collection
            smsCollectionService.stopCollection()
            
            // Since we can't easily restart the SDK, we'll restart the entire app
            Toast.makeText(this, "SMS permissions granted! Restarting app to initialize SMS SDK properly...", Toast.LENGTH_LONG).show()
            
            // Restart the app to properly initialize SMS SDK with permissions
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            
        } catch (e: Exception) {
            Toast.makeText(this, "Error restarting SMS SDK: ${e.message}", Toast.LENGTH_LONG).show()
            // Fallback to normal start
            startSMSCollection()
        }
    }
    
    private fun showDebugInfo() {
        try {
            val stats = smsCollectionService.getCollectionStats()
            val debugInfo = StringBuilder()
            debugInfo.append("=== SMS DEBUG INFO ===\n")
            debugInfo.append("Collection Active: ${smsCollectionService.isCollectionActive()}\n")
            debugInfo.append("SMS Permissions: ${hasSMSPermissions()}\n")
            
            if (stats != null) {
                debugInfo.append("Total Messages: ${stats.totalMessagesCollected}\n")
                debugInfo.append("Pending Messages: ${stats.messagesPending}\n")
                debugInfo.append("Last Sync: ${stats.lastSyncTime}\n")
            } else {
                debugInfo.append("Stats: Not available\n")
            }
            
            debugInfo.append("Historical Config Enabled: ${SMSConfig.Historical.ENABLE_HISTORICAL_SYNC}\n")
            debugInfo.append("Max History Days: ${SMSConfig.Historical.MAX_HISTORICAL_DAYS}\n")
            debugInfo.append("===================")
            
            AlertDialog.Builder(this)
                .setTitle("SMS Debug Information")
                .setMessage(debugInfo.toString())
                .setPositiveButton("OK") { dialog, _ -> dialog.dismiss() }
                .setNeutralButton("Trigger Historical") { _, _ ->
                    // Try to trigger historical processing manually if possible
                    smsCollectionService.performManualSync()
                    Toast.makeText(this, "Manual sync triggered", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Restart App") { _, _ ->
                    // Restart the app to reinitialize SMS SDK
                    val intent = Intent(this, MainActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                }
                .show()
                
        } catch (e: Exception) {
            Toast.makeText(this, "Debug error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
