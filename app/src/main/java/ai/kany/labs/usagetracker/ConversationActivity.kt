package ai.kany.labs.usagetracker

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ai.kany.labs.usagetracker.repository.ConversationRepository
import ai.kany.labs.usagetracker.repository.ObjectCollectionRepository
import ai.kany.labs.usagetracker.network.models.ConversationMessage
import ai.kany.labs.usagetracker.network.models.SuggestedQuestion
import kotlinx.coroutines.launch
import com.google.android.flexbox.FlexboxLayout
import java.io.File
import java.io.FileOutputStream

class ConversationActivity : AppCompatActivity() {

    private lateinit var messagesRecyclerView: RecyclerView
    private lateinit var messagesAdapter: ConversationMessagesAdapter
    private lateinit var messageInput: EditText
    private lateinit var sendButton: Button
    private lateinit var attachButton: Button
    private lateinit var endConversationButton: Button
    private lateinit var suggestedQuestionsContainer: FlexboxLayout
    private lateinit var dataCompletenessBar: ProgressBar
    private lateinit var dataCompletenessText: TextView

    private lateinit var conversationRepository: ConversationRepository
    private lateinit var objectCollectionRepository: ObjectCollectionRepository
    private var conversationId: String? = null
    private var objectName: String? = null

    companion object {
        private const val TAG = "ConversationActivity"
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA
        )
    }

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { handleFileSelection(it) }
    }

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success) {
            currentPhotoUri?.let { uri ->
                handleFileSelection(uri, isImage = true)
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] == true
        if (cameraGranted) {
            // Camera permission granted, execute pending action
            pendingCameraAction?.invoke()
            pendingCameraAction = null
        } else {
            Toast.makeText(this, "Camera permission required", Toast.LENGTH_SHORT).show()
        }
    }

    private var pendingCameraAction: (() -> Unit)? = null
    private var currentPhotoUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_conversation)

        // Adjust layout when keyboard appears - move content up
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        conversationId = intent.getStringExtra("conversation_id")
        objectName = intent.getStringExtra("object_name")
        val loadingState = intent.getBooleanExtra("loading_state", false)
        val imagePath = intent.getStringExtra("image_path")

        // If we're in loading state, show the UI immediately and start conversation in background
        if (loadingState && imagePath != null) {
            // Show loading UI
            initializeViews()
            setupRecyclerView()
            setupClickListeners()
            initializeRepository()

            // Add a loading message
            messagesAdapter.addMessage(ConversationMessage(
                id = "loading",
                conversationId = "",
                content = "Starting conversation about ${objectName}...",
                sender = ai.kany.labs.usagetracker.network.models.MessageSender.ASSISTANT,
                timestamp = System.currentTimeMillis(),
                messageType = ai.kany.labs.usagetracker.network.models.MessageType.TEXT,
                isProcessing = true
            ))

            // Start conversation in background
            lifecycleScope.launch {
                val imageFile = File(imagePath)
                if (imageFile.exists()) {
                    val result = conversationRepository.startConversationWithImage(imageFile, objectName ?: "Object")
                    result.fold(
                        onSuccess = { convId ->
                            conversationId = convId
                            // Update the object with the conversation ID for future access
                            updateObjectWithConversationId(convId)
                            // Remove loading message and continue with normal flow
                            messagesAdapter.removeMessage("loading")
                            observeConversationState()
                            conversationRepository.resumeConversation(convId)
                        },
                        onFailure = { error ->
                            Log.e(TAG, "Failed to start conversation", error)
                            Toast.makeText(this@ConversationActivity,
                                "Failed to start conversation: ${error.message}",
                                Toast.LENGTH_LONG).show()
                            finish()
                        }
                    )
                }
            }
            return
        }

        if (conversationId == null) {
            Toast.makeText(this, "Invalid conversation", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        initializeViews()
        setupRecyclerView()
        setupClickListeners()
        initializeRepository()
        observeConversationState()

        // Resume conversation if needed
        lifecycleScope.launch {
            conversationRepository.resumeConversation(conversationId!!)
        }
    }

    private fun initializeViews() {
        messagesRecyclerView = findViewById(R.id.messagesRecyclerView)
        messageInput = findViewById(R.id.messageInput)
        sendButton = findViewById(R.id.sendButton)
        attachButton = findViewById(R.id.attachButton)
        endConversationButton = findViewById(R.id.endConversationButton)
        suggestedQuestionsContainer = findViewById(R.id.suggestedQuestionsContainer)
        dataCompletenessBar = findViewById(R.id.dataCompletenessBar)
        dataCompletenessText = findViewById(R.id.dataCompletenessText)

        title = "Chat about ${objectName ?: "Object"}"

        // Auto-scroll when keyboard appears
        setupKeyboardListener()
    }

    private fun setupRecyclerView() {
        messagesAdapter = ConversationMessagesAdapter()
        messagesRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@ConversationActivity)
            adapter = messagesAdapter
        }
    }

    private fun setupClickListeners() {
        sendButton.setOnClickListener {
            sendMessage()
        }

        messageInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }

        // Focus listener to auto-scroll and ensure proper keyboard behavior
        messageInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                // Scroll to bottom when input gets focus
                if (messagesAdapter.itemCount > 0) {
                    messagesRecyclerView.postDelayed({
                        messagesRecyclerView.scrollToPosition(messagesAdapter.itemCount - 1)
                    }, 300) // Delay to account for keyboard animation
                }
            }
        }

        attachButton.setOnClickListener {
            showAttachmentOptions()
        }

        endConversationButton.setOnClickListener {
            showEndConversationDialog()
        }

        findViewById<Button>(R.id.backButton)?.setOnClickListener {
            finish()
        }
    }

    private fun initializeRepository() {
        conversationRepository = ConversationRepository(this)
        objectCollectionRepository = ObjectCollectionRepository(this)
    }

    private fun observeConversationState() {
        lifecycleScope.launch {
            conversationRepository.messages.collect { messages ->
                messagesAdapter.updateMessages(messages)
                if (messages.isNotEmpty()) {
                    messagesRecyclerView.scrollToPosition(messages.size - 1)
                }
            }
        }

        lifecycleScope.launch {
            conversationRepository.suggestedQuestions.collect { questions ->
                updateSuggestedQuestions(questions)
            }
        }

        lifecycleScope.launch {
            conversationRepository.dataCompleteness.collect { completeness ->
                updateDataCompleteness(completeness)
            }
        }

        lifecycleScope.launch {
            conversationRepository.isLoading.collect { isLoading ->
                sendButton.isEnabled = !isLoading
                attachButton.isEnabled = !isLoading
            }
        }
    }

    private fun sendMessage() {
        val message = messageInput.text.toString().trim()
        if (message.isEmpty()) return

        messageInput.text.clear()

        lifecycleScope.launch {
            val result = conversationRepository.sendMessage(message)

            result.fold(
                onSuccess = {
                    // Message handled by state flow
                },
                onFailure = { error ->
                    Log.e(TAG, "Failed to send message", error)
                    Toast.makeText(
                        this@ConversationActivity,
                        "Failed to send message: ${error.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }

    private fun updateSuggestedQuestions(questions: List<SuggestedQuestion>) {
        suggestedQuestionsContainer.removeAllViews()

        questions.take(4).forEach { question ->
            val button = Button(this).apply {
                text = question.question
                layoutParams = FlexboxLayout.LayoutParams(
                    FlexboxLayout.LayoutParams.WRAP_CONTENT,
                    FlexboxLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(8, 4, 8, 4)
                }
                setOnClickListener {
                    messageInput.setText(question.question)
                    sendMessage()
                }
            }
            suggestedQuestionsContainer.addView(button)
        }
    }

    private fun updateDataCompleteness(completeness: Float) {
        val percentage = (completeness * 100).toInt()
        dataCompletenessBar.progress = percentage
        dataCompletenessText.text = "Profile Complete: $percentage%"
    }

    private fun showAttachmentOptions() {
        // No permissions needed for file picker, show dialog directly
        showAttachmentOptionsDialog()
    }

    private fun showAttachmentOptionsDialog() {
        val options = arrayOf("Take Photo", "Choose Image", "Choose Document", "Camera Detection")

        AlertDialog.Builder(this)
            .setTitle("Add to Conversation")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> takePhoto()
                    1 -> chooseImage()
                    2 -> chooseDocument()
                    3 -> openCameraDetection()
                }
            }
            .show()
    }

    private fun openCameraDetection() {
        // Check camera permission before opening camera detection
        if (!hasCameraPermission()) {
            requestCameraPermissionAndThen { openCameraDetectionInternal() }
            return
        }

        openCameraDetectionInternal()
    }

    private fun openCameraDetectionInternal() {
        // Start ObjectDetectionActivity for camera detection
        val intent = Intent(this, ObjectDetectionActivity::class.java).apply {
            putExtra("from_conversation", true)
            putExtra("conversation_id", conversationId)
        }
        startActivity(intent)
    }

    private fun takePhoto() {
        // Check camera permission only when taking photo
        if (!hasCameraPermission()) {
            requestCameraPermissionAndThen { takePhotoInternal() }
            return
        }

        takePhotoInternal()
    }

    private fun takePhotoInternal() {
        try {
            val photoFile = File(cacheDir, "temp_photo_${System.currentTimeMillis()}.jpg")
            currentPhotoUri = androidx.core.content.FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                photoFile
            )
            cameraLauncher.launch(currentPhotoUri)
        } catch (e: Exception) {
            Log.e(TAG, "Error taking photo", e)
            Toast.makeText(this, "Failed to open camera", Toast.LENGTH_SHORT).show()
        }
    }

    private fun chooseImage() {
        filePickerLauncher.launch("image/*")
    }

    private fun chooseDocument() {
        filePickerLauncher.launch("*/*")
    }

    private fun handleFileSelection(uri: Uri, isImage: Boolean = false) {
        lifecycleScope.launch {
            try {
                val file = copyUriToFile(uri)

                if (isImageFile(file) || isImage) {
                    val result = conversationRepository.addImageToConversation(file)

                    result.fold(
                        onSuccess = {
                            Toast.makeText(
                                this@ConversationActivity,
                                "Image added to conversation",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onFailure = { error ->
                            Log.e(TAG, "Failed to add image", error)
                            Toast.makeText(
                                this@ConversationActivity,
                                "Failed to add image: ${error.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                } else {
                    val result = conversationRepository.addDocumentToConversation(file)

                    result.fold(
                        onSuccess = {
                            Toast.makeText(
                                this@ConversationActivity,
                                "Document added to conversation",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onFailure = { error ->
                            Log.e(TAG, "Failed to add document", error)
                            Toast.makeText(
                                this@ConversationActivity,
                                "Failed to add document: ${error.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }

            } catch (e: Exception) {
                Log.e(TAG, "Failed to handle file selection", e)
                Toast.makeText(this@ConversationActivity, "Failed to process file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun copyUriToFile(uri: Uri): File {
        val inputStream = contentResolver.openInputStream(uri)
            ?: throw Exception("Cannot open file")

        // Get original filename and extension from URI
        val originalFileName = getFileNameFromUri(uri)
        val extension = originalFileName?.substringAfterLast('.', "") ?: ""

        val fileName = if (extension.isNotEmpty()) {
            "temp_${System.currentTimeMillis()}.$extension"
        } else {
            "temp_${System.currentTimeMillis()}"
        }
        val tempFile = File(cacheDir, fileName)

        FileOutputStream(tempFile).use { outputStream ->
            inputStream.use { input ->
                input.copyTo(outputStream)
            }
        }

        return tempFile
    }

    private fun getFileNameFromUri(uri: Uri): String? {
        return contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            cursor.moveToFirst()
            if (nameIndex != -1) cursor.getString(nameIndex) else null
        }
    }

    private fun isImageFile(file: File): Boolean {
        val extension = file.extension.lowercase()
        // Include both supported formats and convertible formats
        return extension in listOf(
            // Backend supported formats
            "jpg", "jpeg", "png", "webp",
            // Convertible formats (Android can decode these)
            "mpo", "heic", "heif", "bmp", "gif", "tiff", "tif"
        )
    }

    private fun showEndConversationDialog() {
        AlertDialog.Builder(this)
            .setTitle("End Conversation")
            .setMessage("Are you sure you want to end this conversation? This will finalize your appliance profile.")
            .setPositiveButton("End Conversation") { _, _ ->
                endConversation()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun endConversation() {
        lifecycleScope.launch {
            val result = conversationRepository.endConversation()

            result.fold(
                onSuccess = { summary ->
                    Toast.makeText(
                        this@ConversationActivity,
                        "Conversation completed successfully!",
                        Toast.LENGTH_SHORT
                    ).show()

                    // You could show summary here if needed
                    finish()
                },
                onFailure = { error ->
                    Log.e(TAG, "Failed to end conversation", error)
                    Toast.makeText(
                        this@ConversationActivity,
                        "Failed to end conversation: ${error.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestCameraPermission() {
        permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
    }

    private fun requestCameraPermissionAndThen(action: () -> Unit) {
        pendingCameraAction = action
        requestCameraPermission()
    }

    private fun setupKeyboardListener() {
        val rootView = findViewById<android.view.View>(android.R.id.content)
        rootView.viewTreeObserver.addOnGlobalLayoutListener {
            val rect = android.graphics.Rect()
            rootView.getWindowVisibleDisplayFrame(rect)
            val screenHeight = rootView.rootView.height
            val keypadHeight = screenHeight - rect.bottom

            if (keypadHeight > screenHeight * 0.15) {
                // Keyboard is visible - scroll to bottom and ensure input is visible
                if (messagesAdapter.itemCount > 0) {
                    messagesRecyclerView.postDelayed({
                        messagesRecyclerView.scrollToPosition(messagesAdapter.itemCount - 1)
                    }, 50)
                }

                // Ensure the input field stays visible
                messageInput.postDelayed({
                    messageInput.requestFocus()
                }, 100)
            }
        }
    }

    private fun updateObjectWithConversationId(conversationId: String) {
        lifecycleScope.launch {
            try {
                objectCollectionRepository.updateObjectConversationId(
                    objectName = objectName ?: "",
                    imagePath = intent.getStringExtra("image_path"),
                    conversationId = conversationId
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update object with conversation ID", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Clean up temporary files
        cacheDir.listFiles()?.filter { it.name.startsWith("temp_") }?.forEach { it.delete() }
    }
}