package com.example.recipes.activities

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.recipes.R
import com.example.recipes.utils.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Recibe imágenes compartidas directamente (pulsación larga -> "Compartir imagen" en Chrome/Google Imágenes,
 * o desde la Galería/Google Fotos), las estandariza automáticamente a 512×512 JPEG en local y las
 * inyecta directamente en CategoriesActivity sin pedir confirmaciones extra.
 */
class ReceiveImageActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.action != Intent.ACTION_SEND || intent.type?.startsWith("image/") != true) {
            finish()
            return
        }

        val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        val imageUri: Uri? = streamUri
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri

        if (imageUri == null) {
            Toast.makeText(this, R.string.category_image_error, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        Toast.makeText(this, R.string.share_image_processing, Toast.LENGTH_SHORT).show()

        lifecycleScope.launch(Dispatchers.IO) {
            val savedPath = ImageUtils.decodeAndSaveFromUri(this@ReceiveImageActivity, imageUri)
            withContext(Dispatchers.Main) {
                if (savedPath != null) {
                    val catIntent = Intent(this@ReceiveImageActivity, CategoriesActivity::class.java).apply {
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
                        this@ReceiveImageActivity,
                        R.string.category_image_error,
                        Toast.LENGTH_SHORT
                    ).show()
                }
                finish()
            }
        }
    }
}
