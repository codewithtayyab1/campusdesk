package app.campusdesk

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8741
    val dbPath = System.getenv("DB_PATH") ?: "data/campusdesk.db"
    val secret = System.getenv("JWT_SECRET") ?: "campusdesk-dev-secret-change-me"
    DatabaseFactory.init(dbPath)
    DemoSeed.seedIfEmpty()
    val jwt = JwtService(secret)
    println("CampusDesk API   http://localhost:$port")
    println("Demo account     ${DemoSeed.EMAIL}  /  ${DemoSeed.PASSWORD}")
    embeddedServer(Netty, port = port, host = "0.0.0.0", module = { module(jwt) }).start(wait = true)
}

fun Application.module(jwt: JwtService) {
    val service = CampusService(jwt)
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    install(CallLogging)
    install(CORS) {
        anyHost()
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Patch)
        allowMethod(HttpMethod.Delete)
        allowMethod(HttpMethod.Options)
    }
    install(StatusPages) {
        exception<AppException> { call, cause ->
            call.respond(cause.status, ErrorBody(cause.message ?: "Request failed"))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorBody("The request body could not be read"))
        }
        exception<Throwable> { call, cause ->
            call.application.log.error("Unhandled failure", cause)
            call.respond(HttpStatusCode.InternalServerError, ErrorBody("Something went wrong"))
        }
    }
    install(Authentication) {
        jwt("auth") {
            realm = "campusdesk"
            verifier(jwt.verifier())
            validate { credential ->
                val uid = credential.payload.getClaim("uid").asString()
                if (uid.isNullOrBlank()) null else JWTPrincipal(credential.payload)
            }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ErrorBody("Sign in required"))
            }
        }
    }
    routing {
        get("/api/health") {
            call.respond(HealthDto(status = "ok", service = "campusdesk"))
        }
        post("/api/auth/register") {
            call.respond(HttpStatusCode.Created, service.register(call.receive()))
        }
        post("/api/auth/login") {
            call.respond(service.login(call.receive()))
        }
        authenticate("auth") {
            get("/api/me") { call.respond(service.profile(call.uid())) }
            put("/api/me") { call.respond(service.updateProfile(call.uid(), call.receive())) }
            get("/api/dashboard") { call.respond(service.dashboard(call.uid())) }

            route("/api/courses") {
                get { call.respond(service.courses(call.uid())) }
                post { call.respond(HttpStatusCode.Created, service.createCourse(call.uid(), call.receive())) }
                get("/{id}") { call.respond(service.course(call.uid(), call.reqId())) }
                put("/{id}") { call.respond(service.updateCourse(call.uid(), call.reqId(), call.receive())) }
                delete("/{id}") {
                    service.deleteCourse(call.uid(), call.reqId())
                    call.respond(HttpStatusCode.NoContent)
                }
            }
            route("/api/assignments") {
                get {
                    call.respond(
                        service.assignments(
                            call.uid(),
                            call.request.queryParameters["courseId"],
                            call.request.queryParameters["status"],
                        ),
                    )
                }
                post { call.respond(HttpStatusCode.Created, service.createAssignment(call.uid(), call.receive())) }
                get("/{id}") { call.respond(service.assignment(call.uid(), call.reqId())) }
                put("/{id}") { call.respond(service.updateAssignment(call.uid(), call.reqId(), call.receive())) }
                patch("/{id}/status") {
                    call.respond(service.updateAssignmentStatus(call.uid(), call.reqId(), call.receive()))
                }
                delete("/{id}") {
                    service.deleteAssignment(call.uid(), call.reqId())
                    call.respond(HttpStatusCode.NoContent)
                }
            }
            route("/api/notes") {
                get { call.respond(service.notes(call.uid(), call.request.queryParameters["courseId"])) }
                post { call.respond(HttpStatusCode.Created, service.createNote(call.uid(), call.receive())) }
                get("/{id}") { call.respond(service.note(call.uid(), call.reqId())) }
                put("/{id}") { call.respond(service.updateNote(call.uid(), call.reqId(), call.receive())) }
                delete("/{id}") {
                    service.deleteNote(call.uid(), call.reqId())
                    call.respond(HttpStatusCode.NoContent)
                }
            }
            route("/api/grades") {
                get("/summary") { call.respond(service.summary(call.uid())) }
                get { call.respond(service.grades(call.uid(), call.request.queryParameters["courseId"])) }
                post { call.respond(HttpStatusCode.Created, service.createGrade(call.uid(), call.receive())) }
                put("/{id}") { call.respond(service.updateGrade(call.uid(), call.reqId(), call.receive())) }
                delete("/{id}") {
                    service.deleteGrade(call.uid(), call.reqId())
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }
}

private fun ApplicationCall.uid(): String =
    principal<JWTPrincipal>()?.payload?.getClaim("uid")?.asString()?.takeIf { it.isNotBlank() }
        ?: throw AppException(HttpStatusCode.Unauthorized, "Sign in required")

private fun ApplicationCall.reqId(): String =
    parameters["id"] ?: throw AppException(HttpStatusCode.BadRequest, "Missing id")
