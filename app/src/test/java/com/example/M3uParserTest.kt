package com.example

import com.example.data.parser.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class M3uParserTest {

    @Test
    fun parse_extractsChannelsHeadersAndFrenchCategories() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="France24.fr" tvg-logo="https://example.com/f24.png" group-title="News",France 24 Français (1080p)
            #EXTVLCOPT:http-user-agent=CustomAgent/2.0
            #EXTVLCOPT:http-referrer=https://france24.com/
            https://stream.example.com/france24/index.m3u8

            #EXTINF:-1 tvg-id="Arte.fr" group-title="Documentary",Arte [Geo-blocked]
            https://stream.example.com/arte/live.m3u8|User-Agent=PipeUA&Referer=https://arte.tv

            #EXTINF:-1 group-title="XXX",Adult Channel
            https://stream.example.com/adult.m3u8
        """.trimIndent()

        val countryIndex = mapOf(
            "https://stream.example.com/france24/index.m3u8" to ("France" to "🇫🇷"),
            "https://stream.example.com/arte/live.m3u8" to ("France" to "🇫🇷")
        )

        val f24Id = M3uParser.deterministicId("https://stream.example.com/france24/index.m3u8")
        val existingStates = mapOf(f24Id to (true to 123456789L))

        val result = M3uParser.parse(
            inputStream = ByteArrayInputStream(sampleM3u.toByteArray()),
            playlistId = "iptv-org-global",
            countryByStreamUrl = countryIndex,
            existingStates = existingStates
        )

        assertEquals(3, result.size)

        val f24 = result[0]
        assertEquals("France 24 Français", f24.name)
        assertEquals("Actualités", f24.category)
        assertEquals("France", f24.country)
        assertEquals("🇫🇷", f24.countryFlag)
        assertEquals("https://example.com/f24.png", f24.logoUrl)
        assertEquals("CustomAgent/2.0", f24.userAgent)
        assertEquals("https://france24.com/", f24.referrer)
        assertTrue(f24.isFavorite)
        assertEquals(123456789L, f24.lastWatchedAt)
        assertFalse(f24.isNsfw)

        val arte = result[1]
        assertEquals("Arte", arte.name)
        assertEquals("Documentaires", arte.category)
        assertEquals("PipeUA", arte.userAgent)
        assertEquals("https://arte.tv", arte.referrer)
        assertFalse(arte.isNsfw)

        val adult = result[2]
        assertTrue(adult.isNsfw)
    }

    @Test
    fun parseCountryIndex_mapsCountriesToFrenchAndFlags() {
        val countryM3u = """
            #EXTM3U
            #EXTINF:-1 group-title="Belgium",RTBF La Une
            https://rtbf.example.com/laune.m3u8
            #EXTINF:-1 group-title="United States",NASA TV
            https://nasa.example.com/live.m3u8
        """.trimIndent()

        val map = M3uParser.parseCountryIndex(ByteArrayInputStream(countryM3u.toByteArray()))
        assertEquals("Belgique" to "🇧🇪", map["https://rtbf.example.com/laune.m3u8"])
        assertEquals("États-Unis" to "🇺🇸", map["https://nasa.example.com/live.m3u8"])
    }
}
