package app.campusdesk.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

class Repository(private val session: SessionStore) {
    private val http = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 8_000
        }
    }

    suspend fun savedBase(): String = session.baseUrl()

    suspend fun login(baseUrl: String, email: String, password: String): AuthResponse {
        val base = normalizeBase(baseUrl)
        session.rememberBase(base)
        val body = call<AuthResponse>(HttpMethod.Post, "$base/api/auth/login", LoginRequest(email.trim(), password), token = null)
        session.save(body.token, body.user.name, body.user.email, base)
        return body
    }

    suspend fun register(
        baseUrl: String,
        name: String,
        email: String,
        password: String,
        program: String,
        semester: Int,
    ): AuthResponse {
        val base = normalizeBase(baseUrl)
        session.rememberBase(base)
        val body = call<AuthResponse>(
            HttpMethod.Post,
            "$base/api/auth/register",
            RegisterRequest(name.trim(), email.trim(), password, program.trim(), semester),
            token = null,
        )
        session.save(body.token, body.user.name, body.user.email, base)
        return body
    }

    suspend fun me(): UserDto = authed(HttpMethod.Get, "/api/me")

    suspend fun updateMe(name: String, program: String, semester: Int): UserDto {
        val user = authed<UserDto>(HttpMethod.Put, "/api/me", ProfileRequest(name.trim(), program.trim(), semester))
        session.rememberName(user.name)
        return user
    }

    suspend fun dashboard(): DashboardDto = authed(HttpMethod.Get, "/api/dashboard")

    suspend fun courses(): List<CourseDto> = authed(HttpMethod.Get, "/api/courses")

    suspend fun course(id: String): CourseDto = authed(HttpMethod.Get, "/api/courses/$id")

    suspend fun saveCourse(id: String?, request: CourseRequest): CourseDto =
        if (id == null) authed(HttpMethod.Post, "/api/courses", request)
        else authed(HttpMethod.Put, "/api/courses/$id", request)

    suspend fun deleteCourse(id: String) = authedUnit(HttpMethod.Delete, "/api/courses/$id")

    suspend fun assignments(): List<AssignmentDto> = authed(HttpMethod.Get, "/api/assignments")

    suspend fun assignment(id: String): AssignmentDto = authed(HttpMethod.Get, "/api/assignments/$id")

    suspend fun saveAssignment(id: String?, request: AssignmentRequest): AssignmentDto =
        if (id == null) authed(HttpMethod.Post, "/api/assignments", request)
        else authed(HttpMethod.Put, "/api/assignments/$id", request)

    suspend fun updateStatus(id: String, status: String): AssignmentDto =
        authed(HttpMethod.Patch, "/api/assignments/$id/status", StatusRequest(status))

    suspend fun deleteAssignment(id: String) = authedUnit(HttpMethod.Delete, "/api/assignments/$id")

    suspend fun notes(): List<NoteDto> = authed(HttpMethod.Get, "/api/notes")

    suspend fun note(id: String): NoteDto = authed(HttpMethod.Get, "/api/notes/$id")

    suspend fun saveNote(id: String?, request: NoteRequest): NoteDto =
        if (id == null) authed(HttpMethod.Post, "/api/notes", request)
        else authed(HttpMethod.Put, "/api/notes/$id", request)

    suspend fun deleteNote(id: String) = authedUnit(HttpMethod.Delete, "/api/notes/$id")

    suspend fun grades(): List<GradeDto> = authed(HttpMethod.Get, "/api/grades")

    suspend fun summary(): GradesSummaryDto = authed(HttpMethod.Get, "/api/grades/summary")

    suspend fun saveGrade(id: String?, request: GradeRequest): GradeDto =
        if (id == null) authed(HttpMethod.Post, "/api/grades", request)
        else authed(HttpMethod.Put, "/api/grades/$id", request)

    suspend fun deleteGrade(id: String) = authedUnit(HttpMethod.Delete, "/api/grades/$id")

    suspend fun signOut() {
        session.clearAuth()
    }

    private suspend inline fun <reified T> authed(method: HttpMethod, path: String, body: Any? = null): T {
        val base = session.baseUrl().trimEnd('/')
        val token = session.token()
        return call(method, "$base$path", body, token)
    }

    private suspend fun authedUnit(method: HttpMethod, path: String) {
        val base = session.baseUrl().trimEnd('/')
        val token = session.token()
        val response = raw(method, "$base$path", null, token)
        if (response.status.value == 401 && token != null) session.clearAuth()
        if (response.status.value !in 200..299) {
            throw ApiException(response.status.value, errorMessage(response))
        }
    }

    private suspend inline fun <reified T> call(method: HttpMethod, url: String, body: Any?, token: String?): T {
        val response = raw(method, url, body, token)
        if (response.status.value == 401 && token != null) session.clearAuth()
        if (response.status.value !in 200..299) {
            throw ApiException(response.status.value, errorMessage(response))
        }
        return response.body()
    }

    private suspend fun raw(method: HttpMethod, url: String, body: Any?, token: String?): HttpResponse =
        try {
            http.request(url) {
                this.method = method
                if (!token.isNullOrBlank()) headers.append(HttpHeaders.Authorization, "Bearer $token")
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            throw friendly(error)
        }

    private suspend fun errorMessage(response: HttpResponse): String =
        runCatching { response.body<ErrorBody>().error }.getOrNull()
            ?: "Request failed (${response.status.value})"

    private fun normalizeBase(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw ApiException(0, "Server address should start with http:// or https://")
        }
        return trimmed
    }

    private fun friendly(error: Throwable): ApiException {
        if (error is ApiException) return error
        val text = error.message.orEmpty()
        val message = if (
            text.contains("timeout", ignoreCase = true) ||
            text.contains("Failed to connect", ignoreCase = true) ||
            text.contains("ConnectException", ignoreCase = true) ||
            text.contains("Unable to resolve", ignoreCase = true)
        ) {
            "Cannot reach the server. Start CampusDesk on your computer and check the address."
        } else {
            text.ifBlank { "Something went wrong" }
        }
        return ApiException(0, message)
    }
}
