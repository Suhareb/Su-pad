package com.suhareb.su_pad.ui.archive

import com.suhareb.su_pad.data.repo.NoteRepository
import com.suhareb.su_pad.data.sync.core.BackendProvider
import com.suhareb.su_pad.preferences.PreferenceRepository
import com.suhareb.su_pad.ui.common.AbstractNotesViewModel

class ArchiveViewModel(
    noteRepository: NoteRepository,
    preferenceRepository: PreferenceRepository,
    backendProvider: BackendProvider
) : AbstractNotesViewModel(preferenceRepository, backendProvider) {
    override val provideNotes = noteRepository::getArchived
}
