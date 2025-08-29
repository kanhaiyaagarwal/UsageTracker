package ai.kany.labs.usagetracker

import android.graphics.RectF
import java.util.*

data class DetectedObject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val confidence: Float,
    val boundingBox: BoundingBox,
    val category: ObjectCategory? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class BoundingBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    
    fun toRectF(): RectF = RectF(left, top, right, bottom)
}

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
    BAG("Bag", "Goods/Bag"),
    
    // Generic fallback
    OTHER("Other", "Other");
    
    companion object {
        fun fromMlKitLabel(label: String): ObjectCategory {
            return values().find { it.mlKitLabel.equals(label, ignoreCase = true) } 
                ?: values().find { label.contains(it.displayName, ignoreCase = true) }
                ?: OTHER
        }
    }
}