package com.suhareb.su_pad.ui.deleted

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.suhareb.su_pad.components.MediaStorageManager
import com.suhareb.su_pad.data.repo.NoteRepository
import com.suhareb.su_pad.data.sync.core.BackendProvider
import com.suhareb.su_pad.preferences.PreferenceRepository
import com.suhareb.su_pad.ui.common.AbstractNotesViewModel

class DeletedViewModel(
    private val notesRepository: NoteRepository,
    private val mediaStorageManager: MediaStorageManager,
    preferenceRepository: PreferenceRepository,
    backendProvider: BackendProvider,
) : AbstractNotesViewModel(preferenceRepository, backendProvider) {

    override val provideNotes = notesRepository::getDeleted

    fun permanentlyDeleteNotesInBin() {
        viewModelScope.launch(Dispatchers.IO) {
            notesRepository.permanentlyDeleteNotesInBin()
            mediaStorageManager.cleanUpStorage()
        }
    }
}
