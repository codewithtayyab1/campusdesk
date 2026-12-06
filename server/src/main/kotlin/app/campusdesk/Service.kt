package app.campusdesk

import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.util.UUID

class CampusService(private val tokens: JwtService) {
    fun register(req: RegisterRequest): AuthResponse = transaction {
        val name = req.name.bounded(2, 60, "Name")
        val email = emailOf(req.email)
        val password = passwordOf(req.password)
        val program = req.program.bounded(2, 80, "Program")
        val semester = semesterOf(req.semester)
        if (Users.selectAll().where { Users.email eq email }.count() > 0) {
            throw AppException(HttpStatusCode.Conflict, "An account with this email already exists")
        }
        val id = UUID.randomUUID().toString()
        Users.insert { row ->
            row[Users.id] = id
            row[Users.name] = name
            row[Users.email] = email
            row[passwordHash] = Passwords.hash(password)
            row[Users.program] = program
            row[Users.semester] = semester
        }
        AuthResponse(tokens.sign(id), userById(id))
    }

    fun login(req: LoginRequest): AuthResponse = transaction {
        val email = emailOf(req.email)
        val row = Users.selectAll().where { Users.email eq email }.singleOrNull()
            ?: throw AppException(HttpStatusCode.Unauthorized, "Email or password is wrong")
        if (!Passwords.matches(req.password, row[Users.passwordHash])) {
            throw AppException(HttpStatusCode.Unauthorized, "Email or password is wrong")
        }
        val user = row.toUser()
        AuthResponse(tokens.sign(user.id), user)
    }

    fun profile(uid: String): UserDto = transaction { userById(uid) }

    fun updateProfile(uid: String, req: ProfileRequest): UserDto = transaction {
        userById(uid)
        val name = req.name.bounded(2, 60, "Name")
        val program = req.program.bounded(2, 80, "Program")
        val semester = semesterOf(req.semester)
        Users.update({ Users.id eq uid }) { row ->
            row[Users.name] = name
            row[Users.program] = program
            row[Users.semester] = semester
        }
        userById(uid)
    }

    fun courses(uid: String): List<CourseDto> = transaction {
        userById(uid)
        Courses.selectAll()
            .where { Courses.userId eq uid }
            .orderBy(Courses.code to SortOrder.ASC)
            .map { it.toCourse() }
    }

    fun course(uid: String, id: String): CourseDto = transaction { requireCourse(uid, id).toCourse() }

    fun createCourse(uid: String, req: CourseRequest): CourseDto = transaction {
        userById(uid)
        val id = UUID.randomUUID().toString()
        insertCourse(id, uid, req)
        requireCourse(uid, id).toCourse()
    }

    fun updateCourse(uid: String, id: String, req: CourseRequest): CourseDto = transaction {
        requireCourse(uid, id)
        val fields = courseFields(req)
        Courses.update({ (Courses.id eq id) and (Courses.userId eq uid) }) { row ->
            row[code] = fields.code
            row[title] = fields.title
            row[instructor] = fields.instructor
            row[creditHours] = fields.creditHours
            row[color] = fields.color
        }
        requireCourse(uid, id).toCourse()
    }

    fun deleteCourse(uid: String, id: String) {
        transaction {
            requireCourse(uid, id)
            Assignments.deleteWhere { (Assignments.courseId eq id) and (Assignments.userId eq uid) }
            Notes.deleteWhere { (Notes.courseId eq id) and (Notes.userId eq uid) }
            Grades.deleteWhere { (Grades.courseId eq id) and (Grades.userId eq uid) }
            Courses.deleteWhere { (Courses.id eq id) and (Courses.userId eq uid) }
        }
    }

    fun assignments(uid: String, courseId: String?, status: String?): List<AssignmentDto> = transaction {
        userById(uid)
        assignmentList(uid, courseId, status)
    }

    fun assignment(uid: String, id: String): AssignmentDto = transaction { requireAssignment(uid, id) }

    fun createAssignment(uid: String, req: AssignmentRequest): AssignmentDto = transaction {
        userById(uid)
        val course = requireCourse(uid, req.courseId.trim())
        val fields = assignmentFields(req)
        val id = UUID.randomUUID().toString()
        Assignments.insert { row ->
            row[Assignments.id] = id
            row[userId] = uid
            row[courseId] = course[Courses.id]
            row[title] = fields.title
            row[details] = fields.details
            row[dueAt] = fields.dueAt
            row[priority] = fields.priority
            row[status] = fields.status
            row[createdAt] = System.currentTimeMillis()
        }
        toAssignment(id, course[Courses.code])
    }

    fun updateAssignment(uid: String, id: String, req: AssignmentRequest): AssignmentDto = transaction {
        requireAssignment(uid, id)
        val course = requireCourse(uid, req.courseId.trim())
        val fields = assignmentFields(req)
        Assignments.update({ (Assignments.id eq id) and (Assignments.userId eq uid) }) { row ->
            row[courseId] = course[Courses.id]
            row[title] = fields.title
            row[details] = fields.details
            row[dueAt] = fields.dueAt
            row[priority] = fields.priority
            row[status] = fields.status
        }
        toAssignment(id, course[Courses.code])
    }

    fun updateAssignmentStatus(uid: String, id: String, req: StatusRequest): AssignmentDto = transaction {
        val current = requireAssignment(uid, id)
        val status = statusOf(req.status)
        Assignments.update({ (Assignments.id eq id) and (Assignments.userId eq uid) }) { row ->
            row[Assignments.status] = status
        }
        current.copy(status = status)
    }

    fun deleteAssignment(uid: String, id: String) {
        transaction {
            requireAssignment(uid, id)
            Assignments.deleteWhere { (Assignments.id eq id) and (Assignments.userId eq uid) }
        }
    }

    fun notes(uid: String, courseId: String?): List<NoteDto> = transaction {
        userById(uid)
        noteList(uid).filter { courseId.isNullOrBlank() || it.courseId == courseId }
    }

    fun note(uid: String, id: String): NoteDto = transaction { requireNote(uid, id) }

    fun createNote(uid: String, req: NoteRequest): NoteDto = transaction {
        userById(uid)
        val courseId = optionalCourse(uid, req.courseId)
        val fields = noteFields(req)
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        Notes.insert { row ->
            row[Notes.id] = id
            row[userId] = uid
            row[Notes.courseId] = courseId
            row[title] = fields.title
            row[body] = fields.body
            row[updatedAt] = now
        }
        requireNote(uid, id)
    }

    fun updateNote(uid: String, id: String, req: NoteRequest): NoteDto = transaction {
        requireNote(uid, id)
        val courseId = optionalCourse(uid, req.courseId)
        val fields = noteFields(req)
        Notes.update({ (Notes.id eq id) and (Notes.userId eq uid) }) { row ->
            row[Notes.courseId] = courseId
            row[title] = fields.title
            row[body] = fields.body
            row[updatedAt] = System.currentTimeMillis()
        }
        requireNote(uid, id)
    }

    fun deleteNote(uid: String, id: String) {
        transaction {
            requireNote(uid, id)
            Notes.deleteWhere { (Notes.id eq id) and (Notes.userId eq uid) }
        }
    }

    fun grades(uid: String, courseId: String?): List<GradeDto> = transaction {
        userById(uid)
        gradeList(uid).filter { courseId.isNullOrBlank() || it.courseId == courseId }
    }

    fun createGrade(uid: String, req: GradeRequest): GradeDto = transaction {
        userById(uid)
        val course = requireCourse(uid, req.courseId.trim())
        val fields = gradeFields(req)
        val id = UUID.randomUUID().toString()
        Grades.insert { row ->
            row[Grades.id] = id
            row[userId] = uid
            row[courseId] = course[Courses.id]
            row[title] = fields.title
            row[score] = fields.score
            row[maxScore] = fields.maxScore
            row[weight] = fields.weight
        }
        toGrade(id, course[Courses.code])
    }

    fun updateGrade(uid: String, id: String, req: GradeRequest): GradeDto = transaction {
        requireGrade(uid, id)
        val course = requireCourse(uid, req.courseId.trim())
        val fields = gradeFields(req)
        Grades.update({ (Grades.id eq id) and (Grades.userId eq uid) }) { row ->
            row[courseId] = course[Courses.id]
            row[title] = fields.title
            row[score] = fields.score
            row[maxScore] = fields.maxScore
            row[weight] = fields.weight
        }
        toGrade(id, course[Courses.code])
    }

    fun deleteGrade(uid: String, id: String) {
        transaction {
            requireGrade(uid, id)
            Grades.deleteWhere { (Grades.id eq id) and (Grades.userId eq uid) }
        }
    }

    fun summary(uid: String): GradesSummaryDto = transaction { summaryInside(uid) }

    fun dashboard(uid: String): DashboardDto = transaction {
        val user = userById(uid)
        val courseCount = Courses.selectAll().where { Courses.userId eq uid }.count().toInt()
        val tasks = assignmentList(uid, null, null)
        val now = Instant.now()
        val open = tasks.count { it.status != "DONE" }
        val overdue = tasks.count { it.status != "DONE" && Instant.parse(it.dueAt).isBefore(now) }
        val finished = tasks.count { it.status == "DONE" }
        val upcoming = tasks.filter { it.status != "DONE" }.sortedBy { it.dueAt }.take(5)
        DashboardDto(
            user = user,
            courseCount = courseCount,
            openTasks = open,
            overdue = overdue,
            finished = finished,
            gpa = summaryInside(uid).gpa,
            upcoming = upcoming,
        )
    }

    private fun summaryInside(uid: String): GradesSummaryDto {
        userById(uid)
        val courseRows = Courses.selectAll().where { Courses.userId eq uid }.toList()
        val byCourse = Grades.selectAll().where { Grades.userId eq uid }.groupBy { it[Grades.courseId] }
        val items = courseRows.mapNotNull { course ->
            val marks = byCourse[course[Courses.id]].orEmpty().map {
                Mark(it[Grades.score], it[Grades.maxScore], it[Grades.weight])
            }
            val percentage = Gpa.percentage(marks) ?: return@mapNotNull null
            CourseGradeDto(
                courseId = course[Courses.id],
                code = course[Courses.code],
                title = course[Courses.title],
                creditHours = course[Courses.creditHours],
                percentage = percentage,
                points = Gpa.pointsForPercentage(percentage),
                weightCovered = Gpa.round2(marks.sumOf { it.weight }),
            )
        }.sortedBy { it.code }
        return GradesSummaryDto(
            gpa = Gpa.combine(items.map { it.points to it.creditHours }),
            scale = Gpa.scale,
            courses = items,
        )
    }

    private fun assignmentList(uid: String, courseId: String?, status: String?): List<AssignmentDto> {
        val wantedStatus = status?.takeIf { it.isNotBlank() }?.let { statusOf(it) }
        val codes = courseCodes(uid)
        return Assignments.selectAll()
            .where { Assignments.userId eq uid }
            .orderBy(Assignments.dueAt to SortOrder.ASC)
            .map { row ->
                AssignmentDto(
                    id = row[Assignments.id],
                    courseId = row[Assignments.courseId],
                    courseCode = codes[row[Assignments.courseId]] ?: "—",
                    title = row[Assignments.title],
                    details = row[Assignments.details],
                    dueAt = Instant.ofEpochMilli(row[Assignments.dueAt]).toString(),
                    priority = row[Assignments.priority],
                    status = row[Assignments.status],
                )
            }
            .filter { courseId.isNullOrBlank() || it.courseId == courseId }
            .filter { wantedStatus == null || it.status == wantedStatus }
    }

    private fun noteList(uid: String): List<NoteDto> {
        val codes = courseCodes(uid)
        return Notes.selectAll()
            .where { Notes.userId eq uid }
            .orderBy(Notes.updatedAt to SortOrder.DESC)
            .map { row ->
                val course = row[Notes.courseId]
                NoteDto(
                    id = row[Notes.id],
                    courseId = course,
                    courseCode = course?.let { codes[it] },
                    title = row[Notes.title],
                    body = row[Notes.body],
                    updatedAt = Instant.ofEpochMilli(row[Notes.updatedAt]).toString(),
                )
            }
    }

    private fun gradeList(uid: String): List<GradeDto> {
        val codes = courseCodes(uid)
        return Grades.selectAll()
            .where { Grades.userId eq uid }
            .map { row ->
                GradeDto(
                    id = row[Grades.id],
                    courseId = row[Grades.courseId],
                    courseCode = codes[row[Grades.courseId]] ?: "—",
                    title = row[Grades.title],
                    score = row[Grades.score],
                    maxScore = row[Grades.maxScore],
                    weight = row[Grades.weight],
                )
            }
            .sortedWith(compareBy({ it.courseCode }, { it.title }))
    }

    private fun courseCodes(uid: String): Map<String, String> =
        Courses.selectAll().where { Courses.userId eq uid }.associate { it[Courses.id] to it[Courses.code] }

    private fun userById(uid: String): UserDto =
        Users.selectAll().where { Users.id eq uid }.singleOrNull()?.toUser()
            ?: throw AppException(HttpStatusCode.Unauthorized, "This account no longer exists")

    private fun requireCourse(uid: String, id: String): ResultRow =
        Courses.selectAll().where { (Courses.id eq id) and (Courses.userId eq uid) }.singleOrNull()
            ?: throw AppException(HttpStatusCode.NotFound, "Course not found")

    private fun optionalCourse(uid: String, courseId: String?): String? {
        val id = courseId?.trim().orEmpty()
        if (id.isEmpty()) return null
        requireCourse(uid, id)
        return id
    }

    private fun requireAssignment(uid: String, id: String): AssignmentDto {
        val row = Assignments.selectAll().where { (Assignments.id eq id) and (Assignments.userId eq uid) }.singleOrNull()
            ?: throw AppException(HttpStatusCode.NotFound, "Assignment not found")
        val code = courseCodes(uid)[row[Assignments.courseId]] ?: "—"
        return AssignmentDto(
            id = row[Assignments.id],
            courseId = row[Assignments.courseId],
            courseCode = code,
            title = row[Assignments.title],
            details = row[Assignments.details],
            dueAt = Instant.ofEpochMilli(row[Assignments.dueAt]).toString(),
            priority = row[Assignments.priority],
            status = row[Assignments.status],
        )
    }

    private fun toAssignment(id: String, courseCode: String): AssignmentDto {
        val row = Assignments.selectAll().where { Assignments.id eq id }.single()
        return AssignmentDto(
            id = row[Assignments.id],
            courseId = row[Assignments.courseId],
            courseCode = courseCode,
            title = row[Assignments.title],
            details = row[Assignments.details],
            dueAt = Instant.ofEpochMilli(row[Assignments.dueAt]).toString(),
            priority = row[Assignments.priority],
            status = row[Assignments.status],
        )
    }

    private fun requireNote(uid: String, id: String): NoteDto {
        val row = Notes.selectAll().where { (Notes.id eq id) and (Notes.userId eq uid) }.singleOrNull()
            ?: throw AppException(HttpStatusCode.NotFound, "Note not found")
        val course = row[Notes.courseId]
        val code = course?.let { courseCodes(uid)[it] }
        return NoteDto(
            id = row[Notes.id],
            courseId = course,
            courseCode = code,
            title = row[Notes.title],
            body = row[Notes.body],
            updatedAt = Instant.ofEpochMilli(row[Notes.updatedAt]).toString(),
        )
    }

    private fun requireGrade(uid: String, id: String): GradeDto {
        Grades.selectAll().where { (Grades.id eq id) and (Grades.userId eq uid) }.singleOrNull()
            ?: throw AppException(HttpStatusCode.NotFound, "Grade not found")
        return toGrade(id, courseCodeForGrade(uid, id))
    }

    private fun courseCodeForGrade(uid: String, id: String): String {
        val courseId = Grades.selectAll().where { Grades.id eq id }.single()[Grades.courseId]
        return courseCodes(uid)[courseId] ?: "—"
    }

    private fun toGrade(id: String, courseCode: String): GradeDto {
        val row = Grades.selectAll().where { Grades.id eq id }.single()
        return GradeDto(
            id = row[Grades.id],
            courseId = row[Grades.courseId],
            courseCode = courseCode,
            title = row[Grades.title],
            score = row[Grades.score],
            maxScore = row[Grades.maxScore],
            weight = row[Grades.weight],
        )
    }

    private fun insertCourse(id: String, uid: String, req: CourseRequest) {
        val fields = courseFields(req)
        Courses.insert { row ->
            row[Courses.id] = id
            row[userId] = uid
            row[code] = fields.code
            row[title] = fields.title
            row[instructor] = fields.instructor
            row[creditHours] = fields.creditHours
            row[color] = fields.color
        }
    }

    private data class CourseFields(
        val code: String,
        val title: String,
        val instructor: String,
        val creditHours: Int,
        val color: String,
    )

    private fun courseFields(req: CourseRequest): CourseFields {
        val hours = req.creditHours
        if (hours !in 1..6) throw AppException(HttpStatusCode.BadRequest, "Credit hours must be from 1 to 6")
        return CourseFields(
            code = req.code.bounded(2, 12, "Course code"),
            title = req.title.bounded(2, 120, "Course title"),
            instructor = req.instructor.bounded(2, 80, "Instructor"),
            creditHours = hours,
            color = colorOf(req.color),
        )
    }

    private data class AssignmentFields(
        val title: String,
        val details: String,
        val dueAt: Long,
        val priority: String,
        val status: String,
    )

    private fun assignmentFields(req: AssignmentRequest): AssignmentFields {
        val details = req.details.trim()
        if (details.length > 4000) throw AppException(HttpStatusCode.BadRequest, "Details are too long")
        return AssignmentFields(
            title = req.title.bounded(2, 120, "Title"),
            details = details,
            dueAt = isoToMillis(req.dueAt),
            priority = priorityOf(req.priority),
            status = statusOf(req.status.ifBlank { "TODO" }),
        )
    }

    private data class NoteFields(val title: String, val body: String)

    private fun noteFields(req: NoteRequest): NoteFields {
        val body = req.body.trim()
        if (body.isEmpty()) throw AppException(HttpStatusCode.BadRequest, "Write something in the note")
        if (body.length > 8000) throw AppException(HttpStatusCode.BadRequest, "Note is too long")
        return NoteFields(req.title.bounded(2, 120, "Title"), body)
    }

    private data class GradeFields(val title: String, val score: Double, val maxScore: Double, val weight: Double)

    private fun gradeFields(req: GradeRequest): GradeFields {
        if (!req.score.isFinite() || !req.maxScore.isFinite() || !req.weight.isFinite()) {
            throw AppException(HttpStatusCode.BadRequest, "Marks must be ordinary numbers")
        }
        if (req.maxScore <= 0.0) throw AppException(HttpStatusCode.BadRequest, "Maximum marks must be greater than 0")
        if (req.score < 0.0 || req.score > req.maxScore) {
            throw AppException(HttpStatusCode.BadRequest, "Score must sit between 0 and the maximum")
        }
        if (req.weight <= 0.0 || req.weight > 100.0) {
            throw AppException(HttpStatusCode.BadRequest, "Weight must be greater than 0 and at most 100")
        }
        return GradeFields(req.title.bounded(1, 80, "Title"), req.score, req.maxScore, req.weight)
    }

    private fun ResultRow.toUser() = UserDto(
        id = this[Users.id],
        name = this[Users.name],
        email = this[Users.email],
        program = this[Users.program],
        semester = this[Users.semester],
    )

    private fun ResultRow.toCourse() = CourseDto(
        id = this[Courses.id],
        code = this[Courses.code],
        title = this[Courses.title],
        instructor = this[Courses.instructor],
        creditHours = this[Courses.creditHours],
        color = this[Courses.color],
    )

    private fun String.bounded(min: Int, max: Int, label: String): String {
        val value = trim()
        if (value.length < min) throw AppException(HttpStatusCode.BadRequest, "$label is too short")
        if (value.length > max) throw AppException(HttpStatusCode.BadRequest, "$label is too long")
        return value
    }

    private fun emailOf(raw: String): String {
        val value = raw.trim().lowercase()
        if (value.length > 160 || !value.matches(EMAIL)) {
            throw AppException(HttpStatusCode.BadRequest, "Enter a valid email")
        }
        return value
    }

    private fun passwordOf(raw: String): String {
        if (raw.length < 6) throw AppException(HttpStatusCode.BadRequest, "Password must be at least 6 characters")
        if (raw.length > 72) throw AppException(HttpStatusCode.BadRequest, "Password must be at most 72 characters")
        return raw
    }

    private fun semesterOf(value: Int): Int {
        if (value !in 1..12) throw AppException(HttpStatusCode.BadRequest, "Semester must be from 1 to 12")
        return value
    }

    private fun colorOf(raw: String): String {
        val value = raw.trim()
        if (!value.matches(COLOR)) throw AppException(HttpStatusCode.BadRequest, "Pick a color like #1F6B4A")
        return value.uppercase()
    }

    private fun statusOf(raw: String): String {
        val value = raw.trim().uppercase()
        if (value !in STATUSES) {
            throw AppException(HttpStatusCode.BadRequest, "Status must be TODO, IN_PROGRESS, or DONE")
        }
        return value
    }

    private fun priorityOf(raw: String): String {
        val value = raw.trim().uppercase()
        if (value !in PRIORITIES) {
            throw AppException(HttpStatusCode.BadRequest, "Priority must be LOW, MEDIUM, or HIGH")
        }
        return value
    }

    private fun isoToMillis(raw: String): Long =
        try {
            Instant.parse(raw.trim()).toEpochMilli()
        } catch (_: Exception) {
            throw AppException(
                HttpStatusCode.BadRequest,
                "Due date must be an ISO-8601 timestamp, for example 2026-05-02T14:30:00Z",
            )
        }

    companion object {
        private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private val COLOR = Regex("^#[0-9A-Fa-f]{6}$")
        private val STATUSES = setOf("TODO", "IN_PROGRESS", "DONE")
        private val PRIORITIES = setOf("LOW", "MEDIUM", "HIGH")
    }
}
