package ai.kany.labs.usagetracker

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.bumptech.glide.Glide
import kotlinx.coroutines.*
import ai.kany.labs.usagetracker.database.CollectedObject
import ai.kany.labs.usagetracker.repository.ObjectCollectionRepository
import java.io.File

class ImageViewActivity : Activity() {
    
    private lateinit var fullScreenImageView: ImageView
    private lateinit var backButton: Button
    private lateinit var shareButton: Button
    private lateinit var objectNameOverlay: TextView
    
    private lateinit var repository: ObjectCollectionRepository
    private var currentObject: CollectedObject? = null
    private var imagePath: String? = null
    
    companion object {
        private const val TAG = "ImageViewActivity"
        const val EXTRA_IMAGE_PATH = "image_path"
        const val EXTRA_OBJECT_ID = "object_id"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_image_view)
        
        // Hide system UI for full screen experience
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
            or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )
        
        repository = ObjectCollectionRepository(this)
        
        initializeViews()
        setupClickListeners()
        loadObjectData()
    }
    
    private fun initializeViews() {
        fullScreenImageView = findViewById(R.id.fullScreenImageView)
        backButton = findViewById(R.id.backButton)
        shareButton = findViewById(R.id.shareButton)
        objectNameOverlay = findViewById(R.id.objectNameOverlay)
    }
    
    private fun setupClickListeners() {
        backButton.setOnClickListener { finish() }
        
        shareButton.setOnClickListener { shareObject() }
        
        // Also allow tapping the image to go back
        fullScreenImageView.setOnClickListener { finish() }
    }
    
    private fun loadObjectData() {
        imagePath = intent.getStringExtra(EXTRA_IMAGE_PATH)
        val objectId = intent.getStringExtra(EXTRA_OBJECT_ID)
        
        if (objectId != null) {
            CoroutineScope(Dispatchers.IO).launch {
                currentObject = repository.getObjectById(objectId)
                withContext(Dispatchers.Main) {
                    currentObject?.let { obj ->
                        objectNameOverlay.text = obj.objectName
                        loadImage()
                    } ?: run {
                        Log.w(TAG, "Object not found: $objectId")
                        finish()
                    }
                }
            }
        } else {
            Log.w(TAG, "No object ID provided")
            finish()
        }
    }
    
    private fun loadImage() {
        if (imagePath != null) {
            val imageFile = File(imagePath!!)
            if (imageFile.exists()) {
                Log.d(TAG, "Loading full screen image: $imagePath")
                
                Glide.with(applicationContext)
                    .load(imageFile)
                    .centerInside()
                    .into(fullScreenImageView)
            } else {
                Log.w(TAG, "Image file not found: $imagePath")
                finish()
            }
        } else {
            Log.w(TAG, "No image path provided")
            finish()
        }
    }
    
    private fun shareObject() {
        val obj = currentObject ?: return
        val imgPath = imagePath ?: return
        
        try {
            val imageFile = File(imgPath)
            if (!imageFile.exists()) {
                Toast.makeText(this, "Image file not found", Toast.LENGTH_SHORT).show()
                return
            }
            
            // Create file URI using FileProvider
            val imageUri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                imageFile
            )
            
            // Create detailed text
            val shareText = buildString {
                append("📱 Object: ${obj.objectName}\n")
                if (obj.objectType.isNotEmpty()) append("🏷️ Type: ${obj.objectType}\n")
                if (obj.objectUse.isNotEmpty()) append("🎯 Use: ${obj.objectUse}\n")
                append("🎯 Confidence: ${obj.getFormattedConfidence()}\n")
                append("📂 Category: ${obj.category}\n")
                if (obj.details.isNotEmpty()) append("📝 Details: ${obj.details}\n")
                obj.getFormattedPurchaseDate()?.let { append("🛒 Purchased: $it\n") }
                obj.getFormattedWarrantyDate()?.let { append("🛡️ Warranty: $it\n") }
                append("📅 Detected: ${obj.getFormattedTimestamp()}\n")
                append("\n📸 Captured with UsageTracker")
            }
            
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, imageUri)
                putExtra(Intent.EXTRA_TEXT, shareText)
                putExtra(Intent.EXTRA_SUBJECT, "Object: ${obj.objectName}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            startActivity(Intent.createChooser(shareIntent, "Share Object"))
            
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing object", e)
            Toast.makeText(this, "Failed to share: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
    
}