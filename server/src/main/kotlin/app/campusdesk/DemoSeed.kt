package app.campusdesk

import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

object DemoSeed {
    const val EMAIL = "demo@campusdesk.app"
    const val PASSWORD = "demo1234"

    fun seedIfEmpty() {
        val empty = transaction { Users.selectAll().count() == 0L }
        if (!empty) return
        transaction {
            val userId = UUID.randomUUID().toString()
            Users.insert { row ->
                row[id] = userId
                row[name] = "Ayesha Khan"
                row[email] = EMAIL
                row[passwordHash] = Passwords.hash(PASSWORD)
                row[program] = "BS Computer Science"
                row[semester] = 5
            }
            val ds = course(userId, "CS201", "Data Structures", "Dr. Hina Qureshi", 3, "#1F6B4A")
            val os = course(userId, "CS301", "Operating Systems", "Dr. Faraz Ahmed", 3, "#C4552A")
            val db = course(userId, "CS310", "Database Systems", "Ms. Sara Malik", 3, "#2C4A6E")
            val math = course(userId, "MT204", "Discrete Mathematics", "Dr. Imran Shah", 3, "#8A5A2A")

            val now = System.currentTimeMillis()
            val day = 86_400_000L
            task(userId, os, "Scheduling lab report", "Trace FCFS, SJF, and round robin on the worksheet from lab 6. Include the Gantt chart.", now + day, "HIGH", "IN_PROGRESS", now)
            task(userId, ds, "AVL rotation worksheet", "Insert the given keys and show each single and double rotation.", now + 3 * day, "MEDIUM", "TODO", now)
            task(userId, db, "Library schema to 3NF", "Start from the flat loan sheet and finish in third normal form. Name every key.", now + 5 * day, "LOW", "TODO", now)
            task(userId, math, "Problem set 4", "Relations, equivalence classes, and the two proof questions at the end.", now - day, "HIGH", "TODO", now)
            task(userId, ds, "Recursion reflection", "Half a page on where the tree code stopped being obvious.", now - 2 * day, "LOW", "DONE", now)

            note(userId, os, "Process and thread", "A process owns the address space. A thread shares it and keeps its own stack and registers. Context switches between threads in one process are cheaper.", now)
            note(userId, db, "Normal forms, said plainly", "1NF: no repeating groups. 2NF: every non-key column depends on the whole key. 3NF: non-key columns do not depend on each other.", now - 3_600_000)
            note(userId, null, "Questions for the viva", "Why is the phone not the source of truth? Where is the password stored? What happens if weights do not add up to 100?", now - 7_200_000)

            grade(userId, ds, "Quiz 1", 17.0, 20.0, 10.0)
            grade(userId, ds, "Homework", 18.0, 20.0, 10.0)
            grade(userId, ds, "Midterm", 34.0, 40.0, 30.0)
            grade(userId, os, "Quiz 1", 14.0, 20.0, 10.0)
            grade(userId, os, "Midterm", 28.0, 40.0, 30.0)
            grade(userId, db, "Quiz 1", 16.0, 20.0, 10.0)
            grade(userId, db, "Schema project", 42.0, 50.0, 20.0)
            grade(userId, math, "Quiz 1", 15.0, 20.0, 15.0)
            grade(userId, math, "Midterm", 30.0, 40.0, 30.0)
        }
        println("Seeded demo account  $EMAIL  /  $PASSWORD")
    }

    private fun course(userId: String, code: String, title: String, instructor: String, hours: Int, color: String): String {
        val id = UUID.randomUUID().toString()
        Courses.insert { row ->
            row[Courses.id] = id
            row[Courses.userId] = userId
            row[Courses.code] = code
            row[Courses.title] = title
            row[Courses.instructor] = instructor
            row[creditHours] = hours
            row[Courses.color] = color
        }
        return id
    }

    private fun task(
        userId: String,
        courseId: String,
        title: String,
        details: String,
        dueAt: Long,
        priority: String,
        status: String,
        createdAt: Long,
    ) {
        Assignments.insert { row ->
            row[id] = UUID.randomUUID().toString()
            row[Assignments.userId] = userId
            row[Assignments.courseId] = courseId
            row[Assignments.title] = title
            row[Assignments.details] = details
            row[Assignments.dueAt] = dueAt
            row[Assignments.priority] = priority
            row[Assignments.status] = status
            row[Assignments.createdAt] = createdAt
        }
    }

    private fun note(userId: String, courseId: String?, title: String, body: String, updatedAt: Long) {
        Notes.insert { row ->
            row[id] = UUID.randomUUID().toString()
            row[Notes.userId] = userId
            row[Notes.courseId] = courseId
            row[Notes.title] = title
            row[Notes.body] = body
            row[Notes.updatedAt] = updatedAt
        }
    }

    private fun grade(userId: String, courseId: String, title: String, score: Double, maxScore: Double, weight: Double) {
        Grades.insert { row ->
            row[id] = UUID.randomUUID().toString()
            row[Grades.userId] = userId
            row[Grades.courseId] = courseId
            row[Grades.title] = title
            row[Grades.score] = score
            row[Grades.maxScore] = maxScore
            row[Grades.weight] = weight
        }
    }
}
