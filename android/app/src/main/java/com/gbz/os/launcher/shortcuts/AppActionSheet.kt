package com.gbz.os.launcher.shortcuts

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.platform.AppInfo
import com.gbz.os.launcher.FolderUi
import com.gbz.os.launcher.LauncherUiState
import com.gbz.os.launcher.LauncherViewModel

@Composable
private fun ActionRow(icon: ImageVector, text: String, danger: Boolean = false, onClick: () -> Unit) {
    val p = LocalGbz.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).bounceClick(onClick, role = Role.Button).padding(horizontal = GbzSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (danger) p.danger else p.highlight, modifier = Modifier.size(GbzIconSize.md))
        Spacer(Modifier.width(GbzSpacing.lg))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (danger) p.danger else p.textPrimary)
    }
}

@Composable
fun NameDialog(title: String, initial: String, confirmText: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val p = LocalGbz.current
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surface,
        title = { Text(title, color = p.textPrimary) },
        text = { GbzTextField(text, { text = it.take(40) }, "Name", imeAction = androidx.compose.ui.text.input.ImeAction.Done, onImeAction = { if (text.isNotBlank()) onConfirm(text) }) },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onConfirm(text) }) { Text(confirmText, color = p.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = p.textSecondary) } },
    )
}

/** Long-press menu for an app. "Remove" actions only touch GBZ shortcuts – uninstalling goes through Android's confirmation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionSheet(app: AppInfo, state: LauncherUiState, vm: LauncherViewModel, onDismiss: () -> Unit) {
    val p = LocalGbz.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFolders by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    val fav = state.isFavorite(app.packageName)
    val dock = state.isInDock(app.packageName)
    val hidden = state.isHidden(app.packageName)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = p.surface, contentColor = p.textPrimary) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = GbzSpacing.lg).padding(bottom = GbzSpacing.xxl).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = GbzSpacing.md)) {
                AppIcon(app, 48.dp)
                Spacer(Modifier.width(GbzSpacing.md))
                Column {
                    Text(app.label, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                }
            }
            if (!showFolders) {
                ActionRow(Icons.Rounded.OpenInNew, "Open") { vm.launch(app); onDismiss() }
                ActionRow(if (fav) Icons.Rounded.StarBorder else Icons.Rounded.Star, if (fav) "Remove from favorites" else "Add to favorites") { vm.toggleFavorite(app); onDismiss() }
                ActionRow(Icons.Rounded.DockOutlined(), if (dock) "Remove from dock" else "Add to dock") { vm.toggleDock(app, !dock); onDismiss() }
                if (fav || dock) {
                    ActionRow(Icons.Rounded.ArrowBack, "Move earlier") { vm.move(app, -1) }
                    ActionRow(Icons.Rounded.ArrowForward, "Move later") { vm.move(app, 1) }
                }
                ActionRow(Icons.Rounded.CreateNewFolder, "Add to folder…") { showFolders = true }
                state.foldersOf(app.packageName).forEach { f ->
                    ActionRow(Icons.Rounded.FolderOff, "Remove from “${f.name}”") { vm.removeFromFolder(f.id, app); onDismiss() }
                }
                ActionRow(if (hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, if (hidden) "Show in GBZ drawer" else "Hide from GBZ drawer") { vm.setHidden(app, !hidden); onDismiss() }
                ActionRow(Icons.Rounded.Info, "App info") { vm.appInfo(app); onDismiss() }
                ActionRow(Icons.Rounded.DeleteOutline, "Uninstall (Android asks to confirm)", danger = true) { vm.uninstall(app); onDismiss() }
            } else {
                Text("Add to folder", style = MaterialTheme.typography.titleSmall, color = p.highlight, modifier = Modifier.padding(vertical = GbzSpacing.sm))
                state.folders.forEach { f: FolderUi ->
                    ActionRow(Icons.Rounded.Folder, f.name) { vm.addToFolder(f.id, app); onDismiss() }
                }
                ActionRow(Icons.Rounded.Add, "New folder…") { newFolder = true }
                ActionRow(Icons.Rounded.ArrowBack, "Back") { showFolders = false }
            }
        }
    }
    if (newFolder) {
        NameDialog("New folder", "", "Create", { newFolder = false }) { name ->
            vm.createFolder(name, app); newFolder = false; onDismiss()
        }
    }
}

private fun Icons.Rounded.DockOutlined(): ImageVector = Icons.Rounded.Dock

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderDialog(folder: FolderUi, vm: LauncherViewModel, onDismiss: () -> Unit) {
    val p = LocalGbz.current
    val settings = LocalSettings.current
    var rename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surface,
        title = { Text(folder.name, color = p.textPrimary) },
        text = {
            if (folder.apps.isEmpty()) {
                Text("This folder is empty. Long-press an app and choose “Add to folder…”.", color = p.textSecondary)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm), verticalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
                    folder.apps.forEach { a ->
                        AppTile(a, (GbzIconSize.app * settings.iconScale), true, onClick = { vm.launch(a); onDismiss() }, onLongClick = { vm.removeFromFolder(folder.id, a) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = p.accent) } },
        dismissButton = {
            Row {
                TextButton(onClick = { rename = true }) { Text("Rename", color = p.textSecondary) }
                TextButton(onClick = { confirmDelete = true }) { Text("Delete folder", color = p.danger) }
            }
        },
    )
    if (rename) NameDialog("Rename folder", folder.name, "Save", { rename = false }) { vm.renameFolder(folder.id, it); rename = false; onDismiss() }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = p.surface,
            title = { Text("Delete “${folder.name}”?", color = p.textPrimary) },
            text = { Text("Only the folder is deleted. The apps stay installed and in your drawer.", color = p.textSecondary) },
            confirmButton = { TextButton(onClick = { vm.deleteFolder(folder.id); confirmDelete = false; onDismiss() }) { Text("Delete", color = p.danger) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = p.textSecondary) } },
        )
    }
}
