package com.suhareb.su_pad.ui.utils

import android.app.NotificationManager
import java.time.Instant

fun NotificationManager.generateId(): Int = Instant.now().toEpochMilli().toInt()
