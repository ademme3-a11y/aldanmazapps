package com.aldanmaz.drivedashboard.trafficagent

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Harita uygulamasından paylaşılan yeri koordinatlı bir hedefe çevirir.
 *
 * 1. Paylaşımda koordinat varsa doğrudan kullanılır.
 * 2. Yoksa kısa bağlantı (maps.app.goo.gl, Yandex kısa bağlantısı) yönlendirmeleri izlenir.
 * 3. Hâlâ koordinat yoksa yer adı TomTom ile aranır.
 */
object ExternalPlaceResolver {

    private const val MAX_REDIRECTS = 6
    private const val TIMEOUT_MS = 6_000
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AldanmazDrive"

    // Konum bilinmiyorsa arama yanlılığı için Türkiye'nin merkezi.
    private const val DEFAULT_BIAS_LAT = 39.0
    private const val DEFAULT_BIAS_LON = 35.0

    suspend fun resolve(
        input: SharedPlace,
        biasLat: Double?,
        biasLon: Double?
    ): HedefAramaSonucu? = withContext(Dispatchers.IO) {
        var place = input

        if (!place.hasCoordinates) {
            place.url?.let { start -> place = followLinks(start, place) }
        }

        if (!place.hasCoordinates) {
            val query = place.name?.takeIf { it.isNotBlank() } ?: return@withContext null
            return@withContext geocode(query, biasLat, biasLon)
        }

        HedefAramaSonucu(
            ad = place.name?.takeIf { it.isNotBlank() } ?: "Paylaşılan hedef",
            adres = place.address.orEmpty(),
            enlem = place.lat!!,
            boylam = place.lon!!,
            uzaklikMetre = null
        )
    }

    /** Yönlendirmeleri tek tek, her adımda güvenlik kontrolüyle izler; sayfa içeriğini indirmez. */
    private fun followLinks(startUrl: String, initial: SharedPlace): SharedPlace {
        var place = initial
        var current = startUrl

        repeat(MAX_REDIRECTS) {
            if (!SharedPlaceParser.isAllowedMapUrl(current)) return place

            val next = redirectTarget(current) ?: return place

            val resolved = unwrapConsent(next)
            SharedPlaceParser.parseMapUrl(resolved)?.let { found ->
                place = place.copy(
                    name = place.name ?: found.name,
                    lat = found.lat ?: place.lat,
                    lon = found.lon ?: place.lon
                )
            }
            if (place.hasCoordinates) return place
            current = resolved
        }
        return place
    }

    /** Yönlendirme varsa hedef adresini döndürür; yoksa veya hata olursa null. */
    private fun redirectTarget(url: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9")
            }
            val code = connection.responseCode
            if (code !in 300..399) return null
            val location = connection.getHeaderField("Location") ?: return null
            URI(url).resolve(location).toString()
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** AB'de Google, çerez onayı sayfasına yönlendirebilir; gerçek hedef `continue` parametresindedir. */
    private fun unwrapConsent(url: String): String {
        val host = Regex("""^https?://([^/?#]+)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.get(1)?.lowercase() ?: return url
        if (!host.startsWith("consent.google.")) return url
        return SharedPlaceParser.queryParams(url)["continue"] ?: url
    }

    private suspend fun geocode(
        query: String,
        biasLat: Double?,
        biasLon: Double?
    ): HedefAramaSonucu? = suspendCancellableCoroutine { cont ->
        TomTomSearchClient.hedefAra(
            aramaMetni = query,
            mevcutEnlem = biasLat ?: DEFAULT_BIAS_LAT,
            mevcutBoylam = biasLon ?: DEFAULT_BIAS_LON,
            basarili = { results -> if (cont.isActive) cont.resume(results.firstOrNull()) },
            hata = { if (cont.isActive) cont.resume(null) }
        )
    }
}
