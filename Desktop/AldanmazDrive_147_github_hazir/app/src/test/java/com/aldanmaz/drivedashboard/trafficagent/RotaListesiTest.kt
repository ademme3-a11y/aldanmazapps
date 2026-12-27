package com.aldanmaz.drivedashboard.trafficagent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class RotaListesiTest {
    private val ant = RotaSatiri("Antalya Havalimanı", "Antalya", 36.9, 30.8)

    @Test fun bosListe20Satir() {
        assertEquals(20, RotaListesi.bos().size)
        assertEquals(0, RotaListesi.doluSayisi(RotaListesi.bos()))
    }

    @Test fun kaydetVeDegistir() {
        var l = RotaListesi.kaydet(RotaListesi.bos(), 0, ant)
        assertEquals("Antalya Havalimanı", l[0]?.ad)
        l = RotaListesi.kaydet(l, 0, ant.copy(ad = "  Lara  "))
        assertEquals("Lara", l[0]?.ad)
        assertEquals(1, RotaListesi.doluSayisi(l))
    }

    @Test fun silSadeceOSatiri() {
        var l = RotaListesi.kaydet(RotaListesi.bos(), 0, ant)
        l = RotaListesi.kaydet(l, 5, ant.copy(ad = "Liman"))
        l = RotaListesi.sil(l, 0)
        assertNull(l[0]); assertEquals("Liman", l[5]?.ad)
    }

    @Test fun sinirDisiVeGecersizVeriDegistirmez() {
        val b = RotaListesi.bos()
        assertSame(b, RotaListesi.kaydet(b, 20, ant))
        assertSame(b, RotaListesi.kaydet(b, -1, ant))
        assertSame(b, RotaListesi.kaydet(b, 0, ant.copy(ad = "  ")))
        assertSame(b, RotaListesi.kaydet(b, 0, ant.copy(enlem = 120.0)))
        assertSame(b, RotaListesi.kaydet(b, 0, ant.copy(boylam = Double.NaN)))
        assertSame(b, RotaListesi.sil(b, 99))
        assertEquals(20, RotaListesi.bos().size)
    }

    @Test fun sesliEsleme() {
        var l = RotaListesi.kaydet(RotaListesi.bos(), 0, ant)
        l = RotaListesi.kaydet(l, 1, ant.copy(ad = "Liman Mahallesi"))
        l = RotaListesi.kaydet(l, 2, ant.copy(ad = "Lara"))
        assertEquals(0, RotaListesi.sesliEsle(l, "Antalya Havalimanına git"))
        assertEquals(0, RotaListesi.sesliEsle(l, "havalimanı rotası"))
        assertEquals(1, RotaListesi.sesliEsle(l, "Liman mahallesine"))
        assertEquals(2, RotaListesi.sesliEsle(l, "Lara'ya"))
        assertEquals(1, RotaListesi.sesliEsle(l, "2. rota"))
        assertNull(RotaListesi.sesliEsle(l, "7"))
        assertNull(RotaListesi.sesliEsle(l, "Kemer"))
        assertNull(RotaListesi.sesliEsle(l, ""))
    }

    @Test fun panelAcilistaGorunurIkiDakikaSonraKaybolur() {
        val z = RotaSecZamanlayici()
        assertEquals(true, z.tick(0, true))
        assertEquals(true, z.tick(119_000, true))
        assertEquals(false, z.tick(120_000, true))
    }

    @Test fun kisaDurusPaneliAcmaz() {
        val z = RotaSecZamanlayici()
        z.tick(0, false); z.tick(130_000, false)
        assertEquals(false, z.tick(200_000, true))
        assertEquals(false, z.tick(200_000 + 29 * 60_000L, true))
    }

    @Test fun otuzDakikaDurusPaneliYenidenAcarVeIkiDakikaSonraKapanir() {
        val z = RotaSecZamanlayici()
        z.tick(0, false); z.tick(130_000, false)
        z.tick(200_000, true)
        assertEquals(true, z.tick(200_000 + 30 * 60_000L, true))
        assertEquals(false, z.tick(200_000 + 32 * 60_000L + 1, true))
    }

    @Test fun hareketDurusSayaciniSifirlar() {
        val z = RotaSecZamanlayici()
        z.tick(0, false); z.tick(130_000, false)
        z.tick(200_000, true)
        z.tick(200_000 + 20 * 60_000L, false)
        assertEquals(false, z.tick(200_000 + 40 * 60_000L, true))
    }

    @Test fun kapatPaneliGizler() {
        val z = RotaSecZamanlayici()
        z.tick(0, true); z.kapat()
        assertEquals(false, z.gorunur)
    }

    @Test fun uzatSureyiBastanBaslatir() {
        val z = RotaSecZamanlayici()
        z.tick(0, false); z.uzat(100_000)
        assertEquals(true, z.tick(200_000, false))
        assertEquals(false, z.tick(220_000, false))
    }
}
