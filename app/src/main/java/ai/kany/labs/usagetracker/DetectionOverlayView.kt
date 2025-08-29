package ai.kany.labs.usagetracker

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat

class DetectionOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
        textSize = 48f
        typeface = Typeface.DEFAULT_BOLD
        isAntiAlias = true
    }
    
    private val backgroundPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private var detections = listOf<DetectedObject>()
    private var onObjectTapped: ((DetectedObject) -> Unit)? = null
    
    // Colors for different object categories
    private val colors = listOf(
        "#4CAF50", // Green
        "#2196F3", // Blue  
        "#FF9800", // Orange
        "#9C27B0", // Purple
        "#F44336", // Red
        "#00BCD4", // Cyan
        "#FFEB3B", // Yellow
        "#795548"  // Brown
    )

    fun updateDetections(detections: List<DetectedObject>) {
        this.detections = detections
        invalidate()
    }
    
    fun setOnObjectTappedListener(listener: (DetectedObject) -> Unit) {
        onObjectTapped = listener
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        detections.forEachIndexed { index, detection ->
            val colorIndex = index % colors.size
            val color = Color.parseColor(colors[colorIndex])
            
            // Draw bounding box
            paint.color = color
            val rect = RectF(
                detection.boundingBox.left,
                detection.boundingBox.top,
                detection.boundingBox.right,
                detection.boundingBox.bottom
            )
            canvas.drawRect(rect, paint)
            
            // Draw label background
            val label = "${detection.name} (${(detection.confidence * 100).toInt()}%)"
            val textBounds = Rect()
            paint.getTextBounds(label, 0, label.length, textBounds)
            
            val labelBackground = RectF(
                detection.boundingBox.left,
                detection.boundingBox.top - textBounds.height() - 16f,
                detection.boundingBox.left + textBounds.width() + 24f,
                detection.boundingBox.top
            )
            
            backgroundPaint.color = color
            canvas.drawRect(labelBackground, backgroundPaint)
            
            // Draw label text
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawText(
                label,
                detection.boundingBox.left + 12f,
                detection.boundingBox.top - 8f,
                paint
            )
            
            // Reset paint style
            paint.style = Paint.Style.STROKE
        }
    }
    
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val touchedObject = findDetectionAtPoint(event.x, event.y)
            touchedObject?.let { detection ->
                onObjectTapped?.invoke(detection)
                showTapFeedback(detection)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
    
    private fun findDetectionAtPoint(x: Float, y: Float): DetectedObject? {
        return detections.find { detection ->
            val bbox = detection.boundingBox
            x >= bbox.left && x <= bbox.right &&
            y >= bbox.top && y <= bbox.bottom
        }
    }
    
    private fun showTapFeedback(detection: DetectedObject) {
        // Create a brief visual feedback animation
        val originalAlpha = alpha
        alpha = 0.7f
        
        post {
            alpha = originalAlpha
        }
    }
}