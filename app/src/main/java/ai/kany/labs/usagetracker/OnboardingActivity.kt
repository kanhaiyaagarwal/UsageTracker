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
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class OnboardingActivity : AppCompatActivity() {
    
    private lateinit var permissionWarning: LinearLayout
    private lateinit var grantPermissionButton: Button
    private lateinit var smsPermissionSection: LinearLayout
    private lateinit var grantSMSPermissionButton: Button
    private lateinit var smsPermissionStatus: TextView
    private lateinit var appsList: LinearLayout
    private lateinit var selectedCounter: TextView
    private lateinit var skipButton: Button
    private lateinit var continueButton: Button
    
    private val selectedApps = mutableSetOf<String>()
    private val maxSelection = 5
    private lateinit var prefs: SharedPreferences
    
    // SMS Permission launcher
    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        updateSMSPermissionUI()
        if (allGranted) {
            // Save SMS permissions granted
            prefs.edit().putBoolean("sms_permissions_granted", true).apply()
        }
    }
    
    // Default predefined apps
    private val defaultApps = listOf(
        "com.instagram.android" to "Instagram",
        "com.whatsapp" to "WhatsApp", 
        "com.netflix.mediaclient" to "Netflix",
        "com.android.chrome" to "Chrome",
        "com.nis.app" to "Inshorts"
    )
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_onboarding)
        
        prefs = getSharedPreferences("usage_tracker_prefs", Context.MODE_PRIVATE)
        
        initializeViews()
        setupClickListeners()
        loadAvailableApps()
        updateUI()
    }
    
    override fun onResume() {
        super.onResume()
        updateUI()
    }
    
    private fun initializeViews() {
        permissionWarning = findViewById(R.id.permission_warning)
        grantPermissionButton = findViewById(R.id.grant_permission_button)
        smsPermissionSection = findViewById(R.id.sms_permission_section)
        grantSMSPermissionButton = findViewById(R.id.grant_sms_permission_button)
        smsPermissionStatus = findViewById(R.id.sms_permission_status)
        appsList = findViewById(R.id.apps_list)
        selectedCounter = findViewById(R.id.selected_counter)
        skipButton = findViewById(R.id.skip_button)
        continueButton = findViewById(R.id.continue_button)
    }
    
    private fun setupClickListeners() {
        grantPermissionButton.setOnClickListener {
            openUsageAccessSettings()
        }
        
        grantSMSPermissionButton.setOnClickListener {
            requestSMSPermissions()
        }
        
        skipButton.setOnClickListener {
            // Skip - use default apps
            saveDefaultAppsAndFinish()
        }
        
        continueButton.setOnClickListener {
            // Save selected apps and finish
            saveSelectedAppsAndFinish()
        }
    }
    
    private fun updateUI() {
        val hasPermission = hasUsageStatsPermission()
        
        // Show/hide permission warning
        permissionWarning.visibility = if (hasPermission) View.GONE else View.VISIBLE
        
        // Update SMS permission UI
        updateSMSPermissionUI()
        
        // Update selected counter
        selectedCounter.text = "Selected: ${selectedApps.size}/$maxSelection"
        
        // Update continue button state
        continueButton.isEnabled = selectedApps.isNotEmpty()
        continueButton.alpha = if (selectedApps.isNotEmpty()) 1.0f else 0.5f
        
        // If permission granted, refresh the apps list
        if (hasPermission) {
            loadAvailableApps()
        }
    }
    
    private fun loadAvailableApps() {
        appsList.removeAllViews()
        
        val availableApps = mutableListOf<Pair<String, String>>()
        
        if (hasUsageStatsPermission()) {
            // Get actual usage data and show top apps
            val usageHelper = UsageStatsHelper(this)
            val allUsageData = usageHelper.getAllUsageData()
            
            // Combine default apps with top used apps
            val topAppsFromUsage = allUsageData.topApps.take(10).map { 
                it.packageName to it.appName 
            }
            
            // Create a combined list: default apps first, then top usage apps
            val combinedApps = mutableSetOf<Pair<String, String>>()
            combinedApps.addAll(defaultApps)
            combinedApps.addAll(topAppsFromUsage)
            
            availableApps.addAll(combinedApps.take(15)) // Limit to 15 apps
        } else {
            // No permission - just show default apps
            availableApps.addAll(defaultApps)
        }
        
        // Create checkboxes for each app
        availableApps.forEach { (packageName, appName) ->
            val appView = createAppSelectionView(packageName, appName)
            appsList.addView(appView)
        }
        
        // Add info text
        val infoText = TextView(this).apply {
            text = if (hasUsageStatsPermission()) {
                "Apps are sorted by your usage. Default tracking apps are shown first."
            } else {
                "Grant permission to see your most used apps for better selection."
            }
            setTextColor(Color.parseColor("#999999"))
            textSize = 12f
            setPadding(16, 16, 16, 16)
        }
        appsList.addView(infoText)
    }
    
    private fun createAppSelectionView(packageName: String, appName: String): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 12, 16, 12)
            setBackgroundColor(Color.parseColor("#11FFFFFF"))
            
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 8)
            layoutParams = params
        }
        
        val checkbox = CheckBox(this).apply {
            isChecked = selectedApps.contains(packageName)
            setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    if (selectedApps.size < maxSelection) {
                        selectedApps.add(packageName)
                    } else {
                        // Max selection reached
                        this.isChecked = false
                        return@setOnCheckedChangeListener
                    }
                } else {
                    selectedApps.remove(packageName)
                }
                updateUI()
            }
        }
        
        val appLabel = TextView(this).apply {
            text = appName
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(16, 0, 0, 0)
            
            val params = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.weight = 1f
            layoutParams = params
        }
        
        // Show usage info if available
        val usageInfo = if (hasUsageStatsPermission()) {
            val usageHelper = UsageStatsHelper(this)
            val allUsageData = usageHelper.getAllUsageData()
            val appInfo = allUsageData.topApps.find { it.packageName == packageName }
            if (appInfo != null) {
                TextView(this).apply {
                    text = usageHelper.formatTime(appInfo.usageData.todayUsage)
                    setTextColor(Color.parseColor("#4CAF50"))
                    textSize = 12f
                }
            } else null
        } else null
        
        container.addView(checkbox)
        container.addView(appLabel)
        usageInfo?.let { container.addView(it) }
        
        return container
    }
    
    private fun saveDefaultAppsAndFinish() {
        // Save default apps as selected
        val defaultPackageNames = defaultApps.map { it.first }
        prefs.edit()
            .putStringSet("selected_apps", defaultPackageNames.toSet())
            .putBoolean("onboarding_completed", true)
            .putBoolean("use_default_apps", true)
            .apply()
        
        finishOnboarding()
    }
    
    private fun saveSelectedAppsAndFinish() {
        // Save user-selected apps
        prefs.edit()
            .putStringSet("selected_apps", selectedApps)
            .putBoolean("onboarding_completed", true)
            .putBoolean("use_default_apps", false)
            .apply()
        
        finishOnboarding()
    }
    
    private fun finishOnboarding() {
        // Trigger widget update
        val updateIntent = Intent("ai.kany.labs.usagetracker.UPDATE")
        sendBroadcast(updateIntent)
        
        // Go to main activity
        val mainIntent = Intent(this, MainActivity::class.java)
        startActivity(mainIntent)
        finish()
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
    
    private fun updateSMSPermissionUI() {
        val hasSMSPermissions = hasSMSPermissions()
        
        if (hasSMSPermissions) {
            smsPermissionStatus.visibility = View.VISIBLE
            grantSMSPermissionButton.visibility = View.GONE
            smsPermissionStatus.text = "✅ SMS permissions granted"
        } else {
            smsPermissionStatus.visibility = View.GONE
            grantSMSPermissionButton.visibility = View.VISIBLE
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
    
    private fun requestSMSPermissions() {
        val requiredPermissions = arrayOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS
        )
        
        val missingPermissions = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        
        if (missingPermissions.isNotEmpty()) {
            smsPermissionLauncher.launch(missingPermissions.toTypedArray())
        }
    }
}