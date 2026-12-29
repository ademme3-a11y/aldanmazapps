package com.aldanmaz.drivedashboard.trafficagent

import org.junit.Assert.assertEquals
import org.junit.Test

class YakinYerListesiTest {
    private fun y(ad: String, m: Int, lat: Double = 36.9, lon: Double = 30.7, k: String = "Market") =
        YakinYer(k, ad, "", lat, lon, m)

    @Test fun yakindanUzagaSiralar() {
        val l = YakinYerListesi.birlestir(listOf(y("B", 80, lat = 36.91), y("A", 20), y("C", 50, lat = 36.92)))
        assertEquals(listOf("A", "C", "B"), l.map { it.ad })
    }

    @Test fun ayniYerTekrarEdilmez() {
        val l = YakinYerListesi.birlestir(listOf(y("Migros", 30, k = "Market"), y("MIGROS", 30, k = "Park yeri")))
        assertEquals(1, l.size)
    }
}
