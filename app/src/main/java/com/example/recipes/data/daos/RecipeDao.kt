package com.example.recipes.data.daos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.recipes.data.entities.Recipe

data class CategoryRecipeCount(
    val category: String,
    val count: Int
)

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes")
    fun getAllRecipes(): List<Recipe>

    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun getRecipeById(id: String): Recipe?

    @Query("SELECT count(*) FROM recipes")
    suspend fun countRecipes(): Int

    @Query("SELECT count(*) FROM recipes WHERE isFavorite = 1")
    suspend fun countFavoriteRecipes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(recipes: List<Recipe>)

    @Query("SELECT * FROM recipes ORDER BY name ASC")
    suspend fun getAll(): List<Recipe>

    @Query("SELECT * FROM recipes WHERE isFavorite = 1 ORDER BY name ASC")
    suspend fun getFavorites(): List<Recipe>

    @Query("SELECT * FROM recipes WHERE category = :categoryName ORDER BY name ASC")
    suspend fun getByCategory(categoryName: String): List<Recipe>

    @Query("SELECT * FROM recipes WHERE isFavorite = 1 AND category = :categoryName ORDER BY name ASC")
    suspend fun getFavoritesByCategory(categoryName: String): List<Recipe>

    @Query(
        """
        SELECT * FROM recipes
        WHERE name LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
           OR categories LIKE '%' || :query || '%'
           OR category LIKE '%' || :query || '%'
           OR ingredients LIKE '%' || :query || '%'
        ORDER BY name ASC
        """
    )
    suspend fun searchRecipes(query: String): List<Recipe>

    @Query(
        """
        SELECT * FROM recipes
        WHERE isFavorite = 1
          AND (
              name LIKE '%' || :query || '%'
              OR description LIKE '%' || :query || '%'
              OR categories LIKE '%' || :query || '%'
              OR category LIKE '%' || :query || '%'
              OR ingredients LIKE '%' || :query || '%'
          )
        ORDER BY name ASC
        """
    )
    suspend fun searchFavoriteRecipes(query: String): List<Recipe>

    @Query(
        """
        SELECT * FROM recipes
        WHERE category = :categoryName
          AND (
              name LIKE '%' || :query || '%'
              OR description LIKE '%' || :query || '%'
              OR categories LIKE '%' || :query || '%'
              OR ingredients LIKE '%' || :query || '%'
          )
        ORDER BY name ASC
        """
    )
    suspend fun searchRecipesInCategory(categoryName: String, query: String): List<Recipe>

    @Query(
        """
        SELECT * FROM recipes
        WHERE isFavorite = 1
          AND category = :categoryName
          AND (
              name LIKE '%' || :query || '%'
              OR description LIKE '%' || :query || '%'
              OR categories LIKE '%' || :query || '%'
              OR ingredients LIKE '%' || :query || '%'
          )
        ORDER BY name ASC
        """
    )
    suspend fun searchFavoriteRecipesInCategory(categoryName: String, query: String): List<Recipe>

    @Query("UPDATE recipes SET isFavorite = :isFavorite WHERE id = :recipeId")
    suspend fun updateFavorite(recipeId: String, isFavorite: Boolean)

    @Query("UPDATE recipes SET videoUrl = :videoUrl WHERE id = :recipeId")
    suspend fun updateVideoUrl(recipeId: String, videoUrl: String?)

    @Query("UPDATE recipes SET category = :newCategory, image = :newImage WHERE id = :recipeId")
    suspend fun updateRecipeCategory(recipeId: String, newCategory: String, newImage: String)

    @Query("UPDATE recipes SET category = :newCategory, image = :newImage WHERE category = :oldCategory")
    suspend fun updateCategoryForAllRecipes(oldCategory: String, newCategory: String, newImage: String)

    @Query("SELECT category, COUNT(*) as count FROM recipes GROUP BY category")
    suspend fun getRecipeCountsByCategory(): List<CategoryRecipeCount>
}
