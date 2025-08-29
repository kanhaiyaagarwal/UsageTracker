package ai.kany.labs.usagetracker

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import ai.kany.labs.usagetracker.database.CollectedObject
import com.bumptech.glide.Glide
import java.io.File
import android.util.Log

class CollectedObjectsAdapter(
    private val onDeleteClick: (CollectedObject) -> Unit,
    private val onItemClick: (CollectedObject) -> Unit
) : RecyclerView.Adapter<CollectedObjectsAdapter.ObjectViewHolder>() {
    
    private var objects = listOf<CollectedObject>()
    
    // Icon mapping for different object types
    private val objectIcons = mapOf(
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
    
    fun updateObjects(newObjects: List<CollectedObject>) {
        objects = newObjects
        notifyDataSetChanged()
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ObjectViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_collected_object, parent, false)
        return ObjectViewHolder(view)
    }
    
    override fun onBindViewHolder(holder: ObjectViewHolder, position: Int) {
        holder.bind(objects[position])
    }
    
    override fun getItemCount(): Int = objects.size
    
    inner class ObjectViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val objectImageView: ImageView = itemView.findViewById(R.id.objectImageView)
        private val objectIconText: TextView = itemView.findViewById(R.id.objectIconText)
        private val objectNameText: TextView = itemView.findViewById(R.id.objectNameText)
        private val confidenceText: TextView = itemView.findViewById(R.id.confidenceText)
        private val categoryText: TextView = itemView.findViewById(R.id.categoryText)
        private val timestampText: TextView = itemView.findViewById(R.id.timestampText)
        private val deleteButton: Button = itemView.findViewById(R.id.deleteButton)
        
        fun bind(collectedObject: CollectedObject) {
            Log.d("CollectedObjectsAdapter", "Binding object: ${collectedObject.objectName}, imagePath: ${collectedObject.imagePath}")
            
            // Try to load captured image first, fallback to emoji icon
            if (!collectedObject.imagePath.isNullOrEmpty()) {
                val imageFile = File(collectedObject.imagePath)
                val exists = imageFile.exists()
                val size = if (exists) imageFile.length() else 0
                Log.d("CollectedObjectsAdapter", "Image file exists: $exists, size: $size bytes, path: ${collectedObject.imagePath}")
                
                if (exists && size > 0) {
                    // Show the captured image
                    objectImageView.visibility = View.VISIBLE
                    objectIconText.visibility = View.GONE
                    
                    Log.d("CollectedObjectsAdapter", "Loading image with Glide for: ${collectedObject.objectName}")
                    Glide.with(itemView.context)
                        .load(imageFile)
                        .centerInside()
                        .placeholder(android.graphics.Color.parseColor("#333333"))
                        .error(android.graphics.Color.parseColor("#333333"))
                        .into(objectImageView)
                } else {
                    // Image file doesn't exist or is empty, show emoji fallback
                    Log.d("CollectedObjectsAdapter", "Image file missing or empty, using emoji fallback")
                    showEmojiFallback(collectedObject)
                }
            } else {
                // No image path, show emoji fallback
                Log.d("CollectedObjectsAdapter", "No image path, using emoji fallback")
                showEmojiFallback(collectedObject)
            }
            
            objectNameText.text = collectedObject.objectName
            confidenceText.text = collectedObject.getFormattedConfidence()
            categoryText.text = collectedObject.category
            timestampText.text = collectedObject.getFormattedTimestamp()
            
            // Set confidence color
            val confidenceValue = (collectedObject.confidence * 100).toInt()
            val confidenceColor = when {
                confidenceValue >= 80 -> android.graphics.Color.parseColor("#4CAF50") // Green
                confidenceValue >= 60 -> android.graphics.Color.parseColor("#FF9800") // Orange
                else -> android.graphics.Color.parseColor("#F44336") // Red
            }
            confidenceText.setTextColor(confidenceColor)
            
            // Set click listeners
            itemView.setOnClickListener {
                onItemClick(collectedObject)
            }
            
            deleteButton.setOnClickListener {
                onDeleteClick(collectedObject)
            }
        }
        
        private fun showEmojiFallback(collectedObject: CollectedObject) {
            objectImageView.visibility = View.GONE
            objectIconText.visibility = View.VISIBLE
            
            val icon = getIconForObject(collectedObject.objectName)
            objectIconText.text = icon
        }
        
        private fun getIconForObject(objectName: String): String {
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
    }
}