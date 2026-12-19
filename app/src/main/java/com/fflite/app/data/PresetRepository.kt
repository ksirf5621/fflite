package com.fflite.app.data

import com.fflite.app.data.db.PresetDao
import com.fflite.app.data.db.PresetEntity
import com.fflite.app.domain.EncodeSpec
import com.fflite.app.domain.Preset
import com.fflite.app.domain.PresetCategory
import com.fflite.app.domain.Presets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class PresetRepository(private val dao: PresetDao) {
    fun observeCustom(): Flow<List<Preset>> = dao.observeAll().map { rows ->
        rows.mapNotNull { row ->
            runCatching {
                Preset(
                    id = row.id,
                    name = row.name,
                    subtitle = row.subtitle,
                    category = runCatching { PresetCategory.valueOf(row.category) }
                        .getOrDefault(PresetCategory.TRANSCODE),
                    spec = AppJson.json.decodeFromString<EncodeSpec>(row.specJson)
                )
            }.getOrNull()
        }
    }

    suspend fun save(name: String, category: PresetCategory, spec: EncodeSpec): Preset {
        val preset = Preset(
            id = "custom_${UUID.randomUUID()}",
            name = name.trim().ifBlank { "我的预设" },
            subtitle = summarize(spec),
            category = category,
            spec = spec
        )
        dao.upsert(
            PresetEntity(
                id = preset.id,
                name = preset.name,
                subtitle = preset.subtitle,
                category = category.name,
                specJson = AppJson.json.encodeToString(EncodeSpec.serializer(), spec)
            )
        )
        return preset
    }

    suspend fun delete(id: String) = dao.deleteById(id)

    private fun summarize(spec: EncodeSpec): String = when (spec.format.kind) {
        com.fflite.app.domain.OutputKind.AUDIO -> "仅音频 · ${spec.audioCodec.label} · ${spec.audioBitrateKbps}k"
        com.fflite.app.domain.OutputKind.GIF -> "GIF · ${spec.gifFps} fps · ${spec.gifWidth}px"
        else -> "${spec.videoCodec.label} · ${spec.resolution?.let { "${it}p" } ?: "原始"} · 画质 ${spec.quality}"
    }

    companion object {
        fun allPresets(custom: List<Preset>): List<Preset> = Presets.builtIn + custom
    }
}
