package com.goog.libhls

import org.junit.Test
import org.junit.Assert.*

class HLSParserTest {

    @Test
    fun parseAttributeList_quotedValues() {
        val line = "#EXT-X-KEY:METHOD=AES-128,URI=\"https://example.com/key.bin\",IV=0x1234"
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("AES-128", attrs["METHOD"])
        assertEquals("https://example.com/key.bin", attrs["URI"])
        assertEquals("0x1234", attrs["IV"])
    }

    @Test
    fun parseAttributeList_unquotedValues() {
        val line = "#EXT-X-STREAM-INF:BANDWIDTH=1280000,RESOLUTION=640x480,CODECS=\"avc1.4d001e\""
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("1280000", attrs["BANDWIDTH"])
        assertEquals("640x480", attrs["RESOLUTION"])
        assertEquals("avc1.4d001e", attrs["CODECS"])
    }

    @Test
    fun parseAttributeList_mixedQuoted() {
        val line = "#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"English\",URI=\"track.m3u8\""
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("AUDIO", attrs["TYPE"])
        assertEquals("audio", attrs["GROUP-ID"])
        assertEquals("English", attrs["NAME"])
        assertEquals("track.m3u8", attrs["URI"])
    }

    @Test
    fun parseAttributeList_emptyValues() {
        val line = "#EXT-X-KEY:METHOD=NONE"
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("NONE", attrs["METHOD"])
        assertNull(attrs["URI"])
    }

    @Test
    fun parseAttributeList_singleQuotedAttribute() {
        val line = "#EXT-X-MAP:URI=\"init.mp4\""
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("init.mp4", attrs["URI"])
    }

    @Test
    fun parseAttributeList_withSpaces() {
        val line = "#EXT-X-STREAM-INF: BANDWIDTH=1280000, CODECS=\"avc1\""
        val attrs = HLSParser.parseAttributeList(line)
        assertEquals("1280000", attrs["BANDWIDTH"])
        assertEquals("avc1", attrs["CODECS"])
    }

    @Test
    fun parseAttributeList_noAttributes() {
        val line = "#EXT-X-ENDLIST"
        val attrs = HLSParser.parseAttributeList(line)
        assertTrue(attrs.isEmpty())
    }
}
