package app.campusdesk.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.campusdesk.AppGraph
import app.campusdesk.data.SessionStore
import app.campusdesk.ui.PrimaryButton
import kotlinx.coroutines.launch

@Composable
fun AuthScreen() {
    val repo = AppGraph.repo
    val scope = rememberCoroutineScope()
    var register by rememberSaveable { mutableStateOf(false) }
    var base by rememberSaveable { mutableStateOf(SessionStore.EMULATOR) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var ready by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var program by rememberSaveable { mutableStateOf("BS Computer Science") }
    var semester by rememberSaveable { mutableIntStateOf(5) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!ready) {
            base = repo.savedBase()
            custom = base != SessionStore.EMULATOR && base != SessionStore.USB
            ready = true
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(28.dp))
            Text("CampusDesk", style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Serif)
            Text(
                "Assignments, notes, and grades for one semester.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Server", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = base == SessionStore.EMULATOR && !custom,
                    onClick = { custom = false; base = SessionStore.EMULATOR },
                    label = { Text("Emulator") },
                )
                FilterChip(
                    selected = base == SessionStore.USB && !custom,
                    onClick = { custom = false; base = SessionStore.USB },
                    label = { Text("USB phone") },
                )
                FilterChip(
                    selected = custom,
                    onClick = { custom = true },
                    label = { Text("Custom") },
                )
            }
            if (custom) {
                OutlinedTextField(
                    value = base,
                    onValueChange = { base = it },
                    label = { Text("Server address") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    supportingText = { Text("Example: http://192.168.1.20:8741") },
                )
            }
            if (register) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(program, { program = it }, label = { Text("Program") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(
                    value = semester.toString(),
                    onValueChange = { raw -> raw.toIntOrNull()?.let { if (it in 1..12) semester = it } },
                    label = { Text("Semester (1–12)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            if (error != null) {
                Text(error!!, color = MaterialTheme.colorScheme.error)
            }
            PrimaryButton(
                text = if (busy) "Please wait…" else if (register) "Create account" else "Sign in",
                enabled = !busy,
                onClick = {
                    error = null
                    busy = true
                    scope.launch {
                        try {
                            if (register) {
                                repo.register(base, name, email, password, program, semester)
                            } else {
                                repo.login(base, email, password)
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "Could not sign in"
                        } finally {
                            busy = false
                        }
                    }
                },
            )
            TextButton(onClick = { register = !register; error = null }) {
                Text(if (register) "I already have an account" else "Create an account")
            }
            TextButton(onClick = {
                register = false
                email = "demo@campusdesk.app"
                password = "demo1234"
                error = null
            }) {
                Text("Fill the demo account")
            }
            Text(
                "The phone keeps the token. Courses, deadlines, and marks live on the server.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
