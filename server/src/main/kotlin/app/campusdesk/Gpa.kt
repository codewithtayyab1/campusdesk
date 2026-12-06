package app.campusdesk

import kotlin.math.round

/** One entered mark. `weight` is that item's share of the course, usually out of 100. */
data class Mark(val score: Double, val maxScore: Double, val weight: Double)

/**
 * Semester GPA used by CampusDesk.
 *
 * A course percentage is the weighted average of its marks. That percentage is rounded
 * to two decimals, mapped onto the band below, then combined across courses by credit hours.
 * Courses with no marks are left out. This is a teaching scale, not an official transcript.
 */
object Gpa {
    val scale: List<ScaleBandDto> = listOf(
        ScaleBandDto("85 and above", 4.0),
        ScaleBandDto("80 – 84.99", 3.7),
        ScaleBandDto("75 – 79.99", 3.3),
        ScaleBandDto("70 – 74.99", 3.0),
        ScaleBandDto("65 – 69.99", 2.7),
        ScaleBandDto("60 – 64.99", 2.3),
        ScaleBandDto("55 – 59.99", 2.0),
        ScaleBandDto("50 – 54.99", 1.0),
        ScaleBandDto("Below 50", 0.0),
    )

    fun round2(value: Double): Double = round(value * 100.0) / 100.0

    fun percentage(marks: List<Mark>): Double? {
        if (marks.isEmpty()) return null
        val weight = marks.sumOf { it.weight }
        if (weight <= 0.0) return null
        val earned = marks.sumOf { (it.score / it.maxScore) * it.weight }
        return round2(earned / weight * 100.0)
    }

    fun pointsForPercentage(percentage: Double): Double {
        val band = round2(percentage)
        return when {
            band >= 85.0 -> 4.0
            band >= 80.0 -> 3.7
            band >= 75.0 -> 3.3
            band >= 70.0 -> 3.0
            band >= 65.0 -> 2.7
            band >= 60.0 -> 2.3
            band >= 55.0 -> 2.0
            band >= 50.0 -> 1.0
            else -> 0.0
        }
    }

    /** `courses` is points to credit hours. */
    fun combine(courses: List<Pair<Double, Int>>): Double? {
        val credits = courses.sumOf { it.second }
        if (credits == 0) return null
        val total = courses.sumOf { it.first * it.second }
        return round2(total / credits)
    }
}
