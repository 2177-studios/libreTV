package com.example

import com.example.data.model.ChannelEntity
import com.example.data.parser.M3uParser
import com.example.data.parser.XmltvParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class XmltvParserTest {

    @Test
    fun parseXmltvTimestamp_handlesMultipleTimezoneFormats() {
        val utcRef = XmltvParser.parseXmltvTimestamp("20261123183000 Z")
        val utcBare = XmltvParser.parseXmltvTimestamp("20261123183000")
        val cetOffset = XmltvParser.parseXmltvTimestamp("20261123193000 +0100")
        val colonOffset = XmltvParser.parseXmltvTimestamp("20261123193000 +01:00")
        val estOffset = XmltvParser.parseXmltvTimestamp("20261123133000 -0500")
        val noSeconds = XmltvParser.parseXmltvTimestamp("202611231930 +0100")

        assertNotNull(utcRef)
        assertEquals(utcRef, utcBare)
        assertEquals(utcRef, cetOffset)
        assertEquals(utcRef, colonOffset)
        assertEquals(utcRef, estOffset)
        assertEquals(utcRef, noSeconds)
        assertNull(XmltvParser.parseXmltvTimestamp("invalid"))
    }

    @Test
    fun parse_plainXmlAndGzippedXml_extractsProgramsAndAliasesInWindow() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv generator-info-name="LibreTV-Test">
              <channel id="TF1.fr">
                <display-name>TF1</display-name>
                <display-name>TF1 HD</display-name>
              </channel>
              <channel id="France2.fr">
                <display-name>France 2</display-name>
              </channel>
              <programme start="20261123190000 +0100" stop="20261123200000 +0100" channel="TF1.fr">
                <title lang="fr">JT de 19h</title>
                <sub-title>Édition nationale</sub-title>
                <desc lang="fr">Le grand journal d'information.</desc>
                <category lang="fr">Information</category>
                <icon src="https://example.com/jt.png"/>
              </programme>
              <programme start="20261123200000 +0100" stop="20261123213000 +0100" channel="TF1.fr">
                <title lang="fr">Cinéma du Soir</title>
                <category lang="fr">Cinéma</category>
              </programme>
              <programme start="20261123190000 +0100" stop="20261123210000 +0100" channel="France2.fr">
                <title lang="fr">20 Heures</title>
              </programme>
              <programme start="20261120100000 +0100" stop="20261120110000 +0100" channel="TF1.fr">
                <title lang="fr">Programme expiré</title>
              </programme>
            </tv>
        """.trimIndent()

        val nowMs = XmltvParser.parseXmltvTimestamp("20261123193000 +0100")!!

        val plainResult = XmltvParser.parse(
            inputStream = ByteArrayInputStream(sampleXml.toByteArray(Charsets.UTF_8)),
            sourceId = "test-epg",
            nowMs = nowMs
        )

        assertEquals(2, plainResult.totalChannelsDeclared)
        assertEquals(3, plainResult.programs.size)
        assertTrue(plainResult.programs.none { it.title == "Programme expiré" })

        val jt = plainResult.programs.first { it.title == "JT de 19h" }
        assertEquals("Édition nationale", jt.subtitle)
        assertEquals("Information", jt.category)
        assertEquals("https://example.com/jt.png", jt.iconUrl)

        // Verify GZIP auto-detection produces identical parsed results
        val gzBytes = ByteArrayOutputStream().use { baos ->
            GZIPOutputStream(baos).use { gz ->
                gz.write(sampleXml.toByteArray(Charsets.UTF_8))
            }
            baos.toByteArray()
        }
        val gzResult = XmltvParser.parse(
            inputStream = ByteArrayInputStream(gzBytes),
            sourceId = "test-epg",
            nowMs = nowMs
        )
        assertEquals(plainResult.programs.size, gzResult.programs.size)
        assertEquals(plainResult.aliases.size, gzResult.aliases.size)

        // Verify Now/Next matching by baseTvgId (stripping @SD) AND by normalized display-name fallback
        val tf1ById = ChannelEntity(
            id = "ch1",
            name = "TF1 FHD",
            streamUrl = "https://example.com/tf1.m3u8",
            tvgId = "TF1.fr@SD",
            playlistId = "p1"
        )
        val fr2ByNameOnly = ChannelEntity(
            id = "ch2",
            name = "France 2 [HD]",
            streamUrl = "https://example.com/fr2.m3u8",
            tvgId = null,
            playlistId = "p1"
        )

        val nowNext = XmltvParser.buildNowNextMap(
            channels = listOf(tf1ById, fr2ByNameOnly),
            programs = gzResult.programs,
            aliases = gzResult.aliases,
            nowMs = nowMs
        )

        assertEquals("JT de 19h", nowNext["ch1"]?.current?.title)
        assertEquals("Cinéma du Soir", nowNext["ch1"]?.next?.title)
        assertEquals("20 Heures", nowNext["ch2"]?.current?.title)
        assertNull(nowNext["ch2"]?.next)
    }

    @Test
    fun m3uParser_extractsEmbeddedEpgUrls() {
        val m3u = """
            #EXTM3U url-tvg="https://xmltvfr.fr/xmltv/xmltv_fr.xml.gz, https://example.com/backup.xml" x-tvg-url="https://epgshare01.online/epg.xml.gz"
            #EXTINF:-1 tvg-id="TF1.fr",TF1
            https://example.com/tf1.m3u8
        """.trimIndent()

        val urls = M3uParser.extractEpgUrls(ByteArrayInputStream(m3u.toByteArray(Charsets.UTF_8)))
        assertEquals(
            listOf(
                "https://xmltvfr.fr/xmltv/xmltv_fr.xml.gz",
                "https://example.com/backup.xml",
                "https://epgshare01.online/epg.xml.gz"
            ),
            urls
        )
    }
}
