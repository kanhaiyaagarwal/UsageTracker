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
        strokeWidth = 6f
        textSize = 32f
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

        val usedLabelPositions = mutableListOf<RectF>()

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
            
            // Draw label background with bounds checking
            val label = "${detection.name} (${(detection.confidence * 100).toInt()}%)"
            val textBounds = Rect()
            paint.getTextBounds(label, 0, label.length, textBounds)

            val padding = 12f
            val labelHeight = textBounds.height() + padding * 2
            val labelWidth = textBounds.width() + padding * 2

            // Position label above box, but keep within screen bounds
            var labelLeft = detection.boundingBox.left
            var labelTop = detection.boundingBox.top - labelHeight

            // Ensure label doesn't go off screen horizontally
            if (labelLeft + labelWidth > width) {
                labelLeft = width - labelWidth
            }
            if (labelLeft < 0) {
                labelLeft = 0f
            }

            // Ensure label doesn't go off screen vertically
            // Keep minimum distance from top and bottom edges accounting for UI controls
            val topControlsHeight = 120f // Approximate height of top controls with padding
            val bottomControlsHeight = 180f // Approximate height of bottom controls
            val minTopMargin = topControlsHeight + 16f
            val minBottomMargin = bottomControlsHeight + 16f

            if (labelTop < minTopMargin) {
                // Not enough space above, try below the box
                val belowPosition = detection.boundingBox.bottom + 8f
                if (belowPosition + labelHeight + minBottomMargin <= height) {
                    labelTop = belowPosition
                } else {
                    // Neither above nor below fits, position at minimum margin from top
                    labelTop = minTopMargin
                }
            }

            // Ensure label doesn't go below the bottom controls area
            if (labelTop + labelHeight > height - minBottomMargin) {
                labelTop = height - minBottomMargin - labelHeight
            }

            // Check for collision with existing labels and adjust position
            var finalLabelRect = RectF(labelLeft, labelTop, labelLeft + labelWidth, labelTop + labelHeight)

            for (existingRect in usedLabelPositions) {
                if (RectF.intersects(finalLabelRect, existingRect)) {
                    // Move label to avoid collision
                    labelTop += labelHeight + 8f // Add some spacing
                    finalLabelRect = RectF(labelLeft, labelTop, labelLeft + labelWidth, labelTop + labelHeight)
                }
            }

            // Keep track of this label position
            usedLabelPositions.add(finalLabelRect)

            val labelBackground = finalLabelRect

            backgroundPaint.color = color
            backgroundPaint.alpha = 200 // Slight transparency
            canvas.drawRoundRect(labelBackground, 8f, 8f, backgroundPaint)

            // Draw label text
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawText(
                label,
                finalLabelRect.left + padding,
                finalLabelRect.top + padding + textBounds.height(),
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