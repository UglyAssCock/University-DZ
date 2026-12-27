package com.universitydz.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.universitydz.app.calc.CalculatorState
import com.universitydz.app.calc.ModuleGrades
import com.universitydz.app.calc.Weighting
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {

    private val store = (application as UniversityApp).calculator

    val state: StateFlow<CalculatorState> =
        store.data.stateIn(viewModelScope, SharingStarted.Eagerly, CalculatorState())

    /** Applies to new modules and to existing ones, except those graded on the exam alone. */
    fun setWeighting(weighting: Weighting) = update { state ->
        state.copy(
            weighting = weighting,
            semesters = state.semesters.map { modules ->
                modules.map {
                    if (it.weighting == Weighting.EXAM_ONLY) it else it.copy(weighting = weighting)
                }
            },
        )
    }

    /** Adds [module], or replaces the one with the same id. */
    fun save(semester: Int, module: ModuleGrades) = updateSemester(semester) { modules ->
        if (modules.any { it.id == module.id }) {
            modules.map { if (it.id == module.id) module else it }
        } else {
            modules + module
        }
    }

    fun delete(semester: Int, id: String) = updateSemester(semester) { modules ->
        modules.filterNot { it.id == id }
    }

    private fun updateSemester(semester: Int, change: (List<ModuleGrades>) -> List<ModuleGrades>) =
        update { state ->
            state.copy(
                semesters = state.semesters.mapIndexed { index, modules ->
                    if (index == semester) change(modules) else modules
                },
            )
        }

    private fun update(change: (CalculatorState) -> CalculatorState) {
        viewModelScope.launch { store.updateData { change(it) } }
    }
}
