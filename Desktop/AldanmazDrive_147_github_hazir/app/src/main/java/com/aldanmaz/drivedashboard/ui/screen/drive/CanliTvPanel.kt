package com.aldanmaz.drivedashboard.ui.screen.drive

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.MotionEvent
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.aldanmaz.drivedashboard.tv.DortDokunmaSayaci
import com.aldanmaz.drivedashboard.tv.TvDeposu
import com.aldanmaz.drivedashboard.tv.TvKanal
import com.aldanmaz.drivedashboard.tv.TvKanalListesi

/**
 * Canlı TV: önce kanal listesi, kanala dokununca yayın multimedya çerçevesini kaplar.
 * Yayın açıkken ekrana art arda 4 kez vurmak TV'yi kapatıp normal ekrana döndürür.
 */
@Composable
internal fun CanliTvPanel(
    hareketteAcik: Boolean,
    onHareketteAcikChange: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var kanallar by remember { mutableStateOf(TvDeposu.kanallar(context)) }
    var oynayan by remember { mutableStateOf<TvKanal?>(null) }
    var duzenleModu by remember { mutableStateOf(false) }
    var duzenlenen by remember { mutableStateOf<Int?>(null) } // -1 = yeni
    var tamEkran by remember { mutableStateOf(false) }

    fun kaydet(yeni: List<TvKanal>) {
        kanallar = yeni
        TvDeposu.kanallariYaz(context, yeni)
    }

    val oynat = oynayan
    if (oynat != null) {
        // Büyüt: yayın tüm cihaz ekranını kaplar (yayın yeniden yüklenir). 4 vuruş yine TV'yi kapatır.
        if (tamEkran) {
            Box(Modifier.fillMaxSize().background(Color.Black))
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { tamEkran = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    TvWebView(url = oynat.url, onFourTaps = onClose)
                    TvBoyutDugmesi("⤡", Modifier.align(Alignment.TopEnd).padding(10.dp)) { tamEkran = false }
                }
            }
        } else {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                TvWebView(url = oynat.url, onFourTaps = onClose)
                TvBoyutDugmesi("⛶", Modifier.align(Alignment.TopEnd).padding(6.dp)) { tamEkran = true }
            }
        }
        return
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF030507))) {
        Column(Modifier.fillMaxSize().padding(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("CANLI TV", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { duzenleModu = !duzenleModu }) { Text(if (duzenleModu) "BİTTİ" else "DÜZENLE", fontSize = 11.sp) }
                TextButton(onClick = onClose) { Text("×", fontSize = 18.sp) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                kanallar.forEachIndexed { i, k ->
                    Row(
                        Modifier.fillMaxWidth().clickable { if (duzenleModu) duzenlenen = i else oynayan = k }.padding(vertical = 9.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(k.ad, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        if (duzenleModu) {
                            Text("SİL", color = Color(0xFFFF6B6B), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { kaydet(TvKanalListesi.sil(kanallar, i)) }.padding(8.dp))
                        } else Text("▶", color = Color(0xFF31E39A), fontSize = 14.sp)
                    }
                }
                if (kanallar.isEmpty()) Text("Kanal yok. DÜZENLE ile ekleyebilirsin.", color = Color(0xFFB0B8C0), fontSize = 12.sp)
                if (duzenleModu) {
                    TextButton(onClick = { duzenlenen = -1 }) { Text("+ KANAL EKLE", fontSize = 12.sp) }
                    TextButton(onClick = { TvDeposu.varsayilanaDon(context); kanallar = TvDeposu.kanallar(context) }) { Text("VARSAYILANA DÖN", fontSize = 12.sp) }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Hareket halinde de açık kalsın", color = Color(0xFFB0B8C0), fontSize = 11.sp, modifier = Modifier.weight(1f))
                Switch(checked = hareketteAcik, onCheckedChange = {
                    TvDeposu.hareketteAcikAyarla(context, it)
                    onHareketteAcikChange(it)
                })
            }
            Text("Yayında: ekrana 4 kez vur, TV kapanır.", color = Color(0xFF7C8791), fontSize = 10.sp)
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
                    if (url.isNotBlank() && !TvKanalListesi.gecerliUrl(url)) Text("Adres https:// ile başlamalı.", fontSize = 12.sp, color = Color(0xFFC62828))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    kaydet(if (mevcut == null) TvKanalListesi.ekle(kanallar, ad, url) else TvKanalListesi.degistir(kanallar, sira, ad, url))
                    duzenlenen = null
                }) { Text("KAYDET") }
            },
            dismissButton = { TextButton(onClick = { duzenlenen = null }) { Text("VAZGEÇ") } }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun TvWebView(url: String, onFourTaps: () -> Unit) {
    val onClose by rememberUpdatedState(onFourTaps)
    var webView by remember { mutableStateOf<WebView?>(null) }
    val sayac = remember { DortDokunmaSayaci() }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                // Dokunuşu tüketmeden say: sayfa normal çalışır, 4. vuruşta TV kapanır.
                setOnTouchListener { _, e ->
                    if (e.action == MotionEvent.ACTION_UP && sayac.dokun(SystemClock.elapsedRealtime())) {
                        post { onClose() }
                    }
                    false
                }
                loadUrl(url)
                webView = this
            }
        }
    )
    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.loadUrl("about:blank")
            webView?.destroy()
            webView = null
        }
    }
}

@Composable
private fun TvBoyutDugmesi(simge: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(38.dp).background(Color(0x99000000), androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(simge, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
}
