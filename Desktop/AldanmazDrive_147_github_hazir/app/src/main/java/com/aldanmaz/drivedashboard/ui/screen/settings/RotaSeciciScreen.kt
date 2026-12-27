package com.aldanmaz.drivedashboard.ui.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aldanmaz.drivedashboard.trafficagent.HedefAramaSonucu
import com.aldanmaz.drivedashboard.trafficagent.RotaListesi
import com.aldanmaz.drivedashboard.trafficagent.RotaSatiri
import com.aldanmaz.drivedashboard.trafficagent.RotaSeciciDeposu
import com.aldanmaz.drivedashboard.trafficagent.TomTomSearchClient

/**
 * Rota Seçici: A4 / Excel sayfası gibi, 20 sabit satır yukarıdan aşağıya.
 * Dolu satıra dokunmak rotayı başlatır. Her satırda DEĞİŞTİR ve SİL, boş satırda EKLE vardır.
 */
@Composable
fun RotaSeciciScreen(
    biasLat: Double,
    biasLon: Double,
    onStartRoute: (HedefAramaSonucu, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var liste by remember { mutableStateOf(RotaSeciciDeposu.oku(context)) }
    var googleNav by remember { mutableStateOf(RotaSeciciDeposu.googleNavDaBaslat(context)) }
    var duzenlenen by remember { mutableStateOf<Int?>(null) }
    var silinecek by remember { mutableStateOf<Int?>(null) }
    var kareDuzenle by remember { mutableStateOf(false) }
    var kareSecili by remember { mutableStateOf<Int?>(null) }

    var overlayOk by remember { mutableStateOf(android.provider.Settings.canDrawOverlays(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) overlayOk = android.provider.Settings.canDrawOverlays(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val ink = Color(0xFF111111)
    val line = Color(0xFF9A9A9A)

    fun degistir(yeni: List<RotaSatiri?>) {
        liste = yeni
        RotaSeciciDeposu.yaz(context, yeni)
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF0A0A0A)).padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ GERİ", fontSize = 16.sp) }
            Text(
                "ROTA SEÇİCİ  (${RotaListesi.doluSayisi(liste)}/${RotaListesi.SATIR_SAYISI})",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Google Navigasyon da başlasın",
                color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f)
            )
            Switch(checked = googleNav, onCheckedChange = {
                googleNav = it
                RotaSeciciDeposu.googleNavDaBaslatAyarla(context, it)
            })
        }

        Row(
            Modifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (overlayOk) "Ana ekrana otomatik dönüş: izin verildi"
                else "Ana ekrana otomatik dönüş için izin gerekli",
                color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f)
            )
            if (!overlayOk) {
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                }) { Text("İZİN VER", fontSize = 13.sp) }
            }
        }

        TextButton(onClick = {
            com.aldanmaz.drivedashboard.trafficagent.RotaSecDurum.goster(System.currentTimeMillis())
            onBack()
        }) { Text("RS PANELİNİ ŞİMDİ ANA EKRANDA GÖSTER", fontSize = 13.sp) }
        TextButton(onClick = { kareDuzenle = true }) { Text("12 KARELİ ROTA SEÇ EKRANINI DÜZENLE (ad + görsel)", fontSize = 13.sp) }

        // "Sayfa": beyaz zeminli, ince çizgili 20 satırlık tablo
        Column(
            Modifier.fillMaxWidth().weight(1f)
                .background(Color(0xFFF8F8F8))
                .border(1.dp, line)
                .verticalScroll(rememberScrollState())
        ) {
            liste.forEachIndexed { i, r ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 46.dp).border(0.5.dp, line),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.width(34.dp).heightIn(min = 46.dp).background(Color(0xFFE4E4E4)),
                        contentAlignment = Alignment.Center
                    ) { Text("${i + 1}", color = ink, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                    Column(
                        Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 4.dp)
                            .then(
                                if (r != null) Modifier.clickable { onStartRoute(r.hedefe(), googleNav) }
                                else Modifier
                            )
                    ) {
                        if (r == null) {
                            Text("— boş —", color = Color(0xFF888888), fontSize = 14.sp)
                        } else {
                            Text(r.ad, color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (r.adres.isNotBlank()) {
                                Text(r.adres, color = Color(0xFF555555), fontSize = 11.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (r == null) {
                        TextButton(onClick = { duzenlenen = i }) { Text("EKLE", fontSize = 13.sp) }
                    } else {
                        TextButton(onClick = { duzenlenen = i }) { Text("DEĞİŞTİR", fontSize = 12.sp) }
                        TextButton(onClick = { silinecek = i }) { Text("SİL", fontSize = 12.sp, color = Color(0xFFC62828)) }
                    }
                }
            }
        }
        Text(
            "Dolu satıra dokun: rota Trafik Ajanı ve 3D haritada başlar.",
            color = Color(0xFFBBBBBB), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
        )
    }

    duzenlenen?.let { satir ->
        RotaAramaDialog(
            satirNo = satir + 1,
            biasLat = biasLat,
            biasLon = biasLon,
            onPick = { s ->
                degistir(RotaListesi.kaydet(liste, satir, RotaSatiri(s.ad, s.adres, s.enlem, s.boylam)))
                duzenlenen = null
            },
            onDismiss = { duzenlenen = null }
        )
    }

    if (kareDuzenle) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { kareDuzenle = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(Modifier.fillMaxSize().background(Color(0xFF0A0A0A)).padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { kareDuzenle = false }) { Text("‹ GERİ", fontSize = 16.sp) }
                    Text("12 KARE: bir kareye dokun", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                com.aldanmaz.drivedashboard.ui.screen.drive.RotaKareGrid(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    duzenleModu = true,
                    onKareTikla = { kareSecili = it }
                )
            }
            kareSecili?.let { com.aldanmaz.drivedashboard.ui.screen.drive.RotaKareDuzenleDialog(it) { kareSecili = null } }
        }
    }

    silinecek?.let { satir ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text("SİL") },
            text = { Text("${satir + 1}. satır silinsin mi: ${liste.getOrNull(satir)?.ad ?: ""}") },
            confirmButton = {
                TextButton(onClick = { degistir(RotaListesi.sil(liste, satir)); silinecek = null }) { Text("SİL") }
            },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("VAZGEÇ") } }
        )
    }
}

@Composable
private fun RotaAramaDialog(
    satirNo: Int,
    biasLat: Double,
    biasLon: Double,
    onPick: (HedefAramaSonucu) -> Unit,
    onDismiss: () -> Unit
) {
    var metin by remember { mutableStateOf("") }
    var sonuclar by remember { mutableStateOf<List<HedefAramaSonucu>>(emptyList()) }
    var durum by remember { mutableStateOf("Yer adı yazıp ARA'ya dokunun (şehir de yazabilirsiniz).") }
    var araniyor by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$satirNo. SATIR") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = metin, onValueChange = { metin = it }, singleLine = true,
                    label = { Text("Hedef (örn. Antalya Havalimanı)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(durum, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
                sonuclar.forEach { s ->
                    Column(
                        Modifier.fillMaxWidth().clickable { onPick(s) }.padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(s.ad, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (s.adres.isNotBlank()) Text(s.adres, fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = metin.trim().length >= 2 && !araniyor,
                onClick = {
                    araniyor = true
                    durum = "Aranıyor…"
                    TomTomSearchClient.hedefAra(
                        aramaMetni = metin.trim(),
                        mevcutEnlem = biasLat,
                        mevcutBoylam = biasLon,
                        basarili = { r ->
                            araniyor = false
                            sonuclar = r
                            durum = if (r.isEmpty()) "Sonuç yok." else "Bir sonuca dokunarak kaydedin:"
                        },
                        hata = { m ->
                            araniyor = false
                            sonuclar = emptyList()
                            durum = "Arama başarısız: $m"
                        }
                    )
                }
            ) { Text("ARA") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("VAZGEÇ") } }
    )
}
