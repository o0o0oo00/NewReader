package com.zcy.reader.sample.shared

expect fun readTextFile(path: String): String?

expect fun writeTextFile(path: String, text: String)
