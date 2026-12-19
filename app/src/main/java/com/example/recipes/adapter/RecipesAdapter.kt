package com.example.recipes.adapter

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.recipes.R
import com.example.recipes.data.entities.Recipe
import com.example.recipes.databinding.ItemRecipeBinding
import com.example.recipes.utils.ImageUtils

class RecipesAdapter(
    private var recipes: List<Recipe>,
    private val onClick: (Recipe) -> Unit,
    private val onFavoriteToggle: (Recipe) -> Unit
) : RecyclerView.Adapter<RecipesAdapter.RecipeViewHolder>() {

    private val expandedIds = mutableSetOf<String>()

    fun updateList(newItems: List<Recipe>) {
        this.recipes = newItems
        notifyDataSetChanged()
    }

    inner class RecipeViewHolder(val binding: ItemRecipeBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecipeViewHolder {
        val binding = ItemRecipeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return RecipeViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RecipeViewHolder, position: Int) {
        val recipe = recipes[position]
        with(holder.binding) {
            // 1. Textos principales y Etiqueta Dorada
            tvRecipeName.text = recipe.name
            tvCategoryBadge.text = recipe.category.ifBlank { "Otros Platos" }
            val description = recipe.description.orEmpty().trim()
            tvRecipeDescription.text = description
            tvRecipeDescription.visibility = if (description.isEmpty()) View.GONE else View.VISIBLE
            ivExpand.visibility = if (description.isEmpty()) View.GONE else View.VISIBLE

            // 2. Estado de Favorito (corazón rojo relleno / contorno gris)
            if (recipe.isFavorite) {
                btnFavorite.setImageResource(R.drawable.ic_favorite_filled)
                btnFavorite.imageTintList = ColorStateList.valueOf(Color.parseColor("#E53935"))
            } else {
                btnFavorite.setImageResource(R.drawable.ic_favorite_border)
                btnFavorite.imageTintList = ColorStateList.valueOf(Color.parseColor("#95A5A6"))
            }
            btnFavorite.setOnClickListener { onFavoriteToggle(recipe) }

            // 3. Estado de expansión controlado por ID de receta (3 líneas colapsado)
            val isExpanded = expandedIds.contains(recipe.id)
            applyExpandState(this, isExpanded)

            ivExpand.setOnClickListener {
                val nowExpanded = if (expandedIds.contains(recipe.id)) {
                    expandedIds.remove(recipe.id)
                    false
                } else {
                    expandedIds.add(recipe.id)
                    true
                }
                applyExpandState(this, nowExpanded)
            }

            // 4. Nutrientes compactos a ancho completo con iconos finos y colores diferenciados
            val context = root.context
            val iconSize = (10 * context.resources.displayMetrics.density).toInt()

            fun resizeIcon(textView: TextView) {
                val drawables = textView.compoundDrawablesRelative
                drawables[0]?.let {
                    it.setBounds(0, 0, iconSize, iconSize)
                    textView.setCompoundDrawablesRelative(it, null, null, null)
                }
            }

            resizeIcon(tvCalories)
            resizeIcon(tvProtein)
            resizeIcon(tvFat)
            resizeIcon(tvSalt)

            val calColor = ContextCompat.getColor(context, android.R.color.holo_red_dark)
            tvCalories.text = "${recipe.calories?.toInt() ?: 0} kcal"
            tvCalories.setTextColor(calColor)
            tvCalories.compoundDrawableTintList = ColorStateList.valueOf(calColor)

            val protColor = ContextCompat.getColor(context, android.R.color.holo_green_dark)
            tvProtein.text = "${recipe.proteins?.toInt() ?: 0}g P"
            tvProtein.setTextColor(protColor)
            tvProtein.compoundDrawableTintList = ColorStateList.valueOf(protColor)

            val fatColor = ContextCompat.getColor(context, android.R.color.holo_orange_dark)
            tvFat.text = "${recipe.fat?.toInt() ?: 0}g G"
            tvFat.setTextColor(fatColor)
            tvFat.compoundDrawableTintList = ColorStateList.valueOf(fatColor)

            val saltColor = ContextCompat.getColor(context, android.R.color.holo_blue_dark)
            tvSalt.text = "${recipe.salt?.toInt() ?: 0}mg"
            tvSalt.setTextColor(saltColor)
            tvSalt.compoundDrawableTintList = ColorStateList.valueOf(saltColor)

            // 5. Imagen con Glide a través de ImageUtils (soporta drawables y fotos personalizadas)
            Glide.with(ivRecipeImage.context)
                .load(ImageUtils.resolveImageModel(ivRecipeImage.context, recipe.image))
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .error(R.drawable.placeholder_food)
                .centerCrop()
                .into(ivRecipeImage)

            // 6. Indicador discreto de vídeo guardado en la esquina inferior derecha de la foto
            ivVideoBadge.visibility =
                if (!recipe.videoUrl.isNullOrBlank()) View.VISIBLE else View.GONE

            root.setOnClickListener { onClick(recipe) }
        }
    }

    private fun applyExpandState(binding: ItemRecipeBinding, isExpanded: Boolean) {
        if (isExpanded) {
            binding.tvRecipeDescription.maxLines = Integer.MAX_VALUE
            binding.ivExpand.rotation = 180f
        } else {
            binding.tvRecipeDescription.maxLines = 2
            binding.ivExpand.rotation = 0f
        }
    }

    override fun getItemCount() = recipes.size
}
