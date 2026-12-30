package com.aldanmaz.drivedashboard.tv

import android.content.Context

data class TvKanal(val ad: String, val url: String)

/** Kanal listesi işlemleri (saf mantık, birim test edilir). Yalnızca https adresleri kabul edilir. */
object TvKanalListesi {
    const val EN_COK = 40

    // Adresler resmî yayıncı sayfalarıdır; değişirse uygulamadan düzenlenebilir.
    val varsayilan: List<TvKanal> = listOf(
        TvKanal("TRT 1", "https://www.tabii.com/tr/watch/live/trt1?trackId=150002"),
        TvKanal("TRT Haber", "https://www.trthaber.com/canli-yayin-izle.html"),
        TvKanal("TRT World", "https://www.trtworld.com/live"),
        TvKanal("NTV", "https://www.ntv.com.tr/canli-yayin/ntv"),
        TvKanal("Habertürk", "https://www.haberturk.com/canliyayin"),
        TvKanal("Halk TV", "https://halktv.com.tr/canli-yayin"),
        TvKanal("CNN Türk", "https://www.cnnturk.com/canli-yayin")
    )

    fun gecerliUrl(url: String): Boolean {
        val u = url.trim()
        if (!u.startsWith("https://", ignoreCase = true)) return false
        val host = u.substring(8).substringBefore('/').substringBefore('?').substringBefore('#')
        return host.contains('.') && !host.contains('@') && !host.contains(' ')
    }

    private fun temiz(ad: String, url: String): TvKanal? {
        val a = ad.trim().take(30)
        val u = url.trim()
        return if (a.isEmpty() || !gecerliUrl(u)) null else TvKanal(a, u)
    }

    /** TV listesinde görünen kanallar: havuzdan, gizlenenler (adres olarak) çıkarılır. */
    fun gorunenler(havuz: List<TvKanal>, gizli: Set<String>): List<TvKanal> = havuz.filter { it.url !in gizli }

    fun gizliDegistir(gizli: Set<String>, url: String): Set<String> =
        if (url in gizli) gizli - url else gizli + url

    fun ekle(liste: List<TvKanal>, ad: String, url: String): List<TvKanal> {
        val k = temiz(ad, url) ?: return liste
        return if (liste.size >= EN_COK) liste else liste + k
    }

    fun degistir(liste: List<TvKanal>, sira: Int, ad: String, url: String): List<TvKanal> {
        if (sira !in liste.indices) return liste
        val k = temiz(ad, url) ?: return liste
        return liste.toMutableList().also { it[sira] = k }
    }

    fun sil(liste: List<TvKanal>, sira: Int): List<TvKanal> =
        if (sira in liste.indices) liste.toMutableList().also { it.removeAt(sira) } else liste
}

/** Ekrana art arda 4 kez vurma algılayıcı: her vuruş son vuruştan en fazla [araMs] sonra gelmelidir. */
class DortDokunmaSayaci(private val araMs: Long = 1_200L, private val hedef: Int = 4) {
    private var sayi = 0
    private var son = 0L

    /** Vuruş sayısı hedefe ulaşırsa true döner ve sayaç sıfırlanır. */
    fun dokun(simdiMs: Long): Boolean {
        sayi = if (sayi > 0 && simdiMs - son <= araMs) sayi + 1 else 1
        son = simdiMs
        if (sayi >= hedef) {
            sayi = 0
            return true
        }
        return false
    }
}

object TvDeposu {
    private const val PREFS = "canli_tv"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun kanallar(c: Context): List<TvKanal> {
        val p = prefs(c)
        if (!p.contains("n")) return TvKanalListesi.varsayilan
        return List(p.getInt("n", 0)) { i -> TvKanal(p.getString("a$i", "") ?: "", p.getString("u$i", "") ?: "") }
            .filter { it.ad.isNotBlank() && TvKanalListesi.gecerliUrl(it.url) }
    }

    fun kanallariYaz(c: Context, liste: List<TvKanal>) {
        val e = prefs(c).edit()
        e.putInt("n", liste.size)
        liste.forEachIndexed { i, k -> e.putString("a$i", k.ad).putString("u$i", k.url) }
        e.apply()
    }

    fun varsayilanaDon(c: Context) {
        prefs(c).edit().remove("n").apply()
    }

    /** TV listesinden gizlenen kanalların adresleri (varsayılan: hiçbiri; yani havuzdaki hepsi görünür). */
    fun gizliAdresler(c: Context): Set<String> = prefs(c).getStringSet("gizli", emptySet())?.toSet() ?: emptySet()

    fun gizliAdresleriYaz(c: Context, gizli: Set<String>) {
        prefs(c).edit().putStringSet("gizli", gizli).apply()
    }

    /** Araç hareket halindeyken (>= 5 km/s) TV açık kalabilsin mi? Varsayılan: hayır. */
    fun hareketteAcik(c: Context): Boolean = prefs(c).getBoolean("hareket_acik", false)

    fun hareketteAcikAyarla(c: Context, deger: Boolean) {
        prefs(c).edit().putBoolean("hareket_acik", deger).apply()
    }
}

/** Ayarlardan "TV'de oynat" isteği: ana ekrandaki Canlı TV bu kanalı açar. */
object TvIstegi {
    val kanal = kotlinx.coroutines.flow.MutableStateFlow<TvKanal?>(null)
    fun iste(k: TvKanal) { kanal.value = k }
    fun temizle() { kanal.value = null }
}
