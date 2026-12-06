package app.campusdesk.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.campusdesk.AppGraph
import app.campusdesk.data.CourseColors
import app.campusdesk.data.CourseDto
import app.campusdesk.data.CourseRequest
import app.campusdesk.ui.ColorSwatch
import app.campusdesk.ui.ConfirmDialog
import app.campusdesk.ui.DeskFab
import app.campusdesk.ui.DeskScaffold
import app.campusdesk.ui.LoadState
import app.campusdesk.ui.LoadingPane
import app.campusdesk.ui.MessagePane
import app.campusdesk.ui.PrimaryButton
import app.campusdesk.ui.Routes
import app.campusdesk.ui.theme.parseHex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@Composable
fun CoursesScreen(onTab: (String) -> Unit, onOpen: (String) -> Unit) {
    val vm = viewModel { CoursesViewModel() }
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CourseDto?>(null) }
    var creating by remember { mutableStateOf(false) }
    DeskScaffold(
        title = "Courses",
        currentTab = Routes.COURSES,
        onTab = onTab,
        actions = { IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") } },
        floating = { DeskFab({ creating = true }, "Add a course") },
    ) { padding ->
        when (val current = state) {
            LoadState.Loading -> LoadingPane(padding)
            is LoadState.Failed -> MessagePane(padding, "Courses did not load", current.message, "Try again", vm::refresh)
            is LoadState.Ready -> {
                if (current.value.isEmpty()) {
                    MessagePane(padding, "No courses yet", "Add the ones on your timetable.", "Add a course") { creating = true }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = padding.calculateTopPadding() + 16.dp,
                            bottom = padding.calculateBottomPadding() + 88.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(current.value, key = { it.id }) { course ->
                            CourseCard(course, onClick = { onOpen(course.id) })
                        }
                    }
                }
            }
        }
    }
    if (creating || editing != null) {
        CourseDialog(
            initial = editing,
            onDismiss = { creating = false; editing = null },
            onSaved = { creating = false; editing = null; vm.refresh() },
        )
    }
}

@Composable
fun CourseCard(course: CourseDto, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row {
            Surface(
                modifier = Modifier.width(8.dp).height(92.dp),
                color = parseHex(course.color),
            ) {}
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(course.code, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(course.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${course.instructor} · ${course.creditHours} credit hours",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun CourseDialog(initial: CourseDto?, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var instructor by remember { mutableStateOf(initial?.instructor ?: "") }
    var hours by remember { mutableStateOf((initial?.creditHours ?: 3).toString()) }
    var color by remember { mutableStateOf(initial?.color ?: CourseColors.first()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(if (initial == null) "New course" else "Edit course", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(code, { code = it }, label = { Text("Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(instructor, { instructor = it }, label = { Text("Instructor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(hours, { hours = it.filter { ch -> ch.isDigit() }.take(1) }, label = { Text("Credit hours") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CourseColors.forEach { hex ->
                        ColorSwatch(hex, selected = hex.equals(color, ignoreCase = true), onClick = { color = hex })
                    }
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                PrimaryButton(if (busy) "Saving…" else "Save", enabled = !busy) {
                    busy = true
                    scope.launch {
                        try {
                            AppGraph.repo.saveCourse(
                                initial?.id,
                                CourseRequest(code, title, instructor, hours.toIntOrNull() ?: 0, color),
                            )
                            onSaved()
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message
                            busy = false
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
            }
        }
    }
}

data class CourseDesk(
    val course: CourseDto,
    val tasks: List<app.campusdesk.data.AssignmentDto>,
    val notes: List<app.campusdesk.data.NoteDto>,
    val grades: List<app.campusdesk.data.GradeDto>,
)

@Composable
fun CourseDetailScreen(
    courseId: String,
    onTab: (String) -> Unit,
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit,
    onAddTask: (String) -> Unit,
    onOpenNote: (String) -> Unit,
    onAddNote: (String) -> Unit,
) {
    val vm = viewModel(key = courseId) { CourseDetailViewModel(courseId) }
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var gradeEditing by remember { mutableStateOf<app.campusdesk.data.GradeDto?>(null) }
    var addingGrade by remember { mutableStateOf(false) }
    DeskScaffold(
        title = (state as? LoadState.Ready)?.value?.course?.code ?: "Course",
        currentTab = Routes.COURSES,
        onTab = onTab,
        onBack = onBack,
        actions = {
            IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, contentDescription = "Edit course") }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete course") }
        },
    ) { padding ->
        when (val current = state) {
            LoadState.Loading -> LoadingPane(padding)
            is LoadState.Failed -> MessagePane(padding, "Course did not load", current.message, "Try again", vm::refresh)
            is LoadState.Ready -> CourseDeskBody(
                padding = padding,
                desk = current.value,
                onOpenTask = onOpenTask,
                onAddTask = { onAddTask(courseId) },
                onOpenNote = onOpenNote,
                onAddNote = { onAddNote(courseId) },
                onOpenGrade = { gradeEditing = it },
                onAddGrade = { addingGrade = true },
            )
        }
    }
    val ready = (state as? LoadState.Ready)?.value
    if (editing && ready != null) {
        CourseDialog(initial = ready.course, onDismiss = { editing = false }, onSaved = { editing = false; vm.refresh() })
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Remove this course?",
            body = "Its assignments, notes, and marks go with it.",
            confirm = "Remove",
            onConfirm = {
                confirmDelete = false
                vm.delete(onBack)
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if ((addingGrade || gradeEditing != null) && ready != null) {
        GradeDialog(
            courses = listOf(ready.course),
            initial = gradeEditing,
            lockedCourseId = courseId,
            onDismiss = { addingGrade = false; gradeEditing = null },
            onSaved = { addingGrade = false; gradeEditing = null; vm.refresh() },
        )
    }
}

@Composable
private fun CourseDeskBody(
    padding: PaddingValues,
    desk: CourseDesk,
    onOpenTask: (String) -> Unit,
    onAddTask: () -> Unit,
    onOpenNote: (String) -> Unit,
    onAddNote: () -> Unit,
    onOpenGrade: (app.campusdesk.data.GradeDto) -> Unit,
    onAddGrade: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 16.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(desk.course.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                "${desk.course.instructor} · ${desk.course.creditHours} credit hours",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { SectionHeader("Tasks", "Add", onAddTask) }
        if (desk.tasks.isEmpty()) {
            item { Text("No deadlines for this course.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(desk.tasks, key = { it.id }) { task ->
                TaskRow(task, onClick = { onOpenTask(task.id) }, onCycle = null)
            }
        }
        item { SectionHeader("Notes", "Add", onAddNote) }
        if (desk.notes.isEmpty()) {
            item { Text("No notes filed here.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(desk.notes, key = { it.id }) { note ->
                NoteRow(note, onClick = { onOpenNote(note.id) })
            }
        }
        item { SectionHeader("Marks", "Add", onAddGrade) }
        if (desk.grades.isEmpty()) {
            item { Text("No marks yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(desk.grades, key = { it.id }) { grade ->
                GradeRow(grade, onClick = { onOpenGrade(grade) })
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = onAction) { Text(action) }
    }
}

private class CoursesViewModel : ViewModel() {
    val state = MutableStateFlow<LoadState<List<CourseDto>>>(LoadState.Loading)
    init { refresh() }
    fun refresh() {
        viewModelScope.launch {
            if (state.value !is LoadState.Ready) state.value = LoadState.Loading
            state.value = try {
                LoadState.Ready(AppGraph.repo.courses())
            } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                LoadState.Failed(e.message ?: "Could not load courses")
            }
        }
    }
}

private class CourseDetailViewModel(private val courseId: String) : ViewModel() {
    val state = MutableStateFlow<LoadState<CourseDesk>>(LoadState.Loading)
    init { refresh() }
    fun refresh() {
        viewModelScope.launch {
            if (state.value !is LoadState.Ready) state.value = LoadState.Loading
            state.value = try {
                val repo = AppGraph.repo
                LoadState.Ready(
                    CourseDesk(
                        course = repo.course(courseId),
                        tasks = repo.assignments().filter { it.courseId == courseId },
                        notes = repo.notes().filter { it.courseId == courseId },
                        grades = repo.grades().filter { it.courseId == courseId },
                    ),
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                LoadState.Failed(e.message ?: "Could not load this course")
            }
        }
    }
    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                AppGraph.repo.deleteCourse(courseId)
                onDone()
            } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                state.value = LoadState.Failed(e.message ?: "Could not delete the course")
            }
        }
    }
}
