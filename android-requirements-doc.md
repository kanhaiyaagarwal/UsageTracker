# Android Object Scanner App - Requirements Document

## 📱 Project Overview

### Vision
Create a native Android application that uses the device camera to detect objects in real-time and allows users to tap detected objects to save them to a personal collection.

### Target Platform
- **Primary**: Android (API Level 21+, Android 5.0+)
- **Architecture**: MVVM with Android Architecture Components
- **Language**: Kotlin
- **Minimum SDK**: 21 (covers 95%+ of Android devices)
- **Target SDK**: 34 (Android 14)

---

## 🏗️ Core Technical Stack

| Component | Technology | Purpose |
|-----------|------------|---------|
| **Camera** | CameraX | Provides lifecycle-aware, simplified API for camera preview, image capture, and image analysis |
| **ML Model** | ML Kit Object Detection API | Google's on-device solution for real-time object detection. Uses pre-trained model optimized for mobile |
| **Local Database** | Room Persistence Library | Stores user's collection of saved objects (image path, label, timestamp, confidence score) |
| **Async Operations** | Kotlin Coroutines | Handles background tasks (ML processing, database operations) without blocking main thread |
| **Image Loading** | Glide | Efficiently loads and displays saved images in collection list with caching |
| **UI Data Binding** | ViewBinding + LiveData | Provides clean interface between View (UI) and ViewModel (logic) |
| **Dependency Injection** | Hilt (Dagger) | Manages dependencies across the application |
| **Navigation** | Navigation Component | Handles fragment transitions and deep linking |

---

## ⚡ Core Features & User Stories

### 1. Real-Time Object Detection
**As a user, I want to see live camera preview with detected objects highlighted**

**Acceptance Criteria:**
- ✅ Camera preview fills the screen in portrait mode
- ✅ Detected objects show colored bounding boxes with labels
- ✅ Object detection runs at 2-3 FPS for smooth performance
- ✅ Minimum 70% confidence threshold for object display
- ✅ Support up to 10 simultaneous object detections per frame
- ✅ Detection overlay shows object name and confidence percentage

**Technical Implementation:**
```kotlin
// CameraFragment.kt - Real-time detection
class CameraFragment : Fragment() {
    private val imageAnalyzer = ImageAnalysis.Analyzer { imageProxy ->
        objectDetector.process(imageProxy)
            .addOnSuccessListener { detections ->
                updateDetectionOverlay(detections)
            }
    }
}
```

### 2. Add Objects to Collection from Video Stream
**As a user, I want to tap on detected objects to add them to my collection**

**Acceptance Criteria:**
- ✅ Tapping a detected object bounding box adds it to collection
- ✅ Visual feedback shows object was successfully added (green flash animation)
- ✅ Duplicate prevention: same object type within 5 seconds is ignored
- ✅ Auto-capture image of detected object for collection
- ✅ Object metadata saved: name, confidence, timestamp, image path
- ✅ Collection counter updates in real-time

**Technical Implementation:**
```kotlin
// DetectionOverlayView.kt - Touch handling
class DetectionOverlayView : View {
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val touchedDetection = findDetectionAtPoint(event.x, event.y)
        touchedDetection?.let { detection ->
            viewModel.addObjectToCollection(detection)
            showSuccessAnimation()
        }
        return true
    }
}
```

### 3. Object Collection Management
**As a user, I want to view and manage my saved objects**

**Acceptance Criteria:**
- ✅ Grid/list view of all collected objects with thumbnails
- ✅ Display object name, confidence score, and collection timestamp
- ✅ Search functionality by object name
- ✅ Filter by date range or object category
- ✅ Sort by name, date, or confidence score
- ✅ Delete individual objects with confirmation dialog
- ✅ Bulk delete with multi-select
- ✅ Export collection data as JSON
- ✅ Clear entire collection with confirmation

**Technical Implementation:**
```kotlin
// CollectionFragment.kt - Collection display
class CollectionFragment : Fragment() {
    private val adapter = CollectionAdapter { objectItem ->
        when (it) {
            is CollectionAction.Delete -> viewModel.deleteObject(objectItem.id)
            is CollectionAction.View -> showObjectDetails(objectItem)
        }
    }
}
```

### 4. Camera Controls & Settings
**As a user, I want to control camera behavior and app settings**

**Acceptance Criteria:**
- ✅ Start/stop object detection toggle button
- ✅ Switch between front/back camera
- ✅ Flashlight toggle for low-light scenarios
- ✅ Confidence threshold adjustment (50%-95%)
- ✅ Detection frame rate control (1-5 FPS)
- ✅ Auto-focus and exposure controls
- ✅ Camera permission handling with user-friendly messaging

---

## 🎯 Supported Object Categories

### ML Kit Object Detection Classes
```kotlin
enum class ObjectCategory(val displayName: String, val mlKitLabel: String) {
    // Daily Household Items
    ELECTRONICS_TV("Television", "Goods/Electronics/Television"),
    ELECTRONICS_LAPTOP("Laptop", "Goods/Electronics/Computer/Laptop"),
    ELECTRONICS_PHONE("Mobile Phone", "Goods/Electronics/Mobile phone"),
    
    // Furniture  
    FURNITURE_CHAIR("Chair", "Furniture/Chair"),
    FURNITURE_TABLE("Table", "Furniture/Table"),
    FURNITURE_SOFA("Sofa", "Furniture/Sofa bed"),
    
    // Kitchen Items
    KITCHEN_APPLIANCE("Kitchen Appliance", "Goods/Kitchen & dining/Kitchen appliance"),
    KITCHEN_UTENSIL("Kitchen Utensil", "Goods/Kitchen & dining/Kitchen utensil"),
    
    // Common Items
    BOOK("Book", "Goods/Book"),
    BOTTLE("Bottle", "Goods/Bottle"),
    BAG("Bag", "Goods/Bag")
}
```

**Note:** ML Kit supports 400+ object labels with hierarchical classification, providing more detailed detection than COCO-SSD.

---

## 🏛️ App Architecture (MVVM)

### Architecture Overview
```
┌─────────────────────────────────────┐
│             UI Layer                │
│  ┌─────────────┐  ┌─────────────┐   │
│  │ Camera      │  │ Collection  │   │ 
│  │ Fragment    │  │ Fragment    │   │
│  └─────────────┘  └─────────────┘   │
└─────────────────────────────────────┘
                  │
┌─────────────────────────────────────┐
│           ViewModel Layer           │
│  ┌─────────────┐  ┌─────────────┐   │
│  │ Camera      │  │ Collection  │   │
│  │ ViewModel   │  │ ViewModel   │   │
│  └─────────────┘  └─────────────┘   │
└─────────────────────────────────────┘
                  │
┌─────────────────────────────────────┐
│          Repository Layer           │
│  ┌─────────────┐  ┌─────────────┐   │
│  │ Object      │  │ Collection  │   │
│  │ Detection   │  │ Repository  │   │
│  │ Repository  │  │             │   │
│  └─────────────┘  └─────────────┘   │
└─────────────────────────────────────┘
                  │
┌─────────────────────────────────────┐
│           Data Layer                │
│  ┌─────────────┐  ┌─────────────┐   │
│  │ ML Kit      │  │ Room        │   │
│  │ API         │  │ Database    │   │
│  └─────────────┘  └─────────────┘   │
└─────────────────────────────────────┘
```

### Key Components

#### 1. Data Models
```kotlin
@Entity(tableName = "collected_objects")
data class CollectedObject(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val objectName: String,
    val confidence: Float,
    val imagePath: String,
    val boundingBox: String, // JSON serialized
    val collectedAt: Long = System.currentTimeMillis(),
    val category: String
)

data class DetectedObject(
    val id: String,
    val label: String,
    val confidence: Float,
    val boundingBox: Rect,
    val category: ObjectCategory
)
```

#### 2. Database Schema
```kotlin
@Dao
interface CollectedObjectDao {
    @Query("SELECT * FROM collected_objects ORDER BY collectedAt DESC")
    fun getAllObjects(): Flow<List<CollectedObject>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObject(obj: CollectedObject)
    
    @Delete
    suspend fun deleteObject(obj: CollectedObject)
    
    @Query("DELETE FROM collected_objects")
    suspend fun clearAllObjects()
    
    @Query("SELECT * FROM collected_objects WHERE objectName LIKE :query")
    suspend fun searchObjects(query: String): List<CollectedObject>
}
```

---

## 🔧 Technical Implementation Details

### 1. Camera Integration
```kotlin
class CameraRepository @Inject constructor() {
    
    fun setupImageAnalysis(): ImageAnalysis {
        return ImageAnalysis.Builder()
            .setTargetResolution(Size(640, 480))
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { 
                it.setAnalyzer(cameraExecutor, objectDetectionAnalyzer)
            }
    }
    
    private val objectDetectionAnalyzer = ImageAnalysis.Analyzer { imageProxy ->
        processImageForDetection(imageProxy)
    }
}
```

### 2. ML Kit Integration
```kotlin
class ObjectDetectionRepository @Inject constructor() {
    
    private val detector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableClassification()
            .build()
    )
    
    suspend fun detectObjects(image: InputImage): List<DetectedObject> {
        return suspendCoroutine { continuation ->
            detector.process(image)
                .addOnSuccessListener { objects ->
                    val detections = objects.map { it.toDetectedObject() }
                    continuation.resume(detections)
                }
                .addOnFailureListener { exception ->
                    continuation.resumeWithException(exception)
                }
        }
    }
}
```

### 3. Collection Management
```kotlin
class CollectionRepository @Inject constructor(
    private val dao: CollectedObjectDao,
    private val imageStorage: ImageStorageService
) {
    
    suspend fun addObjectToCollection(
        detection: DetectedObject,
        imageData: ByteArray
    ): Result<CollectedObject> {
        return try {
            // Save image to internal storage
            val imagePath = imageStorage.saveImage(imageData, detection.id)
            
            // Create collection object
            val collectedObject = CollectedObject(
                id = detection.id,
                objectName = detection.label,
                confidence = detection.confidence,
                imagePath = imagePath,
                boundingBox = Gson().toJson(detection.boundingBox),
                category = detection.category.displayName
            )
            
            // Save to database
            dao.insertObject(collectedObject)
            Result.success(collectedObject)
            
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
```

---

## 📱 User Interface Specifications

### 1. Camera Screen Layout
```xml
<!-- fragment_camera.xml -->
<androidx.constraintlayout.widget.ConstraintLayout>
    
    <!-- Camera Preview -->
    <androidx.camera.view.PreviewView
        android:id="@+id/previewView"
        android:layout_width="match_parent"
        android:layout_height="match_parent" />
    
    <!-- Detection Overlay -->
    <com.app.ui.DetectionOverlayView
        android:id="@+id/detectionOverlay"
        android:layout_width="match_parent"
        android:layout_height="match_parent" />
    
    <!-- Controls Bottom Sheet -->
    <LinearLayout
        android:id="@+id/controlsLayout"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_alignParentBottom="true">
        
        <Button
            android:id="@+id/startStopButton"
            android:text="@string/start_detection" />
            
        <TextView
            android:id="@+id/detectionCounter"
            android:text="0 objects" />
            
    </LinearLayout>
    
</androidx.constraintlayout.widget.ConstraintLayout>
```

### 2. Collection Screen Layout
```xml
<!-- fragment_collection.xml -->
<LinearLayout android:orientation="vertical">
    
    <!-- Search Bar -->
    <com.google.android.material.textfield.TextInputLayout>
        <com.google.android.material.textfield.TextInputEditText
            android:id="@+id/searchEditText"
            android:hint="Search objects..." />
    </com.google.android.material.textfield.TextInputLayout>
    
    <!-- Collection Stats -->
    <TextView 
        android:id="@+id/collectionStatsText"
        android:text="12 objects collected" />
    
    <!-- Objects RecyclerView -->
    <androidx.recyclerview.widget.RecyclerView
        android:id="@+id/objectsRecyclerView"
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1" />
        
</LinearLayout>
```

---

## ⚙️ Performance Requirements

### 1. Detection Performance
- **Target FPS**: 2-3 frames per second
- **Max Detection Latency**: 500ms per frame
- **Memory Usage**: < 200MB during active detection
- **CPU Usage**: < 50% on mid-range devices
- **Battery Impact**: < 20% drain per hour of use

### 2. Storage Requirements
- **Collection Size**: Support up to 1000 objects
- **Image Storage**: 50KB per object image (compressed)
- **Database Size**: < 5MB for full collection
- **Cache Management**: Auto-cleanup old images after 30 days

### 3. Device Requirements
- **Minimum**: Android 5.0 (API 21), 2GB RAM, rear camera
- **Recommended**: Android 8.0+ (API 26), 4GB RAM, auto-focus camera
- **Storage**: 100MB app size + collection storage

---

## 🔒 Permissions & Security

### Required Permissions
```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" 
                 android:maxSdkVersion="28" />
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />

<uses-feature android:name="android.hardware.camera" android:required="true" />
<uses-feature android:name="android.hardware.camera.autofocus" />
```

### Privacy Considerations
- **Local Processing**: All ML processing happens on-device
- **No Network Access**: App works completely offline
- **User Control**: Users can delete any saved images/data
- **Secure Storage**: Images stored in app-private directory

---

## 🧪 Testing Strategy

### 1. Unit Tests
- ViewModel logic testing
- Repository operations testing  
- Object detection result processing
- Database operations testing

### 2. Integration Tests
- Camera + ML Kit pipeline
- Detection → Collection flow
- Database + UI integration
- Permission handling

### 3. UI Tests (Espresso)
- Camera preview functionality
- Object detection overlay interaction
- Collection list manipulation
- Navigation between screens

### 4. Performance Tests
- Memory leak detection
- Battery usage monitoring
- Frame processing benchmarks
- Large collection handling

---

## 🚀 Development Phases

### Phase 1: Foundation (Week 1)
- ✅ Basic camera preview with CameraX
- ✅ ML Kit integration with mock detection overlay
- ✅ Room database setup with basic CRUD
- ✅ MVVM architecture with ViewModels

### Phase 2: Core Features (Week 2)
- ✅ Real-time object detection with ML Kit
- ✅ Touch-to-collect functionality
- ✅ Collection fragment with RecyclerView
- ✅ Image capture and storage

### Phase 3: Enhanced Features (Week 3)
- ✅ Search and filter functionality
- ✅ Advanced camera controls
- ✅ Export/import collection data
- ✅ Settings and preferences

### Phase 4: Polish & Testing (Week 4)
- ✅ UI/UX improvements and animations
- ✅ Comprehensive testing suite
- ✅ Performance optimization
- ✅ Documentation and code cleanup

---

## 📋 Definition of Done

### For Each Feature:
- ✅ Code implemented following MVVM architecture
- ✅ Unit tests written and passing
- ✅ UI tests covering main scenarios
- ✅ Code reviewed and approved
- ✅ Performance benchmarks met
- ✅ Accessibility features implemented
- ✅ Documentation updated

### For Release:
- ✅ All acceptance criteria met
- ✅ Performance requirements satisfied
- ✅ Security review completed
- ✅ User acceptance testing passed
- ✅ Play Store requirements met
- ✅ Crash-free rate > 99.5%