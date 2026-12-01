package com.example

import com.example.data.model.ChannelEntity
import com.example.data.parser.M3uParser
import com.example.network.ChannelMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class ChannelMatcherTest {

    @Test
    fun parse_setsIsGeoBlockedFlagWhileCleaningDisplayTitle() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="France2.fr" group-title="General",France 2 [Geo-blocked]
            https://blocked.example.com/fr2.m3u8
            #EXTINF:-1 tvg-id="France2.fr@HD" group-title="General",France 2 (1080p)
            https://open.example.com/fr2.m3u8
        """.trimIndent()

        val channels = M3uParser.parse(
            inputStream = ByteArrayInputStream(m3u.toByteArray()),
            playlistId = "iptv-org-fr"
        )

        assertEquals(2, channels.size)
        assertEquals("France 2", channels[0].name)
        assertTrue(channels[0].isGeoBlocked)
        assertEquals("France 2", channels[1].name)
        assertFalse(channels[1].isGeoBlocked)
    }

    @Test
    fun isEquivalentChannel_matchesMirrorsByBaseTvgIdOrNormalizedNameWithoutConfusion() {
        val primary = ChannelEntity(
            id = "1",
            name = "France 2",
            streamUrl = "https://primary.example.com/fr2.m3u8",
            tvgId = "France2.fr",
            playlistId = "iptv-org-fr",
            isGeoBlocked = true
        )
        val mirrorByTvg = ChannelEntity(
            id = "2",
            name = "France 2 HD",
            streamUrl = "https://mirror.example.com/fr2_hd.m3u8",
            tvgId = "France2.fr@HD",
            playlistId = "iptv-org-fra",
            isGeoBlocked = false
        )
        val mirrorByName = ChannelEntity(
            id = "3",
            name = "France 2 (FHD)",
            streamUrl = "https://mirror2.example.com/fr2.m3u8",
            tvgId = null,
            playlistId = "preset-free-tv",
            isGeoBlocked = false
        )
        val differentChannel = ChannelEntity(
            id = "4",
            name = "France 24",
            streamUrl = "https://other.example.com/fr24.m3u8",
            tvgId = "France24.fr",
            playlistId = "iptv-org-fr",
            isGeoBlocked = false
        )

        assertTrue(ChannelMatcher.isEquivalentChannel(primary, mirrorByTvg))
        assertTrue(ChannelMatcher.isEquivalentChannel(primary, mirrorByName))
        assertFalse(ChannelMatcher.isEquivalentChannel(primary, differentChannel))
        assertFalse(ChannelMatcher.isEquivalentChannel(primary, primary))
    }
}
