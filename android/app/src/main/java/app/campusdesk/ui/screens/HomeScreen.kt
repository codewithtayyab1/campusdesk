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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.campusdesk.AppGraph
import app.campusdesk.data.AssignmentDto
import app.campusdesk.data.DashboardDto
import app.campusdesk.ui.DeskFab
import app.campusdesk.ui.DeskScaffold
import app.campusdesk.ui.LoadState
import app.campusdesk.ui.LoadingPane
import app.campusdesk.ui.MessagePane
import app.campusdesk.ui.Routes
import app.campusdesk.ui.SectionLabel
import app.campusdesk.ui.StatTile
import app.campusdesk.ui.formatGpa
import app.campusdesk.ui.prettyPriority
import app.campusdesk.ui.theme.LocalDesk
import app.campusdesk.util.TimeFmt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun HomeScreen(
    onTab: (String) -> Unit,
    onProfile: () -> Unit,
    onOpenTask: (String) -> Unit,
    onAddTask: () -> Unit,
) {
    val vm = viewModel { HomeViewModel() }
    val state by vm.state.collectAsStateWithLifecycle()
    DeskScaffold(
        title = "CampusDesk",
        currentTab = Routes.HOME,
        onTab = onTab,
        actions = {
            IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
            IconButton(onClick = onProfile) { Icon(Icons.Filled.Person, contentDescription = "Profile") }
        },
        floating = { DeskFab(onAddTask, "Add a task") },
    ) { padding ->
        when (val current = state) {
            LoadState.Loading -> LoadingPane(padding)
            is LoadState.Failed -> MessagePane(padding, "The desk did not load", current.message, "Try again", vm::refresh)
            is LoadState.Ready -> DeskBody(padding, current.value, onOpenTask)
        }
    }
}

@Composable
private fun DeskBody(padding: PaddingValues, desk: DashboardDto, onOpenTask: (String) -> Unit) {
    val tone = LocalDesk.current
    val hour = LocalTime.now().hour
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
            Text(
                "${TimeFmt.greeting(hour)}, ${desk.user.name.substringBefore(' ')}",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                "Semester ${desk.user.semester} · ${desk.user.program}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(desk.courseCount.toString(), "Courses", tone.pine)
                StatTile(desk.openTasks.toString(), "Open", MaterialTheme.colorScheme.primary)
                StatTile(desk.overdue.toString(), "Overdue", tone.danger)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(18.dp)) {
                    Text("Semester GPA", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatGpa(desk.gpa), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                    Text(
                        if (desk.gpa == null) "Add marks and a GPA will appear here."
                        else "Credit-weighted, from the marks entered so far. ${desk.finished} finished.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { SectionLabel("Coming up") }
        if (desk.upcoming.isEmpty()) {
            item {
                Text(
                    "Nothing open. When a deadline shows up, it will sit here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(desk.upcoming, key = { it.id }) { task ->
                UpcomingRow(task, onClick = { onOpenTask(task.id) })
            }
        }
    }
}

@Composable
private fun UpcomingRow(task: AssignmentDto, onClick: () -> Unit) {
    val overdue = task.status != "DONE" && TimeFmt.isOverdue(task.dueAt)
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(task.courseCode, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(task.title, style = MaterialTheme.typography.titleMedium)
            Text(
                buildString {
                    append(TimeFmt.formatDue(task.dueAt))
                    append(" · ")
                    append(prettyPriority(task.priority))
                    if (overdue) append(" · Overdue")
                },
                color = if (overdue) LocalDesk.current.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = if (task.status == "DONE") TextDecoration.LineThrough else null,
            )
        }
    }
}

private class HomeViewModel : ViewModel() {
    val state = MutableStateFlow<LoadState<DashboardDto>>(LoadState.Loading)

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            if (state.value !is LoadState.Ready) state.value = LoadState.Loading
            state.value = try {
                LoadState.Ready(AppGraph.repo.dashboard())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                LoadState.Failed(e.message ?: "Could not load the desk")
            }
        }
    }
}
