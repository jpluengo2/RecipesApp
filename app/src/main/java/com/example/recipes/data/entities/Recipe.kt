package com.example.recipes.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

@Entity(tableName = "recipes")
data class Recipe(
    @PrimaryKey
    @SerializedName("id") val id: String,

    @SerializedName("Titulo") val name: String,

    @SerializedName("Descripcion") val description: String? = "",

    @SerializedName("Categorias") val categories: String?,

    @SerializedName("Ingredientes") val ingredients: String,

    @SerializedName("Instrucciones") val instructions: String,

    @SerializedName("Calorias") val calories: Double? = 0.0,
    @SerializedName("Proteinas") val proteins: Double? = 0.0,
    @SerializedName("Grasa") val fat: Double? = 0.0,
    @SerializedName("Sal") val salt: Double? = 0.0,

    @SerializedName("Rating") val rating: Double? = 0.0,

    @SerializedName("Imagen") val image: String,
    @SerializedName("Category") val category: String = "Otros Platos",

    val isFavorite: Boolean = false,
    val videoUrl: String? = null
)
