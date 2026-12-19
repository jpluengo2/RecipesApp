package com.example.recipes.utils

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.recipes.data.daos.CategoryDao
import com.example.recipes.data.daos.RecipeDao
import com.example.recipes.data.entities.Category
import com.example.recipes.data.entities.Recipe

@Database(entities = [Recipe::class, Category::class], version = 7, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun recipeDao(): RecipeDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recipes ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recipes ADD COLUMN videoUrl TEXT")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    INSERT INTO categories (name, imagePath)
                    SELECT 'Dieta Vegana', 'cat_vegano.jpg'
                    WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = 'Dieta Vegana')
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE recipes
                    SET category = 'Dieta Vegana', image = 'cat_vegano.jpg'
                    WHERE id IN (
                        '11815','16817','6502','11920','10002',
                        '8545','14144','16779','271','3882',
                        '18443','1014','18982','15458','10149',
                        '1470','10056','8863','7720','10464',
                        '17054','19678','19279','14979','12894'
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "recipes_database"
                )
                    .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
