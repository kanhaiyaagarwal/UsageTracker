package ai.kany.labs.usagetracker.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.*

@Entity(tableName = "collected_objects")
data class CollectedObject(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val objectName: String,
    val confidence: Float,
    val imagePath: String? = null,
    val boundingBoxJson: String, // JSON serialized BoundingBox
    val collectedAt: Long = System.currentTimeMillis(),
    val category: String = "Other",
    // New editable fields
    val objectType: String = "", // Custom type/classification
    val objectUse: String = "", // What it's used for
    val details: String = "", // Additional details/notes
    val purchaseDate: Long? = null, // When it was purchased
    val warrantyDate: Long? = null, // When warranty expires
    val reminderText: String = "", // Reminder text
    val reminderDate: Long? = null, // When to remind
    val isReminderActive: Boolean = false, // Is reminder enabled
    val conversationId: String? = null // Associated conversation ID
) {
    fun getFormattedTimestamp(): String {
        return java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.getDefault())
            .format(Date(collectedAt))
    }
    
    fun getFormattedConfidence(): String {
        return "${(confidence * 100).toInt()}%"
    }
    
    fun getFormattedPurchaseDate(): String? {
        return purchaseDate?.let {
            java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(Date(it))
        }
    }
    
    fun getFormattedWarrantyDate(): String? {
        return warrantyDate?.let {
            java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(Date(it))
        }
    }
    
    fun getFormattedReminderDate(): String? {
        return reminderDate?.let {
            java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.getDefault()).format(Date(it))
        }
    }
}