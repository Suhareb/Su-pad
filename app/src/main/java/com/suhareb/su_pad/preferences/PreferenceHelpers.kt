package com.suhareb.su_pad.preferences

interface HasNameResource {
    val nameResource: Int
}

interface HasSupportRequirement {
    fun isSupported() = true
}