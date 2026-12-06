package app.campusdesk.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.campusdesk.AppGraph
import app.campusdesk.ui.ConfirmDialog
import app.campusdesk.ui.DeskScaffold
import app.campusdesk.ui.PrimaryButton
import app.campusdesk.ui.Routes
import app.campusdesk.ui.theme.LocalDesk
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(onTab: (String) -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var program by remember { mutableStateOf("") }
    var semester by remember { mutableIntStateOf(1) }
    var server by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val me = AppGraph.repo.me()
            name = me.name
            email = me.email
            program = me.program
            semester = me.semester
            server = AppGraph.repo.savedBase()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
        }
    }

    DeskScaffold(title = "Profile", currentTab = Routes.HOME, onTab = onTab, onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "CampusDesk keeps one semester on a single desk: courses, deadlines, notes, and a credit-weighted GPA. It is a coursework project, not an official university portal.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(name, { name = it; saved = false }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(email, {}, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = false)
            OutlinedTextField(program, { program = it; saved = false }, label = { Text("Program") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(
                value = semester.toString(),
                onValueChange = { raw ->
                    raw.toIntOrNull()?.let { if (it in 1..12) semester = it }
                    saved = false
                },
                label = { Text("Semester") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Text("Server  $server", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            if (saved) Text("Saved.", color = LocalDesk.current.pine)
            PrimaryButton(if (busy) "Saving…" else "Save profile", enabled = !busy) {
                busy = true
                scope.launch {
                    try {
                        AppGraph.repo.updateMe(name, program, semester)
                        saved = true
                        error = null
                    } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
                        error = e.message
                    } finally {
                        busy = false
                    }
                }
            }
            TextButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Sign out", color = LocalDesk.current.danger)
            }
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = "Sign out?",
            body = "The token on this phone is forgotten. Your courses stay on the server.",
            confirm = "Sign out",
            onConfirm = {
                confirm = false
                scope.launch { AppGraph.repo.signOut() }
            },
            onDismiss = { confirm = false },
        )
    }
}
