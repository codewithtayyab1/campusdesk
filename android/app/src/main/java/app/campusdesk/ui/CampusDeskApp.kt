package app.campusdesk.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.campusdesk.AppGraph
import app.campusdesk.data.SessionState
import app.campusdesk.ui.screens.AuthScreen
import app.campusdesk.ui.screens.CourseDetailScreen
import app.campusdesk.ui.screens.CoursesScreen
import app.campusdesk.ui.screens.GradesScreen
import app.campusdesk.ui.screens.HomeScreen
import app.campusdesk.ui.screens.NoteEditorScreen
import app.campusdesk.ui.screens.NotesScreen
import app.campusdesk.ui.screens.ProfileScreen
import app.campusdesk.ui.screens.TaskEditorScreen
import app.campusdesk.ui.screens.TasksScreen

object Routes {
    const val BOOT = "boot"
    const val AUTH = "auth"
    const val HOME = "home"
    const val COURSES = "courses"
    const val COURSE = "course/{courseId}"
    const val TASKS = "tasks"
    const val TASK_EDITOR = "taskEditor?courseId={courseId}&taskId={taskId}"
    const val NOTES = "notes"
    const val NOTE_EDITOR = "noteEditor?courseId={courseId}&noteId={noteId}"
    const val GRADES = "grades"
    const val PROFILE = "profile"
}

@Composable
fun CampusDeskApp() {
    val nav = rememberNavController()
    val session by AppGraph.session.state.collectAsStateWithLifecycle(initialValue = SessionState.Unknown)
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    LaunchedEffect(session, route) {
        when (session) {
            SessionState.Unknown -> Unit
            SessionState.SignedOut -> if (route != Routes.AUTH) {
                nav.navigate(Routes.AUTH) {
                    popUpTo(nav.graph.id) { inclusive = true }
                }
            }
            is SessionState.SignedIn -> if (route == Routes.BOOT || route == Routes.AUTH || route == null) {
                nav.navigate(Routes.HOME) {
                    popUpTo(nav.graph.id) { inclusive = true }
                }
            }
        }
    }

    NavHost(navController = nav, startDestination = Routes.BOOT, modifier = Modifier.fillMaxSize()) {
        composable(Routes.BOOT) {
            Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.Center) {
                Text("CampusDesk", style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Serif)
            }
        }
        composable(Routes.AUTH) { AuthScreen() }
        composable(Routes.HOME) {
            HomeScreen(
                onTab = nav::goTab,
                onProfile = { nav.navigate(Routes.PROFILE) },
                onOpenTask = { nav.navigate("taskEditor?courseId=&taskId=$it") },
                onAddTask = { nav.navigate("taskEditor?courseId=&taskId=") },
            )
        }
        composable(Routes.COURSES) {
            CoursesScreen(
                onTab = nav::goTab,
                onOpen = { nav.navigate("course/$it") },
            )
        }
        composable(
            Routes.COURSE,
            arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
        ) { entry ->
            CourseDetailScreen(
                courseId = entry.arguments?.getString("courseId").orEmpty(),
                onTab = nav::goTab,
                onBack = { nav.popBackStack() },
                onOpenTask = { nav.navigate("taskEditor?courseId=&taskId=$it") },
                onAddTask = { nav.navigate("taskEditor?courseId=$it&taskId=") },
                onOpenNote = { nav.navigate("noteEditor?courseId=&noteId=$it") },
                onAddNote = { nav.navigate("noteEditor?courseId=$it&noteId=") },
            )
        }
        composable(Routes.TASKS) {
            TasksScreen(
                onTab = nav::goTab,
                onOpen = { nav.navigate("taskEditor?courseId=&taskId=$it") },
                onAdd = { nav.navigate("taskEditor?courseId=&taskId=") },
            )
        }
        composable(
            Routes.TASK_EDITOR,
            arguments = listOf(
                navArgument("courseId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("taskId") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry ->
            TaskEditorScreen(
                courseId = entry.arguments?.getString("courseId"),
                taskId = entry.arguments?.getString("taskId"),
                onBack = { nav.popBackStack() },
                onDone = { nav.popBackStack() },
            )
        }
        composable(Routes.NOTES) {
            NotesScreen(
                onTab = nav::goTab,
                onOpen = { nav.navigate("noteEditor?courseId=&noteId=$it") },
                onAdd = { nav.navigate("noteEditor?courseId=&noteId=") },
            )
        }
        composable(
            Routes.NOTE_EDITOR,
            arguments = listOf(
                navArgument("courseId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("noteId") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry ->
            NoteEditorScreen(
                courseId = entry.arguments?.getString("courseId"),
                noteId = entry.arguments?.getString("noteId"),
                onBack = { nav.popBackStack() },
                onDone = { nav.popBackStack() },
            )
        }
        composable(Routes.GRADES) { GradesScreen(onTab = nav::goTab) }
        composable(Routes.PROFILE) {
            ProfileScreen(onTab = nav::goTab, onBack = { nav.popBackStack() })
        }
    }
}

private fun NavHostController.goTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
