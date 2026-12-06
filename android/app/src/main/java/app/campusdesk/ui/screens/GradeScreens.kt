package app.campusdesk.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import app.campusdesk.data.CourseDto
import app.campusdesk.data.GradeDto
import app.campusdesk.data.GradeRequest
import app.campusdesk.data.GradesSummaryDto
import app.campusdesk.ui.ConfirmDialog
import app.campusdesk.ui.DeskFab
import app.campusdesk.ui.DeskScaffold
import app.campusdesk.ui.LoadState
import app.campusdesk.ui.LoadingPane
import app.campusdesk.ui.MessagePane
import app.campusdesk.ui.PrimaryButton
import app.campusdesk.ui.Routes
import app.campusdesk.ui.formatGpa
import app.campusdesk.ui.formatMark
import app.campusdesk.ui.formatPercent
import app.campusdesk.ui.theme.LocalDesk
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

data class GradeDesk(val summary: GradesSummaryDto, val grades: List<GradeDto>, val courses: List<CourseDto>)

@Composable
fun GradesScreen(onTab: (String) -> Unit) {
    val vm = viewModel { GradesViewModel() }
    val state by vm.state.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<GradeDto?>(null) }
    var showScale by remember { mutableStateOf(false) }
    DeskScaffold(
        title = "Grades",
        currentTab = Routes.GRADES,
        onTab = onTab,
        actions = { IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") } },
        floating = { DeskFab({ adding = true }, "Add marks") },
    ) { padding ->
        when (val current = state) {
            LoadState.Loading -> LoadingPane(padding)
            is LoadState.Failed -> MessagePane(padding, "Grades did not load", current.message, "Try again", vm::refresh)
            is LoadState.Ready -> GradeBody(padding, current.value, onOpen = { editing = it }, onToggleScale = { showScale = !showScale }, showScale = showScale)
        }
    }
    val ready = (state as? LoadState.Ready)?.value
    if ((adding || editing != null) && ready != null) {
        GradeDialog(
            courses = ready.courses,
            initial = editing,
            lockedCourseId = null,
            onDismiss = { adding = false; editing = null },
            onSaved = { adding = false; editing = null; vm.refresh() },
        )
    }
}

@Composable
private fun GradeBody(
    padding: PaddingValues,
    desk: GradeDesk,
    onOpen: (GradeDto) -> Unit,
    onToggleScale: () -> Unit,
    showScale: Boolean,
) {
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
        item {
            Text("Semester GPA", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatGpa(desk.summary.gpa), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                "Each course is a weighted average of its marks. The GPA weights those bands by credit hours. Courses with no marks are left out.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onToggleScale) { Text(if (showScale) "Hide the scale" else "Show the scale") }
        }
        if (showScale) {
            items(desk.summary.scale, key = { it.label }) { band ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(band.label)
                    Text(formatGpa(band.points))
                }
            }
        }
        if (desk.summary.courses.isEmpty() && desk.grades.isEmpty()) {
            item { Text("No marks yet. A quiz, a midterm, or a project is enough to start.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(desk.summary.courses, key = { it.courseId }) { course ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${course.code} · ${course.title}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${formatPercent(course.percentage)} · ${formatGpa(course.points)} points · ${course.creditHours} credits · weight ${formatMark(course.weightCovered)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    desk.grades.filter { it.courseId == course.courseId }.forEach { grade ->
                        GradeRow(grade) { onOpen(grade) }
                    }
                }
            }
        }
    }
}

@Composable
fun GradeRow(grade: GradeDto, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(grade.title, style = MaterialTheme.typography.titleMedium)
            Text(
                "${formatMark(grade.score)} / ${formatMark(grade.maxScore)} · weight ${formatMark(grade.weight)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradeDialog(
    courses: List<CourseDto>,
    initial: GradeDto?,
    lockedCourseId: String?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var courseId by remember { mutableStateOf(lockedCourseId ?: initial?.courseId ?: courses.firstOrNull()?.id.orEmpty()) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var score by remember { mutableStateOf(initial?.let { formatMark(it.score) } ?: "") }
    var maxScore by remember { mutableStateOf(initial?.let { formatMark(it.maxScore) } ?: "100") }
    var weight by remember { mutableStateOf(initial?.let { formatMark(it.weight) } ?: "10") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(if (initial == null) "New marks" else "Edit marks", style = MaterialTheme.typography.titleLarge)
                if (courses.isEmpty()) {
                    Text("Add a course first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (lockedCourseId == null) {
                    ChoiceMenu("Course", courseId, courses.map { it.id to "${it.code} · ${it.title}" }) { courseId = it }
                }
                OutlinedTextField(title, { title = it }, label = { Text("Item") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(score, { score = it }, label = { Text("Score") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(maxScore, { maxScore = it }, label = { Text("Out of") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    weight,
                    { weight = it },
                    label = { Text("Weight") },
                    supportingText = { Text("Share of the course, up to 100. A midterm might be 30.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                PrimaryButton(if (busy) "Saving…" else "Save", enabled = !busy && courses.isNotEmpty()) {
                    val parsedScore = parseMark(score)
                    val parsedMax = parseMark(maxScore)
                    val parsedWeight = parseMark(weight)
                    if (parsedScore == null || parsedMax == null || parsedWeight == null) {
                        error = "Use numbers for the marks and the weight"
                        return@PrimaryButton
                    }
                    busy = true
                    scope.launch {
                        try {
                            AppGraph.repo.saveGrade(
                                initial?.id,
                                GradeRequest(courseId, title, parsedScore, parsedMax, parsedWeight),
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
                if (initial != null) {
                    TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete marks", color = LocalDesk.current.danger)
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
            }
        }
    }
    if (confirmDelete && initial != null) {
        ConfirmDialog(
            title = "Delete these marks?",
            body = "The course percentage will be recalculated.",
            confirm = "Delete",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    try {
                        AppGraph.repo.deleteGrade(initial.id)
                        onSaved()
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

private fun parseMark(raw: String): Double? = raw.trim().replace(',', '.').toDoubleOrNull()

private class GradesViewModel : ViewModel() {
    val state = MutableStateFlow<LoadState<GradeDesk>>(LoadState.Loading)
    init { refresh() }
    fun refresh() {
        viewModelScope.launch {
            if (state.value !is LoadState.Ready) state.value = LoadState.Loading
            state.value = try {
                LoadState.Ready(
                    coroutineScope {
                        val summary = async { AppGraph.repo.summary() }
                        val grades = async { AppGraph.repo.grades() }
                        val courses = async { AppGraph.repo.courses() }
                        GradeDesk(summary.await(), grades.await(), courses.await())
                    },
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                LoadState.Failed(e.message ?: "Could not load grades")
            }
        }
    }
}
