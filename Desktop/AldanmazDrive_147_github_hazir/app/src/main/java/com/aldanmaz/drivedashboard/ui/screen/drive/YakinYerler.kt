package com.aldanmaz.drivedashboard.ui.screen.drive

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.aldanmaz.drivedashboard.trafficagent.YakinKategori
import com.aldanmaz.drivedashboard.trafficagent.YakinKategoriDeposu
import com.aldanmaz.drivedashboard.trafficagent.YakinKategoriListesi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aldanmaz.drivedashboard.trafficagent.YakinYer
import com.aldanmaz.drivedashboard.trafficagent.YakinYerlerClient

private fun sonKonum(context: Context): Location? {
    val izinli = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!izinli) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return runCatching {
        lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    }.getOrNull()
}

/** Seçilen yere Google Haritalar'da yol tarifi başlatır; Google yoksa herhangi bir harita uygulaması açılır. */
private fun googleYolTarifi(context: Context, yer: YakinYer): Boolean {
    fun dene(i: Intent) = runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    val google = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("google.navigation:q=${yer.enlem},${yer.boylam}&mode=d"))
        .setPackage("com.google.android.apps.maps")
    if (dene(google)) return true
    return dene(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:${yer.enlem},${yer.boylam}?q=${yer.enlem},${yer.boylam}(${android.net.Uri.encode(yer.ad)})")))
}

@Composable
fun YakinYerlerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var kategoriler by remember { mutableStateOf(YakinKategoriDeposu.oku(context)) }
    var secilen by remember { mutableStateOf<YakinKategori?>(null) }
    var duzenleModu by remember { mutableStateOf(false) }
    var duzenlenen by remember { mutableStateOf<Int?>(null) } // -1 = yeni ekle
    var durum by remember { mutableStateOf("") }
    var yerler by remember { mutableStateOf<List<YakinYer>>(emptyList()) }
    var yaricapNotu by remember { mutableStateOf("") }

    fun kaydet(yeni: List<YakinKategori>) {
        kategoriler = yeni
        YakinKategoriDeposu.yaz(context, yeni)
    }

    fun aramaBaslat(k: YakinKategori) {
        secilen = k
        yerler = emptyList()
        yaricapNotu = ""
        val konum = sonKonum(context)
        if (konum == null) {
            durum = "Konum alınamadı. Konum izni ve GPS açık olmalı."
            return
        }
        durum = "${k.etiket} aranıyor…"
        YakinYerlerClient.ara(
            enlem = konum.latitude,
            boylam = konum.longitude,
            kategori = k,
            basarili = { liste, yaricap ->
                yerler = liste
                durum = if (liste.isEmpty()) "500 m çevrede ${k.etiket.lowercase()} bulunamadı." else ""
                yaricapNotu = if (liste.isNotEmpty() && yaricap > 100) "100 m çevrede yer çıkmadı, arama $yaricap m'ye genişletildi." else ""
            },
            hata = { durum = it }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(secilen?.let { "ÇEVREDE ARA: ${it.etiket}" } ?: "ÇEVREDE ARA") },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                val k = secilen
                if (k == null) {
                    Text(if (duzenleModu) "Bir seçeneğe dokun: değiştir." else "Ne arıyorsun? Bir seçeneğe dokun.", fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
                    kategoriler.forEachIndexed { i, kat ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (duzenleModu) duzenlenen = i else aramaBaslat(kat)
                            }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(kat.etiket, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            if (duzenleModu) {
                                Text("SİL", color = Color(0xFFC62828), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { kaydet(YakinKategoriListesi.sil(kategoriler, i)) }.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                    if (kategoriler.isEmpty()) Text("Seçenek yok. DÜZENLE ile ekleyebilirsin.", fontSize = 13.sp)
                    if (duzenleModu) {
                        TextButton(onClick = { duzenlenen = -1 }) { Text("+ SEÇENEK EKLE") }
                        TextButton(onClick = { YakinKategoriDeposu.varsayilanaDon(context); kategoriler = YakinKategoriDeposu.oku(context) }) { Text("VARSAYILANA DÖN") }
                    }
                } else {
                    TextButton(onClick = { secilen = null; yerler = emptyList(); durum = ""; yaricapNotu = "" }) { Text("‹ SEÇENEKLER") }
                    if (durum.isNotBlank()) Text(durum, fontSize = 14.sp)
                    if (yaricapNotu.isNotBlank()) Text(yaricapNotu, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                    yerler.forEach { y ->
                        Column(
                            Modifier.fillMaxWidth().clickable {
                                if (googleYolTarifi(context, y)) onDismiss()
                                else android.widget.Toast.makeText(context, "Harita uygulaması açılamadı.", android.widget.Toast.LENGTH_LONG).show()
                            }.padding(vertical = 7.dp)
                        ) {
                            Text(y.ad, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("${y.mesafeMetre} m" + if (y.adres.isNotBlank()) " · ${y.adres}" else "", fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("KAPAT") } },
        dismissButton = {
            if (secilen == null) {
                TextButton(onClick = { duzenleModu = !duzenleModu }) { Text(if (duzenleModu) "BİTTİ" else "DÜZENLE") }
            }
        }
    )

    duzenlenen?.let { sira ->
        val mevcut = kategoriler.getOrNull(sira)
        var etiket by remember(sira) { mutableStateOf(mevcut?.etiket ?: "") }
        var sorgu by remember(sira) { mutableStateOf(mevcut?.sorgu ?: "") }
        AlertDialog(
            onDismissRequest = { duzenlenen = null },
            title = { Text(if (mevcut == null) "SEÇENEK EKLE" else "SEÇENEĞİ DEĞİŞTİR") },
            text = {
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = etiket, onValueChange = { etiket = it }, singleLine = true,
                        label = { Text("Listede görünen ad (örn. Eczane)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sorgu, onValueChange = { sorgu = it }, singleLine = true,
                        label = { Text("Aranacak sözcük (boşsa ad kullanılır)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    kaydet(
                        if (mevcut == null) YakinKategoriListesi.ekle(kategoriler, etiket, sorgu)
                        else YakinKategoriListesi.degistir(kategoriler, sira, etiket, sorgu)
                    )
                    duzenlenen = null
                }) { Text("KAYDET") }
            },
            dismissButton = { TextButton(onClick = { duzenlenen = null }) { Text("VAZGEÇ") } }
        )
    }
}
