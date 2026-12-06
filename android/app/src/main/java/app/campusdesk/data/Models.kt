package app.campusdesk.data

import kotlinx.serialization.Serializable

/** JSON shapes shared with the Ktor server. Field names must stay identical. */

@Serializable
data class ErrorBody(val error: String)

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val email: String,
    val program: String,
    val semester: Int,
)

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    val program: String,
    val semester: Int,
)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class ProfileRequest(val name: String, val program: String, val semester: Int)

@Serializable
data class CourseDto(
    val id: String,
    val code: String,
    val title: String,
    val instructor: String,
    val creditHours: Int,
    val color: String,
)

@Serializable
data class CourseRequest(
    val code: String,
    val title: String,
    val instructor: String,
    val creditHours: Int,
    val color: String,
)

@Serializable
data class AssignmentDto(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val title: String,
    val details: String,
    val dueAt: String,
    val priority: String,
    val status: String,
)

@Serializable
data class AssignmentRequest(
    val courseId: String,
    val title: String,
    val details: String = "",
    val dueAt: String,
    val priority: String,
    val status: String = "TODO",
)

@Serializable
data class StatusRequest(val status: String)

@Serializable
data class NoteDto(
    val id: String,
    val courseId: String? = null,
    val courseCode: String? = null,
    val title: String,
    val body: String,
    val updatedAt: String,
)

@Serializable
data class NoteRequest(
    val courseId: String? = null,
    val title: String,
    val body: String,
)

@Serializable
data class GradeDto(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val title: String,
    val score: Double,
    val maxScore: Double,
    val weight: Double,
)

@Serializable
data class GradeRequest(
    val courseId: String,
    val title: String,
    val score: Double,
    val maxScore: Double,
    val weight: Double,
)

@Serializable
data class ScaleBandDto(val label: String, val points: Double)

@Serializable
data class CourseGradeDto(
    val courseId: String,
    val code: String,
    val title: String,
    val creditHours: Int,
    val percentage: Double,
    val points: Double,
    val weightCovered: Double,
)

@Serializable
data class GradesSummaryDto(
    val gpa: Double?,
    val scale: List<ScaleBandDto>,
    val courses: List<CourseGradeDto>,
)

@Serializable
data class DashboardDto(
    val user: UserDto,
    val courseCount: Int,
    val openTasks: Int,
    val overdue: Int,
    val finished: Int,
    val gpa: Double?,
    val upcoming: List<AssignmentDto>,
)

class ApiException(val code: Int, message: String) : Exception(message)

val CourseColors = listOf(
    "#1F6B4A",
    "#C4552A",
    "#2C4A6E",
    "#8A5A2A",
    "#6B3A5D",
    "#3E6B6B",
    "#8C3A3A",
    "#3F4A34",
)
