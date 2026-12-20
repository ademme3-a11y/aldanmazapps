package com.aldanmaz.drivedashboard.trafficagent

import java.net.URLDecoder

/**
 * Harita uygulamalarından (Google Haritalar, Yandex Haritalar) paylaşılan ya da `geo:` ile
 * açılan bir yer. [lat] ve [lon] ya birlikte vardır ya da ikisi de null'dır.
 */
data class SharedPlace(
    val name: String?,
    val address: String?,
    val lat: Double?,
    val lon: Double?,
    val url: String?
) {
    val hasCoordinates: Boolean get() = lat != null && lon != null
}

/**
 * Paylaşım metni, harita bağlantısı ve geo: adresi ayrıştırıcısı.
 *
 * Bu sınıf Android'e bağlı değildir ve ağa çıkmaz; yalnızca metni çözer. Kısa bağlantıların
 * takip edilmesi [ExternalPlaceResolver] içindedir.
 *
 * Koordinat sırası haritaya göre değişir: Google `enlem,boylam`, Yandex `boylam,enlem` kullanır.
 */
object SharedPlaceParser {

    private const val NUM = """-?\d{1,3}(?:\.\d+)?"""
    private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val COORD_ONLY = Regex("""^\s*($NUM)\s*,\s*($NUM)\s*$""")
    private val GEO_Q_COORD = Regex("""^\s*($NUM)\s*,\s*($NUM)\s*(?:\((.*)\))?\s*$""")
    private val GOOGLE_PIN = Regex("""!3d($NUM)!4d($NUM)""")
    private val GOOGLE_AT = Regex("""@($NUM),($NUM)""")

    /** Ağ isteği yalnızca bu alan adlarına (ve alt alan adlarına) yapılır. */
    private val ALLOWED_HOSTS = listOf(
        "google.com",
        "google.com.tr",
        "goo.gl",
        "yandex.com",
        "yandex.com.tr",
        "yandex.ru"
    )

    private const val MAX_NAME_LENGTH = 120
    private const val MAX_ADDRESS_LENGTH = 200

    // ---------------------------------------------------------------- paylaşım metni

    /**
     * "Paylaş" ile gelen metni çözer. Google tipik olarak şunu gönderir:
     * `Yer adı\nAdres\nhttps://maps.app.goo.gl/xxxx`
     */
    fun parseSharedText(text: String, subject: String? = null): SharedPlace? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null

        val url = extractUrl(trimmed)
        val remainingLines = (if (url != null) trimmed.replace(url, " ") else trimmed)
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Yalnızca "36.90,30.80" gibi bir koordinat paylaşıldıysa (Google sırası: enlem,boylam).
        if (url == null && remainingLines.size == 1) {
            COORD_ONLY.matchEntire(remainingLines[0])?.let { m ->
                val lat = m.groupValues[1].toDoubleOrNull()
                val lon = m.groupValues[2].toDoubleOrNull()
                if (validCoordinates(lat, lon)) {
                    return SharedPlace(subject.cleanName(), null, lat, lon, null)
                }
            }
        }

        val fromUrl = url?.let { parseMapUrl(it) }
        val textName = remainingLines.firstOrNull().cleanName()
        val address = remainingLines.getOrNull(1)?.take(MAX_ADDRESS_LENGTH)
        val name = textName ?: subject.cleanName() ?: fromUrl?.name

        val place = SharedPlace(
            name = name,
            address = address,
            lat = fromUrl?.lat,
            lon = fromUrl?.lon,
            url = url
        )
        return if (place.name == null && !place.hasCoordinates && place.url == null) null else place
    }

    fun extractUrl(text: String): String? =
        URL_REGEX.find(text)?.value?.trimEnd('.', ',', ';', ')', ']', '!')

    // ---------------------------------------------------------------- harita bağlantısı

    /** Bir harita bağlantısının içindeki koordinatı ve yer adını okur; ağa çıkmaz. */
    fun parseMapUrl(url: String): SharedPlace? {
        val host = hostOf(url) ?: return null
        val isYandex = host == "yandex.com" || host.endsWith(".yandex.com") ||
            host == "yandex.com.tr" || host.endsWith(".yandex.com.tr") ||
            host == "yandex.ru" || host.endsWith(".yandex.ru")
        val decoded = safeDecode(url)
        val params = queryParams(url)

        var lat: Double? = null
        var lon: Double? = null
        var name: String? = null

        if (isYandex) {
            // Yandex: pt ve ll "boylam,enlem" sırasındadır.
            for (key in listOf("pt", "ll")) {
                val pair = params[key]?.let { lonLat(it) }
                if (pair != null) { lat = pair.first; lon = pair.second; break }
            }
            // rtext=~enlem,boylam (rota hedefi; son nokta alınır) — burada sıra enlem,boylam'dır.
            if (lat == null) {
                params["rtext"]?.split('~')?.lastOrNull()?.let { last ->
                    COORD_ONLY.matchEntire(last)?.let { m ->
                        val la = m.groupValues[1].toDoubleOrNull()
                        val lo = m.groupValues[2].toDoubleOrNull()
                        if (validCoordinates(la, lo)) { lat = la; lon = lo }
                    }
                }
            }
            name = params["text"]?.takeUnless { COORD_ONLY.matches(it) }.cleanName()
        } else {
            // Google: önce iğnenin gerçek konumu (!3d..!4d..), sonra parametreler, en son @görünüm.
            GOOGLE_PIN.find(decoded)?.let { m ->
                val la = m.groupValues[1].toDoubleOrNull()
                val lo = m.groupValues[2].toDoubleOrNull()
                if (validCoordinates(la, lo)) { lat = la; lon = lo }
            }
            if (lat == null) {
                for (key in listOf("destination", "daddr", "q", "query", "ll", "center", "viewpoint")) {
                    val m = params[key]?.let { COORD_ONLY.matchEntire(it) } ?: continue
                    val la = m.groupValues[1].toDoubleOrNull()
                    val lo = m.groupValues[2].toDoubleOrNull()
                    if (validCoordinates(la, lo)) { lat = la; lon = lo; break }
                }
            }
            if (lat == null) {
                GOOGLE_AT.find(decoded)?.let { m ->
                    val la = m.groupValues[1].toDoubleOrNull()
                    val lo = m.groupValues[2].toDoubleOrNull()
                    if (validCoordinates(la, lo)) { lat = la; lon = lo }
                }
            }
            name = googlePathName(decoded)
                ?: listOf("destination", "daddr", "q", "query").firstNotNullOfOrNull { key ->
                    params[key]?.takeUnless { COORD_ONLY.matches(it) }.cleanName()
                }
        }

        return if (lat == null && name == null) null
        else SharedPlace(name, null, lat, lon, url)
    }

    private fun googlePathName(decodedUrl: String): String? {
        val m = Regex("""/maps/(?:place|search)/([^/?#@]+)""").find(decodedUrl) ?: return null
        val raw = m.groupValues[1].replace('+', ' ').trim()
        return raw.takeUnless { COORD_ONLY.matches(it) }.cleanName()
    }

    // ---------------------------------------------------------------- geo: adresi

    /** `geo:lat,lon`, `geo:0,0?q=lat,lon(Ad)` ve `geo:0,0?q=Ad` biçimlerini çözer. */
    fun parseGeoUri(uri: String): SharedPlace? {
        if (!uri.startsWith("geo:", ignoreCase = true)) return null
        val body = uri.substring(4)
        val head = body.substringBefore('?').substringBefore(';')
        val query = body.substringAfter('?', "")
        val q = queryParams("?$query")["q"]

        var lat: Double? = null
        var lon: Double? = null
        var name: String? = null

        if (q != null) {
            val m = GEO_Q_COORD.matchEntire(q)
            if (m != null) {
                val la = m.groupValues[1].toDoubleOrNull()
                val lo = m.groupValues[2].toDoubleOrNull()
                if (validCoordinates(la, lo)) { lat = la; lon = lo }
                name = m.groupValues[3].cleanName()
            } else {
                name = q.cleanName()
            }
        }

        if (lat == null) {
            COORD_ONLY.matchEntire(head)?.let { m ->
                val la = m.groupValues[1].toDoubleOrNull()
                val lo = m.groupValues[2].toDoubleOrNull()
                if (validCoordinates(la, lo)) { lat = la; lon = lo }
            }
        }

        return if (lat == null && name == null) null else SharedPlace(name, null, lat, lon, null)
    }

    // ---------------------------------------------------------------- güvenlik

    /**
     * Yalnızca https, bilinen harita alan adları, kullanıcı bilgisi ve özel port olmadan.
     * Paylaşım metni güvenilmez girdi olduğu için her ağ isteğinden önce kontrol edilir.
     */
    fun isAllowedMapUrl(url: String): Boolean {
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val authority = url.substring(8).takeWhile { it != '/' && it != '?' && it != '#' }
        if (authority.isEmpty() || '@' in authority) return false
        val host = authority.substringBefore(':').lowercase()
        val port = authority.substringAfter(':', "")
        if (port.isNotEmpty() && port != "443") return false
        return ALLOWED_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    // ---------------------------------------------------------------- yardımcılar

    private fun hostOf(url: String): String? =
        Regex("""^https?://([^/?#:@]+)""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1)?.lowercase()

    private fun lonLat(value: String): Pair<Double, Double>? {
        val m = COORD_ONLY.matchEntire(value) ?: return null
        val lon = m.groupValues[1].toDoubleOrNull()
        val lat = m.groupValues[2].toDoubleOrNull()
        return if (validCoordinates(lat, lon)) lat!! to lon!! else null
    }

    /** Sorgu parametrelerini çözülmüş olarak döndürür. */
    fun queryParams(url: String): Map<String, String> {
        val query = url.substringAfter('?', "").substringBefore('#')
        if (query.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (part in query.split('&')) {
            if (part.isEmpty()) continue
            val key = safeDecode(part.substringBefore('=')).lowercase()
            val value = safeDecode(part.substringAfter('=', ""))
            if (key.isNotEmpty() && key !in result) result[key] = value
        }
        return result
    }

    private fun safeDecode(s: String): String = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (_: IllegalArgumentException) {
        s
    }

    fun validCoordinates(lat: Double?, lon: Double?): Boolean {
        if (lat == null || lon == null) return false
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
        return !(kotlin.math.abs(lat) < 1e-9 && kotlin.math.abs(lon) < 1e-9)
    }

    private fun String?.cleanName(): String? =
        this?.replace(Regex("""\s+"""), " ")?.trim()?.take(MAX_NAME_LENGTH)?.takeIf { it.isNotEmpty() }
}
