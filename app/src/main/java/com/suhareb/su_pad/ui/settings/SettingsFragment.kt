package com.suhareb.su_pad.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import com.suhareb.su_pad.components.export.KeepImporter
import com.suhareb.su_pad.components.export.NotesBulkExport
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import com.suhareb.su_pad.BuildConfig
import com.suhareb.su_pad.R
import com.suhareb.su_pad.components.update.UpdateManager
import com.suhareb.su_pad.databinding.FragmentSettingsBinding
import com.suhareb.su_pad.preferences.AppPreferences
import com.suhareb.su_pad.preferences.AutoBackupFrequency
import com.suhareb.su_pad.preferences.PreferenceRepository
import com.suhareb.su_pad.preferences.CloudService
import com.suhareb.su_pad.preferences.DarkThemeMode
import com.suhareb.su_pad.preferences.DateFormat
import com.suhareb.su_pad.preferences.LayoutMode
import com.suhareb.su_pad.preferences.ThemeMode
import com.suhareb.su_pad.preferences.TimeFormat
import com.suhareb.su_pad.ui.MainActivity
import com.suhareb.su_pad.ui.common.BaseFragment
import com.suhareb.su_pad.ui.update.checkForUpdates
import com.suhareb.su_pad.ui.utils.RestoreNotesContract
import com.suhareb.su_pad.ui.utils.StorageLocationContract
import com.suhareb.su_pad.ui.utils.collect
import com.suhareb.su_pad.ui.utils.liftAppBarOnScroll
import com.suhareb.su_pad.ui.utils.navigateSafely
import com.suhareb.su_pad.ui.utils.viewBinding
import java.text.DateFormat as JavaDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Date

class SettingsFragment : BaseFragment(resId = R.layout.fragment_settings) {
    private val binding by viewBinding(FragmentSettingsBinding::bind)
    private val model: SettingsViewModel by viewModel()

    private val updateManager: UpdateManager by inject()

    private var appPreferences = AppPreferences()
    private var autoBackupFolder = ""

    override val hasMenu = false
    override val toolbar: Toolbar
        get() = binding.layoutAppBar.toolbar
    override val toolbarTitle: String
        get() = getString(R.string.nav_settings)

    private val loadBackupLauncher = registerForActivityResult(RestoreNotesContract) { uri ->
        if (uri == null) return@registerForActivityResult
        (activity as MainActivity).restoreNotes(uri)
    }

    private val autoBackupFolderLauncher = registerForActivityResult(StorageLocationContract) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context?.contentResolver?.takePersistableUriPermission(uri, flags)
            model.setAutoBackupFolder(uri.toString())
        } else if (autoBackupFolder.isBlank()) {
            // Automatic backups can't work without a folder, so don't leave them switched on
            model.setAutoBackupFrequency(AutoBackupFrequency.DISABLED)
        }
    }

    private val bulkExport: NotesBulkExport by inject()
    private val keepImporter: KeepImporter by inject()

    private val markdownZipLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch {
            val count = runCatching { bulkExport.exportMarkdownZip(uri) }.getOrDefault(-1)
            val ctx = context ?: return@launch
            if (count < 0) Toast.makeText(ctx, R.string.msg_export_failed, Toast.LENGTH_SHORT).show()
            else Toast.makeText(ctx, getString(R.string.msg_markdown_exported, count), Toast.LENGTH_LONG).show()
        }
    }

    private val fontImportLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val ctx = requireContext()
        val id = com.suhareb.su_pad.ui.utils.NoteFonts.importFont(ctx, uri)
        if (id == null) {
            Toast.makeText(ctx, R.string.msg_font_import_failed, Toast.LENGTH_SHORT).show()
        } else {
            com.suhareb.su_pad.ui.utils.NoteFonts.setGlobalFamily(ctx, id)
            Toast.makeText(ctx, R.string.msg_font_imported, Toast.LENGTH_SHORT).show()
        }
    }

    private val keepImportLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch {
            val count = runCatching { keepImporter.import(uri) }.getOrDefault(-1)
            val ctx = context ?: return@launch
            if (count < 0) Toast.makeText(ctx, R.string.msg_keep_import_failed, Toast.LENGTH_SHORT).show()
            else Toast.makeText(ctx, getString(R.string.msg_keep_imported, count), Toast.LENGTH_LONG).show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.settingNoteFont.setOnClickListener {
            val ctx = requireContext()
            val fonts = com.suhareb.su_pad.ui.utils.NoteFonts
            val labels = fonts.labels(ctx).toTypedArray()
            com.google.android.material.dialog.MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.preferences_note_font)
                .setSingleChoiceItems(labels, fonts.positionOf(ctx, fonts.globalFamily(ctx))) { d, which ->
                    fonts.setGlobalFamily(ctx, fonts.idAt(ctx, which))
                    d.dismiss()
                }
                .setNeutralButton(R.string.font_import) { _, _ -> fontImportLauncher.launch(arrayOf("*/*")) }
                .show()
        }
        binding.settingExportMarkdown.setOnClickListener {
            markdownZipLauncher.launch("su-pad_notes_markdown.zip")
        }
        binding.settingImportKeep.setOnClickListener {
            keepImportLauncher.launch(arrayOf("application/zip", "application/json", "application/octet-stream"))
        }
        setupPreferenceObservers()
        setupAutoBackupListeners()
        setupUpdateListeners()
        setupColorSchemeListener()
        setupThemeModeListener()
        setupDarkThemeModeListener()
        setupLayoutModeListener()
        setupSortMethodListener()
        setupSortTagsMethodListener()
        setupSortNavdrawerMethodListener()
        setupGroupNotesWithoutNotebookListener()
        setupMoveCheckedItemsListener()
        setupOpenMediaInListener()
        setupNoteDeletionTimeListener()
        setupBackupStrategyListener()
        setupShowDateListener()
        setupShowFontSizeListener()
        setupShowFabChangeModeListener()
        setupDefaultEditorModeListener()
        setupDateFormatListener()
        setupTimeFormatListener()
        setupSyncSettingsListener()

        binding.scrollView.liftAppBarOnScroll(
            binding.layoutAppBar.appBar,
            requireContext().resources.getDimension(R.dimen.app_bar_elevation)
        )

        binding.settingRestoreNotes.setOnClickListener { loadBackupLauncher.launch(null) }

        binding.settingBackupNotes.setOnClickListener {
            activityModel.notesToBackup = null
            exportNotesLauncher.launch(null)
        }
    }

    private fun setupPreferenceObservers() {
        model.appPreferences.collect(viewLifecycleOwner) {
            appPreferences = it

            with(appPreferences) {
                val goToSync = when (cloudService) {
                    CloudService.DISABLED -> getString(R.string.preferences_currently_not_syncing)
                    else -> getString(R.string.preferences_currently_syncing_with, getString(cloudService.nameResource))
                }
                binding.settingGoToSyncSettings.subText = goToSync
                binding.settingLayoutMode.setIcon(
                    when (layoutMode) {
                        LayoutMode.GRID -> R.drawable.ic_grid
                        LayoutMode.LIST -> R.drawable.ic_list
                    }
                )
                binding.settingSortMethod.subText = getString(sortMethod.nameResource)
                binding.settingSortTagsMethod.subText = getString(sortTagsMethod.nameResource)
                binding.settingSortNavdrawerMethod.subText = getString(sortNavdrawerNotebooksMethod.nameResource)
                binding.settingBackupStrategy.subText = getString(backupStrategy.nameResource)
                binding.settingAutoBackupFrequency.subText = getString(autoBackupFrequency.nameResource)
                binding.settingAutoUpdateCheck.subText = getString(autoUpdateCheck.nameResource)
                binding.settingCheckUpdateNow.subText = getString(R.string.update_current_version, BuildConfig.VERSION_NAME)
                binding.settingOpenMedia.subText = getString(openMediaIn.nameResource)
                binding.settingNoteDeletion.subText = getString(noteDeletionTime.nameResource)

                binding.settingGroupNotesWithoutNotebook.subText = getString(groupNotesWithoutNotebook.nameResource)
                binding.settingMoveCheckedItems.subText = getString(moveCheckedItems.nameResource)
                binding.settingShowDate.subText = getString(showDate.nameResource)
                binding.settingFontSize.subText = getString(editorFontSize.nameResource)
                binding.settingShowFab.subText = getString(showFabChangeMode.nameResource)
                binding.settingDefaultEditorMode.subText = getString(defaultEditorMode.nameResource)
                with(DateTimeFormatter.ofPattern(getString(dateFormat.patternResource))) {
                    binding.settingDateFormat.subText = format(LocalDate.now())
                }
                with(DateTimeFormatter.ofPattern(getString(timeFormat.patternResource))) {
                    binding.settingTimeFormat.subText = format(LocalTime.now())
                }

                binding.settingThemeMode.subText = getString(themeMode.nameResource)
                binding.settingDarkThemeMode.subText = getString(darkThemeMode.nameResource)
                binding.settingColorScheme.subText = getString(colorScheme.nameResource)
                binding.settingLayoutMode.subText = getString(layoutMode.nameResource)

            }
        }
    }

    private fun setupSyncSettingsListener() = binding.settingGoToSyncSettings.setOnClickListener {
        findNavController().navigateSafely(SettingsFragmentDirections.actionMainSettingsToSync())
    }

    private fun setupColorSchemeListener() = binding.settingColorScheme.setOnClickListener {
        showPreferenceDialog(R.string.preferences_color_scheme, appPreferences.colorScheme) { selected ->
            lifecycleScope.launch {
                model.setPreferenceSuspending(selected)
                activity?.recreate()
            }
        }
    }

    private fun setupThemeModeListener() = binding.settingThemeMode.setOnClickListener {
        showPreferenceDialog(R.string.preferences_theme_mode, appPreferences.themeMode) { selected ->
            lifecycleScope.launch {
                model.setPreferenceSuspending(selected)
                if (selected.mode != AppCompatDelegate.getDefaultNightMode()) {
                    AppCompatDelegate.setDefaultNightMode(selected.mode)

                    if (selected != ThemeMode.LIGHT && appPreferences.darkThemeMode == DarkThemeMode.BLACK) {
                        activity?.recreate()
                    }
                }
            }
        }
    }

    private fun setupDarkThemeModeListener() = binding.settingDarkThemeMode.setOnClickListener {
        showPreferenceDialog(R.string.preferences_dark_theme_mode, appPreferences.darkThemeMode) { selected ->
            lifecycleScope.launch {
                model.setPreferenceSuspending(selected)
                activity?.recreate()
            }
        }
    }

    private fun setupLayoutModeListener() = binding.settingLayoutMode.setOnClickListener {
        showPreferenceDialog(R.string.preferences_layout_mode, appPreferences.layoutMode) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupSortMethodListener() = binding.settingSortMethod.setOnClickListener {
        showPreferenceDialog(R.string.preferences_sort_method, appPreferences.sortMethod) { selected ->
            model.setPreference(selected)
        }
    }

    /* Changes the sorting method of tags list. */
    private fun setupSortTagsMethodListener() = binding.settingSortTagsMethod.setOnClickListener {
        showPreferenceDialog(R.string.preferences_sort_tags_method, appPreferences.sortTagsMethod) { selected ->
            model.setPreference(selected)
        }
    }

    /* Changes the sorting method of notebooks list in the navigation drawer. */
    private fun setupSortNavdrawerMethodListener() = binding.settingSortNavdrawerMethod.setOnClickListener {
        showPreferenceDialog(R.string.preferences_sort_navdrawer_method, appPreferences.sortNavdrawerNotebooksMethod) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupBackupStrategyListener() = binding.settingBackupStrategy.setOnClickListener {
        showPreferenceDialog(R.string.preferences_backup_strategy, appPreferences.backupStrategy) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupGroupNotesWithoutNotebookListener() = binding.settingGroupNotesWithoutNotebook.setOnClickListener {
        showPreferenceDialog(
            R.string.preferences_group_notes_without_notebook,
            appPreferences.groupNotesWithoutNotebook
        ) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupMoveCheckedItemsListener() = binding.settingMoveCheckedItems.setOnClickListener {
        showPreferenceDialog(R.string.preferences_move_checked_items, appPreferences.moveCheckedItems) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupOpenMediaInListener() = binding.settingOpenMedia.setOnClickListener {
        showPreferenceDialog(R.string.preferences_open_media_in, appPreferences.openMediaIn) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupNoteDeletionTimeListener() = binding.settingNoteDeletion.setOnClickListener {
        showPreferenceDialog(R.string.preferences_note_deletion_time, appPreferences.noteDeletionTime) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupShowDateListener() = binding.settingShowDate.setOnClickListener {
        showPreferenceDialog(R.string.preferences_show_date, appPreferences.showDate) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupShowFontSizeListener() = binding.settingFontSize.setOnClickListener {
        showPreferenceDialog(R.string.preferences_font_size, appPreferences.editorFontSize) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupShowFabChangeModeListener() = binding.settingShowFab.setOnClickListener {
        showPreferenceDialog(R.string.preferences_show_fab_change_mode, appPreferences.showFabChangeMode) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupDefaultEditorModeListener() = binding.settingDefaultEditorMode.setOnClickListener {
        showPreferenceDialog(R.string.preferences_default_editor_mode, appPreferences.defaultEditorMode) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupTimeFormatListener() = binding.settingTimeFormat.setOnClickListener {
        val localTime = LocalTime.now()
        val items = TimeFormat.entries
            .map {
                DateTimeFormatter.ofPattern(getString(it.patternResource)).format(localTime)
            }
            .toTypedArray()

        showPreferenceDialog(R.string.preferences_time_format, appPreferences.timeFormat, items = items) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupDateFormatListener() = binding.settingDateFormat.setOnClickListener {
        val localDate = LocalDate.now()
        val items = DateFormat.entries
            .map {
                DateTimeFormatter.ofPattern(getString(it.patternResource)).format(localDate)
            }
            .toTypedArray()

        showPreferenceDialog(R.string.preferences_date_format, appPreferences.dateFormat, items = items) { selected ->
            model.setPreference(selected)
        }
    }

    private fun setupAutoBackupListeners() {
        binding.settingAutoBackupFrequency.setOnClickListener {
            showPreferenceDialog(R.string.preferences_auto_backup, appPreferences.autoBackupFrequency) { selected ->
                model.setAutoBackupFrequency(selected)
                if (selected != AutoBackupFrequency.DISABLED && autoBackupFolder.isBlank()) {
                    autoBackupFolderLauncher.launch(null)
                }
            }
        }

        binding.settingAutoBackupFolder.setOnClickListener {
            autoBackupFolderLauncher.launch(autoBackupFolder.takeIf { it.isNotBlank() }?.toUri())
        }

        binding.settingAutoBackupNow.setOnClickListener {
            if (autoBackupFolder.isBlank()) {
                Toast.makeText(requireContext(), R.string.auto_backup_needs_folder, Toast.LENGTH_SHORT).show()
                autoBackupFolderLauncher.launch(null)
            } else {
                model.backupNow()
                Toast.makeText(requireContext(), R.string.auto_backup_started, Toast.LENGTH_SHORT).show()
            }
        }

        model.getEncryptedString(PreferenceRepository.AUTO_BACKUP_LOCATION).collect(viewLifecycleOwner) { location ->
            autoBackupFolder = location
            val name = if (location.isNotBlank()) {
                runCatching {
                    val uri = location.toUri()
                    DocumentFile.fromTreeUri(requireContext(), uri)?.name ?: uri.lastPathSegment
                }.getOrNull()
            } else null
            binding.settingAutoBackupFolder.subText = name ?: getString(R.string.preferences_auto_backup_folder_not_set)
        }

        model.getEncryptedString(PreferenceRepository.AUTO_BACKUP_LAST_RUN).collect(viewLifecycleOwner) { lastRun ->
            val millis = lastRun.toLongOrNull() ?: 0L
            binding.settingAutoBackupNow.subText = if (millis > 0) {
                val formatted = JavaDateFormat
                    .getDateTimeInstance(JavaDateFormat.MEDIUM, JavaDateFormat.SHORT)
                    .format(Date(millis))
                getString(R.string.preferences_auto_backup_last, formatted)
            } else {
                getString(R.string.preferences_auto_backup_never)
            }
        }
    }

    private fun setupUpdateListeners() {
        binding.settingAutoUpdateCheck.setOnClickListener {
            showPreferenceDialog(R.string.preferences_auto_update_check, appPreferences.autoUpdateCheck) { selected ->
                model.setPreference(selected)
            }
        }

        binding.settingCheckUpdateNow.setOnClickListener {
            (requireActivity() as AppCompatActivity).checkForUpdates(updateManager, manual = true)
        }
    }
}
