package com.zcy.reader.sample.shared

import java.io.File

actual fun readTextFile(path: String): String? =
    runCatching { File(path).takeIf { it.exists() }?.readText() }.getOrNull()

actual fun writeTextFile(path: String, text: String) {
    val file = File(path)
    file.parentFile?.mkdirs()
    file.writeText(text)
}
