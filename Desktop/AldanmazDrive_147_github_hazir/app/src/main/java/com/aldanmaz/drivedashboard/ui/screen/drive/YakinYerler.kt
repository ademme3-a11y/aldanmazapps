package com.aldanmaz.drivedashboard.ui.screen.drive

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
    var durum by remember { mutableStateOf("Konum alınıyor…") }
    var yerler by remember { mutableStateOf<List<YakinYer>>(emptyList()) }
    var yaricapNotu by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val k = sonKonum(context)
        if (k == null) {
            durum = "Konum alınamadı. Konum izni ve GPS açık olmalı."
            return@LaunchedEffect
        }
        durum = "Çevre aranıyor…"
        YakinYerlerClient.ara(
            enlem = k.latitude,
            boylam = k.longitude,
            basarili = { liste, yaricap ->
                yerler = liste
                durum = if (liste.isEmpty()) "500 m çevrede yer bulunamadı." else ""
                yaricapNotu = if (liste.isNotEmpty() && yaricap > 100) "100 m çevrede yer çıkmadı, arama $yaricap m'ye genişletildi." else ""
            },
            hata = { durum = it }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ÇEVREDE ARA") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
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
                        Text("${y.kategori} · ${y.mesafeMetre} m" + if (y.adres.isNotBlank()) " · ${y.adres}" else "", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("KAPAT") } }
    )
}
