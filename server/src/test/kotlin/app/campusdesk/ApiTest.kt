package app.campusdesk

import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import java.nio.file.Files
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ApiTest {
    @BeforeTest
    fun freshDatabase() {
        val dir = Files.createTempDirectory("campusdesk")
        DatabaseFactory.init(dir.resolve("test.db").toString())
    }

    @Test
    fun healthDoesNotNeedAToken() = testApplication {
        application { module(JwtService("test-secret")) }
        val response = jsonClient().get("/api/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("campusdesk", response.body<HealthDto>().service)
    }

    @Test
    fun registerLoginAndRejectsABadPassword() = testApplication {
        application { module(JwtService("test-secret")) }
        val http = jsonClient()
        val created = http.post("/api/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest("Sara Ali", "Sara@Uni.edu", "secret1", "BS Software Engineering", 3))
        }
        assertEquals(HttpStatusCode.Created, created.status)
        val auth = created.body<AuthResponse>()
        assertEquals("sara@uni.edu", auth.user.email)
        assertEquals("Sara Ali", auth.user.name)

        val me = http.get("/api/me") { header(HttpHeaders.Authorization, "Bearer ${auth.token}") }
        assertEquals(HttpStatusCode.OK, me.status)

        val wrong = http.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest("sara@uni.edu", "nope-nope"))
        }
        assertEquals(HttpStatusCode.Unauthorized, wrong.status)

        val missing = http.get("/api/dashboard")
        assertEquals(HttpStatusCode.Unauthorized, missing.status)

        val again = http.post("/api/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest("Sara Ali", "sara@uni.edu", "secret1", "BS Software Engineering", 3))
        }
        assertEquals(HttpStatusCode.Conflict, again.status)

        val short = http.post("/api/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest("Ali Raza", "ali@uni.edu", "123", "BBA", 1))
        }
        assertEquals(HttpStatusCode.BadRequest, short.status)
    }

    @Test
    fun aStudentCannotSeeAnotherStudentsCourse() = testApplication {
        application { module(JwtService("test-secret")) }
        val http = jsonClient()
        val a = register(http, "Student A", "a@uni.edu")
        val b = register(http, "Student B", "b@uni.edu")
        val course = http.post("/api/courses") {
            bearer(a.token)
            contentType(ContentType.Application.Json)
            setBody(CourseRequest("CS101", "Intro to Computing", "Dr. Nida", 3, "#1F6B4A"))
        }
        assertEquals(HttpStatusCode.Created, course.status)
        val id = course.body<CourseDto>().id
        val hidden = http.get("/api/courses/$id") { bearer(b.token) }
        assertEquals(HttpStatusCode.NotFound, hidden.status)
        val removed = http.delete("/api/courses/$id") { bearer(b.token) }
        assertEquals(HttpStatusCode.NotFound, removed.status)
    }

    @Test
    fun marksProduceAGpaAndDeletingACourseRemovesItsWork() = testApplication {
        application { module(JwtService("test-secret")) }
        val http = jsonClient()
        val auth = register(http, "Hina", "hina@uni.edu")
        val course = http.post("/api/courses") {
            bearer(auth.token)
            contentType(ContentType.Application.Json)
            setBody(CourseRequest("CS201", "Data Structures", "Dr. Hina Qureshi", 3, "#1f6b4a"))
        }.body<CourseDto>()
        assertEquals("#1F6B4A", course.color)

        val task = http.post("/api/assignments") {
            bearer(auth.token)
            contentType(ContentType.Application.Json)
            setBody(
                AssignmentRequest(
                    courseId = course.id,
                    title = "Old lab",
                    details = "Already past.",
                    dueAt = "2020-01-01T00:00:00Z",
                    priority = "HIGH",
                    status = "TODO",
                ),
            )
        }
        assertEquals(HttpStatusCode.Created, task.status)
        val taskId = task.body<AssignmentDto>().id

        val done = http.patch("/api/assignments/$taskId/status") {
            bearer(auth.token)
            contentType(ContentType.Application.Json)
            setBody(StatusRequest("DONE"))
        }
        assertEquals(HttpStatusCode.OK, done.status)
        assertEquals("DONE", done.body<AssignmentDto>().status)

        val open = http.post("/api/assignments") {
            bearer(auth.token)
            contentType(ContentType.Application.Json)
            setBody(
                AssignmentRequest(
                    courseId = course.id,
                    title = "Trees",
                    dueAt = "2030-01-01T00:00:00Z",
                    priority = "low",
                ),
            )
        }
        assertEquals(HttpStatusCode.Created, open.status)

        http.post("/api/grades") {
            bearer(auth.token)
            contentType(ContentType.Application.Json)
            setBody(GradeRequest(course.id, "Midterm", 90.0, 100.0, 40.0))
        }.let { assertEquals(HttpStatusCode.Created, it.status) }

        val summary = http.get("/api/grades/summary") { bearer(auth.token) }.body<GradesSummaryDto>()
        assertEquals(4.0, summary.gpa)
        assertEquals(90.0, summary.courses.single().percentage)
        assertTrue(summary.scale.isNotEmpty())

        val dash = http.get("/api/dashboard") { bearer(auth.token) }.body<DashboardDto>()
        assertEquals(1, dash.courseCount)
        assertEquals(1, dash.openTasks)
        assertEquals(1, dash.finished)
        assertEquals(0, dash.overdue)
        assertEquals("Trees", dash.upcoming.single().title)

        val note = http.post("/api/notes") {
            bearer(auth.token)
            contentType(ContentType.Application.Json)
            setBody(NoteRequest(courseId = course.id, title = "Heaps", body = "A heap is a tree with an order."))
        }
        assertEquals(HttpStatusCode.Created, note.status)

        val deleted = http.delete("/api/courses/${course.id}") { bearer(auth.token) }
        assertEquals(HttpStatusCode.NoContent, deleted.status)
        assertTrue(http.get("/api/assignments") { bearer(auth.token) }.body<List<AssignmentDto>>().isEmpty())
        assertTrue(http.get("/api/notes") { bearer(auth.token) }.body<List<NoteDto>>().isEmpty())
        assertTrue(http.get("/api/grades") { bearer(auth.token) }.body<List<GradeDto>>().isEmpty())
        assertEquals(null, http.get("/api/grades/summary") { bearer(auth.token) }.body<GradesSummaryDto>().gpa)
    }

    @Test
    fun demoAccountOpensADesk() = testApplication {
        application { module(JwtService("test-secret")) }
        DemoSeed.seedIfEmpty()
        val http = jsonClient()
        val login = http.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(DemoSeed.EMAIL, DemoSeed.PASSWORD))
        }
        assertEquals(HttpStatusCode.OK, login.status)
        val auth = login.body<AuthResponse>()
        assertEquals("Ayesha Khan", auth.user.name)
        val dash = http.get("/api/dashboard") { bearer(auth.token) }.body<DashboardDto>()
        assertEquals(4, dash.courseCount)
        assertTrue(dash.overdue >= 1)
        assertNotNull(dash.gpa)
        assertTrue(dash.gpa in 3.0..4.0)
        assertTrue(dash.upcoming.isNotEmpty())
        val notes = http.get("/api/notes") { bearer(auth.token) }.body<List<NoteDto>>()
        assertTrue(notes.any { it.courseId == null })
    }

    private fun ApplicationTestBuilder.jsonClient() = createClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    private suspend fun register(http: io.ktor.client.HttpClient, name: String, email: String): AuthResponse {
        val response = http.post("/api/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest(name, email, "secret1", "BS Computer Science", 5))
        }
        assertEquals(HttpStatusCode.Created, response.status)
        return response.body()
    }
}

private fun io.ktor.client.request.HttpRequestBuilder.bearer(token: String) {
    header(HttpHeaders.Authorization, "Bearer $token")
}
