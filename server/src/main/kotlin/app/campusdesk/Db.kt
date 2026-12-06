package app.campusdesk

import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.transactions.transaction
import java.io.File

object Users : Table("users") {
    val id = varchar("id", 36)
    val name = varchar("name", 80)
    val email = varchar("email", 160).uniqueIndex()
    val passwordHash = varchar("password_hash", 100)
    val program = varchar("program", 80)
    val semester = integer("semester")
    override val primaryKey = PrimaryKey(id)
}

object Courses : Table("courses") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36).index()
    val code = varchar("code", 16)
    val title = varchar("title", 140)
    val instructor = varchar("instructor", 80)
    val creditHours = integer("credit_hours")
    val color = varchar("color", 7)
    override val primaryKey = PrimaryKey(id)
}

object Assignments : Table("assignments") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36).index()
    val courseId = varchar("course_id", 36).index()
    val title = varchar("title", 140)
    val details = varchar("details", 4000)
    val dueAt = long("due_at")
    val priority = varchar("priority", 16)
    val status = varchar("status", 16)
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(id)
}

object Notes : Table("notes") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36).index()
    val courseId = varchar("course_id", 36).nullable().index()
    val title = varchar("title", 140)
    val body = text("body")
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(id)
}

object Grades : Table("grades") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36).index()
    val courseId = varchar("course_id", 36).index()
    val title = varchar("title", 80)
    val score = double("score")
    val maxScore = double("max_score")
    val weight = double("weight")
    override val primaryKey = PrimaryKey(id)
}

object DatabaseFactory {
    fun init(path: String) {
        File(path).parentFile?.mkdirs()
        Database.connect(
            url = "jdbc:sqlite:$path",
            driver = "org.sqlite.JDBC",
        )
        transaction {
            SchemaUtils.create(Users, Courses, Assignments, Notes, Grades)
        }
    }
}
