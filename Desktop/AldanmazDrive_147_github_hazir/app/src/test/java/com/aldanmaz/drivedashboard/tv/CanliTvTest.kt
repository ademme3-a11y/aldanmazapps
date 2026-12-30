package com.aldanmaz.drivedashboard.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanliTvTest {
    @Test fun dortVurusKapatir() {
        val s = DortDokunmaSayaci()
        assertFalse(s.dokun(0)); assertFalse(s.dokun(300)); assertFalse(s.dokun(600))
        assertTrue(s.dokun(900))
    }

    @Test fun yavasVurusSayaciSifirlar() {
        val s = DortDokunmaSayaci()
        s.dokun(0); s.dokun(300); s.dokun(600)
        assertFalse(s.dokun(2_500)) // ara uzun: yeniden 1
        assertFalse(s.dokun(2_800)); assertFalse(s.dokun(3_100))
        assertTrue(s.dokun(3_400))
    }

    @Test fun kapandiktanSonraYenidenSayar() {
        val s = DortDokunmaSayaci()
        s.dokun(0); s.dokun(100); s.dokun(200); assertTrue(s.dokun(300))
        assertFalse(s.dokun(400))
    }

    @Test fun kanalEkleDegistirSil() {
        var l = TvKanalListesi.varsayilan
        assertEquals(7, l.size)
        l = TvKanalListesi.ekle(l, " Haber ", "https://ornek.com/canli")
        assertEquals("Haber", l.last().ad)
        assertEquals(l, TvKanalListesi.ekle(l, "X", "http://ornek.com"))      // https değil
        assertEquals(l, TvKanalListesi.ekle(l, "", "https://ornek.com"))      // ad yok
        assertEquals(l, TvKanalListesi.ekle(l, "X", "https://kullanici@ornek.com")) // @ içeriyor
        l = TvKanalListesi.degistir(l, 7, "Haber 2", "https://ornek.com/2")
        assertEquals("Haber 2", l[7].ad)
        l = TvKanalListesi.sil(l, 0)
        assertEquals("TRT Haber", l[0].ad)
        assertEquals(l, TvKanalListesi.sil(l, 99))
    }

    @Test fun gizliKanallarListedenCikar() {
        val h = TvKanalListesi.varsayilan
        var g = emptySet<String>()
        assertEquals(7, TvKanalListesi.gorunenler(h, g).size)
        g = TvKanalListesi.gizliDegistir(g, h[1].url)
        assertEquals(listOf("TRT 1", "TRT World", "NTV", "Habertürk", "Halk TV", "CNN Türk"), TvKanalListesi.gorunenler(h, g).map { it.ad })
        g = TvKanalListesi.gizliDegistir(g, h[1].url)
        assertEquals(7, TvKanalListesi.gorunenler(h, g).size)
    }
}
