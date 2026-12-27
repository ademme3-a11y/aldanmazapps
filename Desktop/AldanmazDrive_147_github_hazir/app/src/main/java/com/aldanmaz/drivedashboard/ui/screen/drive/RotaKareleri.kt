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
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (r in 0 until satir) {
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (c in 0 until kol) {
                        val i = r * kol + c
                        val ad = remember(surum, i) { RotaKareDeposu.adOku(context, i) }
                        val gorsel by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, surum, i) {
                            value = withContext(Dispatchers.IO) {
                                RotaKareDeposu.gorselDosyasi(context, i)?.let {
                                    runCatching { android.graphics.BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }.getOrNull()
                                }
                            }
                        }
                        val aktif = ad.isNotBlank()
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (aktif) Color(0xFF1E2A33) else Color(0xFF12171B))
                                .border(1.dp, if (aktif) Color(0xFF3FA7FF) else Color(0xFF2A3036), RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    enabled = aktif || duzenleModu,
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
                            if (aktif) {
                                Text(
                                    ad, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp,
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

/** Sürüş ekranındaki "Araç modu" alanının yerini 2 dakika alan Rota Seç paneli. */
@Composable
fun RotaSecPanel(modifier: Modifier) {
    val context = LocalContext.current
    val kalanSn by RotaSecDurum.kalanSn.collectAsState()
    var duzenlenen by remember { mutableStateOf<Int?>(null) }
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF0B0F12)).padding(4.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ROTA SEÇ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("${kalanSn / 60}:${(kalanSn % 60).toString().padStart(2, '0')}", color = Color(0xFF9AA5AE), fontSize = 11.sp)
            TextButton(onClick = { RotaSecDurum.kapat() }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                Text("✕", fontSize = 14.sp)
            }
        }
        RotaKareGrid(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            duzenleModu = false,
            onKareTikla = { i ->
                val ad = RotaKareDeposu.adOku(context, i)
                val kayitli = RotaSeciciDeposu.oku(context)
                val satir = RotaListesi.sesliEsle(kayitli, ad)?.let { kayitli[it] }
                if (satir == null) {
                    android.widget.Toast.makeText(context, "Rota Seçici'de \"$ad\" ile eşleşen tek bir rota yok.", android.widget.Toast.LENGTH_LONG).show()
                } else {
                    RotaSecDurum.kapat()
                    RotaSeciciEylem.baslat?.invoke(satir.hedefe(), RotaSeciciDeposu.googleNavDaBaslat(context))
                }
            },
            onKareUzunBas = { duzenlenen = it }
        )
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
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { RotaKareDeposu.gorselKaydet(context, index, uri) }
            mesaj = if (ok) "Görsel kaydedildi." else "Görsel okunamadı."
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${index + 1}. KARE") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ad, onValueChange = { ad = it }, singleLine = true,
                    label = { Text("Rota adı (Rota Seçici'deki ad)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { secici.launch("image/*") }) { Text("GÖRSEL SEÇ") }
                    TextButton(onClick = { RotaKareDeposu.gorselSil(context, index); mesaj = "Görsel kaldırıldı." }) { Text("GÖRSELİ KALDIR") }
                }
                if (mesaj.isNotBlank()) Text(mesaj, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { RotaKareDeposu.adYaz(context, index, ad); onDismiss() }) { Text("KAYDET") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("KAPAT") } }
    )
}
