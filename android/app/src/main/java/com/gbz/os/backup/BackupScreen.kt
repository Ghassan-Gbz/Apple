package com.gbz.os.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gbz.os.AppContainer
import com.gbz.os.core.designsystem.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupUi(
    val busy: Boolean = false, val message: String? = null, val isError: Boolean = false,
    val exportText: String? = null, val importText: String? = null, val needsPassword: Boolean = false,
    val preview: BackupPreview? = null, val payload: BackupPayload? = null,
)

class BackupViewModel(private val c: AppContainer) : ViewModel() {
    val state = MutableStateFlow(BackupUi())

    fun prepareExport(notes: Boolean, reminders: Boolean, password: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            state.value = BackupUi(busy = true)
            try {
                val text = c.backup.buildBackup(notes, reminders, password.takeIf { it.isNotEmpty() }?.toCharArray())
                state.value = BackupUi(exportText = text)
                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                onReady("gbz-os-backup-$stamp.json")
            } catch (e: Exception) {
                state.value = BackupUi(message = "The backup couldn't be created.", isError = true)
            }
        }
    }

    fun writeExport(uri: Uri?) {
        val text = state.value.exportText
        if (uri == null || text == null) { state.value = BackupUi(message = "Export cancelled.", isError = false); return }
        viewModelScope.launch {
            state.value = BackupUi(busy = true)
            state.value = try { c.backup.writeTo(uri, text); BackupUi(message = "Backup saved successfully.") }
            catch (e: Exception) { BackupUi(message = "The backup file couldn't be written. Choose another location.", isError = true) }
        }
    }

    fun readImport(uri: Uri?, password: String? = null) {
        if (uri == null) return
        viewModelScope.launch {
            state.value = BackupUi(busy = true)
            try {
                val text = c.backup.readFrom(uri)
                evaluate(text, password)
            } catch (e: Exception) {
                state.value = BackupUi(message = e.message?.takeIf { it.length < 90 } ?: "That file couldn't be read.", isError = true)
            }
        }
    }

    fun unlock(password: String) {
        val text = state.value.importText ?: return
        evaluate(text, password)
    }

    private fun evaluate(text: String, password: String?) {
        when (val r = BackupCodec.decode(text, password?.toCharArray())) {
            is DecodeResult.Ok -> state.value = BackupUi(importText = text, preview = r.preview, payload = r.payload)
            is DecodeResult.NeedsPassword -> state.value = BackupUi(importText = text, needsPassword = true, message = "This backup is encrypted. Enter its password.")
            is DecodeResult.Error -> state.value = BackupUi(importText = if (password != null) text else null, needsPassword = password != null && BackupCodec.isEncrypted(text), message = r.message, isError = true)
        }
    }

    fun confirmRestore() {
        val p = state.value.payload ?: return
        viewModelScope.launch {
            state.value = BackupUi(busy = true)
            state.value = try { BackupUi(message = c.backup.restore(p)) } catch (e: Exception) { BackupUi(message = "The restore failed and nothing was partially applied where possible. Your data is unchanged or intact.", isError = true) }
        }
    }

    fun cancelRestore() { state.value = BackupUi() }
}

@Composable
fun BackupScreen(onBack: () -> Unit) {
    val p = LocalGbz.current
    val vm = gbzViewModel { BackupViewModel(it) }
    val st by vm.state.collectAsStateWithLifecycle()
    var incNotes by rememberSaveable { mutableStateOf(false) }
    var incRem by rememberSaveable { mutableStateOf(false) }
    var pw by rememberSaveable { mutableStateOf("") }
    var unlockPw by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { vm.writeExport(it) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { vm.readImport(it) }

    GbzScreen("Backup & restore", onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
            if (st.busy) LoadingState("Working…")
            st.message?.let { m ->
                GlassPanel(Modifier.fillMaxWidth(), highlight = !st.isError) {
                    Row { Icon(if (st.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle, null, tint = if (st.isError) p.danger else p.success); Spacer(Modifier.width(GbzSpacing.md)); Text(m, color = p.textPrimary) }
                }
            }
            Card3(title = "Create a backup") {
                Text("Saves your layout, favorites, folders, theme, gestures and settings to a JSON file you choose with Android's file picker.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                ToggleRow("Include notes", "Your notes are written into the file", incNotes, { incNotes = it })
                ToggleRow("Include reminders", null, incRem, { incRem = it })
                GbzTextField(pw, { pw = it }, "Optional password (encrypts with AES-256-GCM)", imeAction = ImeAction.Done)
                Text(if (pw.isEmpty()) "Without a password the file is readable JSON – keep it somewhere safe." else "Remember this password. It cannot be recovered.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                Spacer(Modifier.height(GbzSpacing.sm))
                PrimaryButton("Export backup", { vm.prepareExport(incNotes, incRem, pw) { name -> create.launch(name) } }, icon = Icons.Rounded.Upload, enabled = !st.busy)
            }
            Card3(title = "Restore from backup") {
                Text("Pick a GBZ OS backup. You'll see what it contains before anything changes.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Spacer(Modifier.height(GbzSpacing.sm))
                GhostButton("Choose backup file", { open.launch(arrayOf("application/json", "application/octet-stream", "text/*", "*/*")) }, icon = Icons.Rounded.Download)
                if (st.needsPassword) {
                    Spacer(Modifier.height(GbzSpacing.md))
                    GbzTextField(unlockPw, { unlockPw = it }, "Backup password", imeAction = ImeAction.Done, onImeAction = { vm.unlock(unlockPw) })
                    Spacer(Modifier.height(GbzSpacing.sm))
                    PrimaryButton("Unlock", { vm.unlock(unlockPw) })
                }
                st.preview?.let { pv ->
                    Spacer(Modifier.height(GbzSpacing.md))
                    SectionHeader("Preview")
                    InfoRow("Created", if (pv.createdAt > 0) DateFormat.getDateTimeInstance().format(Date(pv.createdAt)) else "Unknown")
                    InfoRow("App version", pv.appVersion.ifBlank { "Unknown" }); InfoRow("Schema", pv.schemaVersion.toString())
                    InfoRow("Settings", pv.settingsCount.toString()); InfoRow("Shortcuts", pv.favorites.toString()); InfoRow("Hidden apps", pv.hidden.toString()); InfoRow("Folders", pv.folders.toString())
                    InfoRow("Notes", pv.notes?.toString() ?: "Not included"); InfoRow("Reminders", pv.reminders?.toString() ?: "Not included")
                    Spacer(Modifier.height(GbzSpacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
                        PrimaryButton("Restore…", { confirm = true }); GhostButton("Cancel", vm::cancelRestore)
                    }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false }, containerColor = p.surface,
            title = { Text("Overwrite current layout?", color = p.textPrimary) },
            text = { Text("Your home layout, shortcuts, folders and these settings will be replaced by the backup. Notes and reminders are merged without duplicates. This can't be undone.", color = p.textSecondary) },
            confirmButton = { TextButton(onClick = { confirm = false; vm.confirmRestore() }) { Text("Restore", color = p.danger) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel", color = p.textSecondary) } },
        )
    }
}
