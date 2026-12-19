package com.fflite.app.domain

enum class PresetCategory(val label: String) {
    COMPRESS("压缩"),
    TRANSCODE("转码"),
    AUDIO("音频"),
    GIF("GIF"),
    TRIM("裁剪")
}

data class Preset(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: PresetCategory,
    val spec: EncodeSpec
)

object Presets {
    val builtIn: List<Preset> = listOf(
        Preset(
            id = "share_1080p",
            name = "社交分享 · 1080p",
            subtitle = "H.264 · 均衡画质 · 兼容性最好",
            category = PresetCategory.COMPRESS,
            spec = EncodeSpec(
                format = OutputFormat.MP4,
                videoCodec = VideoCodecKind.H264,
                audioCodec = AudioCodecKind.AAC,
                quality = 65,
                resolution = 1080,
                audioBitrateKbps = 128
            )
        ),
        Preset(
            id = "small_720p",
            name = "小体积 · 720p",
            subtitle = "H.264 · 30 fps · 更省空间",
            category = PresetCategory.COMPRESS,
            spec = EncodeSpec(
                format = OutputFormat.MP4,
                videoCodec = VideoCodecKind.H264,
                audioCodec = AudioCodecKind.AAC,
                quality = 35,
                resolution = 720,
                frameRate = 30,
                audioBitrateKbps = 96
            )
        ),
        Preset(
            id = "high_quality",
            name = "高画质 · 1080p",
            subtitle = "H.264 · 高码率 · 细节优先",
            category = PresetCategory.COMPRESS,
            spec = EncodeSpec(
                format = OutputFormat.MP4,
                videoCodec = VideoCodecKind.H264,
                audioCodec = AudioCodecKind.AAC,
                quality = 85,
                resolution = 1080,
                audioBitrateKbps = 192
            )
        ),
        Preset(
            id = "remux",
            name = "无损封装 · 仅转容器",
            subtitle = "不重新编码 · 速度最快",
            category = PresetCategory.TRANSCODE,
            spec = EncodeSpec(
                format = OutputFormat.MP4,
                videoCodec = VideoCodecKind.COPY,
                audioCodec = AudioCodecKind.COPY,
                resolution = null,
                frameRate = null
            )
        ),
        Preset(
            id = "webm_vp9",
            name = "WebM · VP9",
            subtitle = "开源编码 · 适合网页",
            category = PresetCategory.TRANSCODE,
            spec = EncodeSpec(
                format = OutputFormat.WEBM,
                videoCodec = VideoCodecKind.VP9,
                audioCodec = AudioCodecKind.OPUS,
                quality = 55,
                resolution = 1080,
                audioBitrateKbps = 128
            )
        ),
        Preset(
            id = "mp3_192",
            name = "播客 · MP3 192k",
            subtitle = "仅保留音频 · 通用格式",
            category = PresetCategory.AUDIO,
            spec = EncodeSpec(
                format = OutputFormat.MP3,
                videoCodec = VideoCodecKind.NONE,
                audioCodec = AudioCodecKind.MP3,
                audioBitrateKbps = 192,
                resolution = null,
                frameRate = null
            )
        ),
        Preset(
            id = "flac",
            name = "无损音频 · FLAC",
            subtitle = "仅保留音频 · 无损压缩",
            category = PresetCategory.AUDIO,
            spec = EncodeSpec(
                format = OutputFormat.FLAC,
                videoCodec = VideoCodecKind.NONE,
                audioCodec = AudioCodecKind.FLAC,
                resolution = null,
                frameRate = null
            )
        ),
        Preset(
            id = "gif_720",
            name = "高清 GIF · 720p",
            subtitle = "15 fps · 循环播放",
            category = PresetCategory.GIF,
            spec = EncodeSpec(
                format = OutputFormat.GIF,
                videoCodec = VideoCodecKind.GIF,
                audioCodec = AudioCodecKind.NONE,
                gifFps = 15,
                gifWidth = 720,
                resolution = null,
                frameRate = null
            )
        ),
        Preset(
            id = "trim_30s",
            name = "裁剪 · 前 30 秒",
            subtitle = "保留前 30 秒 · 其余重编码",
            category = PresetCategory.TRIM,
            spec = EncodeSpec(
                format = OutputFormat.MP4,
                videoCodec = VideoCodecKind.H264,
                audioCodec = AudioCodecKind.AAC,
                quality = 65,
                resolution = 1080,
                trimStartMs = 0,
                trimEndMs = 30_000
            )
        )
    )

    val default: Preset = builtIn.first()

    fun forCategory(category: PresetCategory?): List<Preset> =
        if (category == null) builtIn else builtIn.filter { it.category == category }

    fun byId(id: String): Preset? = builtIn.firstOrNull { it.id == id }
}
