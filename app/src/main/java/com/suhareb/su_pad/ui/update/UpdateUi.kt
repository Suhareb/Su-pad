package com.suhareb.su_pad.ui.update

import android.content.Intent
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.suhareb.su_pad.BuildConfig
import com.suhareb.su_pad.R
import com.suhareb.su_pad.components.update.UpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Checks GitHub for a newer release and, if there is one, asks the user whether to download and install it.
 * With [manual] set, the user also gets feedback when there is nothing new or the check failed.
 */
fun AppCompatActivity.checkForUpdates(updateManager: UpdateManager, manual: Boolean) {
    lifecycleScope.launch {
        updateManager.lastCheckTime = System.currentTimeMillis()
        when (val result = updateManager.checkForUpdate()) {
            is UpdateManager.CheckResult.Available -> {
                if (!manual && updateManager.skippedVersion == result.info.tag) return@launch
                showUpdateDialog(updateManager, result.info)
            }

            UpdateManager.CheckResult.UpToDate -> {
                if (manual) Toast.makeText(this@checkForUpdates, R.string.update_up_to_date, Toast.LENGTH_LONG).show()
            }

            is UpdateManager.CheckResult.Failed -> {
                if (manual) {
                    val reason = result.error.message ?: result.error.javaClass.simpleName
                    Toast.makeText(
                        this@checkForUpdates,
                        getString(R.string.update_check_failed, reason),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }
}

private fun AppCompatActivity.showUpdateDialog(updateManager: UpdateManager, info: UpdateManager.UpdateInfo) {
    if (isFinishing || isDestroyed) return

    val message = buildString {
        append(getString(R.string.update_version_line, BuildConfig.VERSION_NAME, info.versionName))
        if (info.notes.isNotBlank()) {
            append("\n\n")
            append(info.notes.take(1500))
        }
    }

    val builder = MaterialAlertDialogBuilder(this)
        .setTitle(getString(R.string.update_available_title, info.versionName))
        .setMessage(message)
        .setNegativeButton(R.string.update_later, null)
        .setNeutralButton(R.string.update_skip) { _, _ -> updateManager.skippedVersion = info.tag }

    if (info.apkUrl != null) {
        builder.setPositiveButton(R.string.update_download_install) { _, _ -> downloadAndInstall(updateManager, info) }
    } else {
        builder.setPositiveButton(R.string.update_open_release) { _, _ ->
            startActivity(Intent(Intent.ACTION_VIEW, info.pageUrl.toUri()))
        }
    }
    builder.show()
}

private fun AppCompatActivity.downloadAndInstall(updateManager: UpdateManager, info: UpdateManager.UpdateInfo) {
    if (updateManager.needsInstallPermission()) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.update_permission_title)
            .setMessage(R.string.update_permission_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.update_open_settings) { _, _ -> updateManager.openInstallPermissionSettings() }
            .show()
        return
    }

    val padding = (24 * resources.displayMetrics.density).toInt()
    val label = TextView(this).apply { text = getString(R.string.update_downloading_progress, 0) }
    val bar = LinearProgressIndicator(this).apply {
        isIndeterminate = true
        max = 100
    }
    val container = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(padding, padding / 2, padding, 0)
        addView(label, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        addView(bar, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    var job: Job? = null
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(R.string.update_downloading)
        .setView(container)
        .setCancelable(false)
        .setNegativeButton(R.string.action_cancel) { _, _ -> job?.cancel() }
        .show()

    job = lifecycleScope.launch {
        try {
            var lastPercent = -1
            val apk = updateManager.download(info) { read, total ->
                if (total <= 0) return@download
                val percent = (read * 100 / total).toInt().coerceIn(0, 100)
                if (percent != lastPercent) {
                    lastPercent = percent
                    bar.post {
                        bar.isIndeterminate = false
                        bar.progress = percent
                        label.text = getString(R.string.update_downloading_progress, percent)
                    }
                }
            }
            dialog.dismiss()
            updateManager.install(apk)
        } catch (e: CancellationException) {
            dialog.dismiss()
            throw e
        } catch (t: Throwable) {
            dialog.dismiss()
            Toast.makeText(
                this@downloadAndInstall,
                getString(R.string.update_download_failed, t.message ?: t.javaClass.simpleName),
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
