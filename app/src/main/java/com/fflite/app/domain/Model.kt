package com.fflite.app.domain

import kotlinx.serialization.Serializable

enum class OutputKind { VIDEO, AUDIO, GIF }

@Serializable
enum class OutputFormat(
    val ext: String,
    val mime: String,
    val label: String,
    val kind: OutputKind
) {
    MP4("mp4", "video/mp4", "MP4", OutputKind.VIDEO),
    MKV("mkv", "video/x-matroska", "MKV", OutputKind.VIDEO),
    WEBM("webm", "video/webm", "WebM", OutputKind.VIDEO),
    MP3("mp3", "audio/mpeg", "MP3", OutputKind.AUDIO),
    M4A("m4a", "audio/mp4", "M4A", OutputKind.AUDIO),
    FLAC("flac", "audio/flac", "FLAC", OutputKind.AUDIO),
    GIF("gif", "image/gif", "GIF", OutputKind.GIF)
}

@Serializable
enum class VideoCodecKind(val label: String) {
    H264("H.264"),
    HEVC("H.265"),
    VP9("VP9"),
    COPY("不重编码"),
    NONE("无视频"),
    GIF("GIF 动图")
}

@Serializable
enum class AudioCodecKind(val label: String) {
    AAC("AAC"),
    MP3("MP3"),
    OPUS("Opus"),
    FLAC("FLAC"),
    COPY("保留源"),
    NONE("无音频")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色")
}

@Serializable
data class EncodeSpec(
    val format: OutputFormat = OutputFormat.MP4,
    val videoCodec: VideoCodecKind = VideoCodecKind.H264,
    val audioCodec: AudioCodecKind = AudioCodecKind.AAC,
    val quality: Int = 65,
    val resolution: Int? = 1080,
    val frameRate: Int? = null,
    val audioBitrateKbps: Int = 128,
    val trimStartMs: Long? = null,
    val trimEndMs: Long? = null,
    val gifFps: Int = 15,
    val gifWidth: Int = 720,
    val hardwareAccel: Boolean = true,
    val extraArgs: List<String> = emptyList()
) {
    fun effectiveDurationMs(sourceDurationMs: Long): Long {
        val start = trimStartMs ?: 0L
        val end = trimEndMs ?: sourceDurationMs
        return (end - start).coerceAtLeast(0L)
    }

    fun seconds(durationMs: Long): String = String.format(java.util.Locale.US, "%.3f", durationMs / 1000.0)
}

@Serializable
data class MediaItem(
    val uri: String,
    val name: String,
    val mime: String?,
    val durationMs: Long,
    val sizeBytes: Long?,
    val width: Int?,
    val height: Int?
)
