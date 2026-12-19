package com.example.recipes.activities

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Patterns
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.example.recipes.R
import com.example.recipes.data.entities.Category
import com.example.recipes.data.entities.Recipe
import com.example.recipes.databinding.ActivityDetailBinding
import com.example.recipes.utils.AppDatabase
import com.example.recipes.utils.ImageUtils
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailBinding
    private lateinit var db: AppDatabase
    private var currentRecipe: Recipe? = null
    private var activeRecipeId: String? = null

    companion object {
        const val EXTRA_RECIPE_ID = "extra_recipe_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = AppDatabase.getDatabase(this)

        val recipeId = intent.getStringExtra(EXTRA_RECIPE_ID)
        if (recipeId != null) {
            activeRecipeId = recipeId
            loadRecipeData(recipeId)
        } else {
            finish()
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnEditCategory.setOnClickListener { showCategoryPickerDialog() }
        binding.tvDetailCategory.setOnClickListener { showCategoryPickerDialog() }
        binding.btnFavorite.setOnClickListener { toggleFavorite() }
        binding.btnShare.setOnClickListener { shareCurrentRecipe() }

        binding.btnWatchVideo.setOnClickListener {
            val recipe = currentRecipe ?: return@setOnClickListener
            val savedUrl = recipe.videoUrl?.trim()
            if (!savedUrl.isNullOrEmpty()) {
                openExternalUrl(savedUrl)
            } else {
                openYouTubeSearch(recipe)
            }
        }
        binding.btnEditVideo.setOnClickListener { showEditVideoDialog() }
        binding.btnSearchMoreVideos.setOnClickListener {
            val recipe = currentRecipe ?: return@setOnClickListener
            openYouTubeSearch(recipe)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val recipeId = intent.getStringExtra(EXTRA_RECIPE_ID)
        if (!recipeId.isNullOrBlank()) {
            activeRecipeId = recipeId
            loadRecipeData(recipeId)
        }
    }

    override fun onResume() {
        super.onResume()
        activeRecipeId?.let { loadRecipeData(it) }
    }

    private fun loadRecipeData(id: String) {
        getSharedPreferences(ReceiveVideoActivity.PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putString(ReceiveVideoActivity.KEY_LAST_RECIPE_ID, id)
            .putString(ReceiveVideoActivity.KEY_LAST_SHARE_CONTEXT, ReceiveVideoActivity.CONTEXT_RECIPE)
            .apply()

        lifecycleScope.launch(Dispatchers.IO) {
            val recipe = db.recipeDao().getRecipeById(id)
            withContext(Dispatchers.Main) {
                if (recipe == null) {
                    finish()
                    return@withContext
                }
                currentRecipe = recipe
                bindRecipe(recipe)
            }
        }
    }

    private fun bindRecipe(recipe: Recipe) {
        binding.tvDetailTitle.text = recipe.name
        binding.tvDetailCategory.text = recipe.category.ifBlank { "Otros Platos" }

        binding.tvCalories.text = "${recipe.calories?.toInt() ?: 0}\nKcal"
        binding.tvproteins.text = "${recipe.proteins?.toInt() ?: 0}g\nProt"
        binding.tvfats.text = "${recipe.fat?.toInt() ?: 0}g\nGrasas"
        binding.tvsalt.text = "${recipe.salt?.toInt() ?: 0}mg\nSal"

        binding.ratingBar.rating = recipe.rating?.toFloat() ?: 0f

        updateFavoriteButton(recipe.isFavorite)
        bindVideoSection(recipe)

        binding.tvIngredientsContent.text = formatAsList(recipe.ingredients, "•")
        binding.tvInstructionsContent.text = formatAsList(recipe.instructions, "➤")

        val imageModel = ImageUtils.resolveImageModel(this, recipe.image)
        Glide.with(this)
            .load(imageModel)
            .diskCacheStrategy(DiskCacheStrategy.NONE)
            .error(R.drawable.placeholder_food)
            .transform(CenterCrop())
            .into(binding.ivDetailImage)
    }

    private fun bindVideoSection(recipe: Recipe) {
        val hasSavedVideo = !recipe.videoUrl.isNullOrBlank()
        if (hasSavedVideo) {
            binding.btnWatchVideo.setText(R.string.video_watch_saved)
            binding.tvVideoStatus.text = getString(R.string.video_saved_subtitle)
            binding.btnSearchMoreVideos.visibility = View.VISIBLE
        } else {
            binding.btnWatchVideo.setText(R.string.video_search_youtube)
            binding.tvVideoStatus.text = getString(R.string.video_auto_subtitle)
            binding.btnSearchMoreVideos.visibility = View.GONE
        }
    }

    private fun openYouTubeSearch(recipe: Recipe) {
        val cleanedTitle = recipe.name
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("[\"'«»]"), "")
            .replace(Regex("\\s+(II|III|IV|V)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        val query = if (cleanedTitle.lowercase().startsWith("receta")) {
            cleanedTitle
        } else {
            "receta $cleanedTitle"
        }

        val searchUrl = "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
        openExternalUrl(searchUrl)
    }

    private fun openExternalUrl(rawUrl: String) {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }

        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.video_no_app_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showEditVideoDialog() {
        val recipe = currentRecipe ?: return
        val dialogView = layoutInflater.inflate(R.layout.dialog_edit_video, null)
        val etUrl = dialogView.findViewById<EditText>(R.id.etVideoUrl)
        val btnPaste = dialogView.findViewById<MaterialButton>(R.id.btnPasteClipboard)
        etUrl.setText(recipe.videoUrl.orEmpty())

        btnPaste.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()

            val extracted = ReceiveVideoActivity.extractFirstUrl(clipText)
            val fallbackCandidate = clipText?.takeIf {
                it.isNotBlank() && Patterns.WEB_URL.matcher(
                    if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                ).matches()
            }

            val toPaste = extracted ?: fallbackCandidate
            if (toPaste != null) {
                etUrl.setText(toPaste)
                etUrl.setSelection(toPaste.length)
                etUrl.error = null
            } else {
                Toast.makeText(this, R.string.video_clipboard_empty, Toast.LENGTH_SHORT).show()
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.video_dialog_title)
            .setView(dialogView)
            .setNeutralButton(R.string.video_delete) { _, _ ->
                saveVideoUrl(recipe, null)
            }
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val input = etUrl.text.toString().trim()
                if (input.isEmpty()) {
                    saveVideoUrl(recipe, null)
                    dialog.dismiss()
                    return@setOnClickListener
                }

                val extracted = ReceiveVideoActivity.extractFirstUrl(input)
                val candidate = extracted ?: if (input.startsWith("http://") || input.startsWith("https://")) {
                    input
                } else {
                    "https://$input"
                }

                if (!Patterns.WEB_URL.matcher(candidate).matches()) {
                    etUrl.error = getString(R.string.video_invalid_url)
                    return@setOnClickListener
                }

                saveVideoUrl(recipe, candidate)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun saveVideoUrl(recipe: Recipe, newUrl: String?) {
        lifecycleScope.launch(Dispatchers.IO) {
            db.recipeDao().updateVideoUrl(recipe.id, newUrl)
            val updated = recipe.copy(videoUrl = newUrl)
            withContext(Dispatchers.Main) {
                currentRecipe = updated
                bindVideoSection(updated)
                val toastRes = if (newUrl.isNullOrBlank()) {
                    R.string.video_removed_toast
                } else {
                    R.string.video_saved_toast
                }
                Toast.makeText(this@DetailActivity, toastRes, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateFavoriteButton(isFavorite: Boolean) {
        if (isFavorite) {
            binding.btnFavorite.setImageResource(R.drawable.ic_favorite_filled)
            binding.btnFavorite.imageTintList = ColorStateList.valueOf(Color.parseColor("#E53935"))
        } else {
            binding.btnFavorite.setImageResource(R.drawable.ic_favorite_border)
            binding.btnFavorite.imageTintList = ColorStateList.valueOf(Color.parseColor("#5D6D7E"))
        }
    }

    private fun toggleFavorite() {
        val recipe = currentRecipe ?: return
        val newFavoriteState = !recipe.isFavorite
        lifecycleScope.launch(Dispatchers.IO) {
            db.recipeDao().updateFavorite(recipe.id, newFavoriteState)
            val updated = recipe.copy(isFavorite = newFavoriteState)
            withContext(Dispatchers.Main) {
                currentRecipe = updated
                updateFavoriteButton(newFavoriteState)
                val msg = if (newFavoriteState) R.string.favorite_added else R.string.favorite_removed
                Toast.makeText(this@DetailActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun shareCurrentRecipe() {
        val recipe = currentRecipe ?: return

        val cal = recipe.calories?.toInt() ?: 0
        val prot = recipe.proteins?.toInt() ?: 0
        val fat = recipe.fat?.toInt() ?: 0
        val salt = recipe.salt?.toInt() ?: 0

        val sb = StringBuilder()
        sb.append("🍽️ ").append(recipe.name).append("\n")
        if (recipe.category.isNotBlank()) {
            sb.append("🏷️ Categoría: ").append(recipe.category).append("\n")
        }
        if (cal > 0 || prot > 0 || fat > 0 || salt > 0) {
            sb.append("📊 ")
                .append("${cal} kcal · ${prot}g prot · ${fat}g grasas · ${salt}mg sal")
                .append("\n")
        }
        if (!recipe.description.isNullOrBlank()) {
            sb.append("\n").append(recipe.description.trim()).append("\n")
        }

        val ingredientsFormatted = formatAsList(recipe.ingredients, "•")
        if (ingredientsFormatted.isNotBlank()) {
            sb.append("\n🛒 INGREDIENTES:\n").append(ingredientsFormatted).append("\n")
        }

        val instructionsFormatted = formatAsNumberedSteps(recipe.instructions)
        if (instructionsFormatted.isNotBlank()) {
            sb.append("\n👨‍🍳 PREPARACIÓN:\n").append(instructionsFormatted).append("\n")
        }

        if (!recipe.videoUrl.isNullOrBlank()) {
            sb.append("\n🎬 Vídeo: ").append(recipe.videoUrl.trim()).append("\n")
        }

        sb.append("\n— Compartido desde RecipesApp")

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, recipe.name)
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_recipe_chooser)))
    }

    private fun showCategoryPickerDialog() {
        val recipe = currentRecipe ?: return

        lifecycleScope.launch(Dispatchers.IO) {
            val allCategories = db.categoryDao().getAllCategories()
            withContext(Dispatchers.Main) {
                if (allCategories.isEmpty()) return@withContext

                val dialogView = layoutInflater.inflate(R.layout.dialog_pick_category, null)
                val etFilter = dialogView.findViewById<EditText>(R.id.etFilterCategory)
                val lvCategories = dialogView.findViewById<ListView>(R.id.lvCategories)

                var filteredCategories: List<Category> = allCategories
                val listAdapter = ArrayAdapter(
                    this@DetailActivity,
                    android.R.layout.simple_list_item_1,
                    filteredCategories.map { it.name }.toMutableList()
                )
                lvCategories.adapter = listAdapter

                etFilter.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val query = s?.toString().orEmpty().trim().lowercase()
                        filteredCategories = if (query.isEmpty()) {
                            allCategories
                        } else {
                            allCategories.filter { it.name.lowercase().contains(query) }
                        }
                        listAdapter.clear()
                        listAdapter.addAll(filteredCategories.map { it.name })
                        listAdapter.notifyDataSetChanged()
                    }
                    override fun afterTextChanged(s: Editable?) = Unit
                })

                val dialog = AlertDialog.Builder(this@DetailActivity)
                    .setTitle(R.string.change_category_title)
                    .setView(dialogView)
                    .setNegativeButton(R.string.cancel, null)
                    .create()

                lvCategories.setOnItemClickListener { _, _, position, _ ->
                    val chosen = filteredCategories[position]
                    updateRecipeCategory(recipe, chosen)
                    dialog.dismiss()
                }

                dialog.show()
            }
        }
    }

    private fun updateRecipeCategory(recipe: Recipe, newCategory: Category) {
        lifecycleScope.launch(Dispatchers.IO) {
            db.recipeDao().updateRecipeCategory(recipe.id, newCategory.name, newCategory.imagePath)
            val updated = recipe.copy(category = newCategory.name, image = newCategory.imagePath)
            withContext(Dispatchers.Main) {
                currentRecipe = updated
                bindRecipe(updated)
                Toast.makeText(
                    this@DetailActivity,
                    getString(R.string.category_updated, newCategory.name),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun formatAsList(text: String?, marker: String): String {
        if (text.isNullOrEmpty()) return ""
        val lines = text.split(Regex("[\n]")).filter { it.isNotBlank() }
        return lines.joinToString("\n") { line ->
            "$marker  ${line.trim().removePrefix("-").removePrefix("•").trim()}"
        }
    }

    private fun formatAsNumberedSteps(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        val lines = text.split(Regex("[\n]")).filter { it.isNotBlank() }
        return lines.mapIndexed { idx, line ->
            "${idx + 1}. ${line.trim().removePrefix("-").removePrefix("•").trim()}"
        }.joinToString("\n\n")
    }
}
