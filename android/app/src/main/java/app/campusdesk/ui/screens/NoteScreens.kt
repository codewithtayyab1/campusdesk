package app.campusdesk.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.campusdesk.AppGraph
import app.campusdesk.data.CourseDto
import app.campusdesk.data.NoteDto
import app.campusdesk.data.NoteRequest
import app.campusdesk.ui.ConfirmDialog
import app.campusdesk.ui.DeskFab
import app.campusdesk.ui.DeskScaffold
import app.campusdesk.ui.LoadState
import app.campusdesk.ui.LoadingPane
import app.campusdesk.ui.MessagePane
import app.campusdesk.ui.PrimaryButton
import app.campusdesk.ui.Routes
import app.campusdesk.ui.theme.LocalDesk
import app.campusdesk.util.TimeFmt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@Composable
fun NotesScreen(onTab: (String) -> Unit, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val vm = viewModel { NotesViewModel() }
    val state by vm.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    DeskScaffold(
        title = "Notes",
        currentTab = Routes.NOTES,
        onTab = onTab,
        actions = { IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") } },
        floating = { DeskFab(onAdd, "Add a note") },
    ) { padding ->
        when (val current = state) {
            LoadState.Loading -> LoadingPane(padding)
            is LoadState.Failed -> MessagePane(padding, "Notes did not load", current.message, "Try again", vm::refresh)
            is LoadState.Ready -> {
                val shown = current.value.filter { note ->
                    val q = query.trim()
                    q.isEmpty() || note.title.contains(q, true) || note.body.contains(q, true)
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
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Search notes") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                    }
                    if (shown.isEmpty()) {
                        item {
                            Text(
                                if (current.value.isEmpty()) "No notes yet. File a lecture, a definition, or a viva question."
                                else "No note matches that search.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(shown, key = { it.id }) { note -> NoteRow(note) { onOpen(note.id) } }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteRow(note: NoteDto, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                note.courseCode ?: "Personal",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(note.title, style = MaterialTheme.typography.titleMedium)
            Text(
                note.body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(TimeFmt.formatUpdated(note.updatedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(courseId: String?, noteId: String?, onBack: () -> Unit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var selectedCourse by rememberSaveable { mutableStateOf(courseId.orEmpty()) }
    var courses by remember { mutableStateOf<List<CourseDto>>(emptyList()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var loaded by rememberSaveable { mutableStateOf(noteId.isNullOrBlank()) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(noteId) {
        try {
            courses = AppGraph.repo.courses()
            if (!noteId.isNullOrBlank() && !loaded) {
                val note = AppGraph.repo.note(noteId)
                title = note.title
                body = note.body
                selectedCourse = note.courseId.orEmpty()
                loaded = true
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
        }
    }

    DeskScaffold(title = if (noteId.isNullOrBlank()) "New note" else "Edit note", currentTab = null, onTab = {}, onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val options = listOf("" to "Personal, no course") + courses.map { it.id to "${it.code} · ${it.title}" }
            ChoiceMenu("Filed under", selectedCourse, options) { selectedCourse = it }
            OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(body, { body = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth(), minLines = 8)
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            PrimaryButton(if (busy) "Saving…" else "Save", enabled = !busy) {
                busy = true
                scope.launch {
                    try {
                        AppGraph.repo.saveNote(
                            noteId?.takeIf { it.isNotBlank() },
                            NoteRequest(selectedCourse.takeIf { it.isNotBlank() }, title, body),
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
            if (!noteId.isNullOrBlank()) {
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete note", color = LocalDesk.current.danger)
                }
            }
        }
    }
    if (confirmDelete && !noteId.isNullOrBlank()) {
        ConfirmDialog(
            title = "Delete this note?",
            body = "It leaves the server.",
            confirm = "Delete",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    try {
                        AppGraph.repo.deleteNote(noteId)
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

private class NotesViewModel : ViewModel() {
    val state = MutableStateFlow<LoadState<List<NoteDto>>>(LoadState.Loading)
    init { refresh() }
    fun refresh() {
        viewModelScope.launch {
            if (state.value !is LoadState.Ready) state.value = LoadState.Loading
            state.value = try {
                LoadState.Ready(AppGraph.repo.notes())
            } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
                LoadState.Failed(e.message ?: "Could not load notes")
            }
        }
    }
}
