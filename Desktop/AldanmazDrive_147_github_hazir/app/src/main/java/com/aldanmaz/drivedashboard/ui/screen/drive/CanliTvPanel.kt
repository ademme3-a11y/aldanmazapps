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
    baslangicKanal: TvKanal?,
    hareketteAcik: Boolean,
    onHareketteAcikChange: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val havuz = remember { TvDeposu.kanallar(context) }
    var gizli by remember { mutableStateOf(TvDeposu.gizliAdresler(context)) }
    var oynayan by remember { mutableStateOf(baslangicKanal) }
    androidx.compose.runtime.LaunchedEffect(baslangicKanal) {
        if (baslangicKanal != null) {
            oynayan = baslangicKanal
            com.aldanmaz.drivedashboard.tv.TvIstegi.temizle()
        }
    }
    var duzenleModu by remember { mutableStateOf(false) }
    var tamEkran by remember { mutableStateOf(false) }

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
                    TvWebView(url = oynat.url, doldur = true, onFourTaps = onClose)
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
                val gosterilen = if (duzenleModu) havuz else TvKanalListesi.gorunenler(havuz, gizli)
                if (duzenleModu) Text("TV listesinde görünsün: dokunarak seç", color = Color(0xFFB0B8C0), fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
                gosterilen.forEach { k ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            if (duzenleModu) {
                                gizli = TvKanalListesi.gizliDegistir(gizli, k.url)
                                TvDeposu.gizliAdresleriYaz(context, gizli)
                            } else oynayan = k
                        }.padding(vertical = 9.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(k.ad, color = if (duzenleModu && k.url in gizli) Color(0xFF6B7782) else Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        if (duzenleModu) Text(if (k.url in gizli) "○" else "✓", color = Color(0xFF31E39A), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        else Text("▶", color = Color(0xFF31E39A), fontSize = 14.sp)
                    }
                }
                if (gosterilen.isEmpty()) Text(
                    if (duzenleModu) "Kanal yok. Ayarlar > Canlı TV kanalları bölümünden ekle."
                    else "Listede kanal yok. DÜZENLE ile kanal seç ya da Ayarlar > Canlı TV kanalları'ndan ekle.",
                    color = Color(0xFFB0B8C0), fontSize = 12.sp
                )
                if (duzenleModu) Text("Kanal eklemek / değiştirmek: Ayarlar > Canlı TV kanalları", color = Color(0xFF7C8791), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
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
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun TvWebView(url: String, doldur: Boolean = false, onFourTaps: () -> Unit) {
    val onClose by rememberUpdatedState(onFourTaps)
    var webView by remember { mutableStateOf<WebView?>(null) }
    val sayac = remember { DortDokunmaSayaci() }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            val kap = android.widget.FrameLayout(context).apply { setBackgroundColor(android.graphics.Color.BLACK) }
            val sayfa = WebView(context).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                // Mobil görünüm: oynatıcı ekran genişliğini doldurur (masaüstü düzeninde küçük kalıyordu).
                settings.userAgentString =
                    "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                settings.useWideViewPort = false
                settings.loadWithOverviewMode = false
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, finishedUrl: String?) {
                        super.onPageFinished(view, finishedUrl)
                        if (doldur) {
                            // Tam ekranda yayın tüm cihaz ekranını kaplasın: video, yoksa en büyük iframe.
                            view.evaluateJavascript(
                                """
                                (function(){
                                  if (window.__aldFill) return; window.__aldFill = true;
                                  var css = 'position:fixed!important;top:0!important;left:0!important;width:100vw!important;height:100vh!important;z-index:2147483646!important;background:#000!important;border:0!important;';
                                  setInterval(function(){
                                    var v = document.querySelector('video');
                                    var t = v;
                                    if (!t) {
                                      var best = null, area = 0;
                                      document.querySelectorAll('iframe').forEach(function(f){
                                        var a = f.offsetWidth * f.offsetHeight;
                                        if (a > area) { area = a; best = f; }
                                      });
                                      t = best;
                                    }
                                    if (!t) return;
                                    t.style.cssText = css + (v ? 'object-fit:contain!important;' : '');
                                    document.documentElement.style.overflow = 'hidden';
                                    document.body.style.overflow = 'hidden';
                                  }, 1000);
                                })();
                                """.trimIndent(),
                                null
                            )
                        }
                    }
                }
                // Sayfadaki oynatıcının kendi tam ekran düğmesi de çalışsın.
                webChromeClient = object : WebChromeClient() {
                    private var ozel: android.view.View? = null
                    private var geri: CustomViewCallback? = null
                    override fun onShowCustomView(view: android.view.View, callback: CustomViewCallback) {
                        ozel?.let { kap.removeView(it) }
                        ozel = view
                        geri = callback
                        view.setOnTouchListener { _, e ->
                            if (e.action == MotionEvent.ACTION_UP && sayac.dokun(SystemClock.elapsedRealtime())) post { onClose() }
                            false
                        }
                        kap.addView(view, android.widget.FrameLayout.LayoutParams(-1, -1))
                        visibility = android.view.View.GONE
                    }
                    override fun onHideCustomView() {
                        ozel?.let { kap.removeView(it) }
                        ozel = null
                        visibility = android.view.View.VISIBLE
                        geri?.onCustomViewHidden()
                        geri = null
                    }
                }
                // Dokunuşu tüketmeden say: sayfa normal çalışır, 4. vuruşta TV kapanır.
                setOnTouchListener { _, e ->
                    if (e.action == MotionEvent.ACTION_UP && sayac.dokun(SystemClock.elapsedRealtime())) {
                        post { onClose() }
                    }
                    false
                }
                loadUrl(url)
            }
            kap.addView(sayfa, android.widget.FrameLayout.LayoutParams(-1, -1))
            webView = sayfa
            kap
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
