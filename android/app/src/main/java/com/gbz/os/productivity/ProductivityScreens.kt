package com.gbz.os.productivity

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gbz.os.AppContainer
import com.gbz.os.core.database.FocusSessionEntity
import com.gbz.os.core.database.NoteEntity
import com.gbz.os.core.database.ReminderEntity
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.platform.NotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

// ---------------------------------------------------------------- Notes

class NotesViewModel(private val c: AppContainer) : ViewModel() {
    val query = MutableStateFlow("")
    private val all = c.notes.notes.catch { emit(emptyList()) }
    val notes: StateFlow<List<NoteEntity>?> = combine(all, query) { list, q ->
        val s = q.trim().lowercase()
        (if (s.isEmpty()) list else list.filter { it.title.lowercase().contains(s) || it.body.lowercase().contains(s) }) as List<NoteEntity>?
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(id: Long, title: String, body: String, pinned: Boolean) {
        viewModelScope.launch {
            if (title.isBlank() && body.isBlank()) return@launch
            runCatching { c.notes.save(id, title, body, pinned) }.onFailure { c.messages.tryEmit("The note couldn't be saved.") }
        }
    }
    fun togglePin(n: NoteEntity) { viewModelScope.launch { runCatching { c.notes.setPinned(n, !n.pinned) } } }
    fun delete(id: Long) { viewModelScope.launch { runCatching { c.notes.delete(id) } } }
}

@Composable
fun NotesScreen(onBack: () -> Unit) {
    val p = LocalGbz.current
    val vm = gbzViewModel { NotesViewModel(it) }
    val notes by vm.notes.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<NoteEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<NoteEntity?>(null) }

    GbzScreen("Notes", onBack, actions = { IconButton(onClick = { creating = true }) { Icon(Icons.Rounded.Add, "New note", tint = p.textPrimary) } }) {
        Column(Modifier.fillMaxSize()) {
            GbzTextField(query, { vm.query.value = it }, "Search notes", Modifier.padding(horizontal = GbzSpacing.lg), leadingIcon = Icons.Rounded.Search)
            val list = notes
            when {
                list == null -> LoadingState()
                list.isEmpty() -> EmptyState(Icons.Rounded.StickyNote2, if (query.isBlank()) "No notes yet" else "No matching notes", "Notes are stored only on this device.", actionText = if (query.isBlank()) "Write a note" else null, onAction = { creating = true })
                else -> LazyColumn(contentPadding = PaddingValues(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
                    items(list, key = { it.id }) { n ->
                        GlassPanel(Modifier.fillMaxWidth(), onClick = { editing = n }, onClickLabel = "Edit note") {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (n.pinned) Icon(Icons.Rounded.PushPin, "Pinned", tint = p.highlight, modifier = Modifier.size(GbzIconSize.sm))
                                    Text(n.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, modifier = Modifier.weight(1f).padding(start = 4.dp), maxLines = 1)
                                    IconButton(onClick = { vm.togglePin(n) }) { Icon(if (n.pinned) Icons.Rounded.PushPin else Icons.Rounded.PushPin, if (n.pinned) "Unpin note" else "Pin note", tint = if (n.pinned) p.highlight else p.textSecondary) }
                                    IconButton(onClick = { deleting = n }) { Icon(Icons.Rounded.DeleteOutline, "Delete note", tint = p.textSecondary) }
                                }
                                Text(n.body, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary, maxLines = 3)
                            }
                        }
                    }
                }
            }
        }
    }
    if (creating || editing != null) {
        val n = editing
        var title by remember(n) { mutableStateOf(n?.title ?: "") }
        var body by remember(n) { mutableStateOf(n?.body ?: "") }
        var pinned by remember(n) { mutableStateOf(n?.pinned ?: false) }
        val close = { creating = false; editing = null }
        AlertDialog(
            onDismissRequest = close, containerColor = p.surface,
            title = { Text(if (n == null) "New note" else "Edit note", color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
                    GbzTextField(title, { title = it }, "Title", imeAction = androidx.compose.ui.text.input.ImeAction.Next)
                    GbzTextField(body, { body = it }, "Write something…", singleLine = false, minLines = 4, imeAction = androidx.compose.ui.text.input.ImeAction.Default)
                    ToggleRow("Pin to top", null, pinned, { pinned = it })
                }
            },
            confirmButton = { TextButton(onClick = { vm.save(n?.id ?: 0, title, body, pinned); close() }) { Text("Save", color = p.accent) } },
            dismissButton = { TextButton(onClick = close) { Text("Cancel", color = p.textSecondary) } },
        )
    }
    deleting?.let { n ->
        AlertDialog(
            onDismissRequest = { deleting = null }, containerColor = p.surface,
            title = { Text("Delete this note?", color = p.textPrimary) },
            text = { Text("“${n.title.ifBlank { n.body.take(30) }}” will be permanently deleted from this device.", color = p.textSecondary) },
            confirmButton = { TextButton(onClick = { vm.delete(n.id); deleting = null }) { Text("Delete", color = p.danger) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel", color = p.textSecondary) } },
        )
    }
}

// ---------------------------------------------------------------- Reminders

class RemindersViewModel(private val c: AppContainer) : ViewModel() {
    val reminders: StateFlow<List<ReminderEntity>?> = c.reminders.reminders.catch { emit(emptyList()) }
        .map<List<ReminderEntity>, List<ReminderEntity>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(id: Long, title: String, at: Long, done: Boolean) {
        viewModelScope.launch {
            if (at <= System.currentTimeMillis() && !done) { c.messages.tryEmit("Pick a time in the future."); return@launch }
            val r = if (id == 0L) c.reminders.add(title, at) else c.reminders.update(ReminderEntity(id, title.ifBlank { "Reminder" }, at, done, System.currentTimeMillis()))
            if (!r.scheduled) c.messages.tryEmit("Saved, but Android would not schedule the alert.")
            else if (!r.notificationsAllowed) c.messages.tryEmit("Saved. Notifications are blocked, so there will be no alert until you allow them.")
            else c.messages.tryEmit("Reminder saved")
        }
    }
    fun toggle(r: ReminderEntity) { viewModelScope.launch { runCatching { c.reminders.setDone(r, !r.done) } } }
    fun delete(r: ReminderEntity) { viewModelScope.launch { runCatching { c.reminders.delete(r.id) } } }
}

@Composable
fun RemindersScreen(onBack: () -> Unit) {
    val p = LocalGbz.current
    val context = LocalContext.current
    val vm = gbzViewModel { RemindersViewModel(it) }
    val list by vm.reminders.collectAsStateWithLifecycle()
    val tick = rememberResumeTick()
    val canNotify = remember(tick) { NotificationHelper.canNotify(context) }
    var dialog by remember { mutableStateOf<ReminderEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    GbzScreen("Reminders", onBack, actions = { IconButton(onClick = { creating = true }) { Icon(Icons.Rounded.Add, "New reminder", tint = p.textPrimary) } }) {
        Column(Modifier.fillMaxSize()) {
            if (!canNotify) {
                GlassPanel(Modifier.fillMaxWidth().padding(GbzSpacing.lg), highlight = true) {
                    Column {
                        Text("Notifications are off", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text("Reminders are saved, but GBZ OS can't alert you until notifications are allowed.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Spacer(Modifier.height(GbzSpacing.sm))
                        PrimaryButton("Allow notifications", {
                            if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else com.gbz.os.core.designsystem.openAppNotificationSettings(context)
                        })
                    }
                }
            }
            val items = list
            when {
                items == null -> LoadingState()
                items.isEmpty() -> EmptyState(Icons.Rounded.Alarm, "No reminders", "Create one here, or say “remind me to … in 30 minutes” to GBZ AI.", actionText = "New reminder", onAction = { creating = true })
                else -> LazyColumn(contentPadding = PaddingValues(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
                    items(items, key = { it.id }) { r ->
                        val overdue = !r.done && r.triggerAt < System.currentTimeMillis()
                        GlassPanel(Modifier.fillMaxWidth(), onClick = { dialog = r }, onClickLabel = "Edit reminder") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = r.done, onCheckedChange = { vm.toggle(r) }, colors = CheckboxDefaults.colors(checkedColor = p.accent))
                                Column(Modifier.weight(1f)) {
                                    Text(r.title, style = MaterialTheme.typography.titleMedium, color = if (r.done) p.textSecondary else p.textPrimary, maxLines = 2)
                                    Text(fmt.format(Date(r.triggerAt)) + if (overdue) " • overdue" else "", style = MaterialTheme.typography.bodySmall, color = if (overdue) p.danger else p.textSecondary)
                                }
                                IconButton(onClick = { vm.delete(r) }) { Icon(Icons.Rounded.DeleteOutline, "Delete reminder", tint = p.textSecondary) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (creating || dialog != null) {
        val r = dialog
        var title by remember(r) { mutableStateOf(r?.title ?: "") }
        var at by remember(r) { mutableLongStateOf(r?.triggerAt ?: (System.currentTimeMillis() + 60 * 60_000L)) }
        val close = { creating = false; dialog = null }
        AlertDialog(
            onDismissRequest = close, containerColor = p.surface,
            title = { Text(if (r == null) "New reminder" else "Edit reminder", color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
                    GbzTextField(title, { title = it }, "What should I remind you about?", imeAction = androidx.compose.ui.text.input.ImeAction.Done)
                    GhostButton(fmt.format(Date(at)), {
                        val cal = Calendar.getInstance().apply { timeInMillis = at }
                        DatePickerDialog(context, { _, y, m, d ->
                            TimePickerDialog(context, { _, h, min ->
                                at = Calendar.getInstance().apply { set(y, m, d, h, min, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), android.text.format.DateFormat.is24HourFormat(context)).show()
                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                    }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Schedule)
                }
            },
            confirmButton = { TextButton(onClick = { vm.save(r?.id ?: 0, title, at, r?.done ?: false); close() }) { Text("Save", color = p.accent) } },
            dismissButton = { TextButton(onClick = close) { Text("Cancel", color = p.textSecondary) } },
        )
    }
}

// ---------------------------------------------------------------- Focus

class FocusViewModel(private val c: AppContainer) : ViewModel() {
    val settings = c.settingsState
    val sessions: StateFlow<List<FocusSessionEntity>> = c.focus.sessions.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun start(minutes: Int) { viewModelScope.launch { runCatching { c.focus.start(minutes) }.onFailure { c.messages.tryEmit("Couldn't start the focus session.") } } }
    fun stop() { viewModelScope.launch { runCatching { c.focus.cancel() } } }
    fun complete() { viewModelScope.launch { runCatching { c.focus.completeIfDue() } } }
    fun clearHistory() { viewModelScope.launch { runCatching { c.focus.clearHistory() } } }
    fun openDnd() { c.system.openSettings(com.gbz.os.core.platform.SettingsTarget.SOUND) }
}

@Composable
fun FocusScreen(onBack: () -> Unit) {
    val p = LocalGbz.current
    val vm = gbzViewModel { FocusViewModel(it) }
    val s by vm.settings.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableIntStateOf(s?.focusMinutes ?: 25) }
    val endsAt = s?.focusEndsAt ?: 0L
    val running = endsAt > 0L
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(running, endsAt) {
        while (running) {
            now = System.currentTimeMillis()
            if (now >= endsAt) { vm.complete(); break }
            delay(1000)
        }
    }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    GbzScreen("Focus", onBack) {
        LazyColumn(contentPadding = PaddingValues(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
            item {
                GlassPanel(Modifier.fillMaxWidth(), highlight = running) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        val left = if (running) ((endsAt - now).coerceAtLeast(0) / 1000) else minutes * 60L
                        Text("%02d:%02d".format(left / 60, left % 60), style = MaterialTheme.typography.displayMedium, color = p.textPrimary)
                        Text(if (running) "Focus session in progress" else "Choose a duration", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Spacer(Modifier.height(GbzSpacing.md))
                        if (!running) {
                            Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) { listOf(15, 25, 45, 60).forEach { m -> GbzChip("$m min", minutes == m, { minutes = m }) } }
                            Spacer(Modifier.height(GbzSpacing.md))
                            PrimaryButton("Start focus", { vm.start(minutes) }, icon = Icons.Rounded.PlayArrow)
                        } else PrimaryButton("Stop session", { vm.stop() }, icon = Icons.Rounded.Stop)
                    }
                }
            }
            item {
                Text("This is a GBZ OS timer and session log. Android doesn't let a launcher block other apps. For notification silencing, use Do Not Disturb.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                Spacer(Modifier.height(GbzSpacing.sm))
                GhostButton("Open Do Not Disturb / sound settings", vm::openDnd, Modifier.fillMaxWidth(), icon = Icons.Rounded.DoNotDisturbOn)
            }
            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { SectionHeader("Session history"); if (sessions.isNotEmpty()) TextButton(onClick = vm::clearHistory) { Text("Clear", color = p.accent) } } }
            if (sessions.isEmpty()) item { Text("No sessions yet.", color = p.textSecondary) }
            items(sessions, key = { it.id }) { f ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (f.completed) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, null, tint = if (f.completed) p.success else p.textSecondary)
                    Spacer(Modifier.width(GbzSpacing.md))
                    Column { Text("${f.durationMin} minutes" + if (f.completed) " – completed" else " – not completed", color = p.textPrimary); Text(fmt.format(Date(f.startedAt)), style = MaterialTheme.typography.bodySmall, color = p.textSecondary) }
                }
            }
        }
    }
}
