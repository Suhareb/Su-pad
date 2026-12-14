package com.suhareb.su_pad.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.msoul.datastore.EnumPreference
import com.suhareb.su_pad.components.backup.AutoBackupManager
import com.suhareb.su_pad.preferences.AutoBackupFrequency
import com.suhareb.su_pad.data.repo.NoteRepository
import com.suhareb.su_pad.data.sync.nextcloud.NextcloudConfig
import com.suhareb.su_pad.preferences.CloudService
import com.suhareb.su_pad.preferences.PreferenceRepository
import com.suhareb.su_pad.preferences.SyncMode

class SettingsViewModel(
    private val preferenceRepository: PreferenceRepository,
    private val noteRepository: NoteRepository,
    private val autoBackupManager: AutoBackupManager,
) : ViewModel() {

    val appPreferences = preferenceRepository.getAll()
    val loggedInUsername = NextcloudConfig.fromPreferences(preferenceRepository).map { it?.username }

    fun <T> setPreference(pref: T) where T : Enum<T>, T : EnumPreference {
        when (pref) {
            is CloudService -> {
                if (pref in listOf(CloudService.FILE_STORAGE, CloudService.DISABLED)) {
                    setPreference(SyncMode.ALWAYS)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferenceRepository.set(pref)
        }
    }

    suspend fun <T> setPreferenceSuspending(pref: T) where T : Enum<T>, T : EnumPreference {
        preferenceRepository.set(pref)
    }

    fun setAutoBackupFrequency(frequency: AutoBackupFrequency) {
        viewModelScope.launch(Dispatchers.IO) {
            preferenceRepository.set(frequency)
            // Takes a first backup right away if one is due and a folder is already chosen.
            if (frequency != AutoBackupFrequency.DISABLED) autoBackupManager.runNow(force = false)
        }
    }

    fun setAutoBackupFolder(uri: String) {
        viewModelScope.launch(Dispatchers.IO) {
            // Resetting the last run makes the first backup into the new folder happen immediately.
            preferenceRepository.putEncryptedStrings(
                PreferenceRepository.AUTO_BACKUP_LOCATION to uri,
                PreferenceRepository.AUTO_BACKUP_LAST_RUN to "0",
            )
            autoBackupManager.runNow(force = false)
        }
    }

    fun backupNow() = autoBackupManager.runNow(force = true)

    fun getEncryptedString(key: String): Flow<String> {
        return preferenceRepository.getEncryptedString(key)
    }

    fun setEncryptedString(key: String, value: String) =
        viewModelScope.launch { preferenceRepository.putEncryptedStrings(key to value) }

    fun clearNextcloudCredentials() = viewModelScope.launch {
        preferenceRepository.putEncryptedStrings(
            PreferenceRepository.NEXTCLOUD_INSTANCE_URL to "",
            PreferenceRepository.NEXTCLOUD_PASSWORD to "",
            PreferenceRepository.NEXTCLOUD_USERNAME to "",
        )
        noteRepository.deleteIdMappingsForCloudService(CloudService.NEXTCLOUD)
    }

    /**
     * Removes all IdMappings for file storage if the current cloud service is FILE_STORAGE
     * and the new storage location is different from the previous one.
     *
     * @param newLocation The new storage location URI as a string
     * @param previousLocation The previous storage location URI as a string
     */
    fun removeFileStorageIdMappingsIfNeeded(newLocation: String, previousLocation: String) {
        if (newLocation != previousLocation) {
            viewModelScope.launch(Dispatchers.IO) {
                val currentCloudService = preferenceRepository.getAll().first().cloudService
                if (currentCloudService == CloudService.FILE_STORAGE) {
                    noteRepository.deleteIdMappingsForCloudService(CloudService.FILE_STORAGE)
                }
            }
        }
    }
}
