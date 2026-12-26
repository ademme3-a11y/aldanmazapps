package com.aldanmaz.drivedashboard.trafficagent

import android.content.Context

/** Rota Seçici'deki tek bir hedef satırı. */
data class RotaSatiri(
    val ad: String,
    val adres: String,
    val enlem: Double,
    val boylam: Double
) {
    fun hedefe(): HedefAramaSonucu = HedefAramaSonucu(ad, adres, enlem, boylam, null)
}

/** Saf liste işlemleri (Android'e bağlı değil, birim test edilir). Liste her zaman [SATIR_SAYISI] uzunluktadır. */
object RotaListesi {
    const val SATIR_SAYISI = 20

    fun bos(): List<RotaSatiri?> = List(SATIR_SAYISI) { null }

    private fun gecerli(satir: Int) = satir in 0 until SATIR_SAYISI

    private fun temiz(r: RotaSatiri): RotaSatiri? {
        val ad = r.ad.trim().take(60)
        if (ad.isEmpty()) return null
        if (!r.enlem.isFinite() || !r.boylam.isFinite()) return null
        if (r.enlem !in -90.0..90.0 || r.boylam !in -180.0..180.0) return null
        return r.copy(ad = ad, adres = r.adres.trim().take(160))
    }

    /** Satırı kaydeder ya da değiştirir. Geçersiz satır numarası/veri listeyi değiştirmez. */
    fun kaydet(liste: List<RotaSatiri?>, satir: Int, rota: RotaSatiri): List<RotaSatiri?> {
        if (!gecerli(satir)) return liste
        val t = temiz(rota) ?: return liste
        return liste.toMutableList().also { it[satir] = t }
    }

    fun sil(liste: List<RotaSatiri?>, satir: Int): List<RotaSatiri?> {
        if (!gecerli(satir)) return liste
        return liste.toMutableList().also { it[satir] = null }
    }

    private fun norm(t: String): String =
        t.lowercase(java.util.Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
            .replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    /**
     * Sesle söylenen ifadeyi bir satırla eşler: "3" / "3. rota" (satır numarası) ya da ad.
     * Ad eşleşmesi çekim eklerine toleranslıdır ("havalimanına" -> "Antalya Havalimanı").
     * Belirsizse (birden çok eşit aday) null döner.
     */
    fun sesliEsle(liste: List<RotaSatiri?>, soylenen: String): Int? {
        val q = norm(soylenen).replace(Regex("\\b(rota|rotasi|rotasina|rotaya|satir|numara|no|git|baslat|yol|tarifi)\\b"), " ")
            .replace(Regex("\\s+"), " ").trim()
        if (q.isEmpty()) return null
        q.toIntOrNull()?.let { n -> return if (n in 1..SATIR_SAYISI && liste.getOrNull(n - 1) != null) n - 1 else null }
        val qw = q.split(' ').filter { it.length >= 3 }
        if (qw.isEmpty()) return null
        var best = -1; var bestScore = 0; var tie = false
        liste.forEachIndexed { i, r ->
            if (r == null) return@forEachIndexed
            val nw = norm(r.ad).split(' ').filter { it.isNotEmpty() }
            val score = qw.count { w ->
                nw.any { n -> n == w || (n.length >= 4 && w.startsWith(n)) || (w.length >= 4 && n.startsWith(w.take(maxOf(4, w.length - 3)))) }
            }
            if (score > bestScore) { best = i; bestScore = score; tie = false }
            else if (score == bestScore && score > 0) tie = true
        }
        return if (bestScore > 0 && !tie) best else null
    }

    fun doluSayisi(liste: List<RotaSatiri?>): Int = liste.count { it != null }
}

/** Satırları SharedPreferences'ta, satır başına ayrı anahtarlarla saklar (JSON gerekmez). */
object RotaSeciciDeposu {
    private const val PREFS = "rota_secici"
    private const val ANAHTAR_GOOGLE = "google_nav_da_baslat"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun oku(context: Context): List<RotaSatiri?> {
        val p = prefs(context)
        return List(RotaListesi.SATIR_SAYISI) { i ->
            val ad = p.getString("r${i}_ad", null)
            if (ad.isNullOrBlank() || !p.contains("r${i}_latb") || !p.contains("r${i}_lonb")) null
            else RotaSatiri(
                ad = ad,
                adres = p.getString("r${i}_adres", "") ?: "",
                enlem = Double.fromBits(p.getLong("r${i}_latb", 0L)),
                boylam = Double.fromBits(p.getLong("r${i}_lonb", 0L))
            )
        }
    }

    fun yaz(context: Context, liste: List<RotaSatiri?>) {
        val e = prefs(context).edit()
        for (i in 0 until RotaListesi.SATIR_SAYISI) {
            val r = liste.getOrNull(i)
            if (r == null) {
                e.remove("r${i}_ad").remove("r${i}_adres")
                    .remove("r${i}_latb").remove("r${i}_lonb")
            } else {
                e.putString("r${i}_ad", r.ad).putString("r${i}_adres", r.adres)
                    .putLong("r${i}_latb", r.enlem.toRawBits()).putLong("r${i}_lonb", r.boylam.toRawBits())
            }
        }
        e.apply()
    }

    fun googleNavDaBaslat(context: Context): Boolean = prefs(context).getBoolean(ANAHTAR_GOOGLE, true)

    fun googleNavDaBaslatAyarla(context: Context, deger: Boolean) {
        prefs(context).edit().putBoolean(ANAHTAR_GOOGLE, deger).apply()
    }
}
