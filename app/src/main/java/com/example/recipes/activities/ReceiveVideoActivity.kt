package com.example.recipes.activities

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Patterns
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.recipes.R
import com.example.recipes.data.entities.Recipe
import com.example.recipes.utils.AppDatabase
import com.example.recipes.utils.ImageUtils
import com.example.recipes.utils.WikimediaImageSearcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReceiveVideoActivity : AppCompatActivity() {

    companion object {
        const val PREFS_NAME = "recipes_prefs"
        const val KEY_LAST_RECIPE_ID = "last_opened_recipe_id"
        const val KEY_LAST_CATEGORY_ID = "last_edited_category_id"
        const val KEY_LAST_SHARE_CONTEXT = "last_share_context"
        const val CONTEXT_RECIPE = "recipe"
        const val CONTEXT_CATEGORY = "category"

        fun extractFirstUrl(rawText: String?): String? {
            if (rawText.isNullOrBlank()) return null
            val match = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE).find(rawText)
            val candidate = match?.value?.trimEnd('.', ',', ';', ')', ']', '"', '\'') ?: return null
            return if (Patterns.WEB_URL.matcher(candidate).matches()) candidate else null
        }

        private fun isVideoUrl(url: String): Boolean {
            val lower = url.lowercase()
            return lower.contains("youtube.com/") ||
                lower.contains("youtu.be/") ||
                lower.contains("vimeo.com/") ||
                lower.contains("tiktok.com/") ||
                lower.contains("dailymotion.com/")
        }

        private fun isLikelyImageOrGoogleShareUrl(url: String): Boolean {
            val lower = url.lowercase()
            val pathNoQuery = lower.substringBefore("?")
            return lower.contains("images.app.goo.gl") ||
                lower.contains("share.google") ||
                lower.contains("google.com/imgres") ||
                lower.contains("google.es/imgres") ||
                lower.contains("googleusercontent.com") ||
                lower.contains("wikimedia.org") ||
                lower.contains("unsplash.com") ||
                lower.contains("pexels.com") ||
                pathNoQuery.endsWith(".jpg") ||
                pathNoQuery.endsWith(".jpeg") ||
                pathNoQuery.endsWith(".png") ||
                pathNoQuery.endsWith(".webp")
        }
    }

    private lateinit var db: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        db = AppDatabase.getDatabase(this)

        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") {
            finish()
            return
        }

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        val extractedUrl = extractFirstUrl(sharedText)

        if (extractedUrl == null) {
            Toast.makeText(this, R.string.share_no_valid_url, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val lastContext = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString(KEY_LAST_SHARE_CONTEXT, CONTEXT_RECIPE)

        val routeAsImage = when {
            isVideoUrl(extractedUrl) -> false
            isLikelyImageOrGoogleShareUrl(extractedUrl) -> true
            lastContext == CONTEXT_CATEGORY -> true
            else -> false
        }

        if (routeAsImage) {
            handleSharedImageUrl(extractedUrl)
        } else {
            handleSharedVideoUrl(extractedUrl)
        }
    }

    /**
     * Descarga y estandariza directamente (512×512 JPEG) la imagen compartida desde Google Imágenes/Chrome
     * sin pedir confirmación extra, devolviéndola al diálogo de Categorías (donde el usuario tiene Guardar/Cancelar).
     */
    private fun handleSharedImageUrl(imagePageUrl: String) {
        Toast.makeText(this, R.string.share_image_processing, Toast.LENGTH_SHORT).show()

        lifecycleScope.launch(Dispatchers.IO) {
            val bitmap = WikimediaImageSearcher.downloadBitmapFromSharedWebUrl(imagePageUrl)
            val savedPath = bitmap?.let {
                try {
                    ImageUtils.saveStandardizedCategoryImage(this@ReceiveVideoActivity, it)
                } finally {
                    if (!it.isRecycled) it.recycle()
                }
            }

            withContext(Dispatchers.Main) {
                if (savedPath != null) {
                    val catIntent = Intent(this@ReceiveVideoActivity, CategoriesActivity::class.java).apply {
                        putExtra(CategoriesActivity.EXTRA_INCOMING_IMAGE_PATH, savedPath)
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    startActivity(catIntent)
                } else {
                    Toast.makeText(
                        this@ReceiveVideoActivity,
                        R.string.share_image_failed,
                        Toast.LENGTH_LONG
                    ).show()
                }
                finish()
            }
        }
    }

    private fun handleSharedVideoUrl(videoUrl: String) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val lastRecipeId = prefs.getString(KEY_LAST_RECIPE_ID, null)

        lifecycleScope.launch(Dispatchers.IO) {
            val lastRecipe = if (!lastRecipeId.isNullOrBlank()) {
                db.recipeDao().getRecipeById(lastRecipeId)
            } else {
                null
            }

            withContext(Dispatchers.Main) {
                if (lastRecipe != null) {
                    showQuickConfirmDialog(lastRecipe, videoUrl)
                } else {
                    showRecipePickerDialog(videoUrl)
                }
            }
        }
    }

    private fun showQuickConfirmDialog(recipe: Recipe, videoUrl: String) {
        AlertDialog.Builder(this)
            .setTitle(R.string.share_confirm_title)
            .setMessage(getString(R.string.share_confirm_message, recipe.name, videoUrl))
            .setPositiveButton(R.string.share_save_here) { _, _ ->
                saveVideoAndOpenRecipe(recipe, videoUrl)
            }
            .setNeutralButton(R.string.share_choose_other) { _, _ ->
                showRecipePickerDialog(videoUrl)
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                finish()
            }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun showRecipePickerDialog(videoUrl: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val allRecipes = db.recipeDao().getAll()
            withContext(Dispatchers.Main) {
                if (allRecipes.isEmpty()) {
                    finish()
                    return@withContext
                }

                val dialogView = layoutInflater.inflate(R.layout.dialog_pick_category, null)
                val etFilter = dialogView.findViewById<EditText>(R.id.etFilterCategory)
                val lvRecipes = dialogView.findViewById<ListView>(R.id.lvCategories)
                etFilter.setHint(R.string.share_pick_recipe_hint)

                var filtered: List<Recipe> = allRecipes
                val listAdapter = ArrayAdapter(
                    this@ReceiveVideoActivity,
                    android.R.layout.simple_list_item_1,
                    filtered.map { it.name }.toMutableList()
                )
                lvRecipes.adapter = listAdapter

                etFilter.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val query = s?.toString().orEmpty().trim().lowercase()
                        filtered = if (query.isEmpty()) {
                            allRecipes
                        } else {
                            allRecipes.filter { it.name.lowercase().contains(query) }
                        }
                        listAdapter.clear()
                        listAdapter.addAll(filtered.map { it.name })
                        listAdapter.notifyDataSetChanged()
                    }
                    override fun afterTextChanged(s: Editable?) = Unit
                })

                val dialog = AlertDialog.Builder(this@ReceiveVideoActivity)
                    .setTitle(R.string.share_pick_recipe_title)
                    .setView(dialogView)
                    .setNegativeButton(R.string.cancel) { _, _ -> finish() }
                    .setOnCancelListener { finish() }
                    .create()

                lvRecipes.setOnItemClickListener { _, _, position, _ ->
                    val chosen = filtered[position]
                    dialog.dismiss()
                    saveVideoAndOpenRecipe(chosen, videoUrl)
                }

                dialog.show()
            }
        }
    }

    private fun saveVideoAndOpenRecipe(recipe: Recipe, videoUrl: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            db.recipeDao().updateVideoUrl(recipe.id, videoUrl)
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@ReceiveVideoActivity,
                    getString(R.string.share_video_saved_in, recipe.name),
                    Toast.LENGTH_SHORT
                ).show()

                val detailIntent = Intent(this@ReceiveVideoActivity, DetailActivity::class.java).apply {
                    putExtra(DetailActivity.EXTRA_RECIPE_ID, recipe.id)
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                }
                startActivity(detailIntent)
                finish()
            }
        }
    }
}
