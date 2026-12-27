package com.universitydz.app.calc

import kotlin.math.max
import kotlinx.serialization.Serializable

const val PASS_MARK = 10.0
const val MAX_GRADE = 20.0
const val SEMESTER_CREDITS = 30

enum class Weighting(val exam: Double) {
    EXAM_60(0.6),
    EXAM_50(0.5),
    EXAM_ONLY(1.0),
    ;

    val continuous: Double get() = 1 - exam
}

@Serializable
data class ModuleGrades(
    val id: String,
    val name: String,
    val coefficient: Double = 1.0,
    val credit: Int = 1,
    val weighting: Weighting = Weighting.EXAM_60,
    val continuous: Double? = null,
    val exam: Double? = null,
    val retake: Double? = null,
) {
    /** The retake replaces the exam grade when it is better. */
    val bestExam: Double?
        get() = if (exam != null && retake != null) max(exam, retake) else exam ?: retake

    val needsContinuous: Boolean get() = weighting != Weighting.EXAM_ONLY && continuous == null

    val average: Double? get() = bestExam?.let(::averageWith)

    val passed: Boolean get() = average?.let(::isPass) == true

    /** Average if the exam part were [grade]. Null while the TD-TP grade is missing. */
    fun averageWith(grade: Double): Double? {
        if (weighting == Weighting.EXAM_ONLY) return grade
        return continuous?.let { it * weighting.continuous + grade * weighting.exam }
    }
}

@Serializable
data class CalculatorState(
    val weighting: Weighting = Weighting.EXAM_60,
    val semesters: List<List<ModuleGrades>> = listOf(emptyList(), emptyList()),
)

data class SemesterResult(
    /** Average of the modules that already have one. */
    val average: Double?,
    /** False while at least one module has no average yet. */
    val complete: Boolean,
    val earnedCredits: Int,
    val totalCredits: Int,
) {
    val passed: Boolean get() = complete && average != null && isPass(average)
}

data class YearResult(val average: Double?, val earnedCredits: Int, val totalCredits: Int)

/** What it takes to reach 10/20. */
sealed interface Goal {
    /** Already at 10 or above whatever happens next. */
    data object Reached : Goal

    /** Below 10 even with 20. */
    data object Impossible : Goal

    /** The TD-TP grade is needed first. */
    data object MissingContinuous : Goal

    data class Needs(val grade: Double, val retake: Boolean) : Goal
}

// Grades like 0.6 * 10 + 0.4 * 10 can land a hair under 10 in floating point.
private const val EPSILON = 1e-9

fun isPass(average: Double): Boolean = average >= PASS_MARK - EPSILON

object Calculator {

    fun semester(modules: List<ModuleGrades>): SemesterResult {
        val average = weightedAverage(modules) { it.average }
        val complete = modules.isNotEmpty() && modules.all { it.average != null }
        val total = modules.sumOf { it.credit }
        // At 10 or above, compensation grants every credit of the semester.
        val earned = if (complete && average != null && isPass(average)) {
            total
        } else {
            modules.filter { it.passed }.sumOf { it.credit }
        }
        return SemesterResult(average, complete, earned, total)
    }

    fun year(first: SemesterResult, second: SemesterResult): YearResult {
        val total = first.totalCredits + second.totalCredits
        val average = if (first.average != null && second.average != null) {
            (first.average + second.average) / 2
        } else {
            null
        }
        val compensated = first.complete && second.complete && average != null && isPass(average)
        val earned = if (compensated) total else first.earnedCredits + second.earnedCredits
        return YearResult(average, earned, total)
    }

    /** Exam or retake grade that brings one module to 10. */
    fun moduleGoal(module: ModuleGrades): Goal = when {
        module.passed -> Goal.Reached
        module.needsContinuous -> Goal.MissingContinuous
        else -> goal(retake = module.exam != null) { module.averageWith(it) ?: 0.0 }
    }

    /**
     * The same grade, in every exam still to come, that brings the semester to 10. When all exams
     * are done, the same grade in the retake of every failed module.
     */
    fun semesterGoal(modules: List<ModuleGrades>): Goal {
        if (modules.isEmpty() || modules.any { it.needsContinuous }) return Goal.MissingContinuous
        val pending = modules.filter { it.bestExam == null }
        val retake = pending.isEmpty()
        val open = if (retake) modules.filterNot { it.passed } else pending
        return goal(retake) { grade ->
            weightedAverage(modules) { module ->
                if (module in open) {
                    module.averageWith(max(grade, module.bestExam ?: 0.0))
                } else {
                    module.average
                }
            } ?: 0.0
        }
    }

    private inline fun weightedAverage(
        modules: List<ModuleGrades>,
        average: (ModuleGrades) -> Double?,
    ): Double? {
        var sum = 0.0
        var coefficients = 0.0
        for (module in modules) {
            val value = average(module) ?: continue
            sum += value * module.coefficient
            coefficients += module.coefficient
        }
        return if (coefficients > 0) sum / coefficients else null
    }

    /** Smallest quarter point for which [averageFor], which never decreases, reaches 10. */
    private inline fun goal(retake: Boolean, averageFor: (Double) -> Double): Goal {
        if (isPass(averageFor(0.0))) return Goal.Reached
        if (!isPass(averageFor(MAX_GRADE))) return Goal.Impossible
        for (step in 1..(MAX_GRADE * 4).toInt()) {
            if (isPass(averageFor(step / 4.0))) return Goal.Needs(step / 4.0, retake)
        }
        return Goal.Impossible
    }
}
