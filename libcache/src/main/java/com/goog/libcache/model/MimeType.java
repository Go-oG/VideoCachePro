package com.goog.libcache.model;

import androidx.annotation.Nullable;

public final class MimeType {
    public static final String BASE_TYPE_VIDEO = "video";
    public static final String BASE_TYPE_AUDIO = "audio";
    public static final String BASE_TYPE_TEXT = "text";
    public static final String BASE_TYPE_IMAGE = "image";
    public static final String BASE_TYPE_APPLICATION = "application";

    public static final String VIDEO_MP4 = "video/mp4";
    public static final String VIDEO_MATROSKA = "video/x-matroska";
    public static final String VIDEO_WEBM = "video/webm";
    public static final String VIDEO_H263 = "video/3gpp";
    public static final String VIDEO_H264 = "video/avc";
    public static final String VIDEO_H265 = "video/hevc";
    public static final String VIDEO_VP8 = "video/x-vnd.on2.vp8";
    public static final String VIDEO_VP9 = "video/x-vnd.on2.vp9";
    public static final String VIDEO_AV1 = "video/av01";
    public static final String VIDEO_MP2T = "video/mp2t";
    public static final String VIDEO_MP4V = "video/mp4v-es";
    public static final String VIDEO_MPEG = "video/mpeg";
    public static final String VIDEO_PS = "video/mp2p";
    public static final String VIDEO_MPEG2 = "video/mpeg2";
    public static final String VIDEO_VC1 = "video/wvc1";
    public static final String VIDEO_DIVX = "video/divx";
    public static final String VIDEO_FLV = "video/x-flv";
    public static final String VIDEO_DOLBY_VISION = "video/dolby-vision";
    public static final String VIDEO_OGG = "video/ogg";
    public static final String VIDEO_AVI = "video/x-msvideo";
    public static final String VIDEO_MJPEG = "video/mjpeg";
    public static final String VIDEO_MP42 = "video/mp42";
    public static final String VIDEO_MP43 = "video/mp43";
    public static final String VIDEO_RAW = "video/raw";
    public static final String VIDEO_UNKNOWN = "video/x-unknown";
    public static final String AUDIO_MP4 = "audio/mp4";
    public static final String AUDIO_AAC = "audio/mp4a-latm";
    public static final String AUDIO_MATROSKA = "audio/x-matroska";
    public static final String AUDIO_WEBM = "audio/webm";
    public static final String AUDIO_MPEG = "audio/mpeg";
    public static final String AUDIO_MPEG_L1 = "audio/mpeg-L1";
    public static final String AUDIO_MPEG_L2 = "audio/mpeg-L2";
    public static final String AUDIO_MPEGH_MHA1 = "audio/mha1";
    public static final String AUDIO_MPEGH_MHM1 = "audio/mhm1";
    public static final String AUDIO_RAW = "audio/raw";
    public static final String AUDIO_ALAW = "audio/g711-alaw";
    public static final String AUDIO_MLAW = "audio/g711-mlaw";
    public static final String AUDIO_AC3 = "audio/ac3";
    public static final String AUDIO_E_AC3 = "audio/eac3";
    public static final String AUDIO_E_AC3_JOC = "audio/eac3-joc";
    public static final String AUDIO_AC4 = "audio/ac4";
    public static final String AUDIO_TRUEHD = "audio/true-hd";
    public static final String AUDIO_DTS = "audio/vnd.dts";
    public static final String AUDIO_DTS_HD = "audio/vnd.dts.hd";
    public static final String AUDIO_DTS_EXPRESS = "audio/vnd.dts.hd;profile=lbr";
    public static final String AUDIO_DTS_X = "audio/vnd.dts.uhd;profile=p2";
    public static final String AUDIO_VORBIS = "audio/vorbis";
    public static final String AUDIO_OPUS = "audio/opus";
    public static final String AUDIO_AMR = "audio/amr";
    public static final String AUDIO_AMR_NB = "audio/3gpp";
    public static final String AUDIO_AMR_WB = "audio/amr-wb";
    public static final String AUDIO_FLAC = "audio/flac";
    public static final String AUDIO_ALAC = "audio/alac";
    public static final String AUDIO_MSGSM = "audio/gsm";
    public static final String AUDIO_OGG = "audio/ogg";
    public static final String AUDIO_WAV = "audio/wav";
    public static final String AUDIO_MIDI = "audio/midi";
    public static final String AUDIO_EXOPLAYER_MIDI = "audio/x-exoplayer-midi";
    public static final String AUDIO_UNKNOWN = "audio/x-unknown";
    public static final String TEXT_VTT = "text/vtt";
    public static final String TEXT_SSA = "text/x-ssa";
    public static final String TEXT_UNKNOWN = "text/x-unknown";
    public static final String APPLICATION_MP4 = "application/mp4";
    public static final String APPLICATION_WEBM = "application/webm";
    public static final String APPLICATION_MATROSKA = "application/x-matroska";
    public static final String APPLICATION_MPD = "application/dash+xml";
    public static final String APPLICATION_M3U8 = "application/x-mpegURL";
    public static final String APPLICATION_SS = "application/vnd.ms-sstr+xml";
    public static final String APPLICATION_ID3 = "application/id3";
    public static final String APPLICATION_CEA608 = "application/cea-608";
    public static final String APPLICATION_CEA708 = "application/cea-708";
    public static final String APPLICATION_SUBRIP = "application/x-subrip";
    public static final String APPLICATION_TTML = "application/ttml+xml";
    public static final String APPLICATION_TX3G = "application/x-quicktime-tx3g";
    public static final String APPLICATION_MP4VTT = "application/x-mp4-vtt";
    public static final String APPLICATION_MP4CEA608 = "application/x-mp4-cea-608";
    public static final String APPLICATION_RAWCC = "application/x-rawcc";
    public static final String APPLICATION_VOBSUB = "application/vobsub";
    public static final String APPLICATION_PGS = "application/pgs";
    public static final String APPLICATION_SCTE35 = "application/x-scte35";
    public static final String APPLICATION_CAMERA_MOTION = "application/x-camera-motion";
    public static final String APPLICATION_EMSG = "application/x-emsg";
    public static final String APPLICATION_DVBSUBS = "application/dvbsubs";
    public static final String APPLICATION_EXIF = "application/x-exif";
    public static final String APPLICATION_ICY = "application/x-icy";
    public static final String APPLICATION_AIT = "application/vnd.dvb.ait";
    public static final String APPLICATION_RTSP = "application/x-rtsp";
    public static final String APPLICATION_MEDIA3_CUES = "application/x-media3-cues";
    public static final String APPLICATION_EXTERNALLY_LOADED_IMAGE = "application/x-image-uri";
    public static final String IMAGE_JPEG = "image/jpeg";
    public static final String IMAGE_PNG = "image/png";
    public static final String IMAGE_HEIF = "image/heif";
    public static final String IMAGE_BMP = "image/bmp";
    public static final String IMAGE_WEBP = "image/webp";
    public static final String CODEC_E_AC3_JOC = "ec+3";

    public static boolean isAudio(@Nullable String mimeType) {
        return "audio".equals(getTopLevelType(mimeType));
    }

    public static boolean isVideo(@Nullable String mimeType) {
        return "video".equals(getTopLevelType(mimeType));
    }

    public static boolean isText(@Nullable String mimeType) {
        return "text".equals(getTopLevelType(mimeType)) || "application/x-media3-cues".equals(mimeType) || "application/cea-608".equals(mimeType) || "application/cea-708".equals(mimeType) || "application/x-mp4-cea-608".equals(mimeType) || "application/x-subrip".equals(mimeType) || "application/ttml+xml".equals(mimeType) || "application/x-quicktime-tx3g".equals(mimeType) || "application/x-mp4-vtt".equals(mimeType) || "application/x-rawcc".equals(mimeType) || "application/vobsub".equals(mimeType) || "application/pgs".equals(mimeType) || "application/dvbsubs".equals(mimeType);
    }

    public static boolean isImage(@Nullable String mimeType) {
        return "image".equals(getTopLevelType(mimeType)) || "application/x-image-uri".equals(mimeType);
    }

    @Nullable
    private static String getTopLevelType(@Nullable String mimeType) {
        if (mimeType == null) {
            return null;
        } else {
            int indexOfSlash = mimeType.indexOf(47);
            return indexOfSlash == -1 ? null : mimeType.substring(0, indexOfSlash);
        }
    }


}

