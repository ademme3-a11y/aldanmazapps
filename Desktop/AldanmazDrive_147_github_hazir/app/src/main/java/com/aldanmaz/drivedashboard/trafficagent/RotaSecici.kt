package com.aldanmaz.drivedashboard.trafficagent

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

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

/**
 * "Rota Seç" paneli zamanlaması (saf mantık, birim test edilir).
 * - Uygulama açılınca panel [sureMs] (2 dk) görünür, sonra kaybolur.
 * - Kısa duruşlar (yakıt vb.) durumu bozmaz: panel olduğu gibi devam eder / gizli kalır.
 * - Araç [uzunDurusMs] (30 dk) kesintisiz hareketsiz kalırsa panel yeniden 2 dk görünür.
 */
class RotaSecZamanlayici(
    private val sureMs: Long = 120_000L,
    private val uzunDurusMs: Long = 1_800_000L
) {
    var gorunur: Boolean = false
        private set
    private var basladi = false
    private var gorunurBaslangic = 0L
    private var durusBaslangic: Long? = null

    fun goster(now: Long) { basladi = true; gorunur = true; gorunurBaslangic = now }

    fun tick(now: Long, hareketsiz: Boolean): Boolean {
        if (!basladi) { basladi = true; goster(now) }
        if (hareketsiz) {
            val d = durusBaslangic ?: now.also { durusBaslangic = it }
            if (now - d >= uzunDurusMs) { goster(now); durusBaslangic = now }
        } else {
            durusBaslangic = null
        }
        if (gorunur && now - gorunurBaslangic >= sureMs) gorunur = false
        return gorunur
    }

    fun kapat() { gorunur = false }

    /** Görünürken süreyi baştan başlatır (kullanıcı düzenleme yaparken panel kaybolmasın). */
    fun uzat(now: Long) { if (gorunur) gorunurBaslangic = now }

    fun kalanMs(now: Long): Long = if (gorunur) maxOf(0L, sureMs - (now - gorunurBaslangic)) else 0L
}

/** Ekranların paylaştığı Rota Seç durumu. */
object RotaSecDurum {
    private val zamanlayici = RotaSecZamanlayici()
    val gorunur = MutableStateFlow(false)
    val kalanSn = MutableStateFlow(0)

    @Volatile
    var duzenleniyor: Boolean = false

    fun tick(now: Long, hareketsiz: Boolean) {
        if (duzenleniyor) zamanlayici.uzat(now)
        gorunur.value = zamanlayici.tick(now, hareketsiz)
        kalanSn.value = ((zamanlayici.kalanMs(now) + 999L) / 1000L).toInt()
    }

    /** Paneli hemen 2 dakika göster (Rota Seçici ekranındaki düğme). */
    fun goster(now: Long) {
        zamanlayici.goster(now)
        gorunur.value = true
        kalanSn.value = 120
    }

    fun kapat() {
        zamanlayici.kapat()
        gorunur.value = false
        kalanSn.value = 0
    }
}

/** MainActivity'nin rota başlatma işlevi; Rota Seç paneli buradan çağırır. */
object RotaSeciciEylem {
    @Volatile
    var baslat: ((HedefAramaSonucu, Boolean) -> Unit)? = null
}

/** 12 karenin adı ve görseli. Görseller uygulama klasörüne küçültülerek kopyalanır. */
object RotaKareDeposu {
    const val KARE_SAYISI = 12
    private const val PREFS = "rota_kareleri"

    /** Her değişiklikte artar; paneller yeniden çizilir. */
    val degisim = MutableStateFlow(0)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun dosya(c: Context, i: Int) = java.io.File(c.applicationContext.filesDir, "rota_kare_$i.jpg")

    fun adOku(c: Context, i: Int): String = prefs(c).getString("k${i}_ad", "") ?: ""

    fun adYaz(c: Context, i: Int, ad: String) {
        if (i !in 0 until KARE_SAYISI) return
        prefs(c).edit().putString("k${i}_ad", ad.trim().take(40)).apply()
        degisim.value = degisim.value + 1
    }

    /** Karenin bağlı olduğu Rota Seçici satırı (0-19), yoksa -1. */
    fun satirOku(c: Context, i: Int): Int = prefs(c).getInt("k${i}_row", -1)

    fun satirYaz(c: Context, i: Int, satir: Int) {
        if (i !in 0 until KARE_SAYISI) return
        prefs(c).edit().putInt("k${i}_row", if (satir in 0 until RotaListesi.SATIR_SAYISI) satir else -1).apply()
        degisim.value = degisim.value + 1
    }

    /** Karenin rotası: bağlı satır; yoksa kare adına göre eşleşme; ad da yoksa Rota Seçici'deki aynı numaralı satır. */
    fun rotaBul(c: Context, i: Int): RotaSatiri? {
        val kayitli = RotaSeciciDeposu.oku(c)
        val bagli = satirOku(c, i)
        if (bagli >= 0) return kayitli.getOrNull(bagli)
        val adlaBulunan = RotaListesi.sesliEsle(kayitli, adOku(c, i))?.let { kayitli[it] }
        if (adlaBulunan != null) return adlaBulunan
        // Hiç ayar yapılmadıysa kare N = Rota Seçici N. satır.
        return if (adOku(c, i).isBlank()) kayitli.getOrNull(i) else null
    }

    fun gorselDosyasi(c: Context, i: Int): java.io.File? = dosya(c, i).takeIf { it.exists() }

    fun gorselSil(c: Context, i: Int) {
        runCatching { dosya(c, i).delete() }
        degisim.value = degisim.value + 1
    }

    /** Seçilen görseli en fazla ~640 px'e küçültüp kaydeder. Başarılıysa true. */
    fun gorselKaydet(c: Context, i: Int, uri: android.net.Uri): Boolean = runCatching<Boolean> {
        if (i !in 0 until KARE_SAYISI) return false
        val cr = c.contentResolver
        val sinir = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, sinir) }
        var ornek = 1
        while (sinir.outWidth / ornek > 1280 || sinir.outHeight / ornek > 1280) ornek *= 2
        val bmp = cr.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = ornek })
        } ?: return false
        val oran = 640f / maxOf(bmp.width, bmp.height)
        val kucuk = if (oran < 1f) android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * oran).toInt().coerceAtLeast(1), (bmp.height * oran).toInt().coerceAtLeast(1), true) else bmp
        dosya(c, i).outputStream().use { kucuk.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }
        degisim.value = degisim.value + 1
        true
    }.getOrDefault(false)
}
