package com.fflite.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.fflite.app.domain.OutputFormat

enum class TaskStatus(val label: String) {
    QUEUED("等待中"),
    RUNNING("处理中"),
    COMPLETED("已完成"),
    FAILED("失败"),
    CANCELED("已取消"),
    INTERRUPTED("已中断");

    val isActive: Boolean get() = this == QUEUED || this == RUNNING
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val groupId: String? = null,
    val inputUri: String,
    val inputName: String,
    val sourceDurationMs: Long,
    val sourceSizeBytes: Long? = null,
    val outputName: String,
    val outputFormat: OutputFormat,
    val presetId: String,
    val presetName: String,
    val specJson: String,
    val commandArgsJson: String,
    val status: TaskStatus = TaskStatus.QUEUED,
    val progress: Float = 0f,
    val speed: Double? = null,
    val fps: Float? = null,
    val currentFrame: Int? = null,
    val outputBytes: Long? = null,
    val outputPath: String? = null,
    val outputUri: String? = null,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val logText: String = ""
)
