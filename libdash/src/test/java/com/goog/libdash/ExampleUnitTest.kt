package com.goog.libdash

import android.net.Uri
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExampleUnitTest {

    @Test
    fun `convert MPD with Representation BaseURL to proxy URLs`() {
        val mpd = """
            <?xml version="1.0" encoding="utf-8"?>
            <MPD xmlns="urn:mpeg:dash:schema:mpd:2011" minBufferTime="PT5S" type="static">
                <Period id="1" duration="PT0H9M54.00S">
                    <AdaptationSet segmentAlignment="true">
                        <Representation id="1" mimeType="video/mp4" bandwidth="1200000">
                            <BaseURL>video_init.mp4</BaseURL>
                            <SegmentBase indexRangeExact="true" indexRange="885-4480"/>
                        </Representation>
                    </AdaptationSet>
                </Period>
            </MPD>
        """.trimIndent()

        val result = DashParser.convert(8080, Uri.parse("http://example.com/path/manifest.mpd"), mpd)

        assertTrue("Should contain XML declaration", result.startsWith("<?xml"))
        assertTrue("Should contain proxy BaseURL", result.contains("http://127.0.0.1:8080/"))
        assertTrue("Should convert representation BaseURL",
            result.contains("pxyAuthority=example.com"))
        assertTrue("Should contain pxyScheme", result.contains("pxyScheme=http"))
    }

    @Test
    fun `convert MPD with SegmentTemplate to proxy URLs`() {
        val mpd = """
            <?xml version="1.0" encoding="utf-8"?>
            <MPD xmlns="urn:mpeg:dash:schema:mpd:2011" minBufferTime="PT5S" type="static">
                <Period id="1" duration="PT0H9M54.00S">
                    <AdaptationSet>
                        <SegmentTemplate initialization="init.mp4" media="segment-${'$'}Number${'$'}.m4s"/>
                        <Representation id="1" mimeType="video/mp4" bandwidth="1200000">
                            <BaseURL>http://cdn.example.com/video/</BaseURL>
                        </Representation>
                    </AdaptationSet>
                </Period>
            </MPD>
        """.trimIndent()

        val result = DashParser.convert(8080, Uri.parse("http://example.com/manifest.mpd"), mpd)

        assertTrue("Should convert SegmentTemplate initialization URL",
            result.contains("pxyAuthority=cdn.example.com"))
        assertTrue("Should convert SegmentTemplate media URL",
            result.contains("pxyScheme=http"))
    }

    @Test
    fun `convert MPD with relative BaseURL resolution`() {
        val mpd = """
            <?xml version="1.0" encoding="utf-8"?>
            <MPD xmlns="urn:mpeg:dash:schema:mpd:2011">
                <BaseURL>videos/</BaseURL>
                <Period>
                    <AdaptationSet>
                        <BaseURL>dash/</BaseURL>
                        <Representation id="1" bandwidth="1200000">
                            <BaseURL>stream.m4v</BaseURL>
                            <SegmentBase indexRange="0-1000"/>
                        </Representation>
                    </AdaptationSet>
                </Period>
            </MPD>
        """.trimIndent()

        val result = DashParser.convert(8080, Uri.parse("http://cdn.example.com/content/manifest.mpd"), mpd)

        assertTrue("Should resolve relative paths to absolute proxy URL",
            result.contains("http://127.0.0.1:8080/"))
        assertTrue("Should include correct authority",
            result.contains("pxyAuthority=cdn.example.com"))
    }

    @Test
    fun `blank content returns empty string`() {
        val result = DashParser.convert(8080, Uri.parse("http://example.com/test.mpd"), "")
        assertEquals("", result)
    }

    @Test
    fun `null-like blank content returns empty string`() {
        val result = DashParser.convert(8080, Uri.parse("http://example.com/test.mpd"), "   ")
        assertEquals("", result)
    }
}
