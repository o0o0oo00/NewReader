package com.zcy.reader.platform

/** 读取 UTF-8 文本文件；文件不存在时返回 null。 */
internal expect suspend fun readTextFile(path: String): String?

/** 覆盖写入 UTF-8 文本文件，父目录不存在时自动创建。 */
internal expect suspend fun writeTextFile(path: String, text: String)

/** 递归删除文件或目录；目标不存在时忽略。 */
internal expect suspend fun deletePath(path: String)
