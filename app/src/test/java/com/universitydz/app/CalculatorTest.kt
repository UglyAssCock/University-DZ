package com.universitydz.app

import com.universitydz.app.calc.Calculator
import com.universitydz.app.calc.Goal
import com.universitydz.app.calc.ModuleGrades
import com.universitydz.app.calc.Weighting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {

    private fun module(
        td: Double?,
        exam: Double?,
        coefficient: Double = 1.0,
        credit: Int = 5,
        weighting: Weighting = Weighting.EXAM_60,
        retake: Double? = null,
    ) = ModuleGrades("$td$exam$coefficient$credit", "M", coefficient, credit, weighting, td, exam, retake)

    @Test
    fun moduleAverageFollowsWeighting() {
        assertEquals(12.4, module(10.0, 14.0).average!!, 1e-9)
        assertEquals(12.0, module(10.0, 14.0, weighting = Weighting.EXAM_50).average!!, 1e-9)
        assertEquals(14.0, module(null, 14.0, weighting = Weighting.EXAM_ONLY).average!!, 1e-9)
        assertNull(module(null, 14.0).average)
    }

    @Test
    fun retakeOnlyReplacesALowerExam() {
        assertEquals(12.0, module(12.0, 5.0, retake = 12.0).average!!, 1e-9)
        assertEquals(12.0, module(12.0, 12.0, retake = 3.0).average!!, 1e-9)
    }

    @Test
    fun exactlyTenPasses() {
        assertTrue(module(10.0, 10.0).passed)
        assertTrue(module(13.0, 8.0).passed)
    }

    @Test
    fun semesterCompensationGrantsAllCredits() {
        val passed = Calculator.semester(
            listOf(module(15.0, 15.0, 3.0, 18), module(6.0, 6.0, 1.0, 12)),
        )
        assertEquals(12.75, passed.average!!, 1e-9)
        assertEquals(30, passed.earnedCredits)

        val failed = Calculator.semester(
            listOf(module(12.0, 12.0, 1.0, 10), module(5.0, 5.0, 3.0, 20)),
        )
        assertFalse(failed.passed)
        assertEquals(10, failed.earnedCredits)
    }

    @Test
    fun unfinishedSemesterIsNotCompensated() {
        val result = Calculator.semester(listOf(module(15.0, 15.0, credit = 6), module(12.0, null, credit = 24)))
        assertFalse(result.complete)
        assertEquals(6, result.earnedCredits)
        assertEquals(30, result.totalCredits)
    }

    @Test
    fun yearAveragesSemestersAndCompensates() {
        val year = Calculator.year(
            Calculator.semester(listOf(module(12.0, 12.0, credit = 30))),
            Calculator.semester(listOf(module(8.0, 8.0, credit = 30))),
        )
        assertEquals(10.0, year.average!!, 1e-9)
        assertEquals(60, year.earnedCredits)
    }

    @Test
    fun moduleGoalGivesTheExamOrRetakeGrade() {
        // 0.4 * 7 + 0.6 * 12 = 10
        assertEquals(Goal.Needs(12.0, retake = false), Calculator.moduleGoal(module(7.0, null)))
        assertEquals(Goal.Needs(12.0, retake = true), Calculator.moduleGoal(module(7.0, 5.0)))
        // 0.4 * 8 + 0.6 * x = 10 needs 11.33, rounded up to the next quarter
        assertEquals(Goal.Needs(11.5, retake = false), Calculator.moduleGoal(module(8.0, null)))
        assertEquals(Goal.Reached, Calculator.moduleGoal(module(10.0, 10.0)))
        assertEquals(Goal.MissingContinuous, Calculator.moduleGoal(module(null, null)))
        assertEquals(
            Goal.Impossible,
            Calculator.moduleGoal(module(0.0, null, weighting = Weighting.EXAM_50).copy(continuous = -1.0)),
        )
    }

    @Test
    fun semesterGoalUsesCompensation() {
        // The finished module brings 14, so the other one only needs an average of 6.
        val modules = listOf(module(14.0, 14.0), module(6.0, null))
        assertEquals(Goal.Needs(6.0, retake = false), Calculator.semesterGoal(modules))
    }

    @Test
    fun semesterGoalSwitchesToRetakes() {
        val modules = listOf(module(11.0, 11.0), module(9.0, 4.0))
        // 11 + 0.4 * 9 + 0.6 * x = 20 needs 9
        assertEquals(Goal.Needs(9.0, retake = true), Calculator.semesterGoal(modules))
    }

    @Test
    fun semesterGoalEdges() {
        assertEquals(Goal.Reached, Calculator.semesterGoal(listOf(module(12.0, 12.0))))
        assertEquals(Goal.MissingContinuous, Calculator.semesterGoal(listOf(module(null, 12.0))))
        assertEquals(
            Goal.Impossible,
            Calculator.semesterGoal(listOf(module(1.0, 1.0, 9.0), module(10.0, null, 1.0))),
        )
    }
}
