package com.zcy.newreader.data

import java.io.Serializable

data class BookChapter(val cid: String, val title: String, val content: String) : Serializable
data class BookBean(val id: String, val title: String, val content: String) : Serializable