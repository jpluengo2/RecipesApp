package com.example.recipes.activities

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.transition.TransitionManager
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.graphics.drawable.DrawableCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.recipes.R
import com.example.recipes.adapter.RecipesAdapter
import com.example.recipes.data.entities.Recipe
import com.example.recipes.databinding.ActivityRecipesBinding
import com.example.recipes.utils.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RecipesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRecipesBinding
    private lateinit var adapter: RecipesAdapter
    private lateinit var db: AppDatabase

    private var searchView: SearchView? = null
    private var favoritesMenuItem: MenuItem? = null
    private var totalRecipesCount: Int = 0
    private var favoriteRecipesCount: Int = 0
    private var onlyFavorites: Boolean = false
    private var activeCategoryFilter: String? = null
    private var currentSearchQuery: String = ""

    private val categoriesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val selectedCategory = result.data?.getStringExtra(CategoriesActivity.EXTRA_SELECTED_CATEGORY)
            if (!selectedCategory.isNullOrBlank()) {
                activeCategoryFilter = selectedCategory
                updateFilterBanner()
                loadRecipes()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRecipesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = AppDatabase.getDatabase(this)

        initView()
    }

    override fun onResume() {
        super.onResume()
        loadRecipes()
    }

    private fun initView() {
        adapter = RecipesAdapter(
            recipes = emptyList(),
            onClick = this::onItemClickListener,
            onFavoriteToggle = this::onFavoriteToggle
        )
        binding.recyclerView.adapter = adapter
        binding.recyclerView.layoutManager = LinearLayoutManager(this)

        binding.btnClearCategoryFilter.setOnClickListener {
            activeCategoryFilter = null
            onlyFavorites = false
            updateFavoritesMenuIcon()
            updateFilterBanner()
            loadRecipes()
        }

        updateFilterBanner()
    }

    private fun updateFilterBanner() {
        val category = activeCategoryFilter
        when {
            onlyFavorites && !category.isNullOrBlank() -> {
                binding.tvActiveCategoryFilter.text =
                    getString(R.string.favorites_and_category_filter_active, category)
                binding.llCategoryFilter.visibility = View.VISIBLE
            }
            onlyFavorites -> {
                binding.tvActiveCategoryFilter.text =
                    getString(R.string.favorites_filter_active, favoriteRecipesCount)
                binding.llCategoryFilter.visibility = View.VISIBLE
            }
            !category.isNullOrBlank() -> {
                binding.tvActiveCategoryFilter.text =
                    getString(R.string.category_filter_active, category)
                binding.llCategoryFilter.visibility = View.VISIBLE
            }
            else -> {
                binding.llCategoryFilter.visibility = View.GONE
            }
        }
    }

    private fun updateFavoritesMenuIcon() {
        val item = favoritesMenuItem ?: return
        if (onlyFavorites) {
            item.setIcon(R.drawable.ic_favorite_filled)
            item.icon?.let { DrawableCompat.setTint(DrawableCompat.wrap(it).mutate(), Color.parseColor("#FFD54F")) }
        } else {
            item.setIcon(R.drawable.ic_favorite_border)
            item.icon?.let { DrawableCompat.setTint(DrawableCompat.wrap(it).mutate(), Color.WHITE) }
        }
    }

    private fun loadRecipes() {
        val category = activeCategoryFilter
        val query = currentSearchQuery
        val favOnly = onlyFavorites

        lifecycleScope.launch(Dispatchers.IO) {
            totalRecipesCount = db.recipeDao().countRecipes()
            favoriteRecipesCount = db.recipeDao().countFavoriteRecipes()

            val recipesList = when {
                favOnly && !category.isNullOrBlank() && query.isNotBlank() ->
                    db.recipeDao().searchFavoriteRecipesInCategory(category, query)
                favOnly && !category.isNullOrBlank() ->
                    db.recipeDao().getFavoritesByCategory(category)
                favOnly && query.isNotBlank() ->
                    db.recipeDao().searchFavoriteRecipes(query)
                favOnly ->
                    db.recipeDao().getFavorites()
                !category.isNullOrBlank() && query.isNotBlank() ->
                    db.recipeDao().searchRecipesInCategory(category, query)
                !category.isNullOrBlank() ->
                    db.recipeDao().getByCategory(category)
                query.isNotBlank() ->
                    db.recipeDao().searchRecipes(query)
                else ->
                    db.recipeDao().getAll()
            }

            withContext(Dispatchers.Main) {
                updateFilterBanner()
                updateUI(recipesList)
                updateSearchHint()
            }
        }
    }

    private fun updateUI(recipes: List<Recipe>) {
        val isEmptyNow = recipes.isEmpty()
        val wasEmpty = binding.recyclerView.visibility != View.VISIBLE

        if (isEmptyNow != wasEmpty) {
            TransitionManager.beginDelayedTransition(binding.root)
        }

        if (isEmptyNow) {
            binding.recyclerView.visibility = View.GONE
            binding.emptyPlaceholder.visibility = View.VISIBLE
            if (onlyFavorites && currentSearchQuery.isBlank() && activeCategoryFilter.isNullOrBlank()) {
                binding.tvEmptyTitle.setText(R.string.empty_favorites_title)
                binding.tvEmptyAdvice.setText(R.string.empty_favorites_advice)
            } else {
                binding.tvEmptyTitle.setText(R.string.empty_list_title)
                binding.tvEmptyAdvice.setText(R.string.empty_list_advice)
            }
        } else {
            adapter.updateList(recipes)
            binding.recyclerView.visibility = View.VISIBLE
            binding.emptyPlaceholder.visibility = View.GONE
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.recipes_menu, menu)
        val searchItem = menu?.findItem(R.id.menu_search)
        favoritesMenuItem = menu?.findItem(R.id.action_favorites)
        updateFavoritesMenuIcon()
        initSearchView(searchItem)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_favorites -> {
                onlyFavorites = !onlyFavorites
                updateFavoritesMenuIcon()
                updateFilterBanner()
                loadRecipes()
                true
            }
            R.id.action_categories -> {
                categoriesLauncher.launch(Intent(this, CategoriesActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun initSearchView(searchItem: MenuItem?) {
        searchView = searchItem?.actionView as? SearchView

        searchView?.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                currentSearchQuery = query.orEmpty().trim()
                loadRecipes()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                currentSearchQuery = newText.orEmpty().trim()
                loadRecipes()
                return true
            }
        })

        updateSearchHint()
    }

    private fun updateSearchHint() {
        val hint = if (onlyFavorites) {
            getString(R.string.search_favorites_hint, favoriteRecipesCount)
        } else {
            getString(R.string.search_hint, totalRecipesCount)
        }
        searchView?.queryHint = hint
    }

    private fun onFavoriteToggle(recipe: Recipe) {
        val newFavoriteState = !recipe.isFavorite
        lifecycleScope.launch(Dispatchers.IO) {
            db.recipeDao().updateFavorite(recipe.id, newFavoriteState)
            withContext(Dispatchers.Main) {
                val msg = if (newFavoriteState) R.string.favorite_added else R.string.favorite_removed
                Toast.makeText(this@RecipesActivity, msg, Toast.LENGTH_SHORT).show()
                loadRecipes()
            }
        }
    }

    private fun onItemClickListener(recipe: Recipe) {
        val intent = Intent(this, DetailActivity::class.java)
        intent.putExtra(DetailActivity.EXTRA_RECIPE_ID, recipe.id)
        startActivity(intent)
    }
}
