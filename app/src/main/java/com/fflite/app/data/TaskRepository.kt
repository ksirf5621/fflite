package com.fflite.app.data

import com.fflite.app.data.db.TaskDao
import com.fflite.app.data.db.TaskEntity
import com.fflite.app.data.db.TaskStatus
import com.fflite.app.domain.EncodeSpec
import kotlinx.coroutines.flow.Flow

class TaskRepository(private val dao: TaskDao) {
    fun observeAll(): Flow<List<TaskEntity>> = dao.observeAll()
    fun observeById(id: String): Flow<TaskEntity?> = dao.observeById(id)
    suspend fun getById(id: String): TaskEntity? = dao.getById(id)
    suspend fun upsert(task: TaskEntity) = dao.upsert(task)
    suspend fun update(task: TaskEntity) = dao.update(task)
    suspend fun delete(task: TaskEntity) = dao.delete(task)
    suspend fun nextQueued(): List<TaskEntity> = dao.getByStatus(TaskStatus.QUEUED)
    suspend fun markInterrupted() = dao.markInterrupted(
        running = TaskStatus.RUNNING,
        interrupted = TaskStatus.INTERRUPTED,
        message = "任务被系统中断，可从历史记录中重试",
        finishedAt = System.currentTimeMillis()
    )

    suspend fun appendLog(id: String, line: String) {
        val task = dao.getById(id) ?: return
        val next = (task.logText + line + "\n").takeLast(24_000)
        dao.update(task.copy(logText = next))
    }

    suspend fun updateProgress(
        id: String,
        progress: Float,
        speed: Double?,
        fps: Float?,
        frame: Int?,
        logText: String? = null
    ) {
        val task = dao.getById(id) ?: return
        if (task.status != TaskStatus.RUNNING) return
        dao.update(
            task.copy(
                progress = progress.coerceIn(0f, 1f),
                speed = speed,
                fps = fps,
                currentFrame = frame,
                logText = logText ?: task.logText
            )
        )
    }

    fun specOf(task: TaskEntity): EncodeSpec =
        runCatching { AppJson.json.decodeFromString<EncodeSpec>(task.specJson) }
            .getOrDefault(EncodeSpec())
}
