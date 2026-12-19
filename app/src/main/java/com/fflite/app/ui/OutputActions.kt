package com.fflite.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.fflite.app.data.db.TaskEntity
import java.io.File

object OutputActions {
    fun resolveUri(context: Context, task: TaskEntity): Uri? {
        val stored = task.outputUri
        if (!stored.isNullOrBlank()) return Uri.parse(stored)
        val path = task.outputPath ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    fun share(context: Context, task: TaskEntity): Boolean {
        val uri = resolveUri(context, task) ?: return false
        return runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = task.outputFormat.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "分享 ${task.outputName}"))
            true
        }.getOrDefault(false)
    }

    fun open(context: Context, task: TaskEntity): Boolean {
        val uri = resolveUri(context, task) ?: return false
        return runCatching {
            val view = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, task.outputFormat.mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(view, "打开 ${task.outputName}"))
            true
        }.getOrDefault(false)
    }
}
