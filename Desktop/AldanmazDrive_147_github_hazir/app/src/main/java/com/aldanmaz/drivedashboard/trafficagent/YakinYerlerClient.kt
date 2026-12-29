package com.aldanmaz.drivedashboard.trafficagent

import android.os.Handler
import android.os.Looper
import com.aldanmaz.drivedashboard.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

data class YakinYer(
    val kategori: String,
    val ad: String,
    val adres: String,
    val enlem: Double,
    val boylam: Double,
    val mesafeMetre: Int
)

/** Saf liste işlemleri: aynı yer iki aramadan gelirse tek kalır, yakından uzağa sıralanır. */
object YakinYerListesi {
    fun birlestir(hamListe: List<YakinYer>): List<YakinYer> =
        hamListe
            .distinctBy { "${it.ad.lowercase(Locale("tr", "TR"))}|${"%.4f".format(Locale.US, it.enlem)}|${"%.4f".format(Locale.US, it.boylam)}" }
            .sortedBy { it.mesafeMetre }
}

/**
 * Bulunulan noktanın çevresindeki yerleri TomTom yer aramasıyla bulur.
 * Önce 100 m denenir; hiç sonuç yoksa 300 m, sonra 500 m.
 */
object YakinYerlerClient {
    private val kategoriler = listOf(
        "Park yeri" to "otopark",
        "Lokanta" to "restoran",
        "Cami" to "cami",
        "Petrol istasyonu" to "benzin istasyonu",
        "Fırın" to "fırın",
        "Market" to "market",
        "Karavan kampı" to "karavan kampı"
    )
    private val yaricaplar = listOf(100, 300, 500)
    private val ana = Handler(Looper.getMainLooper())

    fun ara(
        enlem: Double,
        boylam: Double,
        basarili: (yerler: List<YakinYer>, kullanilanYaricap: Int) -> Unit,
        hata: (String) -> Unit
    ) {
        val anahtar = BuildConfig.TOMTOM_API_KEY.trim()
        if (anahtar.isBlank()) {
            ana.post { hata("TomTom API anahtarı bulunamadı.") }
            return
        }
        thread {
            try {
                var sonHata: String? = null
                for (yaricap in yaricaplar) {
                    val toplam = java.util.Collections.synchronizedList(mutableListOf<YakinYer>())
                    val kapi = CountDownLatch(kategoriler.size)
                    for ((etiket, sorgu) in kategoriler) {
                        thread {
                            try {
                                toplam += istek(anahtar, enlem, boylam, yaricap, etiket, sorgu)
                            } catch (e: Exception) {
                                sonHata = e.message ?: "Arama hatası"
                            } finally {
                                kapi.countDown()
                            }
                        }
                    }
                    kapi.await(25, TimeUnit.SECONDS)
                    val liste = YakinYerListesi.birlestir(toplam.toList())
                    if (liste.isNotEmpty()) {
                        ana.post { basarili(liste, yaricap) }
                        return@thread
                    }
                }
                val h = sonHata
                ana.post {
                    if (h != null) hata("Arama başarısız: $h") else basarili(emptyList(), yaricaplar.last())
                }
            } catch (e: Exception) {
                ana.post { hata("Arama başarısız: ${e.message}") }
            }
        }
    }

    private fun istek(anahtar: String, enlem: Double, boylam: Double, yaricap: Int, etiket: String, sorgu: String): List<YakinYer> {
        val q = URLEncoder.encode(sorgu, "UTF-8").replace("+", "%20")
        val adres = "https://api.tomtom.com/search/2/poiSearch/$q.json" +
            "?key=${URLEncoder.encode(anahtar, "UTF-8")}" +
            "&lat=${String.format(Locale.US, "%.6f", enlem)}" +
            "&lon=${String.format(Locale.US, "%.6f", boylam)}" +
            "&radius=$yaricap&limit=10&language=tr-TR&view=TR"
        val c = URL(adres).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "GET"
            c.connectTimeout = 15_000
            c.readTimeout = 15_000
            if (c.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("TomTom yanıt kodu ${c.responseCode}")
            }
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val sonuclar = json.optJSONArray("results") ?: return emptyList()
            val cikti = mutableListOf<YakinYer>()
            for (i in 0 until sonuclar.length()) {
                val r = sonuclar.getJSONObject(i)
                val pos = r.optJSONObject("position") ?: continue
                val ad = r.optJSONObject("poi")?.optString("name").orEmpty()
                if (ad.isBlank()) continue
                val mesafe = r.optDouble("dist", Double.NaN)
                if (mesafe.isNaN() || mesafe > yaricap + 50) continue
                cikti += YakinYer(
                    kategori = etiket,
                    ad = ad,
                    adres = r.optJSONObject("address")?.optString("freeformAddress").orEmpty(),
                    enlem = pos.getDouble("lat"),
                    boylam = pos.getDouble("lon"),
                    mesafeMetre = mesafe.toInt()
                )
            }
            return cikti
        } finally {
            c.disconnect()
        }
    }
}
