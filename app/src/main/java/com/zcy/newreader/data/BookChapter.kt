package com.zcy.newreader.data

import kotlinx.serialization.Serializable

@Serializable
data class BookChapter(val cid: String, val title: String, val content: String)
