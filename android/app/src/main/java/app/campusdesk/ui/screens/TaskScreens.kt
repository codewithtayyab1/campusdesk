package app.campusdesk.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.campusdesk.AppGraph
import app.campusdesk.data.AssignmentDto
import app.campusdesk.data.AssignmentRequest
import app.campusdesk.data.CourseDto
import app.campusdesk.ui.ConfirmDialog
import app.campusdesk.ui.DeskFab
import app.campusdesk.ui.DeskScaffold
import app.campusdesk.ui.LoadState
import app.campusdesk.ui.LoadingPane
import app.campusdesk.ui.MessagePane
import app.campusdesk.ui.PrimaryButton
import app.campusdesk.ui.Routes
import app.campusdesk.ui.prettyPriority
import app.campusdesk.ui.prettyStatus
import app.campusdesk.ui.theme.LocalDesk
import app.campusdesk.util.TimeFmt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun TasksScreen(onTab: (String) -> Unit, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val vm = viewModel { TasksViewModel() }
    val state by vm.state.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("Open") }
    DeskScaffold(
        title = "Tasks",
        currentTab = Routes.TASKS,
        onTab = onTab,
        actions = { IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") } },
        floating = { DeskFab(onAdd, "Add a task") },
    ) { padding ->
        when (val current = state) {
            LoadState.Loading -> LoadingPane(padding)
            is LoadState.Failed -> MessagePane(padding, "Tasks did not load", current.message, "Try again", vm::refresh)
            is LoadState.Ready -> {
                val shown = current.value.filter { task ->
                    when (filter) {
                        "Open" -> task.status != "DONE"
                        "Overdue" -> task.status != "DONE" && TimeFmt.isOverdue(task.dueAt)
                        "Done" -> task.status == "DONE"
                        else -> true
                    }
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = padding.calculateTopPadding() + 12.dp,
                        bottom = padding.calculateBottomPadding() + 88.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Open", "Overdue", "Done", "All").forEach { label ->
                                FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) })
                            }
                        }
                    }
                    if (shown.isEmpty()) {
                        item {
                            Text(
                                "Nothing in this filter.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    } else {
                        items(shown, key = { it.id }) { task ->
                            TaskRow(task, onClick = { onOpen(task.id) }, onCycle = { vm.cycle(task) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskRow(task: AssignmentDto, onClick: () -> Unit, onCycle: (() -> Unit)?) {
    val overdue = task.status != "DONE" && TimeFmt.isOverdue(task.dueAt)
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(task.courseCode, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                task.title,
                style = MaterialTheme.typography.titleMedium,
                textDecoration = if (task.status == "DONE") TextDecoration.LineThrough else null,
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                    buildString {
                        append(TimeFmt.formatDue(task.dueAt))
                        append(" · ")
                        append(prettyPriority(task.priority))
                        if (overdue) append(" · Overdue")
                    },
                    color = if (overdue) LocalDesk.current.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (onCycle != null) {
                    TextButton(onClick = onCycle) { Text(prettyStatus(task.status)) }
                } else {
                    Text(prettyStatus(task.status), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(courseId: String?, taskId: String?, onBack: () -> Unit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableStateOf("MEDIUM") }
    var status by rememberSaveable { mutableStateOf("TODO") }
    var selectedCourse by rememberSaveable { mutableStateOf(courseId.orEmpty()) }
    var dateMillis by rememberSaveable { mutableStateOf(TimeFmt.datePickerMillis(LocalDate.now().plusDays(1))) }
    var hour by rememberSaveable { mutableIntStateOf(17) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var courses by remember { mutableStateOf<List<CourseDto>>(emptyList()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var loaded by rememberSaveable { mutableStateOf(taskId.isNullOrBlank()) }
    var showDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(taskId) {
        try {
            courses = AppGraph.repo.courses()
            if (selectedCourse.isBlank()) selectedCourse = courseId?.takeIf { it.isNotBlank() } ?: courses.firstOrNull()?.id.orEmpty()
            if (!taskId.isNullOrBlank() && !loaded) {
                val task = AppGraph.repo.assignment(taskId)
                title = task.title
                details = task.details
                priority = task.priority
                status = task.status
                selectedCourse = task.courseId
                val zoned = Instant.parse(task.dueAt).atZone(ZoneId.systemDefault())
                dateMillis = TimeFmt.datePickerMillis(zoned.toLocalDate())
                hour = zoned.hour
                minute = zoned.minute
                loaded = true
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
        }
    }

    DeskScaffold(title = if (taskId.isNullOrBlank()) "New task" else "Edit task", currentTab = null, onTab = {}, onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (courses.isEmpty()) {
                Text("Add a course before you assign work.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                ChoiceMenu(
                    label = "Course",
                    value = selectedCourse,
                    options = courses.map { it.id to "${it.code} · ${it.title}" },
                    onSelect = { selectedCourse = it },
                )
            }
            OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(details, { details = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
            TextButton(onClick = { showDate = true }) {
                val label = TimeFmt.formatDue(
                    TimeFmt.toInstant(TimeFmt.dateFromPicker(dateMillis), hour, minute).toString(),
                )
                Text("Due $label")
            }
            ChoiceMenu("Hour", hour.toString(), (0..23).map { it.toString() to "%02d".format(it) }) { hour = it.toInt() }
            val minutes = (listOf(0, 15, 30, 45) + minute).distinct().sorted()
            ChoiceMenu("Minute", minute.toString(), minutes.map { it.toString() to "%02d".format(it) }) { minute = it.toInt() }
            ChoiceMenu("Priority", priority, listOf("LOW", "MEDIUM", "HIGH").map { it to prettyPriority(it) }) { priority = it }
            ChoiceMenu("Status", status, listOf("TODO", "IN_PROGRESS", "DONE").map { it to prettyStatus(it) }) { status = it }
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            PrimaryButton(if (busy) "Saving…" else "Save", enabled = !busy && courses.isNotEmpty()) {
                busy = true
                scope.launch {
                    try {
                        val due = TimeFmt.toInstant(TimeFmt.dateFromPicker(dateMillis), hour, minute).toString()
                        AppGraph.repo.saveAssignment(
                            taskId?.takeIf { it.isNotBlank() },
                            AssignmentRequest(selectedCourse, title, details, due, priority, status),
                        )
                        onDone()
                    } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
                        error = e.message
                        busy = false
                    }
                }
            }
            if (!taskId.isNullOrBlank()) {
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete task", color = LocalDesk.current.danger)
                }
            }
        }
    }
    if (showDate) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { dateMillis = it }
                    showDate = false
                }) { Text("Set date") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = picker) }
    }
    if (confirmDelete && !taskId.isNullOrBlank()) {
        ConfirmDialog(
            title = "Delete this task?",
            body = "It leaves the server. This cannot be undone from the phone.",
            confirm = "Delete",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    try {
                        AppGraph.repo.deleteAssignment(taskId)
                        onDone()
                    } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
                        error = e.message
                    }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoiceMenu(label: String, value: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == value }?.second ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (id, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(id); open = false })
            }
        }
    }
}

private class TasksViewModel : ViewModel() {
    val state = MutableStateFlow<LoadState<List<AssignmentDto>>>(LoadState.Loading)
    init { refresh() }
    fun refresh() {
        viewModelScope.launch {
            if (state.value !is LoadState.Ready) state.value = LoadState.Loading
            state.value = try {
                LoadState.Ready(AppGraph.repo.assignments())
            } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
                LoadState.Failed(e.message ?: "Could not load tasks")
            }
        }
    }
    fun cycle(task: AssignmentDto) {
        val next = when (task.status) {
            "TODO" -> "IN_PROGRESS"
            "IN_PROGRESS" -> "DONE"
            else -> "TODO"
        }
        viewModelScope.launch {
            try {
                AppGraph.repo.updateStatus(task.id, next)
                refresh()
            } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
                state.value = LoadState.Failed(e.message ?: "Could not update the task")
            }
        }
    }
}
