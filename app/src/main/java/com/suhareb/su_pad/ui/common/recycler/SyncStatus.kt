package com.suhareb.su_pad.ui.common.recycler

import com.suhareb.su_pad.data.model.IdMapping
import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.preferences.CloudService

enum class SyncStatus {
    /** Sync is not configured, so no icon is shown. */
    NONE,
    SYNCED,
    PENDING,
    NOT_UPLOADED,
    LOCAL_ONLY;

    companion object {
        fun of(note: Note, mappings: Map<Long, IdMapping>, service: CloudService): SyncStatus {
            if (service == CloudService.DISABLED) return NONE
            if (note.isLocalOnly) return LOCAL_ONLY
            val mapping = mappings[note.id]
            return when {
                mapping == null || mapping.remoteNoteId == null -> NOT_UPLOADED
                mapping.isBeingUpdated || mapping.isDeletedLocally -> PENDING
                else -> SYNCED
            }
        }
    }
}
