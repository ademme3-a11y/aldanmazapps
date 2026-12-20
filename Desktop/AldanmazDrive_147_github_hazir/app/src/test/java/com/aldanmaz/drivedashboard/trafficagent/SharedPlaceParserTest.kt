package com.aldanmaz.drivedashboard.trafficagent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedPlaceParserTest {

    private val delta = 1e-6

    // ------------------------------------------------------------ paylaşım metni

    @Test
    fun googleShareText_withShortLink_keepsNameAddressAndUrl() {
        val text = "Antalya Havalimanı\nYeşilköy, Antalya Havalimanı, 07230 Muratpaşa/Antalya\n" +
            "https://maps.app.goo.gl/AbCdEf123"
        val place = SharedPlaceParser.parseSharedText(text)!!

        assertEquals("Antalya Havalimanı", place.name)
        assertEquals("Yeşilköy, Antalya Havalimanı, 07230 Muratpaşa/Antalya", place.address)
        assertEquals("https://maps.app.goo.gl/AbCdEf123", place.url)
        assertFalse(place.hasCoordinates)
    }

    @Test
    fun shareText_withFullGoogleUrl_prefersPinOverViewport() {
        val url = "https://www.google.com/maps/place/Antalya+Havaliman%C4%B1/" +
            "@36.8987,30.8005,15z/data=!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d36.9000!4d30.8000"
        val place = SharedPlaceParser.parseSharedText("Antalya Havalimanı\n$url")!!

        assertEquals(36.9000, place.lat!!, delta)
        assertEquals(30.8000, place.lon!!, delta)
        assertEquals("Antalya Havalimanı", place.name)
    }

    @Test
    fun shareText_plainCoordinates_isLatThenLon() {
        val place = SharedPlaceParser.parseSharedText("36.9,30.8")!!
        assertEquals(36.9, place.lat!!, delta)
        assertEquals(30.8, place.lon!!, delta)
    }

    @Test
    fun shareText_blankOrNoise_returnsNullOrNameOnly() {
        assertNull(SharedPlaceParser.parseSharedText("   "))
        val nameOnly = SharedPlaceParser.parseSharedText("Antalya Havalimanı")!!
        assertEquals("Antalya Havalimanı", nameOnly.name)
        assertFalse(nameOnly.hasCoordinates)
    }

    @Test
    fun shareText_usesSubjectAsNameWhenTextHasOnlyLink() {
        val place = SharedPlaceParser.parseSharedText("https://maps.app.goo.gl/xyz", subject = "Kaleiçi")!!
        assertEquals("Kaleiçi", place.name)
    }

    // ------------------------------------------------------------ Google bağlantıları

    @Test
    fun googleUrl_queryAndDestinationCoordinates() {
        val q = SharedPlaceParser.parseMapUrl("https://www.google.com/maps?q=36.89,30.80")!!
        assertEquals(36.89, q.lat!!, delta)
        assertEquals(30.80, q.lon!!, delta)

        val dir = SharedPlaceParser.parseMapUrl(
            "https://www.google.com/maps/dir/?api=1&destination=36.90%2C30.80"
        )!!
        assertEquals(36.90, dir.lat!!, delta)
        assertEquals(30.80, dir.lon!!, delta)
    }

    @Test
    fun googleUrl_viewportOnly_usesAtCoordinates() {
        val place = SharedPlaceParser.parseMapUrl("https://www.google.com/maps/@36.8969,30.7133,14z")!!
        assertEquals(36.8969, place.lat!!, delta)
        assertEquals(30.7133, place.lon!!, delta)
    }

    @Test
    fun googleUrl_nameOnly_hasNoCoordinates() {
        val place = SharedPlaceParser.parseMapUrl("https://www.google.com/maps/search/Antalya+Havaliman%C4%B1")!!
        assertEquals("Antalya Havalimanı", place.name)
        assertFalse(place.hasCoordinates)
    }

    // ------------------------------------------------------------ Yandex (boylam,enlem sırası!)

    @Test
    fun yandexUrl_llIsLongitudeFirst() {
        val place = SharedPlaceParser.parseMapUrl(
            "https://yandex.com.tr/maps/?ll=30.800000%2C36.900000&z=15&text=Antalya%20Havaliman%C4%B1"
        )!!
        assertEquals(36.9, place.lat!!, delta)
        assertEquals(30.8, place.lon!!, delta)
        assertEquals("Antalya Havalimanı", place.name)
    }

    @Test
    fun yandexUrl_ptWinsOverLl() {
        val place = SharedPlaceParser.parseMapUrl(
            "https://yandex.com/maps/?ll=30.0%2C36.0&pt=30.8,36.9&z=16"
        )!!
        assertEquals(36.9, place.lat!!, delta)
        assertEquals(30.8, place.lon!!, delta)
    }

    @Test
    fun yandexUrl_rtextDestinationIsLatFirst() {
        val place = SharedPlaceParser.parseMapUrl(
            "https://yandex.com.tr/maps/?rtext=36.85,30.70~36.90,30.80&rtt=auto"
        )!!
        assertEquals(36.90, place.lat!!, delta)
        assertEquals(30.80, place.lon!!, delta)
    }

    // ------------------------------------------------------------ geo:

    @Test
    fun geoUri_variants() {
        val plain = SharedPlaceParser.parseGeoUri("geo:36.9,30.8")!!
        assertEquals(36.9, plain.lat!!, delta)
        assertEquals(30.8, plain.lon!!, delta)

        val labelled = SharedPlaceParser.parseGeoUri("geo:0,0?q=36.9,30.8(Antalya%20Havaliman%C4%B1)")!!
        assertEquals(36.9, labelled.lat!!, delta)
        assertEquals(30.8, labelled.lon!!, delta)
        assertEquals("Antalya Havalimanı", labelled.name)

        val textOnly = SharedPlaceParser.parseGeoUri("geo:0,0?q=Antalya%20Havaliman%C4%B1")!!
        assertFalse(textOnly.hasCoordinates)
        assertEquals("Antalya Havalimanı", textOnly.name)

        assertNull(SharedPlaceParser.parseGeoUri("https://example.com"))
        assertNull(SharedPlaceParser.parseGeoUri("geo:0,0"))
    }

    // ------------------------------------------------------------ güvenlik

    @Test
    fun allowedMapUrl_acceptsOnlyKnownHttpsHosts() {
        assertTrue(SharedPlaceParser.isAllowedMapUrl("https://maps.app.goo.gl/AbCd"))
        assertTrue(SharedPlaceParser.isAllowedMapUrl("https://www.google.com/maps/place/X"))
        assertTrue(SharedPlaceParser.isAllowedMapUrl("https://maps.google.com/?q=1,2"))
        assertTrue(SharedPlaceParser.isAllowedMapUrl("https://yandex.com.tr/maps/-/CCUabc"))
        assertTrue(SharedPlaceParser.isAllowedMapUrl("https://www.google.com:443/maps"))
    }

    @Test
    fun allowedMapUrl_rejectsLookalikesAndUnsafeForms() {
        assertFalse(SharedPlaceParser.isAllowedMapUrl("http://www.google.com/maps"))
        assertFalse(SharedPlaceParser.isAllowedMapUrl("https://evil.com/maps"))
        assertFalse(SharedPlaceParser.isAllowedMapUrl("https://google.com.evil.com/maps"))
        assertFalse(SharedPlaceParser.isAllowedMapUrl("https://notgoogle.com/maps"))
        assertFalse(SharedPlaceParser.isAllowedMapUrl("https://google.com@evil.com/maps"))
        assertFalse(SharedPlaceParser.isAllowedMapUrl("https://www.google.com:8443/maps"))
        assertFalse(SharedPlaceParser.isAllowedMapUrl("https://127.0.0.1/maps"))
        assertFalse(SharedPlaceParser.isAllowedMapUrl("file:///etc/passwd"))
    }

    @Test
    fun validCoordinates_rejectsNonsense() {
        assertTrue(SharedPlaceParser.validCoordinates(36.9, 30.8))
        assertFalse(SharedPlaceParser.validCoordinates(0.0, 0.0))
        assertFalse(SharedPlaceParser.validCoordinates(91.0, 30.0))
        assertFalse(SharedPlaceParser.validCoordinates(36.0, 181.0))
        assertFalse(SharedPlaceParser.validCoordinates(null, 30.0))
    }

    @Test
    fun extractUrl_stripsTrailingPunctuation() {
        val url = SharedPlaceParser.extractUrl("Bak: https://maps.app.goo.gl/AbCd.")
        assertNotNull(url)
        assertEquals("https://maps.app.goo.gl/AbCd", url)
    }
}
