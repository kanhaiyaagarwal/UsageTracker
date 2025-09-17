package ai.kany.labs.usagetracker

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ai.kany.labs.usagetracker.database.CollectedObject
import ai.kany.labs.usagetracker.repository.ObjectCollectionRepository
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.File

class CollectionActivity : AppCompatActivity() {
    
    private lateinit var backButton: Button
    private lateinit var clearAllButton: Button
    private lateinit var searchEditText: EditText
    private lateinit var exportButton: Button
    private lateinit var collectionStatsText: TextView
    private lateinit var categoryFiltersLayout: LinearLayout
    private lateinit var allCategoriesButton: Button
    private lateinit var objectsRecyclerView: RecyclerView
    private lateinit var emptyStateLayout: androidx.cardview.widget.CardView
    
    private lateinit var collectionRepository: ObjectCollectionRepository
    private lateinit var adapter: CollectedObjectsAdapter
    
    private var allObjects = listOf<CollectedObject>()
    private var filteredObjects = listOf<CollectedObject>()
    private var selectedCategory: String? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_collection)
        
        initializeViews()
        setupClickListeners()
        setupRecyclerView()
        
        collectionRepository = ObjectCollectionRepository(this)
        
        observeCollection()
        loadCategories()
    }
    
    private fun initializeViews() {
        backButton = findViewById(R.id.backButton)
        clearAllButton = findViewById(R.id.clearAllButton)
        searchEditText = findViewById(R.id.searchEditText)
        exportButton = findViewById(R.id.exportButton)
        collectionStatsText = findViewById(R.id.collectionStatsText)
        categoryFiltersLayout = findViewById(R.id.categoryFiltersLayout)
        allCategoriesButton = findViewById(R.id.allCategoriesButton)
        objectsRecyclerView = findViewById(R.id.objectsRecyclerView)
        emptyStateLayout = findViewById(R.id.emptyStateLayout)
    }
    
    private fun setupClickListeners() {
        backButton.setOnClickListener {
            finish()
        }
        
        clearAllButton.setOnClickListener {
            showClearAllConfirmation()
        }
        
        exportButton.setOnClickListener {
            exportCollection()
        }
        
        allCategoriesButton.setOnClickListener {
            selectCategory(null)
        }
        
        searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                filterObjects(s?.toString() ?: "")
            }
        })
    }
    
    private fun setupRecyclerView() {
        adapter = CollectedObjectsAdapter(
            onDeleteClick = { collectedObject ->
                showDeleteConfirmation(collectedObject)
            },
            onItemClick = { collectedObject ->
                showObjectDetails(collectedObject)
            }
        )
        
        objectsRecyclerView.layoutManager = GridLayoutManager(this, 2)
        objectsRecyclerView.adapter = adapter
    }
    
    private fun observeCollection() {
        lifecycleScope.launch {
            collectionRepository.getAllObjects().collect { objects ->
                allObjects = objects
                updateCollectionStats()
                filterObjects(searchEditText.text.toString())
            }
        }
    }
    
    private fun loadCategories() {
        lifecycleScope.launch {
            val categories = collectionRepository.getAllCategories()
            updateCategoryFilters(categories)
        }
    }
    
    private fun updateCategoryFilters(categories: List<String>) {
        // Clear existing category buttons (keep "All" button)
        val childCount = categoryFiltersLayout.childCount
        if (childCount > 1) {
            categoryFiltersLayout.removeViews(1, childCount - 1)
        }
        
        categories.forEach { category ->
            val button = Button(this).apply {
                text = category
                textSize = 12f
                setTextColor(getColor(android.R.color.white))
                setBackgroundResource(R.drawable.refresh_button_background)
                minWidth = 200
                
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    96 // 32dp in pixels
                )
                params.setMargins(0, 0, 24, 0) // 8dp right margin
                layoutParams = params
                
                setOnClickListener {
                    selectCategory(category)
                }
            }
            
            categoryFiltersLayout.addView(button)
        }
    }
    
    private fun selectCategory(category: String?) {
        selectedCategory = category
        
        // Update button states
        allCategoriesButton.alpha = if (category == null) 1.0f else 0.6f
        
        for (i in 1 until categoryFiltersLayout.childCount) {
            val button = categoryFiltersLayout.getChildAt(i) as Button
            button.alpha = if (button.text == category) 1.0f else 0.6f
        }
        
        filterObjects(searchEditText.text.toString())
    }
    
    private fun filterObjects(searchQuery: String) {
        filteredObjects = allObjects.filter { obj ->
            val matchesSearch = searchQuery.isEmpty() || 
                obj.objectName.contains(searchQuery, ignoreCase = true)
            
            val matchesCategory = selectedCategory == null || 
                obj.category == selectedCategory
            
            matchesSearch && matchesCategory
        }
        
        adapter.updateObjects(filteredObjects)
        updateEmptyState()
    }
    
    private fun updateCollectionStats() {
        val count = allObjects.size
        collectionStatsText.text = when (count) {
            0 -> "No objects collected"
            1 -> "1 object collected"
            else -> "$count objects collected"
        }
    }
    
    private fun updateEmptyState() {
        if (filteredObjects.isEmpty()) {
            objectsRecyclerView.visibility = View.GONE
            emptyStateLayout.visibility = View.VISIBLE
        } else {
            objectsRecyclerView.visibility = View.VISIBLE
            emptyStateLayout.visibility = View.GONE
        }
    }
    
    private fun showDeleteConfirmation(collectedObject: CollectedObject) {
        AlertDialog.Builder(this)
            .setTitle("Delete Object")
            .setMessage("Are you sure you want to delete '${collectedObject.objectName}' from your collection?")
            .setPositiveButton("Delete") { _, _ ->
                deleteObject(collectedObject)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun showClearAllConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("Clear All Objects")
            .setMessage("Are you sure you want to delete ALL objects from your collection? This action cannot be undone.")
            .setPositiveButton("Clear All") { _, _ ->
                clearAllObjects()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun deleteObject(collectedObject: CollectedObject) {
        lifecycleScope.launch {
            collectionRepository.deleteObject(collectedObject)
            Toast.makeText(this@CollectionActivity, "Object deleted", Toast.LENGTH_SHORT).show()
            loadCategories() // Refresh categories
        }
    }
    
    private fun clearAllObjects() {
        lifecycleScope.launch {
            collectionRepository.clearAllObjects()
            Toast.makeText(this@CollectionActivity, "All objects cleared", Toast.LENGTH_SHORT).show()
            selectedCategory = null
            selectCategory(null)
            loadCategories() // Refresh categories
        }
    }
    
    private fun exportCollection() {
        lifecycleScope.launch {
            val json = collectionRepository.exportCollectionToJson()
            
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, json)
                putExtra(Intent.EXTRA_SUBJECT, "Object Collection Export")
            }
            
            startActivity(Intent.createChooser(shareIntent, "Export Collection"))
        }
    }
    
    private fun showObjectDetails(collectedObject: CollectedObject) {
        openObjectDetails(collectedObject)
    }

    private fun openObjectDetails(collectedObject: CollectedObject) {
        val intent = Intent(this, ObjectDetailActivity::class.java)
        intent.putExtra(ObjectDetailActivity.EXTRA_OBJECT_ID, collectedObject.id)
        startActivity(intent)
    }
}