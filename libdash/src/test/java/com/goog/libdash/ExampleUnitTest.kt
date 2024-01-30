package com.goog.libdash

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        val s = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<MPD xmlns=\"urn:mpeg:dash:schema:mpd:2011\" minBufferTime=\"PT5S\" type=\"static\" mediaPresentationDuration=\"PT0H9M54.00S\" profiles=\"urn:mpeg:dash:profile:isoff-on-demand:2011,http://dashif.org/guidelines/dash264\">\n" +
                "    <Period id=\"\" duration=\"PT0H9M54.00S\">\n" +
                "        <AdaptationSet segmentAlignment=\"true\" maxWidth=\"1280\" maxHeight=\"720\" maxFrameRate=\"24\" par=\"16:9\" subsegmentStartsWithSAP=\"1\">\n" +
                "            <Representation id=\"1\" mimeType=\"video/mp4\" codecs=\"avc1.4d401f\" width=\"1280\" height=\"720\" frameRate=\"24\" sar=\"1:1\" startWithSAP=\"1\" bandwidth=\"1200000\">\n" +
                "                <BaseURL>BBB_720_1M_video_init.mp4</BaseURL>\n" +
                "                <SegmentBase indexRangeExact=\"true\" indexRange=\"885-4480\" />\n" +
                "            </Representation>\n" +
                "            <Representation id=\"2\" mimeType=\"video/mp4\" codecs=\"avc1.4d401f\" width=\"1280\" height=\"720\" frameRate=\"24\" sar=\"1:1\" startWithSAP=\"1\" bandwidth=\"2200000\">\n" +
                "                <BaseURL>BBB_720_2M_video_init.mp4</BaseURL>\n" +
                "                <SegmentBase indexRangeExact=\"true\" indexRange=\"885-4480\" />\n" +
                "            </Representation>\n" +
                "        </AdaptationSet>\n" +
                "    </Period>\n" +
                "</MPD>"

        val s2 = DashParser.convert(8080, "http://www.baidu.com", s)
        System.out.println("结果:$s2")

    }
}