package ai.kany.labs.usagetracker

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import kotlinx.coroutines.launch
import ai.kany.labs.usagetracker.database.CollectedObject
import ai.kany.labs.usagetracker.repository.ObjectCollectionRepository
import ai.kany.labs.usagetracker.repository.ConversationRepository
import java.io.File
import java.util.*

class ObjectDetailActivity : AppCompatActivity() {
    
    private lateinit var repository: ObjectCollectionRepository
    private lateinit var conversationRepository: ConversationRepository
    private lateinit var currentObject: CollectedObject
    
    // Views
    private lateinit var backButton: Button
    private lateinit var saveButton: Button
    private lateinit var objectImageView: ImageView
    private lateinit var objectIconText: TextView
    private lateinit var objectNameEdit: EditText
    private lateinit var objectTypeEdit: EditText
    private lateinit var objectUseEdit: EditText
    private lateinit var detailsEdit: EditText
    private lateinit var purchaseDateText: TextView
    private lateinit var purchaseDateButton: Button
    private lateinit var warrantyDateText: TextView
    private lateinit var warrantyDateButton: Button
    private lateinit var reminderSwitch: Switch
    private lateinit var reminderTextEdit: EditText
    private lateinit var reminderDateText: TextView
    private lateinit var reminderDateButton: Button
    private lateinit var confidenceText: TextView
    private lateinit var categoryText: TextView
    private lateinit var timestampText: TextView
    private lateinit var deleteButton: Button
    private lateinit var startConversationButton: Button
    
    // Data
    private var purchaseDate: Long? = null
    private var warrantyDate: Long? = null
    private var reminderDate: Long? = null
    
    companion object {
        private const val TAG = "ObjectDetailActivity"
        const val EXTRA_OBJECT_ID = "object_id"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_object_detail)
        
        repository = ObjectCollectionRepository(this)
        conversationRepository = ConversationRepository(this)
        
        initializeViews()
        setupClickListeners()
        
        val objectId = intent.getStringExtra(EXTRA_OBJECT_ID)
        if (objectId != null) {
            loadObject(objectId)
        } else {
            Log.e(TAG, "No object ID provided")
            finish()
        }
    }
    
    private fun initializeViews() {
        backButton = findViewById(R.id.backButton)
        saveButton = findViewById(R.id.saveButton)
        objectImageView = findViewById(R.id.objectImageView)
        objectIconText = findViewById(R.id.objectIconText)
        objectNameEdit = findViewById(R.id.objectNameEdit)
        objectTypeEdit = findViewById(R.id.objectTypeEdit)
        objectUseEdit = findViewById(R.id.objectUseEdit)
        detailsEdit = findViewById(R.id.detailsEdit)
        purchaseDateText = findViewById(R.id.purchaseDateText)
        purchaseDateButton = findViewById(R.id.purchaseDateButton)
        warrantyDateText = findViewById(R.id.warrantyDateText)
        warrantyDateButton = findViewById(R.id.warrantyDateButton)
        reminderSwitch = findViewById(R.id.reminderSwitch)
        reminderTextEdit = findViewById(R.id.reminderTextEdit)
        reminderDateText = findViewById(R.id.reminderDateText)
        reminderDateButton = findViewById(R.id.reminderDateButton)
        confidenceText = findViewById(R.id.confidenceText)
        categoryText = findViewById(R.id.categoryText)
        timestampText = findViewById(R.id.timestampText)
        deleteButton = findViewById(R.id.deleteButton)
        startConversationButton = findViewById(R.id.startConversationButton)
    }
    
    private fun setupClickListeners() {
        backButton.setOnClickListener { finish() }
        
        saveButton.setOnClickListener { saveObject() }
        
        // Image expansion - create full screen dialog
        val imageClickListener = View.OnClickListener {
            showImageFullScreen()
        }
        objectImageView.setOnClickListener(imageClickListener)
        objectIconText.setOnClickListener(imageClickListener)
        
        purchaseDateButton.setOnClickListener { showPurchaseDatePicker() }
        
        warrantyDateButton.setOnClickListener { showWarrantyDatePicker() }
        
        reminderDateButton.setOnClickListener { showReminderDateTimePicker() }
        
        reminderSwitch.setOnCheckedChangeListener { _, isChecked ->
            reminderTextEdit.isEnabled = isChecked
            reminderDateButton.isEnabled = isChecked
            if (!isChecked) {
                reminderDate = null
                reminderDateText.text = "No date set"
            }
        }
        
        deleteButton.setOnClickListener { deleteObject() }
        startConversationButton.setOnClickListener { startConversationForObject() }
    }
    
    private fun loadObject(objectId: String) {
        lifecycleScope.launch {
            val obj = repository.getObjectById(objectId)
            if (obj != null) {
                currentObject = obj
                populateViews()
            } else {
                Log.e(TAG, "Object not found: $objectId")
                Toast.makeText(this@ObjectDetailActivity, "Object not found", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
    
    private fun populateViews() {
        // Load image
        if (!currentObject.imagePath.isNullOrEmpty()) {
            val imageFile = File(currentObject.imagePath!!)
            if (imageFile.exists()) {
                objectImageView.visibility = View.VISIBLE
                objectIconText.visibility = View.GONE
                
                Glide.with(this)
                    .load(imageFile)
                    .centerInside()
                    .placeholder(android.graphics.Color.parseColor("#333333"))
                    .error(android.graphics.Color.parseColor("#333333"))
                    .into(objectImageView)
            } else {
                showEmojiIcon()
            }
        } else {
            showEmojiIcon()
        }
        
        // Populate editable fields
        objectNameEdit.setText(currentObject.objectName)
        objectTypeEdit.setText(currentObject.objectType)
        objectUseEdit.setText(currentObject.objectUse)
        detailsEdit.setText(currentObject.details)
        
        // Dates
        purchaseDate = currentObject.purchaseDate
        warrantyDate = currentObject.warrantyDate
        reminderDate = currentObject.reminderDate
        
        purchaseDateText.text = currentObject.getFormattedPurchaseDate() ?: "Not set"
        warrantyDateText.text = currentObject.getFormattedWarrantyDate() ?: "Not set"
        
        // Reminder
        reminderSwitch.isChecked = currentObject.isReminderActive
        reminderTextEdit.setText(currentObject.reminderText)
        reminderTextEdit.isEnabled = currentObject.isReminderActive
        reminderDateButton.isEnabled = currentObject.isReminderActive
        reminderDateText.text = currentObject.getFormattedReminderDate() ?: "No date set"
        
        // Detection info (read-only)
        confidenceText.text = currentObject.getFormattedConfidence()
        categoryText.text = currentObject.category
        timestampText.text = currentObject.getFormattedTimestamp()
        
        // Set confidence color
        val confidenceValue = (currentObject.confidence * 100).toInt()
        val confidenceColor = when {
            confidenceValue >= 80 -> android.graphics.Color.parseColor("#4CAF50") // Green
            confidenceValue >= 60 -> android.graphics.Color.parseColor("#FF9800") // Orange
            else -> android.graphics.Color.parseColor("#F44336") // Red
        }
        confidenceText.setTextColor(confidenceColor)
    }
    
    private fun showEmojiIcon() {
        objectImageView.visibility = View.GONE
        objectIconText.visibility = View.VISIBLE
        objectIconText.text = getIconForObject(currentObject.objectName)
    }
    
    private fun getIconForObject(objectName: String): String {
        // Use the same icon logic from CollectedObjectsAdapter
        val objectIcons = mapOf(
            "mobile phone" to "📱",
            "phone" to "📱",
            "laptop" to "💻",
            "computer" to "💻",
            "television" to "📺",
            "tv" to "📺",
            "bottle" to "🍾",
            "book" to "📚",
            "chair" to "🪑",
            "table" to "🪑",
            "sofa" to "🛋️",
            "couch" to "🛋️",
            "bag" to "👜",
            "backpack" to "🎒",
            "car" to "🚗",
            "bicycle" to "🚲",
            "person" to "👤",
            "cup" to "☕",
            "clock" to "🕐",
            "vase" to "🏺",
            "scissors" to "✂️",
            "keyboard" to "⌨️",
            "mouse" to "🖱️",
            "remote" to "📱",
            "microwave" to "📦",
            "oven" to "📦",
            "toaster" to "📦",
            "refrigerator" to "📦",
            "sink" to "🚿"
        )
        
        val lowercaseName = objectName.lowercase()
        
        // Try to find exact match first
        objectIcons[lowercaseName]?.let { return it }
        
        // Try to find partial match
        objectIcons.entries.find { lowercaseName.contains(it.key) }?.value?.let { return it }
        
        // Try category-based icons
        return when {
            lowercaseName.contains("electronic") || lowercaseName.contains("device") -> "📱"
            lowercaseName.contains("furniture") -> "🪑"
            lowercaseName.contains("kitchen") || lowercaseName.contains("appliance") -> "🍴"
            lowercaseName.contains("vehicle") || lowercaseName.contains("transport") -> "🚗"
            lowercaseName.contains("food") || lowercaseName.contains("drink") -> "🍎"
            lowercaseName.contains("clothing") || lowercaseName.contains("wear") -> "👕"
            lowercaseName.contains("tool") -> "🔧"
            lowercaseName.contains("plant") -> "🌱"
            lowercaseName.contains("animal") -> "🐾"
            else -> "📦" // Default icon
        }
    }
    
    private fun showImageFullScreen() {
        if (currentObject.imagePath != null && File(currentObject.imagePath!!).exists()) {
            val intent = Intent(this, ImageViewActivity::class.java)
            intent.putExtra(ImageViewActivity.EXTRA_IMAGE_PATH, currentObject.imagePath)
            intent.putExtra(ImageViewActivity.EXTRA_OBJECT_ID, currentObject.id)
            startActivity(intent)
        }
    }
    
    private fun showPurchaseDatePicker() {
        val calendar = Calendar.getInstance()
        if (purchaseDate != null) {
            calendar.timeInMillis = purchaseDate!!
        }
        
        DatePickerDialog(this, { _, year, month, day ->
            calendar.set(year, month, day)
            purchaseDate = calendar.timeInMillis
            purchaseDateText.text = java.text.SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(calendar.time)
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }
    
    private fun showWarrantyDatePicker() {
        val calendar = Calendar.getInstance()
        if (warrantyDate != null) {
            calendar.timeInMillis = warrantyDate!!
        }
        
        DatePickerDialog(this, { _, year, month, day ->
            calendar.set(year, month, day)
            warrantyDate = calendar.timeInMillis
            warrantyDateText.text = java.text.SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(calendar.time)
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }
    
    private fun showReminderDateTimePicker() {
        val calendar = Calendar.getInstance()
        if (reminderDate != null) {
            calendar.timeInMillis = reminderDate!!
        }
        
        // First show date picker
        DatePickerDialog(this, { _, year, month, day ->
            calendar.set(year, month, day)
            
            // Then show time picker
            TimePickerDialog(this, { _, hour, minute ->
                calendar.set(Calendar.HOUR_OF_DAY, hour)
                calendar.set(Calendar.MINUTE, minute)
                reminderDate = calendar.timeInMillis
                reminderDateText.text = java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(calendar.time)
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
            
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }
    
    private fun saveObject() {
        val updatedObject = currentObject.copy(
            objectName = objectNameEdit.text.toString().trim(),
            objectType = objectTypeEdit.text.toString().trim(),
            objectUse = objectUseEdit.text.toString().trim(),
            details = detailsEdit.text.toString().trim(),
            purchaseDate = purchaseDate,
            warrantyDate = warrantyDate,
            reminderText = reminderTextEdit.text.toString().trim(),
            reminderDate = if (reminderSwitch.isChecked) reminderDate else null,
            isReminderActive = reminderSwitch.isChecked
        )
        
        lifecycleScope.launch {
            try {
                repository.updateObject(updatedObject)
                Toast.makeText(this@ObjectDetailActivity, "Object updated!", Toast.LENGTH_SHORT).show()
                Log.d(TAG, "Object updated: ${updatedObject.objectName}")
                finish()
            } catch (e: Exception) {
                Toast.makeText(this@ObjectDetailActivity, "Failed to save: ${e.message}", Toast.LENGTH_SHORT).show()
                Log.e(TAG, "Failed to update object", e)
            }
        }
    }
    
    private fun deleteObject() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Delete Object")
            .setMessage("Are you sure you want to delete '${currentObject.objectName}'? This action cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                lifecycleScope.launch {
                    try {
                        // Delete the image file if it exists
                        if (!currentObject.imagePath.isNullOrEmpty()) {
                            val imageFile = File(currentObject.imagePath!!)
                            if (imageFile.exists()) {
                                imageFile.delete()
                                Log.d(TAG, "Deleted image file: ${currentObject.imagePath}")
                            }
                        }
                        
                        // Delete from database
                        repository.deleteObject(currentObject)
                        Toast.makeText(this@ObjectDetailActivity, "Object deleted", Toast.LENGTH_SHORT).show()
                        Log.d(TAG, "Object deleted: ${currentObject.objectName}")
                        finish()
                    } catch (e: Exception) {
                        Toast.makeText(this@ObjectDetailActivity, "Failed to delete: ${e.message}", Toast.LENGTH_SHORT).show()
                        Log.e(TAG, "Failed to delete object", e)
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startConversationForObject() {
        // Check if object already has a conversation ID (resume existing conversation)
        if (!currentObject.conversationId.isNullOrEmpty()) {
            // Resume existing conversation
            val intent = Intent(this, ConversationActivity::class.java).apply {
                putExtra("conversation_id", currentObject.conversationId)
                putExtra("object_name", currentObject.objectName)
            }
            startActivity(intent)
            return
        }

        // Check if object has an image file for new conversation
        val imageFile = if (!currentObject.imagePath.isNullOrEmpty()) {
            File(currentObject.imagePath)
        } else null

        if (imageFile != null && imageFile.exists()) {
            // Start new conversation with existing image from this object
            val intent = Intent(this, ConversationActivity::class.java).apply {
                putExtra("object_name", currentObject.objectName)
                putExtra("image_path", currentObject.imagePath)
                putExtra("loading_state", true)
            }
            startActivity(intent)
        } else {
            // No image available, show message and option to take photo
            Toast.makeText(
                this,
                "This object doesn't have an image. Please add an image first to start a conversation.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}