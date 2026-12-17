package com.suhareb.su_pad.ui.reminders

import android.app.DatePickerDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.DatePicker
import android.widget.TimePicker
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import com.suhareb.su_pad.R
import com.suhareb.su_pad.data.model.Recurrence
import com.suhareb.su_pad.data.model.Reminder
import com.suhareb.su_pad.databinding.DialogEditReminderBinding
import com.suhareb.su_pad.ui.common.BaseDialog
import com.suhareb.su_pad.ui.common.setButton
import com.suhareb.su_pad.ui.utils.collect
import com.suhareb.su_pad.ui.utils.requestFocusAndKeyboard
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class EditReminderDialog : BaseDialog<DialogEditReminderBinding>() {
    private val model: EditReminderViewModel by activityViewModel()

    private lateinit var reminder: Reminder
    private var noteId: Long? = null

    private var recurrence: Int = Recurrence.NONE

    private fun recurrenceLabel(value: Int): String = getString(
        when (value) {
            Recurrence.DAILY -> R.string.repeat_daily
            Recurrence.WEEKLY -> R.string.repeat_weekly
            Recurrence.MONTHLY -> R.string.repeat_monthly
            Recurrence.YEARLY -> R.string.repeat_yearly
            else -> R.string.repeat_none
        }
    )

    private fun updateRepeatButton() {
        binding.buttonSetRepeat.text = getString(R.string.reminder_repeat_label, recurrenceLabel(recurrence))
    }

    private var dateFormatter: DateTimeFormatter? = null
    private var timeFormatter: DateTimeFormatter? = null

    private val pushNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                dismiss()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        noteId = arguments?.getLong(NOTE_ID)?.takeIf { it > 0L }
        reminder = arguments?.getParcelable(REMINDER) ?: return
    }

    override fun createBinding(inflater: LayoutInflater) = DialogEditReminderBinding.inflate(layoutInflater)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        when {
            this::reminder.isInitialized -> {
                // Edit an existing reminder
                model.date = ZonedDateTime.ofInstant(Instant.ofEpochSecond(reminder.date), ZoneId.systemDefault())
                dialog.setTitle(getString(R.string.reminder))
                binding.editTextReminderName.setText(reminder.name)
                binding.editTextReminderName.requestFocusAndKeyboard()

                dialog.setButton(AlertDialog.BUTTON_NEUTRAL, getString(R.string.action_delete)) { _, _ ->
                    model.deleteReminder(reminder)
                    dismiss()
                }
                setupListeners(dialog, binding, reminder)
            }

            else -> {
                val noteId = noteId ?: return
                // Create a new reminder
                dialog.setTitle(getString(R.string.action_new_reminder))
                binding.editTextReminderName.requestFocusAndKeyboard()
                setupListeners(dialog, binding, Reminder("", noteId, model.date.toEpochSecond()))
            }
        }

        model.dateTimeFormats.collect(this) { (df, tf) ->
            dateFormatter = DateTimeFormatter.ofPattern(getString(df.patternResource))
            binding.buttonSetDate.text = model.date.format(dateFormatter)

            timeFormatter = DateTimeFormatter.ofPattern(getString(tf.patternResource))
            binding.buttonSetTime.text = model.date.format(timeFormatter)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notificationManager = context?.getSystemService(NotificationManager::class.java)
            if (notificationManager?.areNotificationsEnabled() != true) {
                pushNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupListeners(
        dialog: AlertDialog,
        binding: DialogEditReminderBinding,
        reminder: Reminder,
    ) {
        recurrence = reminder.recurrence
        updateRepeatButton()
        binding.buttonSetRepeat.setOnClickListener {
            val options = listOf(
                Recurrence.NONE, Recurrence.DAILY, Recurrence.WEEKLY, Recurrence.MONTHLY, Recurrence.YEARLY
            )
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.reminder_repeat)
                .setSingleChoiceItems(
                    options.map { recurrenceLabel(it) }.toTypedArray(),
                    options.indexOf(recurrence).coerceAtLeast(0)
                ) { d, which ->
                    recurrence = options[which]
                    updateRepeatButton()
                    d.dismiss()
                }
                .show()
        }

        binding.buttonSetDate.setOnClickListener {
            val callback = { datePicker: DatePicker, i: Int, i1: Int, i2: Int ->
                model.setDate(year = i, month = i1 + 1, dayOfMonth = i2)
                binding.buttonSetDate.text = model.date.format(dateFormatter)
            }
            DatePickerDialog(
                requireContext(),
                callback,
                model.date.year,
                model.date.monthValue - 1,
                model.date.dayOfMonth
            ).show()
        }

        binding.buttonSetTime.setOnClickListener {
            val callback = { timePicker: TimePicker, i: Int, i1: Int ->
                model.setDate(hour = i, minute = i1)
                binding.buttonSetTime.text = model.date.format(timeFormatter)
            }
            TimePickerDialog(requireContext(), callback, model.date.hour, model.date.minute, true).show()
        }

        dialog.setButton(AlertDialog.BUTTON_POSITIVE, getString(R.string.action_save), this) {
            if (model.date.isBefore(ZonedDateTime.now())) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.indicator_cannot_set_past_reminder),
                    Toast.LENGTH_SHORT
                ).show()
                return@setButton
            }
            val newReminder = reminder.copy(
                name = binding.editTextReminderName.text.toString(),
                date = model.date.toEpochSecond(),
                recurrence = recurrence,
            )
            when (newReminder.id) {
                0L -> model.insertReminder(newReminder)
                else -> model.updateReminder(newReminder)
            }
            dismiss()
        }
    }

    companion object {
        private const val REMINDER = "REMINDER"
        private const val NOTE_ID = "NOTE_ID"

        fun build(noteId: Long, reminder: Reminder?): EditReminderDialog {
            return EditReminderDialog().apply {
                arguments = bundleOf(
                    REMINDER to reminder,
                    NOTE_ID to noteId,
                )
            }
        }
    }
}
