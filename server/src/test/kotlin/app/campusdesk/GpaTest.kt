package app.campusdesk

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GpaTest {
    @Test
    fun bands() {
        assertEquals(4.0, Gpa.pointsForPercentage(85.0))
        assertEquals(4.0, Gpa.pointsForPercentage(100.0))
        assertEquals(3.7, Gpa.pointsForPercentage(84.99))
        assertEquals(3.7, Gpa.pointsForPercentage(80.0))
        assertEquals(3.3, Gpa.pointsForPercentage(75.0))
        assertEquals(3.0, Gpa.pointsForPercentage(70.0))
        assertEquals(2.7, Gpa.pointsForPercentage(65.0))
        assertEquals(2.3, Gpa.pointsForPercentage(60.0))
        assertEquals(2.0, Gpa.pointsForPercentage(55.0))
        assertEquals(1.0, Gpa.pointsForPercentage(50.0))
        assertEquals(0.0, Gpa.pointsForPercentage(49.99))
    }

    @Test
    fun weightedPercentage() {
        assertNull(Gpa.percentage(emptyList()))
        assertEquals(90.0, Gpa.percentage(listOf(Mark(90.0, 100.0, 100.0))))
        val mixed = Gpa.percentage(
            listOf(
                Mark(17.0, 20.0, 10.0),
                Mark(18.0, 20.0, 10.0),
                Mark(34.0, 40.0, 30.0),
            ),
        )
        assertEquals(86.0, mixed!!, 0.02)
        assertEquals(4.0, Gpa.pointsForPercentage(mixed))
    }

    @Test
    fun creditWeightedMean() {
        assertNull(Gpa.combine(emptyList()))
        val gpa = Gpa.combine(listOf(4.0 to 3, 3.0 to 3, 3.7 to 3, 3.3 to 3))
        assertEquals(3.5, gpa)
    }
}
