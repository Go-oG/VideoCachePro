package com.goog.libhls

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.net.Uri
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.*

@RunWith(AndroidJUnit4::class)
class HLSInstrumentedTest {

    @Test
    fun useAppContext() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.goog.libhls.test", appContext.packageName)
    }

    @Test
    fun parseAttributeList_quotedUri() {
        val line = "#EXT-X-KEY:METHOD=AES-128,URI=\"https://example.com/key.bin\",IV=0x1234"
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("AES-128", attrs["METHOD"])
        assertEquals("https://example.com/key.bin", attrs["URI"])
        assertEquals("0x1234", attrs["IV"])
    }

    @Test
    fun parseAttributeList_mixed() {
        val line = "#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"English\",URI=\"track.m3u8\""
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("AUDIO", attrs["TYPE"])
        assertEquals("audio", attrs["GROUP-ID"])
        assertEquals("track.m3u8", attrs["URI"])
    }

    @Test
    fun parseAttributeList_noUri() {
        val line = "#EXT-X-KEY:METHOD=NONE"
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("NONE", attrs["METHOD"])
        assertNull(attrs["URI"])
    }

    @Test
    fun playlistType_master() {
        val lines = listOf("#EXTM3U", "#EXT-X-STREAM-INF:BANDWIDTH=1280000", "variant.m3u8")
        val playlist = HLSParser.parse(lines, Uri.parse("http://example.com/master.m3u8"))
        assertEquals(PlaylistType.MASTER, playlist.type)
    }

    @Test
    fun playlistType_vod() {
        val lines = listOf("#EXTM3U", "#EXT-X-TARGETDURATION:10", "#EXTINF:9.0,", "seg0.ts", "#EXT-X-ENDLIST")
        val playlist = HLSParser.parse(lines, Uri.parse("http://example.com/video.m3u8"))
        assertEquals(PlaylistType.VOD, playlist.type)
    }

    @Test
    fun playlistType_live() {
        val lines = listOf("#EXTM3U", "#EXT-X-TARGETDURATION:6", "#EXTINF:5.0,", "seg0.ts")
        val playlist = HLSParser.parse(lines, Uri.parse("http://example.com/live.m3u8"))
        assertEquals(PlaylistType.MEDIA, playlist.type)
        assertEquals(1, playlist.segments.size)
    }

    @Test
    fun extractSegments_complete() {
        val lines = listOf(
            "#EXTM3U",
            "#EXT-X-TARGETDURATION:10",
            "#EXT-X-MEDIA-SEQUENCE:0",
            "#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"",
            "#EXT-X-MAP:URI=\"init.mp4\"",
            "#EXTINF:9.0,",
            "segment0.ts",
            "#EXTINF:10.0,",
            "segment1.ts",
            "#EXT-X-ENDLIST"
        )
        val playlist = HLSParser.parse(lines, Uri.parse("http://example.com/video.m3u8"))
        assertEquals(PlaylistType.VOD, playlist.type)
        assertEquals(10, playlist.targetDuration)
        assertEquals(0L, playlist.mediaSequence)
        assertEquals(2, playlist.segments.size)

        val seg0 = playlist.segments[0]
        assertEquals("segment0.ts", seg0.uri)
        assertEquals(9.0f, seg0.duration)
        assertEquals("AES-128", seg0.key?.method)
        assertEquals("key.bin", seg0.key?.uri)
        assertEquals("init.mp4", seg0.map?.uri)
    }

    @Test
    fun hlsConvert_basicSegments() {
        val uri = Uri.parse("http://example.com/video.m3u8")
        val converter = HLSConvert(uri)
        val lines = listOf("#EXTM3U", "#EXT-X-TARGETDURATION:10", "#EXTINF:9.0,", "segment0.ts")
        val result = converter.convert(8080, lines)
        assertTrue(result.contains("127.0.0.1:8080"))
        assertTrue(result.contains("pxyAuthority"))
    }

    @Test
    fun hlsConvert_keyUri() {
        val uri = Uri.parse("http://example.com/video.m3u8")
        val converter = HLSConvert(uri)
        val lines = listOf(
            "#EXTM3U",
            "#EXT-X-KEY:METHOD=AES-128,URI=\"https://keys.example.com/key.bin\"",
            "#EXTINF:9.0,",
            "segment0.ts"
        )
        val result = converter.convert(8080, lines)
        assertTrue(result.contains("127.0.0.1:8080"))
        assertTrue(!result.contains("keys.example.com") || result.contains("pxyAuthority"))
    }

    @Test
    fun hlsConvert_mapUri() {
        val uri = Uri.parse("http://example.com/fmp4.m3u8")
        val converter = HLSConvert(uri)
        val lines = listOf(
            "#EXTM3U",
            "#EXT-X-MAP:URI=\"init.mp4\"",
            "#EXTINF:4.0,",
            "segment.m4s"
        )
        val result = converter.convert(8080, lines)
        assertTrue(result.contains("127.0.0.1:8080"))
    }
}
