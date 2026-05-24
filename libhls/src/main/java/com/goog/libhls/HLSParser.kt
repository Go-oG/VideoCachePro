package com.goog.libhls

import android.net.Uri

object HLSParser {

    /**
     * 解析HLS清单，返回结构化数据
     */
    fun parse(lines: List<String>, playlistUri: Uri): HLSPlaylist {
        if (lines.isEmpty() || !lines.first().startsWith("#EXTM3U")) {
            return HLSPlaylist(playlistUri, PlaylistType.UNKNOWN, emptyList(), null, null, null)
        }

        val type = detectType(lines)
        val targetDuration = extractTargetDuration(lines)
        val mediaSequence = extractMediaSequence(lines)
        val endList = lines.any { it.trim().startsWith("#EXT-X-ENDLIST") }

        return HLSPlaylist(
            uri = playlistUri,
            type = if (endList && type == PlaylistType.MEDIA) PlaylistType.VOD else type,
            segments = extractSegments(lines),
            targetDuration = targetDuration,
            mediaSequence = mediaSequence,
            playlistType = type
        )
    }

    private fun detectType(lines: List<String>): PlaylistType {
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXT-X-STREAM-INF")) {
                return PlaylistType.MASTER
            }
            if (trimmed.startsWith("#EXTINF")) {
                return PlaylistType.MEDIA
            }
        }
        return PlaylistType.UNKNOWN
    }

    private fun extractTargetDuration(lines: List<String>): Int? {
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXT-X-TARGETDURATION")) {
                val parts = trimmed.split(":")
                if (parts.size >= 2) {
                    return parts[1].trim().toIntOrNull()
                }
            }
        }
        return null
    }

    private fun extractMediaSequence(lines: List<String>): Long {
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXT-X-MEDIA-SEQUENCE")) {
                val parts = trimmed.split(":")
                if (parts.size >= 2) {
                    return parts[1].trim().toLongOrNull() ?: 0
                }
            }
        }
        return 0
    }

    private fun extractSegments(lines: List<String>): List<HLSSegment> {
        val segments = mutableListOf<HLSSegment>()
        var currentKey: HLSKeyInfo? = null
        var currentMap: HLSMapInfo? = null
        var currentByteRange: String? = null
        var pendingDuration: Float? = null
        var pendingTitle: String? = null

        for (line in lines) {
            val trimmed = line.trim()

            when {
                trimmed.startsWith("#EXT-X-KEY") -> {
                    currentKey = parseKeyInfo(trimmed)
                }
                trimmed.startsWith("#EXT-X-MAP") -> {
                    currentMap = parseMapInfo(trimmed)
                }
                trimmed.startsWith("#EXT-X-BYTERANGE") -> {
                    currentByteRange = trimmed.substringAfter(":").trim()
                }
                trimmed.startsWith("#EXTINF") -> {
                    val content = trimmed.substringAfter(":").trim()
                    val commaIndex = content.indexOf(",")
                    if (commaIndex >= 0) {
                        pendingDuration = content.substring(0, commaIndex).trim().toFloatOrNull()
                        pendingTitle = content.substring(commaIndex + 1).trim()
                    } else {
                        pendingDuration = content.toFloatOrNull()
                        pendingTitle = null
                    }
                }
                // 非注释行且非标签行 = URI 行
                !trimmed.startsWith("#") && trimmed.isNotBlank() -> {
                    if (pendingDuration != null) {
                        segments.add(
                            HLSSegment(
                                uri = trimmed,
                                duration = pendingDuration,
                                title = pendingTitle,
                                key = currentKey,
                                map = currentMap,
                                byteRange = currentByteRange
                            )
                        )
                        pendingDuration = null
                        pendingTitle = null
                        currentByteRange = null
                    }
                }
                // 其他标签重置 pending 状态
                trimmed.startsWith("#") && !trimmed.startsWith("#EXT-X-BYTERANGE") -> {
                    // BYTERANGE 已经处理，其他标签不改变 pending 状态
                }
            }
        }
        return segments
    }

    private fun parseKeyInfo(line: String): HLSKeyInfo {
        val attrs = parseAttributeList(line)
        val method = attrs["METHOD"] ?: "NONE"
        val uri = attrs["URI"]
        val iv = attrs["IV"]
        val keyFormat = attrs["KEYFORMAT"]
        val keyFormatVersions = attrs["KEYFORMATVERSIONS"]
        return HLSKeyInfo(method, uri, iv, keyFormat, keyFormatVersions)
    }

    private fun parseMapInfo(line: String): HLSMapInfo {
        val attrs = parseAttributeList(line)
        val uri = attrs["URI"] ?: ""
        val byteRange = attrs["BYTERANGE"]
        return HLSMapInfo(uri, byteRange)
    }

    /**
     * 解析HLS属性列表
     * 例如: METHOD=AES-128,URI="https://example.com/key",IV=0x1234
     */
    fun parseAttributeList(line: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val colonIndex = line.indexOf(":")
        if (colonIndex < 0) return result

        val attrStr = line.substring(colonIndex + 1).trim()
        if (attrStr.isEmpty()) return result

        var i = 0
        while (i < attrStr.length) {
            // 跳过空白
            while (i < attrStr.length && attrStr[i].isWhitespace()) i++
            if (i >= attrStr.length) break

            // 读取 key
            val eqIndex = attrStr.indexOf("=", i)
            if (eqIndex < 0) break
            val key = attrStr.substring(i, eqIndex).trim()
            i = eqIndex + 1

            // 读取 value
            if (i < attrStr.length && attrStr[i] == '"') {
                // 带引号的值
                i++ // 跳过开始引号
                val sb = StringBuilder()
                while (i < attrStr.length) {
                    if (attrStr[i] == '"') {
                        i++ // 跳过结束引号
                        break
                    }
                    sb.append(attrStr[i])
                    i++
                }
                result[key] = sb.toString()
            } else {
                // 不带引号的值
                val start = i
                while (i < attrStr.length && attrStr[i] != ',') {
                    i++
                }
                result[key] = attrStr.substring(start, i).trim()
            }

            // 跳过逗号
            while (i < attrStr.length && attrStr[i] == ',') i++
        }
        return result
    }
}

enum class PlaylistType {
    MASTER,
    MEDIA,
    VOD,
    LIVE,
    UNKNOWN
}

data class HLSPlaylist(
    val uri: Uri,
    val type: PlaylistType,
    val segments: List<HLSSegment>,
    val targetDuration: Int?,
    val mediaSequence: Long?,
    val playlistType: PlaylistType?
)

data class HLSSegment(
    val uri: String,
    val duration: Float,
    val title: String?,
    val key: HLSKeyInfo?,
    val map: HLSMapInfo?,
    val byteRange: String?
)

data class HLSKeyInfo(
    val method: String,
    val uri: String?,
    val iv: String?,
    val keyFormat: String?,
    val keyFormatVersions: String?
)

data class HLSMapInfo(
    val uri: String,
    val byteRange: String?
)
