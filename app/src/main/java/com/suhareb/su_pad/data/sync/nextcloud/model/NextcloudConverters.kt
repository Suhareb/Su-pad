package com.suhareb.su_pad.data.sync.nextcloud.model

import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.data.sync.nextcloud.NextcloudNote

fun Note.asNextcloudNote(id: Long, category: String): NextcloudNote = NextcloudNote(
    id = id,
    title = title,
    content = toStorableContent(),
    category = category,
    favorite = isPinned,
    modified = modifiedDate
)
