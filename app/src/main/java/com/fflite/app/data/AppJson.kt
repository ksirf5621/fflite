package com.fflite.app.data

import kotlinx.serialization.json.Json

object AppJson {
    val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        isLenient = true
    }
}
