package com.suhareb.su_pad.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import me.msoul.datastore.defaultOf
import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.data.sync.core.BackendProvider
import com.suhareb.su_pad.preferences.LayoutMode
import com.suhareb.su_pad.preferences.NoteDeletionTime
import com.suhareb.su_pad.preferences.PreferenceRepository
import com.suhareb.su_pad.preferences.SortMethod

abstract class AbstractNotesViewModel(
    protected val preferenceRepository: PreferenceRepository,
    protected val backendProvider: BackendProvider,
) : ViewModel() {

    protected abstract val provideNotes: (SortMethod) -> Flow<List<Note>>

    val data = preferenceRepository.getAll()
        .flatMapLatest { prefs ->
            provideNotes(prefs.sortMethod).map { notes ->
                Data(notes, prefs.sortMethod, prefs.layoutMode, prefs.noteDeletionTime.toDays())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Data())

    fun isSyncingEnabled(): Boolean = backendProvider.isSyncing

    data class Data(
        val notes: List<Note> = emptyList(),
        val sortMethod: SortMethod = defaultOf(),
        val layoutMode: LayoutMode = defaultOf(),
        val noteDeletionTimeInDays: Long = defaultOf<NoteDeletionTime>().toDays(),
    )
}
