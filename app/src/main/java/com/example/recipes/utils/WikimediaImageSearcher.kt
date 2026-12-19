package com.example.recipes.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.google.gson.JsonParser
import java.net.HttpURLConnection
import java.net.URL

data class OnlineImageResult(
    val title: String,
    val thumbUrl: String
)

object WikimediaImageSearcher {

    const val USER_AGENT = "RecipesAppAndroid/1.0 (https://github.com/jpluengo2/RecipesApp; personal cookbook app)"
    private const val TIMEOUT_MS = 10_000

    private val ALLOWED_MIMES = setOf("image/jpeg", "image/png", "image/webp")
    private val EXCLUDED_TITLE_WORDS = listOf(
        "escultura", "monumento", "estatua", "rotonda", "portrait", "retrato",
        "logo", "escudo", "bandera", "flag", "mapa", "map_", "diagram", "chart",
        "icon", "stamp", "sello", "billete", "moneda", "cartel", "poster"
    )

    fun buildGlideUrl(imageUrl: String): GlideUrl {
        return GlideUrl(
            imageUrl,
            LazyHeaders.Builder()
                .addHeader("User-Agent", USER_AGENT)
                .build()
        )
    }

    /**
     * Busca hasta [maxResults] fotos gastronómicas en Wikimedia Commons (API pública gratuita sin clave).
     * Prioriza siempre contexto culinario ("plato", "receta", "comida") para evitar resultados
     * no gastronómicos (estatuas, apellidos, mapas) y divide nombres compuestos si hace falta.
     */
    fun searchImages(query: String, maxResults: Int = 10): List<OnlineImageResult> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()

        val collected = LinkedHashMap<String, OnlineImageResult>()

        fun appendResults(results: List<OnlineImageResult>) {
            for (item in results) {
                if (collected.size >= maxResults) break
                collected.putIfAbsent(item.thumbUrl, item)
            }
        }

        // Extraer términos principales si es compuesto (ej. "Arroces y Paellas")
        val subTerms = cleanQuery
            .split(Regex("[,/]|\\s+y\\s+|\\s+e\\s+", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.length >= 3 && !it.equals(cleanQuery, ignoreCase = true) }

        // 1. Búsquedas con sesgo culinario primero (platos reales cocinados)
        val culinaryQueries = buildList {
            add("plato $cleanQuery")
            add("receta $cleanQuery")
            add("$cleanQuery comida")
            for (sub in subTerms) {
                add("plato $sub")
                add("receta $sub")
            }
        }

        for (cq in culinaryQueries) {
            if (collected.size >= maxResults) break
            appendResults(querySingleTerm(cq, maxResults - collected.size))
        }

        // 2. Solo si faltan resultados (< 6), ampliamos con búsqueda directa filtrando ruido obvio
        if (collected.size < 6) {
            appendResults(querySingleTerm(cleanQuery, maxResults - collected.size))
            for (sub in subTerms) {
                if (collected.size >= maxResults) break
                appendResults(querySingleTerm(sub, maxResults - collected.size))
            }
        }

        return collected.values.take(maxResults)
    }

    private fun querySingleTerm(term: String, limit: Int): List<OnlineImageResult> {
        val encoded = Uri.encode(term)
        val requestLimit = (limit * 2).coerceIn(10, 24)
        val endpoint = "https://commons.wikimedia.org/w/api.php" +
            "?action=query&generator=search&gsrnamespace=6&gsrlimit=$requestLimit" +
            "&gsrsearch=$encoded&prop=imageinfo&iiprop=url%7Cmime&iiurlwidth=512&format=json"

        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
        }

        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return emptyList()
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JsonParser.parseString(body).asJsonObject
            val pagesObj = root.getAsJsonObject("query")?.getAsJsonObject("pages")
                ?: return emptyList()

            val scored = mutableListOf<Pair<Int, OnlineImageResult>>()

            for ((_, pageElement) in pagesObj.entrySet()) {
                val page = pageElement.asJsonObject
                val index = page.get("index")?.asInt ?: Int.MAX_VALUE
                val title = page.get("title")?.asString.orEmpty()
                    .removePrefix("File:")
                    .substringBeforeLast(".")
                val lowerTitle = title.lowercase()
                if (EXCLUDED_TITLE_WORDS.any { lowerTitle.contains(it) }) continue

                val imageInfoArray = page.getAsJsonArray("imageinfo") ?: continue
                if (imageInfoArray.size() == 0) continue

                val info = imageInfoArray[0].asJsonObject
                val mime = info.get("mime")?.asString.orEmpty().lowercase()
                if (mime !in ALLOWED_MIMES) continue

                val thumbUrl = info.get("thumburl")?.asString?.takeIf { it.isNotBlank() }
                    ?: info.get("url")?.asString?.takeIf { it.isNotBlank() }
                    ?: continue

                scored.add(index to OnlineImageResult(title = title, thumbUrl = thumbUrl))
            }

            scored.sortedBy { it.first }
                .map { it.second }
                .take(limit)
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Descarga la imagen elegida para estandarizarla en local a 512×512 JPEG.
     */
    fun downloadBitmap(imageUrl: String): Bitmap? {
        return downloadBitmapInternal(imageUrl, USER_AGENT, depth = 0)
    }

    /**
     * Resuelve una URL compartida desde Google Imágenes, Chrome o una web gastronómica:
     * - Si contiene el parámetro `imgurl=`, descarga esa imagen directa.
     * - Sigue redirecciones (ej. images.app.goo.gl / share.google).
     * - Si el destino es una imagen (Content-Type image), la decodifica directamente.
     * - Si el destino es HTML, extrae `og:image`, `twitter:image` o `imgurl` y descarga la foto.
     */
    fun downloadBitmapFromSharedWebUrl(rawUrl: String): Bitmap? {
        // 1. Parámetro directo imgurl= (típico de google.com/imgres?imgurl=...)
        try {
            val parsed = Uri.parse(rawUrl)
            val directImgUrl = parsed.getQueryParameter("imgurl")
            if (!directImgUrl.isNullOrBlank()) {
                downloadBitmapInternal(directImgUrl, BROWSER_USER_AGENT, depth = 0)?.let { return it }
            }
        } catch (_: Exception) {
            // Continuar con resolución HTTP
        }

        return resolveAndDownloadHtmlOrImage(rawUrl, depth = 0)
    }

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private fun pickUserAgentFor(urlStr: String): String {
        return if (urlStr.contains("wikimedia.org", ignoreCase = true) ||
            urlStr.contains("wikipedia.org", ignoreCase = true)
        ) {
            USER_AGENT
        } else {
            BROWSER_USER_AGENT
        }
    }

    private fun resolveAndDownloadHtmlOrImage(urlStr: String, depth: Int): Bitmap? {
        if (depth > 5) return null
        val connection = try {
            (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", pickUserAgentFor(urlStr))
                setRequestProperty("Accept", "image/*,text/html;q=0.9,*/*;q=0.8")
            }
        } catch (_: Exception) {
            return null
        }

        return try {
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                if (!location.isNullOrBlank()) {
                    val resolvedNext = URL(URL(urlStr), location).toString()
                    // Si la redirección ya trae imgurl= (Google Images redirect), aprovecharlo directo
                    val imgParam = try { Uri.parse(resolvedNext).getQueryParameter("imgurl") } catch (_: Exception) { null }
                    if (!imgParam.isNullOrBlank()) {
                        downloadBitmapInternal(imgParam, BROWSER_USER_AGENT, depth = 0)?.let { return it }
                    }
                    return resolveAndDownloadHtmlOrImage(resolvedNext, depth + 1)
                }
            }
            if (code != HttpURLConnection.HTTP_OK) return null

            val contentType = connection.contentType.orEmpty().lowercase()
            if (contentType.startsWith("image/")) {
                return connection.inputStream.use { BitmapFactory.decodeStream(it) }
            }

            // Leer hasta 180 KB de HTML para extraer og:image / twitter:image / imgurl
            val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(180_000)
                val read = reader.read(buffer)
                if (read > 0) String(buffer, 0, read) else ""
            }

            val extractedImageUrl = extractImageUrlFromHtml(html, urlStr)
            if (!extractedImageUrl.isNullOrBlank()) {
                return downloadBitmapInternal(extractedImageUrl, BROWSER_USER_AGENT, depth = 0)
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun extractImageUrlFromHtml(html: String, baseUrl: String): String? {
        if (html.isBlank()) return null

        val patterns = listOf(
            Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+name=["']twitter:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+name=["']twitter:image["']""", RegexOption.IGNORE_CASE),
            Regex("""imgurl=(https?%3A%2F%2F[^&"'\s]+)""", RegexOption.IGNORE_CASE),
            Regex("""(https?://[^\s"'<>]+\.(?:jpg|jpeg|png|webp)(?:\?[^\s"'<>]*)?)""", RegexOption.IGNORE_CASE)
        )

        for (pattern in patterns) {
            val match = pattern.find(html) ?: continue
            var candidate = match.groupValues[1]
                .replace("&amp;", "&")
                .trim()
            if (candidate.startsWith("http%3A", ignoreCase = true) || candidate.startsWith("https%3A", ignoreCase = true)) {
                candidate = Uri.decode(candidate)
            }
            if (candidate.startsWith("//")) {
                candidate = "https:$candidate"
            } else if (!candidate.startsWith("http://") && !candidate.startsWith("https://")) {
                candidate = try { URL(URL(baseUrl), candidate).toString() } catch (_: Exception) { continue }
            }
            if (candidate.startsWith("http://") || candidate.startsWith("https://")) {
                return candidate
            }
        }
        return null
    }

    private fun downloadBitmapInternal(imageUrl: String, userAgent: String, depth: Int): Bitmap? {
        if (depth > 4) return null
        val effectiveAgent = if (userAgent == BROWSER_USER_AGENT) pickUserAgentFor(imageUrl) else userAgent
        val connection = try {
            (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", effectiveAgent)
            }
        } catch (_: Exception) {
            return null
        }

        return try {
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                if (!location.isNullOrBlank()) {
                    val nextUrl = URL(URL(imageUrl), location).toString()
                    return downloadBitmapInternal(nextUrl, userAgent, depth + 1)
                }
            }
            if (code != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.use { input ->
                BitmapFactory.decodeStream(input)
            }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
