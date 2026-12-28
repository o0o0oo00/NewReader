package com.zcy.reader.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal actual suspend fun readTextFile(path: String): String? = withContext(Dispatchers.IO) {
    val file = File(path)
    if (file.isFile) file.readText(Charsets.UTF_8) else null
}

internal actual suspend fun writeTextFile(path: String, text: String) = withContext(Dispatchers.IO) {
    val file = File(path)
    file.parentFile?.mkdirs()
    val temp = File(file.parentFile, file.name + ".tmp")
    temp.writeText(text, Charsets.UTF_8)
    if (!temp.renameTo(file)) {
        file.writeText(text, Charsets.UTF_8)
        temp.delete()
    }
    Unit
}
