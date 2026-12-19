package com.example.recipes.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.example.recipes.R
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

object ImageUtils {

    private const val CUSTOM_PREFIX = "custom:"
    private const val CUSTOM_DIR_NAME = "category_images"
    private const val TARGET_SIZE_PX = 512
    private const val JPEG_QUALITY = 86

    /**
     * Devuelve el modelo compatible con Glide (File para fotos personalizadas guardadas en local,
     * o Int @DrawableRes para fotos incluidas en res/drawable/), con fallback seguro a placeholder_food.
     */
    fun resolveImageModel(context: Context, imagePath: String?): Any {
        if (imagePath.isNullOrBlank()) return R.drawable.placeholder_food

        if (imagePath.startsWith(CUSTOM_PREFIX)) {
            val fileName = imagePath.removePrefix(CUSTOM_PREFIX).trim()
            if (fileName.isNotEmpty()) {
                val file = File(getCustomImagesDir(context), fileName)
                if (file.exists() && file.length() > 0L) {
                    return file
                }
            }
            return R.drawable.placeholder_food
        }

        return getDrawableIdByName(context, imagePath)
    }

    /**
     * Resuelve el ID de recurso drawable a partir del nombre de archivo (ej. "cat_atun.jpg" o "cat_atun").
     */
    fun getDrawableIdByName(context: Context, imageName: String?): Int {
        if (imageName.isNullOrBlank()) return R.drawable.placeholder_food

        val cleanName = imageName
            .substringAfterLast("/")
            .substringBeforeLast(".")
            .trim()
            .lowercase()

        if (cleanName.isEmpty()) return R.drawable.placeholder_food

        val resId = context.resources.getIdentifier(cleanName, "drawable", context.packageName)
        return if (resId != 0) resId else R.drawable.placeholder_food
    }

    /**
     * Devuelve un texto legible para mostrar debajo de la vista previa en el editor de categorías.
     */
    fun getDisplayLabel(imagePath: String?): String {
        if (imagePath.isNullOrBlank()) return "cat_generico.jpg"
        return if (imagePath.startsWith(CUSTOM_PREFIX)) {
            "Foto personalizada (512×512)"
        } else {
            imagePath
        }
    }

    /**
     * Devuelve la lista ordenada de nombres de drawables disponibles para categorías (prefijo "cat_").
     */
    fun getAvailableCategoryImageNames(): List<String> {
        return R.drawable::class.java.fields
            .map { it.name }
            .filter { it.startsWith("cat_") && !it.contains("_borrar") }
            .sorted()
    }

    /**
     * Estandariza cualquier Bitmap (recorte cuadrado centrado + escalado 512×512 + JPEG calidad 86)
     * y lo guarda en el almacenamiento privado offline de la aplicación.
     * Devuelve la referencia lógica "custom:<archivo>.jpg".
     */
    fun saveStandardizedCategoryImage(context: Context, source: Bitmap): String {
        val squareBitmap = centerCropSquare(source)
        val scaledBitmap = if (squareBitmap.width != TARGET_SIZE_PX || squareBitmap.height != TARGET_SIZE_PX) {
            Bitmap.createScaledBitmap(squareBitmap, TARGET_SIZE_PX, TARGET_SIZE_PX, true)
        } else {
            squareBitmap
        }

        val dir = getCustomImagesDir(context)
        val fileName = "cat_custom_${System.currentTimeMillis()}.jpg"
        val outFile = File(dir, fileName)

        FileOutputStream(outFile).use { fos ->
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
        }

        if (scaledBitmap !== squareBitmap && !scaledBitmap.isRecycled) {
            scaledBitmap.recycle()
        }
        if (squareBitmap !== source && !squareBitmap.isRecycled) {
            squareBitmap.recycle()
        }

        return "$CUSTOM_PREFIX$fileName"
    }

    /**
     * Decodifica de forma segura (sin agotar memoria y respetando orientación EXIF en API 28+)
     * una imagen elegida de la galería del dispositivo y la guarda estandarizada a 512×512 JPEG.
     */
    fun decodeAndSaveFromUri(context: Context, uri: Uri): String? {
        val bitmap = decodeSafeBitmap(context, uri) ?: return null
        return try {
            saveStandardizedCategoryImage(context, bitmap)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun decodeSafeBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = maxOf(info.size.width, info.size.height)
                    if (maxDim > 1024) {
                        val scale = 1024f / maxDim
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOptions)
                }
                var sampleSize = 1
                while (boundsOptions.outWidth / sampleSize > 1024 || boundsOptions.outHeight / sampleSize > 1024) {
                    sampleSize *= 2
                }
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOptions)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun centerCropSquare(src: Bitmap): Bitmap {
        val size = min(src.width, src.height)
        val xOffset = (src.width - size) / 2
        val yOffset = (src.height - size) / 2
        return Bitmap.createBitmap(src, xOffset, yOffset, size, size)
    }

    private fun getCustomImagesDir(context: Context): File {
        val dir = File(context.filesDir, CUSTOM_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}
