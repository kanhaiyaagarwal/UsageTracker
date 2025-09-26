package ai.kany.labs.usagetracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlinx.coroutines.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import ai.kany.labs.usagetracker.repository.ObjectCollectionRepository
import ai.kany.labs.usagetracker.repository.ConversationRepository
import ai.kany.labs.usagetracker.config.ApiConfig
import java.io.File
import java.io.FileOutputStream
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import java.text.SimpleDateFormat
import java.util.*

class ObjectDetectionActivity : AppCompatActivity() {
    
    private lateinit var previewView: PreviewView
    private lateinit var detectionOverlay: DetectionOverlayView
    private lateinit var statusText: TextView
    private lateinit var detectionStatsText: TextView
    private lateinit var startStopButton: Button
    private lateinit var backButton: Button
    private lateinit var cameraToggleButton: Button
    private lateinit var collectionButton: Button
    
    private var cameraProvider: ProcessCameraProvider? = null
    private lateinit var cameraExecutor: ExecutorService
    private var imageAnalyzer: ImageAnalysis? = null
    private var preview: Preview? = null
    
    private lateinit var objectDetector: ObjectDetector
    private lateinit var collectionRepository: ObjectCollectionRepository
    private lateinit var conversationRepository: ConversationRepository
    private var isDetecting = false
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private var isProcessingConversation = false // Prevent duplicate API calls

    private val detectedObjects = mutableListOf<DetectedObject>()
    private var lastProcessingTime = 0L
    private val processingInterval = 500L // Process every 500ms
    
    companion object {
        private const val TAG = "ObjectDetectionActivity"
        private val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)
    }
    
    private val activityResultLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        var permissionGranted = true
        permissions.entries.forEach {
            if (it.key in REQUIRED_PERMISSIONS && !it.value) {
                permissionGranted = false
            }
        }
        if (permissionGranted) {
            startCamera()
        } else {
            Toast.makeText(this, "Camera permission is required for object detection", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private var fromConversation = false
    private var existingConversationId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_object_detection)

        // Check if launched from conversation
        fromConversation = intent.getBooleanExtra("from_conversation", false)
        existingConversationId = intent.getStringExtra("conversation_id")

        initializeViews()
        setupClickListeners()
        initializeObjectDetector()

        collectionRepository = ObjectCollectionRepository(this)
        conversationRepository = ConversationRepository(this)
        cameraExecutor = Executors.newSingleThreadExecutor()

        if (allPermissionsGranted()) {
            startCamera()
        } else {
            requestPermissions()
        }
    }
    
    private fun initializeViews() {
        previewView = findViewById(R.id.previewView)
        detectionOverlay = findViewById(R.id.detectionOverlay)
        statusText = findViewById(R.id.statusText)
        detectionStatsText = findViewById(R.id.detectionStatsText)
        startStopButton = findViewById(R.id.startStopButton)
        backButton = findViewById(R.id.backButton)
        cameraToggleButton = findViewById(R.id.cameraToggleButton)
        collectionButton = findViewById(R.id.collectionButton)
    }
    
    private fun setupClickListeners() {
        backButton.setOnClickListener {
            finish()
        }
        
        startStopButton.setOnClickListener {
            toggleDetection()
        }
        
        cameraToggleButton.setOnClickListener {
            flipCamera()
        }
        
        collectionButton.setOnClickListener {
            val intent = Intent(this, CollectionActivity::class.java)
            startActivity(intent)
        }
        
        detectionOverlay.setOnObjectTappedListener { detectedObject ->
            addObjectToCollection(detectedObject)
        }
    }
    
    private fun initializeObjectDetector() {
        // Use SINGLE_IMAGE_MODE for more reliable detection
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()  // Re-enable classification for SINGLE_IMAGE_MODE
            .build()
            
        objectDetector = ObjectDetection.getClient(options)
        statusText.text = "Object detector initialized (single image mode)"
        Log.d(TAG, "ML Kit Object Detector initialized with SINGLE_IMAGE_MODE and classification")
    }
    
    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }
    
    private fun requestPermissions() {
        activityResultLauncher.launch(REQUIRED_PERMISSIONS)
    }
    
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        
        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                bindCameraUseCases()
                statusText.text = "Camera ready"
            } catch (exc: Exception) {
                Log.e(TAG, "Use case binding failed", exc)
                statusText.text = "Camera initialization failed"
            }
        }, ContextCompat.getMainExecutor(this))
    }
    
    private fun bindCameraUseCases() {
        val cameraProvider = cameraProvider ?: return
        
        // Preview
        preview = Preview.Builder().build()
        preview?.setSurfaceProvider(previewView.surfaceProvider)
        
        // Image analyzer for object detection
        imageAnalyzer = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        
        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                this,
                cameraSelector,
                preview,
                imageAnalyzer
            )
        } catch (exc: Exception) {
            Log.e(TAG, "Use case binding failed", exc)
            statusText.text = "Camera binding failed"
        }
    }
    
    private fun toggleDetection() {
        if (isDetecting) {
            stopDetection()
        } else {
            startDetection()
        }
    }
    
    private fun startDetection() {
        isDetecting = true
        startStopButton.text = "Stop Detection"
        statusText.text = "Detecting objects..."
        
        imageAnalyzer?.setAnalyzer(cameraExecutor) { imageProxy ->
            val currentTime = System.currentTimeMillis()
            
            // Process only every 500ms to maintain performance
            if (currentTime - lastProcessingTime < processingInterval) {
                imageProxy.close()
                return@setAnalyzer
            }
            
            lastProcessingTime = currentTime
            processImageProxy(imageProxy)
        }
    }
    
    private fun stopDetection() {
        isDetecting = false
        startStopButton.text = "Start Detection"
        statusText.text = "Detection stopped"
        
        imageAnalyzer?.clearAnalyzer()
        
        // Clear current detections
        detectedObjects.clear()
        runOnUiThread {
            detectionOverlay.updateDetections(detectedObjects)
            updateDetectionStats()
        }
    }
    
    private fun flipCamera() {
        cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        
        if (cameraProvider != null) {
            bindCameraUseCases()
        }
    }
    
    @OptIn(ExperimentalGetImage::class)
    private fun processImageProxy(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            Log.d(TAG, "Processing image: ${mediaImage.width}x${mediaImage.height}, rotation: ${imageProxy.imageInfo.rotationDegrees}")
            
            objectDetector.process(image)
                .addOnSuccessListener { detectedObjects ->
                    Log.d(TAG, "ML Kit returned ${detectedObjects.size} detected objects")
                    handleDetectionResults(detectedObjects, imageProxy)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Object detection failed.", e)
                    imageProxy.close()
                }
        } else {
            Log.w(TAG, "MediaImage is null, skipping processing")
            imageProxy.close()
        }
    }
    
    private fun handleDetectionResults(
        mlKitObjects: List<com.google.mlkit.vision.objects.DetectedObject>,
        imageProxy: ImageProxy
    ) {
        val newDetections = mlKitObjects.mapNotNull { mlKitObject ->
            // Debug: Log all labels for this object
            Log.d(TAG, "Object detected with ${mlKitObject.labels.size} labels:")
            mlKitObject.labels.forEachIndexed { index, label ->
                Log.d(TAG, "  Label $index: '${label.text}' (confidence: ${label.confidence})")
            }
            
            // Get the first label if available
            val label = if (mlKitObject.labels.isNotEmpty()) {
                mlKitObject.labels[0].text
            } else {
                "Object"
            }
            
            // Use label confidence or base confidence for unlabeled objects
            val confidence = if (mlKitObject.labels.isNotEmpty()) {
                mlKitObject.labels[0].confidence
            } else {
                // For objects without labels, use 0.7f
                0.7f
            }
            
            Log.d(TAG, "Processing object: '$label', confidence: $confidence, boundingBox: ${mlKitObject.boundingBox}, trackingId: ${mlKitObject.trackingId}")
            
            // Accept objects with confidence >= 0.3f
            if (confidence >= 0.3f) {
                val boundingBox = scaleBoundingBox(mlKitObject.boundingBox, imageProxy)
                
                DetectedObject(
                    name = label,
                    confidence = confidence,
                    boundingBox = boundingBox,
                    category = ObjectCategory.fromMlKitLabel(label)
                )
            } else {
                Log.d(TAG, "Object filtered out due to low confidence: $label ($confidence)")
                null
            }
        }
        
        // Update UI on main thread
        runOnUiThread {
            detectedObjects.clear()
            detectedObjects.addAll(newDetections)
            detectionOverlay.updateDetections(detectedObjects)
            updateDetectionStats()
        }
        
        imageProxy.close()
    }
    
    private fun scaleBoundingBox(
        boundingBox: android.graphics.Rect,
        imageProxy: ImageProxy
    ): BoundingBox {
        // Scale coordinates to match the camera preview dimensions
        val scaleX = previewView.width.toFloat() / imageProxy.width.toFloat()
        val scaleY = previewView.height.toFloat() / imageProxy.height.toFloat()

        return BoundingBox(
            left = boundingBox.left * scaleX,
            top = boundingBox.top * scaleY,
            right = boundingBox.right * scaleX,
            bottom = boundingBox.bottom * scaleY
        )
    }
    
    private fun updateDetectionStats() {
        val count = detectedObjects.size
        detectionStatsText.text = if (count == 0) {
            "No objects detected"
        } else {
            "$count object${if (count == 1) "" else "s"} detected"
        }
    }
    
    private fun addObjectToCollection(detectedObject: DetectedObject) {
        // Prevent multiple API calls
        if (isProcessingConversation) {
            Toast.makeText(this, "Already processing a conversation, please wait...", Toast.LENGTH_SHORT).show()
            return
        }

        // Stop detection immediately when user taps on an object
        if (isDetecting) {
            stopDetection()
        }

        isProcessingConversation = true

        CoroutineScope(Dispatchers.Main).launch {
            // Capture the current camera image on main thread
            val imagePath = captureCurrentImage(detectedObject)

            // Add to local collection first (for backup/offline use)
            val localResult = withContext(Dispatchers.IO) {
                collectionRepository.addDetectedObjectToCollection(detectedObject, imagePath)
            }

            if (localResult.isFailure) {
                val error = localResult.exceptionOrNull()
                if (error?.message?.contains("Duplicate") == true) {
                    Toast.makeText(
                        this@ObjectDetectionActivity,
                        "Object already added recently",
                        Toast.LENGTH_SHORT
                    ).show()
                    isProcessingConversation = false
                    return@launch
                }
            }

            if (imagePath != null) {
                val imageFile = File(imagePath)
                if (imageFile.exists()) {
                    if (fromConversation && existingConversationId != null) {
                        // Add image to existing conversation
                        try {
                            // Set the active conversation first using resumeConversation
                            val conversationId = existingConversationId ?: return@launch
                            conversationRepository.resumeConversation(conversationId)

                            val result = conversationRepository.addImageToConversation(imageFile)
                            result.fold(
                                onSuccess = {
                                    Toast.makeText(
                                        this@ObjectDetectionActivity,
                                        "Image added to conversation",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    // Go back to conversation
                                    finish()
                                },
                                onFailure = { error ->
                                    Log.e(TAG, "Failed to add image to conversation", error)
                                    Toast.makeText(
                                        this@ObjectDetectionActivity,
                                        "Failed to add image: ${error.message}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        } catch (e: Exception) {
                            Log.e(TAG, "Error adding image to conversation", e)
                            Toast.makeText(
                                this@ObjectDetectionActivity,
                                "Failed to add image to conversation",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else if (ApiConfig.enableConversationOnTap) {
                        // Start new conversation (original behavior)
                        val intent = Intent(this@ObjectDetectionActivity, ConversationActivity::class.java).apply {
                            putExtra("object_name", detectedObject.name)
                            putExtra("image_path", imagePath)
                            putExtra("loading_state", true) // Indicate we need to start conversation
                        }

                        Toast.makeText(
                            this@ObjectDetectionActivity,
                            "Opening conversation...",
                            Toast.LENGTH_SHORT
                        ).show()

                        startActivity(intent)
                    } else {
                        // Just save to collection without starting conversation
                        Toast.makeText(
                            this@ObjectDetectionActivity,
                            "Object saved to collection",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    // Reset processing flag after successful navigation
                    isProcessingConversation = false
                } else {
                    Log.w(TAG, "Image file not found: $imagePath")
                    Toast.makeText(
                        this@ObjectDetectionActivity,
                        "Image capture failed, added to local collection only",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                Toast.makeText(
                    this@ObjectDetectionActivity,
                    "Image capture failed, added to local collection only",
                    Toast.LENGTH_SHORT
                ).show()
                isProcessingConversation = false
            }
        }.invokeOnCompletion { throwable ->
            // Ensure processing flag is reset even if there's an error
            if (throwable != null) {
                Log.e(TAG, "Error in addObjectToCollection", throwable)
                runOnUiThread {
                    isProcessingConversation = false
                    Toast.makeText(
                        this@ObjectDetectionActivity,
                        "Error processing object: ${throwable.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun startConversationInBackground(imageFile: File, hintCategory: String) {
        CoroutineScope(Dispatchers.IO).launch {
            Log.d(TAG, "Starting background conversation for: $hintCategory")

            try {
                val result = conversationRepository.startConversationWithImage(imageFile, hintCategory)

                result.fold(
                    onSuccess = { conversationId ->
                        Log.d(TAG, "Background conversation started successfully: $conversationId")
                        // The ConversationActivity will handle receiving the conversation ID
                        // through its broadcast receiver or polling mechanism
                    },
                    onFailure = { error ->
                        Log.e(TAG, "Failed to start background conversation", error)
                        // ConversationActivity will handle the error state
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "Exception in background conversation", e)
            }
        }
    }

    private suspend fun startConversationWithImage(imageFile: File, hintCategory: String) {
        Toast.makeText(
            this@ObjectDetectionActivity,
            "Starting conversation about ${hintCategory}...",
            Toast.LENGTH_SHORT
        ).show()

        val result = conversationRepository.startConversationWithImage(imageFile, hintCategory)

        result.fold(
            onSuccess = { conversationId ->
                Log.d(TAG, "Conversation started successfully: $conversationId")

                // Navigate to conversation activity
                val intent = Intent(this@ObjectDetectionActivity, ConversationActivity::class.java).apply {
                    putExtra("conversation_id", conversationId)
                    putExtra("object_name", hintCategory)
                }

                Toast.makeText(
                    this@ObjectDetectionActivity,
                    "Conversation started! Opening chat...",
                    Toast.LENGTH_SHORT
                ).show()

                startActivity(intent)
            },
            onFailure = { error ->
                Log.e(TAG, "Failed to start conversation", error)
                Toast.makeText(
                    this@ObjectDetectionActivity,
                    "Failed to start conversation: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }
    
    private suspend fun captureCurrentImage(detectedObject: DetectedObject): String? {
        return try {
            Log.d(TAG, "Starting image capture for object: ${detectedObject.name}")
            
            // Capture from the preview view (must be on main thread)
            val bitmap = previewView.getBitmap()
            Log.d(TAG, "Captured bitmap: ${bitmap?.width}x${bitmap?.height}")
            
            if (bitmap != null) {
                // Crop the bitmap to the detected object's bounding box (with padding)
                val croppedBitmap = cropBitmapToObject(bitmap, detectedObject.boundingBox)
                
                // Switch to IO thread for file operations
                withContext(Dispatchers.IO) {
                    // Create a unique filename for this captured image
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val filename = "object_${detectedObject.id}_$timestamp.jpg"
                    
                    // Create the images directory
                    val imagesDir = File(filesDir, "captured_objects")
                    if (!imagesDir.exists()) {
                        val created = imagesDir.mkdirs()
                        Log.d(TAG, "Created images directory: $created, path: ${imagesDir.absolutePath}")
                    }
                    
                    val imageFile = File(imagesDir, filename)
                    Log.d(TAG, "Target image file: ${imageFile.absolutePath}")
                    
                    // Save the cropped bitmap
                    FileOutputStream(imageFile).use { out ->
                        val success = croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out) // Increased quality to 90
                        Log.d(TAG, "Image compression success: $success")
                    }
                    
                    // Verify the file was created
                    val fileExists = imageFile.exists()
                    val fileSize = if (fileExists) imageFile.length() else 0
                    Log.d(TAG, "Image file created: $fileExists, size: ${fileSize} bytes")
                    Log.d(TAG, "Saved captured image: ${imageFile.absolutePath}")
                    
                    imageFile.absolutePath
                }
            } else {
                Log.w(TAG, "Failed to capture bitmap from preview")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error capturing image", e)
            null
        }
    }
    
    private fun cropBitmapToObject(originalBitmap: Bitmap, boundingBox: BoundingBox): Bitmap {
        return try {
            // Add 25% padding around the detected object for better context
            val objectWidth = boundingBox.width
            val objectHeight = boundingBox.height
            val paddingX = objectWidth * 0.25f // 25% padding horizontally
            val paddingY = objectHeight * 0.25f // 25% padding vertically
            
            val left = maxOf(0, (boundingBox.left - paddingX).toInt())
            val top = maxOf(0, (boundingBox.top - paddingY).toInt())
            val right = minOf(originalBitmap.width, (boundingBox.right + paddingX).toInt())
            val bottom = minOf(originalBitmap.height, (boundingBox.bottom + paddingY).toInt())
            
            val width = right - left
            val height = bottom - top
            
            Log.d(TAG, "Cropping bitmap with 25% padding - Original: ${originalBitmap.width}x${originalBitmap.height}, BoundingBox: ${boundingBox.left},${boundingBox.top},${boundingBox.right},${boundingBox.bottom}")
            Log.d(TAG, "Crop region with 25% padding: left=$left, top=$top, width=$width, height=$height")
            
            if (width > 0 && height > 0) {
                val croppedBitmap = Bitmap.createBitmap(originalBitmap, left, top, width, height)
                Log.d(TAG, "Successfully cropped bitmap to ${croppedBitmap.width}x${croppedBitmap.height}")
                croppedBitmap
            } else {
                Log.w(TAG, "Invalid crop dimensions, using scaled original")
                // If cropping fails, return the original bitmap scaled down
                Bitmap.createScaledBitmap(originalBitmap, 300, 300, true)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error cropping bitmap", e)
            // Return a scaled down version of the original if cropping fails
            Bitmap.createScaledBitmap(originalBitmap, 300, 300, true)
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        objectDetector.close()
    }
}