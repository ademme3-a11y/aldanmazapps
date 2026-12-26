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
}
