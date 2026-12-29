package com.zcy.reader.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal actual suspend fun readTextFile(path: String): String? = withContext(Dispatchers.IO) {
    val file = File(path)
    if (file.isFile) file.readText(Charsets.UTF_8) else null
}

internal actual suspend fun writeTextFile(path: String, text: String) {
    withContext(Dispatchers.IO) {
        val file = File(path)
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + "." + System.nanoTime() + ".tmp")
        try {
            temp.writeText(text, Charsets.UTF_8)
            try {
                Files.move(
                    temp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }
}

internal actual suspend fun deletePath(path: String) {
    withContext(Dispatchers.IO) { File(path).deleteRecursively() }
}
