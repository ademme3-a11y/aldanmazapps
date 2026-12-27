package com.aldanmaz.drivedashboard.ui.screen.drive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aldanmaz.drivedashboard.trafficagent.RotaKareDeposu
import com.aldanmaz.drivedashboard.trafficagent.RotaListesi
import com.aldanmaz.drivedashboard.trafficagent.RotaSecDurum
import com.aldanmaz.drivedashboard.trafficagent.RotaSeciciDeposu
import com.aldanmaz.drivedashboard.trafficagent.RotaSeciciEylem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 12 eşit kare (yatay 4x3, dikey 3x4). Düzenleme modunda boş kareler de dokunulabilir. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RotaKareGrid(
    modifier: Modifier,
    duzenleModu: Boolean,
    onKareTikla: (Int) -> Unit,
    onKareUzunBas: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val surum by RotaKareDeposu.degisim.collectAsState()
    BoxWithConstraints(modifier) {
        val kol = if (maxWidth >= maxHeight) 4 else 3
        val satir = RotaKareDeposu.KARE_SAYISI / kol
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (r in 0 until satir) {
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (c in 0 until kol) {
                        val i = r * kol + c
                        val etiket = remember(surum, i) {
                            RotaKareDeposu.adOku(context, i).ifBlank { RotaKareDeposu.rotaBul(context, i)?.ad.orEmpty() }
                        }
                        val ad = etiket
                        val gorsel by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, surum, i) {
                            value = withContext(Dispatchers.IO) {
                                RotaKareDeposu.gorselDosyasi(context, i)?.let {
                                    runCatching { android.graphics.BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }.getOrNull()
                                }
                            }
                        }
                        val aktif = remember(surum, i) { RotaKareDeposu.rotaBul(context, i) != null || etiket.isNotBlank() }
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (aktif) Color(0xFF1E2A33) else Color(0xFF12171B))
                                .border(1.dp, if (aktif) Color(0xFF3FA7FF) else Color(0xFF2A3036), RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    enabled = true,
                                    onClick = { onKareTikla(i) },
                                    onLongClick = { onKareUzunBas(i) }
                                ),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            gorsel?.let {
                                Image(it, contentDescription = ad, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                            if (gorsel == null && !aktif && duzenleModu) {
                                Text("+", color = Color(0xFF6B7782), fontSize = 22.sp, modifier = Modifier.align(Alignment.Center))
                            }
                            if (etiket.isNotBlank() && gorsel == null) {
                                Text(
                                    etiket, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth().background(Color(0xAA000000)).padding(horizontal = 3.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Sürüş ekranındaki "Araç modu" alanının yerini 2 dakika alan RS (Rota Seçici) paneli: yalnızca 12 kare, başlık/süre/✕ yok. */
@Composable
fun RotaSecPanel(modifier: Modifier) {
    val context = LocalContext.current
    var duzenlenen by remember { mutableStateOf<Int?>(null) }
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF0B0F12)).padding(1.dp)) {
        RotaKareGrid(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            duzenleModu = false,
            onKareTikla = { i ->
                val satir = RotaKareDeposu.rotaBul(context, i)
                val baslat = RotaSeciciEylem.baslat
                when {
                    satir == null -> android.widget.Toast.makeText(
                        context, "Bu kare bir rotaya bağlı değil. Uzun basıp rota seçin.", android.widget.Toast.LENGTH_LONG
                    ).show()
                    baslat == null -> android.widget.Toast.makeText(
                        context, "Rota başlatıcı hazır değil, tekrar deneyin.", android.widget.Toast.LENGTH_LONG
                    ).show()
                    else -> {
                        RotaSecDurum.kapat()
                        baslat(satir.hedefe(), RotaSeciciDeposu.googleNavDaBaslat(context))
                    }
                }
            },
            onKareUzunBas = { duzenlenen = it }
        )
    }
    // Düzenleme açıkken panel kaybolmaz; kapanınca 2 dakikalık süre baştan işler.
    androidx.compose.runtime.DisposableEffect(duzenlenen != null) {
        RotaSecDurum.duzenleniyor = duzenlenen != null
        onDispose { RotaSecDurum.duzenleniyor = false }
    }
    duzenlenen?.let { RotaKareDuzenleDialog(it) { duzenlenen = null } }
}

/** Tek karenin adını ve görselini düzenler. */
@Composable
fun RotaKareDuzenleDialog(index: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ad by remember { mutableStateOf(RotaKareDeposu.adOku(context, index)) }
    var mesaj by remember { mutableStateOf("") }
    var bagliSatir by remember { mutableStateOf(RotaKareDeposu.satirOku(context, index)) }
    val kayitli = remember { RotaSeciciDeposu.oku(context) }
    fun kaydet(uri: android.net.Uri?) {
        if (uri == null) return
        scope.launch {
            val ok = withContext(Dispatchers.IO) { RotaKareDeposu.gorselKaydet(context, index, uri) }
            mesaj = if (ok) "Görsel kaydedildi." else "Görsel okunamadı."
        }
    }
    // Bazı multimedya cihazlarında dosya seçici yoktur; sırayla denenir, hiçbiri yoksa mesaj gösterilir.
    val belgeSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { kaydet(it) }
    val icerikSecici = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { kaydet(it) }
    val galeriSecici = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { kaydet(it.data?.data) }
    fun gorselSec() {
        val yollar = listOf<() -> Unit>(
            { belgeSecici.launch(arrayOf("image/*")) },
            { icerikSecici.launch("image/*") },
            { galeriSecici.launch(android.content.Intent(android.content.Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI)) }
        )
        for (yol in yollar) {
            val acildi = runCatching { yol() }.isSuccess
            if (acildi) return
        }
        mesaj = "Bu cihazda görsel/dosya seçici bulunamadı."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${index + 1}. KARE") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ad, onValueChange = { ad = it }, singleLine = true,
                    label = { Text("Karedeki yazı (boşsa rota adı yazılır)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Rota (Rota Seçici satırı):", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (kayitli.all { it == null }) Text("Rota Seçici'de henüz kayıtlı rota yok.", fontSize = 12.sp)
                kayitli.forEachIndexed { n, r ->
                    if (r != null) {
                        Text(
                            (if (bagliSatir == n) "● " else "○ ") + "${n + 1}. ${r.ad}",
                            fontSize = 14.sp,
                            fontWeight = if (bagliSatir == n) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().clickable {
                                bagliSatir = n
                                if (ad.isBlank()) ad = r.ad
                            }.padding(vertical = 6.dp)
                        )
                    }
                }
                if (bagliSatir >= 0) TextButton(onClick = { bagliSatir = -1 }) { Text("BAĞLANTIYI KALDIR") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { gorselSec() }) { Text("GÖRSEL SEÇ") }
                    TextButton(onClick = { RotaKareDeposu.gorselSil(context, index); mesaj = "Görsel kaldırıldı." }) { Text("GÖRSELİ KALDIR") }
                }
                if (mesaj.isNotBlank()) Text(mesaj, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { RotaKareDeposu.adYaz(context, index, ad); RotaKareDeposu.satirYaz(context, index, bagliSatir); onDismiss() }) { Text("KAYDET") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("KAPAT") } }
    )
}
