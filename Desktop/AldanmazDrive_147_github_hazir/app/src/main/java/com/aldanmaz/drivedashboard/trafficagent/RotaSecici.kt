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
