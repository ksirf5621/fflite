package com.fflite.app.domain

fun estimateOutputBytes(item: MediaItem, spec: EncodeSpec): Long? {
    val durationMs = spec.effectiveDurationMs(item.durationMs).coerceAtLeast(1L)
    val seconds = durationMs / 1000.0
    return when (spec.format.kind) {
        OutputKind.GIF -> {
            val pixels = spec.gifWidth.toLong() * (spec.gifWidth.toLong() * 9 / 16)
            (pixels * spec.gifFps * seconds * 0.35).toLong()
        }
        OutputKind.AUDIO -> {
            if (spec.audioCodec == AudioCodecKind.FLAC) {
                val source = item.sizeBytes ?: return null
                (source * 0.55).toLong().coerceAtLeast(1L)
            } else {
                (seconds * spec.audioBitrateKbps * 1000 / 8).toLong()
            }
        }
        OutputKind.VIDEO -> {
            if (spec.videoCodec == VideoCodecKind.COPY) {
                val source = item.sizeBytes ?: return null
                val ratio = durationMs.toDouble() / item.durationMs.coerceAtLeast(1L).toDouble()
                (source * ratio.coerceAtMost(1.0)).toLong()
            } else {
                val videoKbps = estimatedVideoBitrateKbps(spec)
                val audioKbps = when (spec.audioCodec) {
                    AudioCodecKind.NONE, AudioCodecKind.COPY -> 0
                    else -> spec.audioBitrateKbps
                }
                ((videoKbps + audioKbps) * 1000.0 * seconds / 8.0).toLong()
            }
        }
    }
}

fun estimatedVideoBitrateKbps(spec: EncodeSpec): Int {
    val base = when (spec.resolution) {
        null -> 7000
        2160 -> 12000
        1440 -> 7000
        1080 -> 3500
        720 -> 1800
        480 -> 900
        else -> 2500
    }
    val factor = 0.5 + spec.quality.coerceIn(0, 100) / 100.0
    val fpsFactor = if ((spec.frameRate ?: 30) > 30) 1.35 else 1.0
    return (base * factor * fpsFactor).toInt().coerceAtLeast(250)
}
