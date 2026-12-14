package com.suhareb.su_pad.data

import kotlinx.serialization.Serializable

@Serializable
data class WhatsNew(
    val updates: List<WhatsNewItem>
)

@Serializable
data class WhatsNewItem(
    val id: Int,
    val title: String,
    val items: List<String>
)
