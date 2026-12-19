package com.fflite.app.domain

private val invalidFileNameChars = Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]")

fun buildOutputBaseName(template: String, inputName: String, presetName: String): String {
    val base = inputName.substringBeforeLast('.', inputName).ifBlank { "fflite" }
    val preset = presetName.replace(invalidFileNameChars, "_")
    val raw = template
        .replace("{name}", base)
        .replace("{preset}", preset)
        .ifBlank { base }
    val cleaned = raw.replace(invalidFileNameChars, "_").trim().trimEnd('.')
    return cleaned.take(120).ifBlank { "fflite" }
}

fun buildOutputFileName(
    template: String,
    inputName: String,
    presetName: String,
    extension: String
): String {
    val base = buildOutputBaseName(template, inputName, presetName)
    return if (base.endsWith(".$extension", ignoreCase = true)) base else "$base.$extension"
}

fun uniqueFileName(name: String, extension: String, existing: (String) -> Boolean): String {
    if (!existing(name)) return name
    val base = if (name.endsWith(".$extension", ignoreCase = true)) {
        name.dropLast(extension.length + 1)
    } else {
        name
    }
    for (i in 1..9999) {
        val candidate = "$base ($i).$extension"
        if (!existing(candidate)) return candidate
    }
    return "$base-${System.currentTimeMillis()}.$extension"
}
