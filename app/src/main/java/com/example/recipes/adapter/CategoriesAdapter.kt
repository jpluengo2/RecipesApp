package com.example.recipes.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.recipes.R
import com.example.recipes.data.entities.Category
import com.example.recipes.databinding.ItemCategoryBinding
import com.example.recipes.utils.ImageUtils

class CategoriesAdapter(
    private var categories: List<Category>,
    private var recipeCounts: Map<String, Int>,
    private val onSelectCategory: (Category) -> Unit,
    private val onEditCategory: (Category) -> Unit
) : RecyclerView.Adapter<CategoriesAdapter.CategoryViewHolder>() {

    fun updateData(newCategories: List<Category>, newCounts: Map<String, Int>) {
        this.categories = newCategories
        this.recipeCounts = newCounts
        notifyDataSetChanged()
    }

    inner class CategoryViewHolder(val binding: ItemCategoryBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemCategoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CategoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        val category = categories[position]
        val count = recipeCounts[category.name] ?: 0
        with(holder.binding) {
            tvCategoryName.text = category.name
            tvCategoryCount.text = if (count == 1) "1 receta" else "$count recetas"

            val imageModel = ImageUtils.resolveImageModel(ivCategoryImage.context, category.imagePath)
            Glide.with(ivCategoryImage.context)
                .load(imageModel)
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .error(R.drawable.placeholder_food)
                .centerCrop()
                .into(ivCategoryImage)

            root.setOnClickListener { onSelectCategory(category) }
            btnEditCategory.setOnClickListener { onEditCategory(category) }
        }
    }

    override fun getItemCount() = categories.size
}
