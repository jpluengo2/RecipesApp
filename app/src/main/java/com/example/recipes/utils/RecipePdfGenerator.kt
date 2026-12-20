package com.example.recipes.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.recipes.R
import com.example.recipes.data.entities.Recipe
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Genera una ficha gastronómica en PDF A4 (595×842 pt) 100% offline usando PdfDocument nativo:
 * cabecera editorial, foto real redondeada, etiqueta dorada de categoría, ficha nutricional,
 * ingredientes con viñetas, preparación numerada con paginación automática y enlace de vídeo si existe.
 */
object RecipePdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 38f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN_X
    private const val FOOTER_LINE_Y = 804f
    private const val MAX_BODY_Y = 782f
    private const val SHARED_DIR_NAME = "shared_recipes"

    fun generateRecipePdf(context: Context, recipe: Recipe): File? {
        val dir = File(context.cacheDir, SHARED_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()

        // Limpiar PDFs anteriores para no acumular caché
        dir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.endsWith(".pdf", ignoreCase = true)) {
                old.delete()
            }
        }

        val safeName = buildSafeFileName(recipe.name)
        val outFile = File(dir, "Receta_$safeName.pdf")
        val document = PdfDocument()

        return try {
            var pageNumber = 1
            var currentPage = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = currentPage.canvas
            var y = 0f

            fun finishCurrentPage() {
                drawFooter(canvas, pageNumber)
                document.finishPage(currentPage)
            }

            fun startNewPage() {
                finishCurrentPage()
                pageNumber++
                currentPage = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                canvas = currentPage.canvas
                drawContinuationHeader(canvas, recipe.name)
                y = 58f
            }

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > MAX_BODY_Y) {
                    startNewPage()
                }
            }

            // 1. Banda superior de marca (página 1)
            drawMainHeader(canvas, recipe.rating)
            y = 62f

            // 2. Bloque Hero: foto real (izq) + título, etiqueta dorada y descripción (der)
            val photoSize = 144f
            val photoRect = RectF(MARGIN_X, y, MARGIN_X + photoSize, y + photoSize)
            val photoBitmap = loadRecipeBitmap(context, recipe.image)
            drawRoundedPhoto(canvas, photoBitmap, photoRect, 12f)
            if (photoBitmap != null && !photoBitmap.isRecycled) {
                photoBitmap.recycle()
            }

            val rightX = MARGIN_X + photoSize + 18f
            val rightWidth = (PAGE_WIDTH - MARGIN_X - rightX).toInt()
            var rightY = y + 2f

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B2631")
                textSize = 18.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val titleLayout = buildStaticLayout(recipe.name.trim(), titlePaint, rightWidth, 1.08f)
            canvas.save()
            canvas.translate(rightX, rightY)
            titleLayout.draw(canvas)
            canvas.restore()
            rightY += titleLayout.height + 10f

            // Etiqueta dorada de categoría
            val categoryLabel = recipe.category.ifBlank { "Otros Platos" }
            rightY = drawCategoryBadge(canvas, categoryLabel, rightX, rightY, rightWidth.toFloat())
            rightY += 10f

            // Descripción breve (si existe)
            val desc = recipe.description.orEmpty().trim()
            if (desc.isNotEmpty()) {
                val descPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#566573")
                    textSize = 10f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
                }
                val descLayout = buildStaticLayout(desc, descPaint, rightWidth, 1.22f)
                canvas.save()
                canvas.translate(rightX, rightY)
                descLayout.draw(canvas)
                canvas.restore()
                rightY += descLayout.height
            }

            y = max(photoRect.bottom, rightY) + 18f

            // 3. Tarjeta nutricional (4 cajitas con colores de la app)
            val cal = recipe.calories?.toInt() ?: 0
            val prot = recipe.proteins?.toInt() ?: 0
            val fat = recipe.fat?.toInt() ?: 0
            val salt = recipe.salt?.toInt() ?: 0
            if (cal > 0 || prot > 0 || fat > 0 || salt > 0) {
                ensureSpace(58f)
                y = drawNutritionStrip(canvas, y, cal, prot, fat, salt)
                y += 18f
            }

            // 4. Sección INGREDIENTES
            val ingredients = parseLines(recipe.ingredients)
            if (ingredients.isNotEmpty()) {
                ensureSpace(64f)
                y = drawSectionHeader(canvas, y, "INGREDIENTES")
                y += 10f

                val ingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#2C3E50")
                    textSize = 10.8f
                    typeface = Typeface.SANS_SERIF
                }
                val bulletPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#2E86C1")
                    style = Paint.Style.FILL
                }

                for (item in ingredients) {
                    val layout = buildStaticLayout(item, ingPaint, (CONTENT_WIDTH - 18f).toInt(), 1.22f)
                    ensureSpace(layout.height + 7f)
                    canvas.drawCircle(MARGIN_X + 5f, y + 6.5f, 2.5f, bulletPaint)
                    canvas.save()
                    canvas.translate(MARGIN_X + 16f, y)
                    layout.draw(canvas)
                    canvas.restore()
                    y += layout.height + 6f
                }
                y += 14f
            }

            // 5. Sección PREPARACIÓN
            val steps = parseLines(recipe.instructions)
            if (steps.isNotEmpty()) {
                ensureSpace(68f)
                y = drawSectionHeader(canvas, y, "PREPARACIÓN")
                y += 12f

                val stepNumBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#EBF5FB")
                    style = Paint.Style.FILL
                }
                val stepNumTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#2E86C1")
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val stepBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#34495E")
                    textSize = 10.8f
                    typeface = Typeface.SANS_SERIF
                }

                steps.forEachIndexed { idx, stepText ->
                    val layout = buildStaticLayout(stepText, stepBodyPaint, (CONTENT_WIDTH - 28f).toInt(), 1.28f)
                    val blockHeight = max(layout.height.toFloat(), 20f)
                    ensureSpace(blockHeight + 10f)

                    // Círculo numerado del paso
                    val cx = MARGIN_X + 9.5f
                    val cy = y + 8f
                    canvas.drawCircle(cx, cy, 9f, stepNumBgPaint)
                    val textOffset = (stepNumTextPaint.descent() + stepNumTextPaint.ascent()) / 2f
                    canvas.drawText("${idx + 1}", cx, cy - textOffset, stepNumTextPaint)

                    canvas.save()
                    canvas.translate(MARGIN_X + 26f, y)
                    layout.draw(canvas)
                    canvas.restore()
                    y += blockHeight + 9f
                }
                y += 10f
            }

            // 6. Sección VÍDEO RELACIONADO (si existe enlace guardado)
            val videoUrl = recipe.videoUrl?.trim().orEmpty()
            if (videoUrl.isNotEmpty()) {
                val urlPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#B71C1C")
                    textSize = 9.8f
                    typeface = Typeface.SANS_SERIF
                }
                val urlLayout = buildStaticLayout(videoUrl, urlPaint, (CONTENT_WIDTH - 28f).toInt(), 1.15f)
                val boxHeight = 28f + urlLayout.height + 12f
                ensureSpace(boxHeight + 8f)

                val boxRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxHeight)
                val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#FDEDEC")
                    style = Paint.Style.FILL
                }
                val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E57373")
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                canvas.drawRoundRect(boxRect, 8f, 8f, boxFill)
                canvas.drawRoundRect(boxRect, 8f, 8f, boxStroke)

                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#C62828")
                    textSize = 10.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText("▶ Vídeo paso a paso recomendado:", MARGIN_X + 12f, y + 20f, labelPaint)

                canvas.save()
                canvas.translate(MARGIN_X + 12f, y + 26f)
                urlLayout.draw(canvas)
                canvas.restore()
            }

            finishCurrentPage()

            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
            outFile
        } catch (_: Exception) {
            null
        } finally {
            document.close()
        }
    }

    private fun drawMainHeader(canvas: Canvas, rating: Double?) {
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6200EE")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, bannerPaint)

        // Línea dorada fina bajo la cabecera
        val goldLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD700")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 44f, PAGE_WIDTH.toFloat(), 47f, goldLinePaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("RECETARIO · RECIPESAPP", MARGIN_X, 27f, brandPaint)

        if (rating != null && rating > 0.0) {
            val ratePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFD700")
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val formatted = String.format(Locale.US, "★ %.1f / 5", rating)
            canvas.drawText(formatted, PAGE_WIDTH - MARGIN_X, 27f, ratePaint)
        }
    }

    private fun drawContinuationHeader(canvas: Canvas, title: String) {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F8C8D")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val clipped = if (title.length > 68) title.take(65) + "…" else title
        canvas.drawText(clipped, MARGIN_X, 34f, titlePaint)

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D5DBDB")
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_X, 42f, PAGE_WIDTH - MARGIN_X, 42f, rulePaint)
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int) {
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E8E8")
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_X, FOOTER_LINE_Y, PAGE_WIDTH - MARGIN_X, FOOTER_LINE_Y, rulePaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F8C8D")
            textSize = 8.8f
            typeface = Typeface.SANS_SERIF
        }
        canvas.drawText("Ficha generada con RecipesApp", MARGIN_X, 821f, footerPaint)

        footerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Página $pageNumber", PAGE_WIDTH - MARGIN_X, 821f, footerPaint)
    }

    private fun drawCategoryBadge(
        canvas: Canvas,
        category: String,
        x: Float,
        y: Float,
        maxWidth: Float
    ): Float {
        val padX = 10f
        val padY = 4.5f
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3E2723")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val availTextW = (maxWidth - 2 * padX).toInt().coerceAtLeast(60)
        val layout = buildStaticLayout(category, badgeTextPaint, availTextW, 1.05f)
        var maxLineW = 0f
        for (i in 0 until layout.lineCount) {
            maxLineW = max(maxLineW, layout.getLineWidth(i))
        }
        val boxW = min(maxWidth, maxLineW + 2 * padX)
        val boxH = layout.height + 2 * padY
        val rect = RectF(x, y, x + boxW, y + boxH)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD700")
            style = Paint.Style.FILL
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DAA520")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 9f, 9f, fill)
        canvas.drawRoundRect(rect, 9f, 9f, stroke)

        canvas.save()
        canvas.translate(x + padX, y + padY)
        layout.draw(canvas)
        canvas.restore()

        return rect.bottom
    }

    private fun drawNutritionStrip(
        canvas: Canvas,
        y: Float,
        cal: Int,
        prot: Int,
        fat: Int,
        salt: Int
    ): Float {
        val boxH = 44f
        val gap = 10f
        val boxW = (CONTENT_WIDTH - 3 * gap) / 4f

        val items = listOf(
            Triple("$cal kcal", "Calorías", "#C0392B"),
            Triple("${prot}g", "Proteínas", "#1E8449"),
            Triple("${fat}g", "Grasas", "#D68910"),
            Triple("${salt}mg", "Sal / Sodio", "#2E86C1")
        )

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8F9F9")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6EAF8")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F8C8D")
            textSize = 8.5f
            typeface = Typeface.SANS_SERIF
            textAlign = Paint.Align.CENTER
        }

        items.forEachIndexed { i, (valueStr, labelStr, hexColor) ->
            val left = MARGIN_X + i * (boxW + gap)
            val rect = RectF(left, y, left + boxW, y + boxH)
            canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, borderPaint)

            val centerX = left + boxW / 2f
            valPaint.color = Color.parseColor(hexColor)
            canvas.drawText(valueStr, centerX, y + 20f, valPaint)
            canvas.drawText(labelStr, centerX, y + 34f, lblPaint)
        }

        return y + boxH
    }

    private fun drawSectionHeader(canvas: Canvas, y: Float, title: String): Float {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2E86C1")
            textSize = 10.5f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val textW = textPaint.measureText(title)
        val pillRect = RectF(MARGIN_X, y, MARGIN_X + textW + 20f, y + 22f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EBF5FB")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(pillRect, 6f, 6f, pillPaint)
        canvas.drawText(title, MARGIN_X + 10f, y + 14.5f, textPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6EAF8")
            strokeWidth = 1f
        }
        canvas.drawLine(pillRect.right + 10f, y + 11f, PAGE_WIDTH - MARGIN_X, y + 11f, linePaint)

        return pillRect.bottom
    }

    private fun loadRecipeBitmap(context: Context, imagePath: String?): Bitmap? {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val raw = try {
            val model = ImageUtils.resolveImageModel(context, imagePath)
            when (model) {
                is File -> BitmapFactory.decodeFile(model.absolutePath, opts)
                is Int -> BitmapFactory.decodeResource(context.resources, model, opts)
                else -> BitmapFactory.decodeResource(context.resources, R.drawable.placeholder_food, opts)
            } ?: BitmapFactory.decodeResource(context.resources, R.drawable.placeholder_food, opts)
        } catch (_: Exception) {
            BitmapFactory.decodeResource(context.resources, R.drawable.placeholder_food, opts)
        } ?: return null

        // Recorte cuadrado centrado + escalado a 300×300 px (~150 DPI en 144×144 pt) para PDF ligero (<300 KB)
        val side = min(raw.width, raw.height)
        val left = (raw.width - side) / 2
        val top = (raw.height - side) / 2
        val cropped = Bitmap.createBitmap(raw, left, top, side, side)
        if (cropped !== raw && !raw.isRecycled) raw.recycle()

        val targetPx = 300
        return if (cropped.width != targetPx) {
            val scaled = Bitmap.createScaledBitmap(cropped, targetPx, targetPx, true)
            if (scaled !== cropped && !cropped.isRecycled) cropped.recycle()
            scaled
        } else {
            cropped
        }
    }

    private fun drawRoundedPhoto(canvas: Canvas, bitmap: Bitmap?, destRect: RectF, radius: Float) {
        val clipPath = Path().apply {
            addRoundRect(destRect, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        if (bitmap != null) {
            val side = min(bitmap.width, bitmap.height)
            val left = (bitmap.width - side) / 2
            val top = (bitmap.height - side) / 2
            val srcRect = Rect(left, top, left + side, top + side)
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bitmap, srcRect, destRect, bmpPaint)
        } else {
            val fallback = Paint().apply { color = Color.parseColor("#EAEDED") }
            canvas.drawRect(destRect, fallback)
        }
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D5DBDB")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(destRect, radius, radius, borderPaint)
    }

    private fun parseLines(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("\n")
            .map { it.trim().removePrefix("-").removePrefix("•").trim() }
            .filter { it.isNotEmpty() }
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        lineMult: Float
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, lineMult)
            .setIncludePad(false)
            .build()
    }

    private fun buildSafeFileName(title: String): String {
        val normalized = Normalizer.normalize(title, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
        return normalized.ifEmpty { "RecipesApp" }.take(46)
    }
}
