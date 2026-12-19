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
     * Resuelve una URL compartida desde Google Imágenes, Chrome, Samsung Internet o una web gastronómica:
     * - Si contiene `imgurl=` o `continue=`/`q=` (redirecciones de Google), extrae la URL real.
     * - Sigue redirecciones HTTP (ej. images.app.goo.gl / share.google).
     * - Si el destino es una imagen (Content-Type de imagen), la decodifica directamente.
     * - Si el destino es HTML, extrae múltiples candidatos (`og:image`, `twitter:image`,
     *   Schema.org JSON-LD `"image"`, `itemprop="image"`, `imgurl=`) y prueba hasta descargar una foto válida,
     *   enviando `Referer` para sortear bloqueos anti-hotlinking.
     */
    fun downloadBitmapFromSharedWebUrl(rawUrl: String): Bitmap? {
        // 1. Parámetro directo imgurl= (típico de google.com/imgres?imgurl=...)
        unwrapGoogleRedirect(rawUrl)?.let { unwrapped ->
            if (unwrapped != rawUrl) {
                downloadBitmapFromSharedWebUrl(unwrapped)?.let { return it }
            }
        }
        try {
            val parsed = Uri.parse(rawUrl)
            val directImgUrl = parsed.getQueryParameter("imgurl")
            if (!directImgUrl.isNullOrBlank()) {
                downloadBitmapInternal(directImgUrl, BROWSER_USER_AGENT, depth = 0, referer = rawUrl)
                    ?.let { return it }
            }
        } catch (_: Exception) {
            // Continuar con resolución HTTP
        }

        return resolveAndDownloadHtmlOrImage(rawUrl, depth = 0)
    }

    private fun unwrapGoogleRedirect(urlStr: String): String? {
        return try {
            val parsed = Uri.parse(urlStr)
            val host = parsed.host.orEmpty().lowercase()
            when {
                host.contains("consent.google.") -> parsed.getQueryParameter("continue")
                host.contains("google.") && parsed.path.orEmpty().startsWith("/url") ->
                    parsed.getQueryParameter("q") ?: parsed.getQueryParameter("url")
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private val NON_PHOTO_URL_WORDS = listOf(
        "favicon", "logo", "sprite", "avatar", "icon", "badge", "pixel", "blank.", "placeholder"
    )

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
        if (depth > 6) return null

        unwrapGoogleRedirect(urlStr)?.let { unwrapped ->
            if (unwrapped.startsWith("http://") || unwrapped.startsWith("https://")) {
                if (unwrapped != urlStr) {
                    return resolveAndDownloadHtmlOrImage(unwrapped, depth + 1)
                }
            }
        }

        val connection = try {
            (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", pickUserAgentFor(urlStr))
                setRequestProperty("Accept", "image/*,text/html;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "es-ES,es;q=0.9,en;q=0.7")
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
                    val imgParam = try { Uri.parse(resolvedNext).getQueryParameter("imgurl") } catch (_: Exception) { null }
                    if (!imgParam.isNullOrBlank()) {
                        downloadBitmapInternal(imgParam, BROWSER_USER_AGENT, depth = 0, referer = resolvedNext)
                            ?.let { return it }
                    }
                    return resolveAndDownloadHtmlOrImage(resolvedNext, depth + 1)
                }
            }
            if (code != HttpURLConnection.HTTP_OK) return null

            val contentType = connection.contentType.orEmpty().lowercase()
            if (contentType.startsWith("image/")) {
                return connection.inputStream.use { BitmapFactory.decodeStream(it) }
            }

            // Leer hasta 240 KB de HTML para extraer metadatos de foto (og:image, JSON-LD, etc.)
            val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(240_000)
                val read = reader.read(buffer)
                if (read > 0) String(buffer, 0, read) else ""
            }

            val candidates = extractImageUrlsFromHtml(html, urlStr)
            for (candidate in candidates) {
                val bmp = downloadBitmapInternal(candidate, BROWSER_USER_AGENT, depth = 0, referer = urlStr)
                if (bmp != null && bmp.width >= 100 && bmp.height >= 100) {
                    return bmp
                }
                bmp?.recycle()
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun extractImageUrlsFromHtml(html: String, baseUrl: String): List<String> {
        if (html.isBlank()) return emptyList()

        val found = LinkedHashSet<String>()

        fun normalizeAndAdd(raw: String, skipLogos: Boolean) {
            var candidate = raw
                .replace("&amp;", "&")
                .replace("\\/", "/")
                .replace("\\u0026", "&")
                .trim()
            if (candidate.startsWith("http%3A", ignoreCase = true) ||
                candidate.startsWith("https%3A", ignoreCase = true)
            ) {
                candidate = Uri.decode(candidate)
            }
            if (candidate.startsWith("//")) {
                candidate = "https:$candidate"
            } else if (!candidate.startsWith("http://") && !candidate.startsWith("https://")) {
                candidate = try { URL(URL(baseUrl), candidate).toString() } catch (_: Exception) { return }
            }
            if (!candidate.startsWith("http://") && !candidate.startsWith("https://")) return
            val lower = candidate.lowercase()
            if (lower.endsWith(".svg") || lower.contains(".svg?")) return
            if (skipLogos && NON_PHOTO_URL_WORDS.any { lower.contains(it) }) return
            found.add(candidate)
        }

        // Prioridad 1: metadatos explícitos de imagen principal (OpenGraph, Twitter, Schema.org)
        val metaPatterns = listOf(
            Regex("""<meta[^>]+property=["']og:image:secure_url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+name=["']twitter:image(?::src)?["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+name=["']twitter:image(?::src)?["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+itemprop=["']image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<link[^>]+rel=["']image_src["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""imgurl=(https?%3A%2F%2F[^&"'\s]+)""", RegexOption.IGNORE_CASE),
            // Schema.org JSON-LD muy común en blogs de recetas ("image": "https://..." o "image": ["https://..."])
            Regex(""""image"\s*:\s*\[?\s*"(https?:\\?/\\?/[^"]+\.(?:jpg|jpeg|png|webp)[^"]*)"""", RegexOption.IGNORE_CASE)
        )

        for (pattern in metaPatterns) {
            for (match in pattern.findAll(html).take(3)) {
                normalizeAndAdd(match.groupValues[1], skipLogos = false)
            }
        }

        // Prioridad 2: respaldo buscando fotos reales en el HTML (descartando logos/iconos)
        val fallbackRegex = Regex(
            """(https?://[^\s"'<>\\]+\.(?:jpg|jpeg|png|webp)(?:\?[^\s"'<>\\]*)?)""",
            RegexOption.IGNORE_CASE
        )
        for (match in fallbackRegex.findAll(html).take(12)) {
            if (found.size >= 8) break
            normalizeAndAdd(match.groupValues[1], skipLogos = true)
        }

        return found.take(8)
    }

    private fun downloadBitmapInternal(
        imageUrl: String,
        userAgent: String,
        depth: Int,
        referer: String? = null
    ): Bitmap? {
        if (depth > 4) return null
        val effectiveAgent = if (userAgent == BROWSER_USER_AGENT) pickUserAgentFor(imageUrl) else userAgent
        val connection = try {
            (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", effectiveAgent)
                setRequestProperty("Accept", "image/webp,image/apng,image/*,*/*;q=0.8")
                if (!referer.isNullOrBlank()) {
                    setRequestProperty("Referer", referer)
                }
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
                    return downloadBitmapInternal(nextUrl, userAgent, depth + 1, referer = referer)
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
