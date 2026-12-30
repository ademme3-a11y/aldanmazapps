package com.aldanmaz.drivedashboard.ui.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aldanmaz.drivedashboard.tv.TvDeposu
import com.aldanmaz.drivedashboard.tv.TvKanalListesi

/** Canlı TV kanal havuzu: ad + canlı yayın adresi girilir. TV içindeki DÜZENLE'den hangilerinin listede görüneceği seçilir. */
@Composable
fun TvKanalAyarlariScreen(onBack: () -> Unit, onPlay: (com.aldanmaz.drivedashboard.tv.TvKanal) -> Unit = {}) {
    val context = LocalContext.current
    var kanallar by remember { mutableStateOf(TvDeposu.kanallar(context)) }
    var duzenlenen by remember { mutableStateOf<Int?>(null) } // -1 = yeni
    var silinecek by remember { mutableStateOf<Int?>(null) }

    fun kaydet(yeni: List<com.aldanmaz.drivedashboard.tv.TvKanal>) {
        kanallar = yeni
        TvDeposu.kanallariYaz(context, yeni)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0A0A0A)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ GERİ", fontSize = 16.sp) }
            Text("CANLI TV KANALLARI (${kanallar.size}/${TvKanalListesi.EN_COK})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
        Text(
            "Kanal adı ve resmî canlı yayın sayfası adresi (https://…) gir. TV'de DÜZENLE ile hangilerinin listede görüneceğini seçersin.",
            color = Color(0xFFBBBBBB), fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp)
        )
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).border(1.dp, Color(0xFF444444))) {
            kanallar.forEachIndexed { i, k ->
                Row(Modifier.fillMaxWidth().border(0.5.dp, Color(0xFF333333)).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", color = Color(0xFF9AA5AE), fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(k.ad, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(k.url, color = Color(0xFF9AA5AE), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = { onPlay(k) }) { Text("▶ TV'DE AÇ", fontSize = 12.sp, color = Color(0xFF31E39A)) }
                    TextButton(onClick = { duzenlenen = i }) { Text("DEĞİŞTİR", fontSize = 12.sp) }
                    TextButton(onClick = { silinecek = i }) { Text("SİL", fontSize = 12.sp, color = Color(0xFFFF6B6B)) }
                }
            }
            if (kanallar.isEmpty()) Text("Kanal yok.", color = Color(0xFFBBBBBB), modifier = Modifier.padding(12.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { duzenlenen = -1 }) { Text("+ KANAL EKLE") }
            TextButton(onClick = { TvDeposu.varsayilanaDon(context); kanallar = TvDeposu.kanallar(context) }) { Text("VARSAYILANA DÖN") }
        }
    }

    duzenlenen?.let { sira ->
        val mevcut = kanallar.getOrNull(sira)
        var ad by remember(sira) { mutableStateOf(mevcut?.ad ?: "") }
        var url by remember(sira) { mutableStateOf(mevcut?.url ?: "https://") }
        AlertDialog(
            onDismissRequest = { duzenlenen = null },
            title = { Text(if (mevcut == null) "KANAL EKLE" else "KANALI DEĞİŞTİR") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ad, onValueChange = { ad = it }, singleLine = true, label = { Text("Kanal adı") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, singleLine = true, label = { Text("Canlı yayın sayfası (https://…)") }, modifier = Modifier.fillMaxWidth())
                    if (url.isNotBlank() && !TvKanalListesi.gecerliUrl(url)) Text("Adres https:// ile başlamalı.", fontSize = 12.sp, color = Color(0xFFFF6B6B))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = ad.isNotBlank() && TvKanalListesi.gecerliUrl(url),
                    onClick = {
                        kaydet(if (mevcut == null) TvKanalListesi.ekle(kanallar, ad, url) else TvKanalListesi.degistir(kanallar, sira, ad, url))
                        duzenlenen = null
                    }
                ) { Text("KAYDET") }
            },
            dismissButton = { TextButton(onClick = { duzenlenen = null }) { Text("VAZGEÇ") } }
        )
    }

    silinecek?.let { sira ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text("SİL") },
            text = { Text("${kanallar.getOrNull(sira)?.ad ?: ""} kanalı silinsin mi?") },
            confirmButton = { TextButton(onClick = { kaydet(TvKanalListesi.sil(kanallar, sira)); silinecek = null }) { Text("SİL") } },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("VAZGEÇ") } }
        )
    }
}
