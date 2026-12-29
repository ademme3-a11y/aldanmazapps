package com.aldanmaz.drivedashboard.trafficagent

import android.os.Handler
import android.os.Looper
import com.aldanmaz.drivedashboard.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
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

/** Çevrede Ara seçeneği: listede görünen ad ve TomTom'a gönderilen arama sözcüğü. */
data class YakinKategori(val etiket: String, val sorgu: String)

/** Seçenek listesi işlemleri (saf mantık, birim test edilir). */
object YakinKategoriListesi {
    const val EN_COK = 80

    val varsayilan: List<YakinKategori> = listOf(
        YakinKategori("Park yeri", "otopark"),
        YakinKategori("Lokanta", "restoran"),
        YakinKategori("Cami", "cami"),
        YakinKategori("Petrol istasyonu", "benzin istasyonu"),
        YakinKategori("Fırın", "fırın"),
        YakinKategori("Market", "market"),
        YakinKategori("Karavan kampı", "karavan kampı"),
        YakinKategori("Oto yıkama", "oto yıkama"),
        YakinKategori("Lastikçi", "lastikçi"),
        YakinKategori("Oto servis / tamirci", "oto servis"),
        YakinKategori("Oto elektrik, akü", "oto elektrik"),
        YakinKategori("Oto yedek parça", "oto yedek parça"),
        YakinKategori("Araç muayene", "araç muayene"),
        YakinKategori("Otoyol dinlenme tesisi", "dinlenme tesisi"),
        YakinKategori("Kafe, kahve", "kafe"),
        YakinKategori("Pastane, tatlıcı", "pastane"),
        YakinKategori("Kebapçı, pideci", "kebap"),
        YakinKategori("Eczane", "eczane"),
        YakinKategori("ATM / banka", "atm"),
        YakinKategori("Kasap, manav", "kasap"),
        YakinKategori("Tekel / bakkal", "bakkal"),
        YakinKategori("Çamaşırhane", "çamaşırhane"),
        YakinKategori("Hırdavat, nalbur", "hırdavat"),
        YakinKategori("Gaz tüpü bayii", "tüp gaz"),
        YakinKategori("Kırtasiye", "kırtasiye"),
        YakinKategori("Hastane", "hastane"),
        YakinKategori("Acil servis", "acil servis"),
        YakinKategori("Sağlık ocağı", "sağlık ocağı"),
        YakinKategori("Polis, jandarma", "karakol"),
        YakinKategori("Kamp alanı", "kamp alanı"),
        YakinKategori("Otel, pansiyon", "otel"),
        YakinKategori("Plaj", "plaj"),
        YakinKategori("Piknik alanı", "piknik alanı"),
        YakinKategori("Park (yeşil alan)", "park"),
        YakinKategori("WC / tuvalet", "tuvalet"),
        YakinKategori("Duş", "duş"),
        YakinKategori("Karavan atık su boşaltma", "karavan atık su"),
        YakinKategori("Temiz su alma noktası", "çeşme"),
        YakinKategori("Elektrik bağlantılı park", "karavan park elektrik"),
        YakinKategori("Karavan servisi / satış", "karavan servisi")
    )

    private fun temiz(etiket: String, sorgu: String): YakinKategori? {
        val e = etiket.trim().take(30)
        val q = sorgu.trim().ifBlank { e }.take(40)
        return if (e.isEmpty()) null else YakinKategori(e, q)
    }

    fun ekle(liste: List<YakinKategori>, etiket: String, sorgu: String): List<YakinKategori> {
        val k = temiz(etiket, sorgu) ?: return liste
        if (liste.size >= EN_COK) return liste
        return liste + k
    }

    fun degistir(liste: List<YakinKategori>, sira: Int, etiket: String, sorgu: String): List<YakinKategori> {
        if (sira !in liste.indices) return liste
        val k = temiz(etiket, sorgu) ?: return liste
        return liste.toMutableList().also { it[sira] = k }
    }

    fun sil(liste: List<YakinKategori>, sira: Int): List<YakinKategori> =
        if (sira in liste.indices) liste.toMutableList().also { it.removeAt(sira) } else liste
}

object YakinKategoriDeposu {
    private const val PREFS = "yakin_yer_secenekleri"

    private fun prefs(c: android.content.Context) =
        c.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    /** Hiç kaydedilmediyse varsayılan liste; kullanıcı hepsini silerse boş liste kalır. */
    fun oku(c: android.content.Context): List<YakinKategori> {
        val p = prefs(c)
        if (!p.contains("n")) return YakinKategoriListesi.varsayilan
        return List(p.getInt("n", 0)) { i ->
            YakinKategori(p.getString("e$i", "") ?: "", p.getString("q$i", "") ?: "")
        }.filter { it.etiket.isNotBlank() }
    }

    fun yaz(c: android.content.Context, liste: List<YakinKategori>) {
        val e = prefs(c).edit().clear().putInt("n", liste.size)
        liste.forEachIndexed { i, k -> e.putString("e$i", k.etiket).putString("q$i", k.sorgu) }
        e.apply()
    }

    fun varsayilanaDon(c: android.content.Context) {
        prefs(c).edit().clear().apply()
    }
}

/**
 * Seçilen seçeneği bulunulan noktanın çevresinde TomTom yer aramasıyla arar.
 * Önce 100 m denenir; hiç sonuç yoksa 300 m, sonra 500 m.
 */
object YakinYerlerClient {
    private val yaricaplar = listOf(100, 300, 500)
    private val ana = Handler(Looper.getMainLooper())

    fun ara(
        enlem: Double,
        boylam: Double,
        kategori: YakinKategori,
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
                for (yaricap in yaricaplar) {
                    val liste = YakinYerListesi.birlestir(istek(anahtar, enlem, boylam, yaricap, kategori.etiket, kategori.sorgu))
                    if (liste.isNotEmpty()) {
                        ana.post { basarili(liste, yaricap) }
                        return@thread
                    }
                }
                ana.post { basarili(emptyList(), yaricaplar.last()) }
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
