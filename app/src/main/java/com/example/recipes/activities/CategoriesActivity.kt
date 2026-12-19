package com.example.recipes.activities

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.recipes.R
import com.example.recipes.adapter.CategoriesAdapter
import com.example.recipes.data.entities.Category
import com.example.recipes.databinding.ActivityCategoriesBinding
import com.example.recipes.utils.AppDatabase
import com.example.recipes.utils.ImageUtils
import com.example.recipes.utils.OnlineImageResult
import com.example.recipes.utils.WikimediaImageSearcher
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CategoriesActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SELECTED_CATEGORY = "extra_selected_category"
        const val EXTRA_INCOMING_IMAGE_PATH = "extra_incoming_image_path"
    }

    private lateinit var binding: ActivityCategoriesBinding
    private lateinit var db: AppDatabase
    private lateinit var adapter: CategoriesAdapter

    private var searchView: SearchView? = null
    private var totalCategoriesCount: Int = 0
    private var currentQuery: String = ""

    private var pendingGalleryCallback: ((Uri) -> Unit)? = null
    private var activeEditImageReceiver: ((String) -> Unit)? = null
    private var activeOnlineDialog: AlertDialog? = null

    private val galleryPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val callback = pendingGalleryCallback
        pendingGalleryCallback = null
        if (uri != null && callback != null) {
            callback(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCategoriesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.apply {
            title = getString(R.string.menu_categories)
            setDisplayHomeAsUpEnabled(true)
        }

        db = AppDatabase.getDatabase(this)

        adapter = CategoriesAdapter(
            categories = emptyList(),
            recipeCounts = emptyMap(),
            onSelectCategory = { category ->
                val result = Intent().putExtra(EXTRA_SELECTED_CATEGORY, category.name)
                setResult(RESULT_OK, result)
                finish()
            },
            onEditCategory = { category ->
                showCategoryEditDialog(category)
            }
        )

        binding.rvCategories.layoutManager = LinearLayoutManager(this)
        binding.rvCategories.adapter = adapter

        binding.fabAddCategory.setOnClickListener {
            showCategoryEditDialog(existingCategory = null)
        }

        loadCategories()

        intent?.getStringExtra(EXTRA_INCOMING_IMAGE_PATH)?.let { incomingPath ->
            intent.removeExtra(EXTRA_INCOMING_IMAGE_PATH)
            handleIncomingSharedPhoto(incomingPath)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val incomingPath = intent.getStringExtra(EXTRA_INCOMING_IMAGE_PATH)
        if (!incomingPath.isNullOrBlank()) {
            intent.removeExtra(EXTRA_INCOMING_IMAGE_PATH)
            handleIncomingSharedPhoto(incomingPath)
        }
    }

    /**
     * Aplica directamente una foto estandarizada compartida desde Google Imágenes / Chrome / Galería:
     * - Si el diálogo de Editar/Nueva categoría sigue abierto, inyecta la foto directamente en su vista previa.
     * - Si no estaba abierto, reabre la última categoría en edición (o muestra selector de categoría) con la foto ya cargada.
     */
    private fun handleIncomingSharedPhoto(standardizedPath: String) {
        activeOnlineDialog?.dismiss()
        activeOnlineDialog = null

        val liveReceiver = activeEditImageReceiver
        if (liveReceiver != null) {
            liveReceiver(standardizedPath)
            Toast.makeText(this, R.string.category_image_standardized, Toast.LENGTH_SHORT).show()
            return
        }

        val prefs = getSharedPreferences(ReceiveVideoActivity.PREFS_NAME, MODE_PRIVATE)
        val lastCatId = prefs.getInt(ReceiveVideoActivity.KEY_LAST_CATEGORY_ID, -1)

        lifecycleScope.launch(Dispatchers.IO) {
            val lastCat = if (lastCatId > 0) db.categoryDao().getCategoryById(lastCatId) else null
            withContext(Dispatchers.Main) {
                if (lastCat != null) {
                    showCategoryEditDialog(existingCategory = lastCat, prefilledImagePath = standardizedPath)
                    Toast.makeText(
                        this@CategoriesActivity,
                        R.string.category_image_standardized,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    showPickCategoryForPhotoDialog(standardizedPath)
                }
            }
        }
    }

    private fun showPickCategoryForPhotoDialog(standardizedPath: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val allCategories = db.categoryDao().getAllCategories()
            withContext(Dispatchers.Main) {
                if (allCategories.isEmpty()) {
                    showCategoryEditDialog(existingCategory = null, prefilledImagePath = standardizedPath)
                    return@withContext
                }

                val dialogView = layoutInflater.inflate(R.layout.dialog_pick_category, null)
                val etFilter = dialogView.findViewById<EditText>(R.id.etFilterCategory)
                val lvCategories = dialogView.findViewById<ListView>(R.id.lvCategories)

                var filtered: List<Category> = allCategories
                val listAdapter = ArrayAdapter(
                    this@CategoriesActivity,
                    android.R.layout.simple_list_item_1,
                    filtered.map { it.name }.toMutableList()
                )
                lvCategories.adapter = listAdapter

                etFilter.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val q = s?.toString().orEmpty().trim().lowercase()
                        filtered = if (q.isEmpty()) allCategories else allCategories.filter {
                            it.name.lowercase().contains(q)
                        }
                        listAdapter.clear()
                        listAdapter.addAll(filtered.map { it.name })
                        listAdapter.notifyDataSetChanged()
                    }
                    override fun afterTextChanged(s: Editable?) = Unit
                })

                val dialog = AlertDialog.Builder(this@CategoriesActivity)
                    .setTitle(R.string.share_pick_category_title)
                    .setView(dialogView)
                    .setNegativeButton(R.string.cancel, null)
                    .create()

                lvCategories.setOnItemClickListener { _, _, position, _ ->
                    val chosen = filtered[position]
                    dialog.dismiss()
                    showCategoryEditDialog(existingCategory = chosen, prefilledImagePath = standardizedPath)
                }

                dialog.show()
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.categories_menu, menu)
        val searchItem = menu?.findItem(R.id.menu_search_categories)
        searchView = searchItem?.actionView as? SearchView
        searchView?.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                currentQuery = query.orEmpty().trim()
                loadCategories()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                currentQuery = newText.orEmpty().trim()
                loadCategories()
                return true
            }
        })
        updateSearchHint()
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun loadCategories() {
        lifecycleScope.launch(Dispatchers.IO) {
            val allCategories = db.categoryDao().getAllCategories()
            totalCategoriesCount = allCategories.size

            val filtered = if (currentQuery.isEmpty()) {
                allCategories
            } else {
                db.categoryDao().searchCategories(currentQuery)
            }

            val countsMap = db.recipeDao().getRecipeCountsByCategory()
                .associate { it.category to it.count }

            withContext(Dispatchers.Main) {
                adapter.updateData(filtered, countsMap)
                binding.tvEmptyCategories.visibility =
                    if (filtered.isEmpty()) View.VISIBLE else View.GONE
                binding.rvCategories.visibility =
                    if (filtered.isEmpty()) View.GONE else View.VISIBLE
                updateSearchHint()
            }
        }
    }

    private fun updateSearchHint() {
        searchView?.queryHint = getString(R.string.search_categories_hint, totalCategoriesCount)
    }

    private fun showCategoryEditDialog(
        existingCategory: Category?,
        prefilledImagePath: String? = null
    ) {
        getSharedPreferences(ReceiveVideoActivity.PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putString(ReceiveVideoActivity.KEY_LAST_SHARE_CONTEXT, ReceiveVideoActivity.CONTEXT_CATEGORY)
            .putInt(ReceiveVideoActivity.KEY_LAST_CATEGORY_ID, existingCategory?.id ?: -1)
            .apply()

        val dialogView = layoutInflater.inflate(R.layout.dialog_category_edit, null)
        val etName = dialogView.findViewById<EditText>(R.id.etCategoryName)
        val ivPreview = dialogView.findViewById<ImageView>(R.id.ivSelectedPreview)
        val tvImageName = dialogView.findViewById<TextView>(R.id.tvSelectedImageName)
        val btnSearchOnline = dialogView.findViewById<MaterialButton>(R.id.btnSearchOnline)
        val btnPickGallery = dialogView.findViewById<MaterialButton>(R.id.btnPickGallery)
        val rvImageChoices = dialogView.findViewById<RecyclerView>(R.id.rvImageChoices)

        val availableImages = ImageUtils.getAvailableCategoryImageNames()
        var selectedImagePath = prefilledImagePath?.takeIf { it.isNotBlank() }
            ?: existingCategory?.imagePath?.ifBlank { "cat_generico.jpg" }
            ?: "cat_generico.jpg"

        etName.setText(existingCategory?.name.orEmpty())

        fun refreshPreview() {
            tvImageName.text = ImageUtils.getDisplayLabel(selectedImagePath)
            val model = ImageUtils.resolveImageModel(this, selectedImagePath)
            Glide.with(this)
                .load(model)
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .error(R.drawable.placeholder_food)
                .centerCrop()
                .into(ivPreview)
        }

        refreshPreview()

        val initialClean = if (selectedImagePath.startsWith("custom:")) {
            ""
        } else {
            selectedImagePath.substringAfterLast("/").substringBeforeLast(".").lowercase()
        }

        val imagePickerAdapter = ImageChoiceAdapter(
            imageNames = availableImages,
            selectedName = initialClean
        ) { pickedName ->
            selectedImagePath = "$pickedName.jpg"
            refreshPreview()
        }

        rvImageChoices.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvImageChoices.adapter = imagePickerAdapter

        val initialIdx = availableImages.indexOf(initialClean)
        if (initialIdx >= 0) {
            rvImageChoices.scrollToPosition(initialIdx)
        }

        // Registrar receptor en vivo para fotos compartidas desde Google Imágenes / Chrome
        activeEditImageReceiver = { incomingPath ->
            selectedImagePath = incomingPath
            imagePickerAdapter.clearSelection()
            refreshPreview()
        }

        // Botón 1: Buscar 10 fotos online (Wikimedia Commons + opción Google Imágenes)
        btnSearchOnline.setOnClickListener {
            val queryText = etName.text.toString().trim()
            if (queryText.isEmpty()) {
                etName.error = getString(R.string.category_enter_name_first)
                return@setOnClickListener
            }
            showOnlineImageSearchDialog(queryText) { savedCustomPath ->
                selectedImagePath = savedCustomPath
                imagePickerAdapter.clearSelection()
                refreshPreview()
            }
        }

        // Botón 2: Elegir foto desde la galería del teléfono y estandarizarla a 512×512
        btnPickGallery.setOnClickListener {
            pendingGalleryCallback = { uri ->
                lifecycleScope.launch(Dispatchers.IO) {
                    val savedPath = ImageUtils.decodeAndSaveFromUri(this@CategoriesActivity, uri)
                    withContext(Dispatchers.Main) {
                        if (savedPath != null) {
                            selectedImagePath = savedPath
                            imagePickerAdapter.clearSelection()
                            refreshPreview()
                            Toast.makeText(
                                this@CategoriesActivity,
                                R.string.category_image_standardized,
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(
                                this@CategoriesActivity,
                                R.string.category_image_error,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
            galleryPickerLauncher.launch("image/*")
        }

        val dialogTitle = if (existingCategory == null) {
            R.string.new_category_title
        } else {
            R.string.edit_category_title
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(dialogTitle)
            .setView(dialogView)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null)
            .create()

        dialog.setOnDismissListener {
            activeEditImageReceiver = null
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newName = etName.text.toString().trim()
                if (newName.isEmpty()) {
                    etName.error = getString(R.string.category_name_required)
                    return@setOnClickListener
                }

                saveCategory(existingCategory, newName, selectedImagePath) { errorMessage ->
                    if (errorMessage != null) {
                        etName.error = errorMessage
                    } else {
                        dialog.dismiss()
                        Toast.makeText(
                            this@CategoriesActivity,
                            R.string.category_saved,
                            Toast.LENGTH_SHORT
                        ).show()
                        loadCategories()
                    }
                }
            }
        }

        dialog.show()
    }

    private fun showOnlineImageSearchDialog(
        initialQuery: String,
        onImageStandardized: (String) -> Unit
    ) {
        val view = layoutInflater.inflate(R.layout.dialog_online_images, null)
        val etQuery = view.findViewById<EditText>(R.id.etOnlineQuery)
        val btnSearch = view.findViewById<MaterialButton>(R.id.btnRunOnlineSearch)
        val rvResults = view.findViewById<RecyclerView>(R.id.rvOnlineResults)
        val pbLoading = view.findViewById<ProgressBar>(R.id.pbOnlineLoading)
        val tvStatus = view.findViewById<TextView>(R.id.tvOnlineStatus)
        val btnOpenGoogle = view.findViewById<TextView>(R.id.btnOpenGoogleImages)

        etQuery.setText(initialQuery)
        etQuery.setSelection(initialQuery.length)

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.online_images_title)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .create()

        activeOnlineDialog = dialog
        dialog.setOnDismissListener {
            if (activeOnlineDialog === dialog) activeOnlineDialog = null
        }

        val onlineAdapter = OnlineImagesAdapter(emptyList()) { chosen ->
            pbLoading.visibility = View.VISIBLE
            rvResults.visibility = View.INVISIBLE
            tvStatus.visibility = View.VISIBLE
            tvStatus.setText(R.string.online_images_downloading)

            lifecycleScope.launch(Dispatchers.IO) {
                val bitmap = WikimediaImageSearcher.downloadBitmap(chosen.thumbUrl)
                val savedPath = bitmap?.let {
                    try {
                        ImageUtils.saveStandardizedCategoryImage(this@CategoriesActivity, it)
                    } finally {
                        if (!it.isRecycled) it.recycle()
                    }
                }

                withContext(Dispatchers.Main) {
                    if (!dialog.isShowing) return@withContext
                    pbLoading.visibility = View.GONE
                    if (savedPath != null) {
                        dialog.dismiss()
                        onImageStandardized(savedPath)
                        Toast.makeText(
                            this@CategoriesActivity,
                            R.string.category_image_standardized,
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        rvResults.visibility = View.VISIBLE
                        tvStatus.visibility = View.GONE
                        Toast.makeText(
                            this@CategoriesActivity,
                            R.string.category_image_error,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }

        rvResults.layoutManager = GridLayoutManager(this, 2)
        rvResults.adapter = onlineAdapter

        fun runSearch(rawQuery: String) {
            val q = rawQuery.trim()
            if (q.isEmpty()) return

            pbLoading.visibility = View.VISIBLE
            tvStatus.visibility = View.GONE
            rvResults.visibility = View.INVISIBLE

            lifecycleScope.launch(Dispatchers.IO) {
                val result = try {
                    Result.success(WikimediaImageSearcher.searchImages(q, maxResults = 10))
                } catch (e: Exception) {
                    Result.failure(e)
                }

                withContext(Dispatchers.Main) {
                    if (!dialog.isShowing) return@withContext
                    pbLoading.visibility = View.GONE
                    result.fold(
                        onSuccess = { items ->
                            if (items.isEmpty()) {
                                rvResults.visibility = View.GONE
                                tvStatus.visibility = View.VISIBLE
                                tvStatus.setText(R.string.online_images_empty)
                            } else {
                                onlineAdapter.updateItems(items)
                                tvStatus.visibility = View.GONE
                                rvResults.visibility = View.VISIBLE
                            }
                        },
                        onFailure = {
                            rvResults.visibility = View.GONE
                            tvStatus.visibility = View.VISIBLE
                            tvStatus.setText(R.string.online_images_error)
                        }
                    )
                }
            }
        }

        btnSearch.setOnClickListener { runSearch(etQuery.text.toString()) }
        etQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                runSearch(etQuery.text.toString())
                true
            } else {
                false
            }
        }

        btnOpenGoogle.setOnClickListener {
            getSharedPreferences(ReceiveVideoActivity.PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(ReceiveVideoActivity.KEY_LAST_SHARE_CONTEXT, ReceiveVideoActivity.CONTEXT_CATEGORY)
                .apply()

            val q = etQuery.text.toString().trim().ifEmpty { initialQuery }
            val googleUrl = "https://www.google.com/search?tbm=isch&q=${Uri.encode("plato $q")}"
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(googleUrl)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.video_no_app_error, Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
        runSearch(initialQuery)
    }

    private fun saveCategory(
        existing: Category?,
        newName: String,
        newImagePath: String,
        onComplete: (errorMessage: String?) -> Unit
    ) {
        lifecycleScope.launch(Dispatchers.IO) {
            val duplicate = db.categoryDao().getCategoryByName(newName)
            if (duplicate != null && duplicate.id != existing?.id) {
                withContext(Dispatchers.Main) {
                    onComplete(getString(R.string.category_name_duplicate))
                }
                return@launch
            }

            if (existing == null) {
                db.categoryDao().insertCategory(
                    Category(name = newName, imagePath = newImagePath)
                )
            } else {
                db.categoryDao().updateCategory(
                    existing.copy(name = newName, imagePath = newImagePath)
                )
                db.recipeDao().updateCategoryForAllRecipes(
                    oldCategory = existing.name,
                    newCategory = newName,
                    newImage = newImagePath
                )
            }

            withContext(Dispatchers.Main) {
                onComplete(null)
            }
        }
    }

    private class ImageChoiceAdapter(
        private val imageNames: List<String>,
        private var selectedName: String,
        private val onPick: (String) -> Unit
    ) : RecyclerView.Adapter<ImageChoiceAdapter.ChoiceViewHolder>() {

        class ChoiceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val border: FrameLayout = view.findViewById(R.id.flImageBorder)
            val image: ImageView = view.findViewById(R.id.ivChoiceImage)
        }

        fun clearSelection() {
            val prevIdx = imageNames.indexOf(selectedName)
            selectedName = ""
            if (prevIdx >= 0) notifyItemChanged(prevIdx)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChoiceViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_image_picker, parent, false)
            return ChoiceViewHolder(view)
        }

        override fun onBindViewHolder(holder: ChoiceViewHolder, position: Int) {
            val name = imageNames[position]
            val isSelected = name == selectedName
            holder.border.setBackgroundResource(
                if (isSelected) R.drawable.bg_category_badge else 0
            )
            val resId = ImageUtils.getDrawableIdByName(holder.image.context, name)
            Glide.with(holder.image.context)
                .load(resId)
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .error(R.drawable.placeholder_food)
                .centerCrop()
                .into(holder.image)

            holder.itemView.setOnClickListener {
                val previous = selectedName
                selectedName = name
                val prevIdx = imageNames.indexOf(previous)
                if (prevIdx >= 0) notifyItemChanged(prevIdx)
                notifyItemChanged(holder.adapterPosition)
                onPick(name)
            }
        }

        override fun getItemCount() = imageNames.size
    }

    private class OnlineImagesAdapter(
        private var items: List<OnlineImageResult>,
        private val onPick: (OnlineImageResult) -> Unit
    ) : RecyclerView.Adapter<OnlineImagesAdapter.OnlineViewHolder>() {

        class OnlineViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val image: ImageView = view.findViewById(R.id.ivOnlineThumb)
        }

        fun updateItems(newItems: List<OnlineImageResult>) {
            this.items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OnlineViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_online_image, parent, false)
            return OnlineViewHolder(view)
        }

        override fun onBindViewHolder(holder: OnlineViewHolder, position: Int) {
            val item = items[position]
            Glide.with(holder.image.context)
                .load(WikimediaImageSearcher.buildGlideUrl(item.thumbUrl))
                .placeholder(R.drawable.placeholder_food)
                .error(R.drawable.placeholder_food)
                .centerCrop()
                .into(holder.image)

            holder.itemView.setOnClickListener { onPick(item) }
        }

        override fun getItemCount() = items.size
    }
}
