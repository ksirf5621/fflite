package com.fflite.app.domain

class CommandBuildException(message: String) : Exception(message)

data class EncoderCapabilities(val names: Set<String>) {
    fun has(name: String): Boolean = name in names

    companion object {
        val FullLgpl = EncoderCapabilities(
            setOf(
                "h264_mediacodec",
                "hevc_mediacodec",
                "libopenh264",
                "libvpx-vp9",
                "aac",
                "libmp3lame",
                "libopus",
                "flac"
            )
        )

        private val encoderLine = Regex("""^\s*[VAS][A-Z.]{5}\s+(\S+)""")

        fun parseEncodersOutput(output: String): EncoderCapabilities {
            val found = output.lineSequence()
                .mapNotNull { encoderLine.find(it)?.groupValues?.get(1) }
                .toSet()
            return if (found.isEmpty()) FullLgpl else EncoderCapabilities(found)
        }
    }
}

fun EncodeSpec.normalized(): EncodeSpec {
    val kind = format.kind
    val base = when (kind) {
        OutputKind.GIF -> copy(
            videoCodec = VideoCodecKind.GIF,
            audioCodec = AudioCodecKind.NONE,
            resolution = null,
            frameRate = null
        )
        OutputKind.AUDIO -> copy(
            videoCodec = VideoCodecKind.NONE,
            audioCodec = when (format) {
                OutputFormat.MP3 -> AudioCodecKind.MP3
                OutputFormat.M4A -> AudioCodecKind.AAC
                OutputFormat.FLAC -> AudioCodecKind.FLAC
                else -> AudioCodecKind.AAC
            },
            resolution = null,
            frameRate = null
        )
        OutputKind.VIDEO -> {
            if (format == OutputFormat.WEBM) {
                copy(videoCodec = VideoCodecKind.VP9, audioCodec = AudioCodecKind.OPUS)
            } else {
                val video = if (videoCodec == VideoCodecKind.NONE || videoCodec == VideoCodecKind.GIF) {
                    VideoCodecKind.H264
                } else {
                    videoCodec
                }
                val audio = when {
                    audioCodec == AudioCodecKind.FLAC && format == OutputFormat.MP4 -> AudioCodecKind.AAC
                    audioCodec == AudioCodecKind.OPUS && format == OutputFormat.MP4 -> AudioCodecKind.AAC
                    else -> audioCodec
                }
                copy(
                    videoCodec = video,
                    audioCodec = audio,
                    resolution = if (video == VideoCodecKind.COPY) null else resolution,
                    frameRate = if (video == VideoCodecKind.COPY) null else frameRate
                )
            }
        }
    }
    val start = trimStartMs ?: 0L
    val end = trimEndMs
    return if (end != null && end <= start) base.copy(trimStartMs = 0L, trimEndMs = 1_000L) else base
}

object CommandBuilder {
    fun buildArgs(
        inputPath: String,
        outputPath: String,
        spec: EncodeSpec,
        capabilities: EncoderCapabilities = EncoderCapabilities.FullLgpl
    ): List<String> {
        val s = spec.normalized()
        val args = mutableListOf("-y")
        val start = s.trimStartMs ?: 0L
        if (start > 0L) {
            args += listOf("-ss", s.seconds(start))
        }
        args += listOf("-i", inputPath)
        if (s.trimEndMs != null) {
            val duration = (s.trimEndMs - start).coerceAtLeast(1L)
            args += listOf("-t", s.seconds(duration))
        }
        args += "-sn"

        when (s.format.kind) {
            OutputKind.GIF -> appendGifArgs(args, s)
            OutputKind.AUDIO -> appendAudioOnlyArgs(args, s)
            OutputKind.VIDEO -> appendVideoArgs(args, s, capabilities)
        }

        args += s.extraArgs.filter { it.isNotBlank() }
        if (s.format == OutputFormat.MP4 || s.format == OutputFormat.M4A) {
            args += listOf("-movflags", "+faststart")
        }
        args += outputPath
        return args
    }

    fun previewArgs(
        spec: EncodeSpec,
        capabilities: EncoderCapabilities = EncoderCapabilities.FullLgpl
    ): List<String> {
        val s = spec.normalized()
        return buildArgs(
            inputPath = "input.mp4",
            outputPath = "output.${s.format.ext}",
            spec = s,
            capabilities = capabilities
        )
    }

    fun display(args: List<String>): String =
        "ffmpeg " + args.joinToString(" ") { quoteForDisplay(it) }

    fun quoteForDisplay(arg: String): String {
        if (arg.isNotEmpty() && arg.all { it.isLetterOrDigit() || it in "_./:=+,@%-" }) return arg
        return "'" + arg.replace("'", "'\\''") + "'"
    }

    private fun appendVideoArgs(args: MutableList<String>, spec: EncodeSpec, capabilities: EncoderCapabilities) {
        args += listOf("-map", "0:v:0?")
        if (spec.videoCodec == VideoCodecKind.COPY) {
            args += listOf("-c:v", "copy")
        } else {
            val encoder = resolveVideoEncoder(spec, capabilities)
                ?: throw CommandBuildException("没有可用的视频编码器")
            args += listOf("-c:v", encoder)
            if (encoder == "libvpx-vp9") {
                val crf = (55 - spec.quality.coerceIn(0, 100) * 0.4).toInt().coerceIn(15, 50)
                args += listOf("-b:v", "0", "-crf", crf.toString(), "-deadline", "good", "-cpu-used", "4")
            } else {
                val kbps = estimatedVideoBitrateKbps(spec)
                args += listOf("-b:v", "${kbps}k")
                if (encoder.contains("mediacodec")) {
                    args += listOf("-maxrate", "${kbps}k", "-bufsize", "${kbps * 2}k")
                }
            }
            args += listOf("-pix_fmt", "yuv420p")
            val filters = mutableListOf<String>()
            spec.resolution?.let { height ->
                filters += "scale='if(gte(iw,ih),-2,min(iw,$height))':'if(gte(iw,ih),min(ih,$height),-2)'"
            }
            spec.frameRate?.let { fps -> filters += "fps=$fps" }
            if (filters.isNotEmpty()) {
                args += listOf("-vf", filters.joinToString(","))
            }
        }

        when (spec.audioCodec) {
            AudioCodecKind.NONE -> args += "-an"
            AudioCodecKind.COPY -> {
                args += listOf("-map", "0:a:0?", "-c:a", "copy")
            }
            AudioCodecKind.AAC -> {
                args += listOf("-map", "0:a:0?", "-c:a", "aac", "-b:a", "${spec.audioBitrateKbps}k")
            }
            AudioCodecKind.MP3 -> {
                args += listOf("-map", "0:a:0?", "-c:a", "libmp3lame", "-b:a", "${spec.audioBitrateKbps}k")
            }
            AudioCodecKind.OPUS -> {
                if (!capabilities.has("libopus")) throw CommandBuildException("当前 FFmpeg 构建不支持 Opus")
                args += listOf("-map", "0:a:0?", "-c:a", "libopus", "-b:a", "${spec.audioBitrateKbps}k")
            }
            AudioCodecKind.FLAC -> {
                if (!capabilities.has("flac")) throw CommandBuildException("当前 FFmpeg 构建不支持 FLAC")
                args += listOf("-map", "0:a:0?", "-c:a", "flac")
            }
        }
    }

    private fun appendAudioOnlyArgs(args: MutableList<String>, spec: EncodeSpec) {
        args += listOf("-vn", "-map", "0:a:0?")
        when (spec.audioCodec) {
            AudioCodecKind.MP3 -> args += listOf("-c:a", "libmp3lame", "-b:a", "${spec.audioBitrateKbps}k")
            AudioCodecKind.AAC -> args += listOf("-c:a", "aac", "-b:a", "${spec.audioBitrateKbps}k")
            AudioCodecKind.FLAC -> args += listOf("-c:a", "flac")
            AudioCodecKind.OPUS -> args += listOf("-c:a", "libopus", "-b:a", "${spec.audioBitrateKbps}k")
            AudioCodecKind.COPY -> args += listOf("-c:a", "copy")
            AudioCodecKind.NONE -> args += "-an"
        }
    }

    private fun appendGifArgs(args: MutableList<String>, spec: EncodeSpec) {
        val filter = "fps=${spec.gifFps.coerceIn(5, 30)}," +
            "scale='min(${spec.gifWidth.coerceIn(120, 1920)},iw)':-2:flags=lanczos," +
            "split[s0][s1];[s0]palettegen=max_colors=256[p];[s1][p]paletteuse=dither=sierra2_4a"
        args += listOf("-an", "-map", "0:v:0?", "-vf", filter, "-loop", "0")
    }

    private fun resolveVideoEncoder(spec: EncodeSpec, capabilities: EncoderCapabilities): String? {
        if (spec.videoCodec == VideoCodecKind.COPY || spec.videoCodec == VideoCodecKind.NONE || spec.videoCodec == VideoCodecKind.GIF) {
            return null
        }
        val hardware = spec.hardwareAccel
        return when (spec.videoCodec) {
            VideoCodecKind.H264 -> when {
                hardware && capabilities.has("h264_mediacodec") -> "h264_mediacodec"
                capabilities.has("libopenh264") -> "libopenh264"
                capabilities.has("libx264") -> "libx264"
                else -> throw CommandBuildException("当前 FFmpeg 构建没有可用的 H.264 编码器")
            }
            VideoCodecKind.HEVC -> when {
                hardware && capabilities.has("hevc_mediacodec") -> "hevc_mediacodec"
                capabilities.has("libx265") -> "libx265"
                capabilities.has("libopenh264") -> "libopenh264"
                capabilities.has("libx264") -> "libx264"
                else -> throw CommandBuildException("当前 FFmpeg 构建没有可用的 H.265 编码器")
            }
            VideoCodecKind.VP9 -> if (capabilities.has("libvpx-vp9")) {
                "libvpx-vp9"
            } else {
                throw CommandBuildException("当前 FFmpeg 构建不支持 VP9")
            }
            else -> null
        }
    }
}
