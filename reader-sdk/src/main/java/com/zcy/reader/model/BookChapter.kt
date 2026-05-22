package com.zcy.reader.model

import java.io.Serializable

data class BookChapter(val cid: String, val title: String, val content: String) : Serializable
data class BookBean(val id: String, val title: String, val content: String) : Serializable
