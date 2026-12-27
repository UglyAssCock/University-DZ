package com.universitydz.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.universitydz.app.AppViewModel
import com.universitydz.app.CalculatorViewModel
import com.universitydz.app.R
import com.universitydz.app.UniversityApp
import com.universitydz.app.calc.Calculator
import com.universitydz.app.calc.Goal
import com.universitydz.app.calc.ModuleGrades
import com.universitydz.app.calc.SEMESTER_CREDITS
import com.universitydz.app.calc.SemesterResult
import com.universitydz.app.calc.Weighting
import com.universitydz.app.calc.YearResult
import com.universitydz.app.calc.isPass
import com.universitydz.app.ui.components.LabeledRow
import com.universitydz.app.ui.components.PressableCard
import com.universitydz.app.ui.components.ScreenTitle
import com.universitydz.app.ui.components.SectionTitle
import com.universitydz.app.ui.components.Segmented
import com.universitydz.app.ui.components.findActivity
import com.universitydz.app.ui.components.formatNumber
import com.universitydz.app.ui.components.joinFacts

/** Digits of equal width, so that columns of grades line up. */
private fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

@Composable
fun CalculatorTab(appViewModel: AppViewModel, viewModel: CalculatorViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    var semester by rememberSaveable { mutableIntStateOf(0) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    val modules = state.semesters[semester]
    val results = remember(state) { state.semesters.map(Calculator::semester) }
    val year = remember(results) { Calculator.year(results[0], results[1]) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ScreenTitle(R.string.tab_calculator) }
        item {
            Segmented(
                options = listOf(0, 1),
                selected = semester,
                onSelect = { semester = it },
                label = { stringResource(R.string.semester_n, it + 1) },
            )
        }
        item { SummaryCard(results[semester], year) }
        item {
            SectionTitle(stringResource(R.string.weighting))
            Segmented(
                options = listOf(Weighting.EXAM_60, Weighting.EXAM_50),
                selected = state.weighting,
                onSelect = viewModel::setWeighting,
                label = { it.label() },
            )
        }
        item { SectionTitle(stringResource(R.string.modules)) }
        if (modules.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.empty_modules),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(modules, key = { it.id }) { module ->
            ModuleGradeRow(module, Modifier.animateItem()) { editingId = module.id }
        }
        item {
            FilledTonalButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(stringResource(R.string.add_module), Modifier.padding(start = 8.dp))
            }
        }
        if (modules.isNotEmpty()) {
            item {
                SectionTitle(stringResource(R.string.predictor))
                val unlocked = System.currentTimeMillis() < (settings?.predictorUnlockedUntil ?: 0)
                if (unlocked) Predictions(modules) else LockedPredictor(appViewModel::unlockPredictor)
            }
        }
    }

    val editing = modules.find { it.id == editingId }
    if (adding || editing != null) {
        ModuleEditor(
            module = editing,
            defaultWeighting = state.weighting,
            onSave = { viewModel.save(semester, it) },
            onDelete = { viewModel.delete(semester, it) },
            onDismiss = {
                adding = false
                editingId = null
            },
        )
    }
}

@Composable
fun Weighting.label(): String = stringResource(
    when (this) {
        Weighting.EXAM_60 -> R.string.weight_60
        Weighting.EXAM_50 -> R.string.weight_50
        Weighting.EXAM_ONLY -> R.string.weight_exam
    },
)

@Composable
private fun averageColor(average: Double?): Color = when {
    average == null -> MaterialTheme.colorScheme.outline
    isPass(average) -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.error
}

private fun averageText(average: Double?): String = average?.let { formatNumber(it, 2) } ?: "–"

@Composable
private fun SummaryCard(semester: SemesterResult, year: YearResult) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val provisional = semester.average != null && !semester.complete
            Text(
                stringResource(if (provisional) R.string.provisional_average else R.string.semester_average),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                averageText(semester.average),
                style = MaterialTheme.typography.displayMedium.tabular(),
                color = averageColor(semester.average),
            )
            LabeledRow(stringResource(R.string.credits)) {
                Credits(semester.earnedCredits, SEMESTER_CREDITS)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LabeledRow(stringResource(R.string.annual_average)) {
                Text(
                    averageText(year.average),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = averageColor(year.average),
                )
                Credits(year.earnedCredits, 2 * SEMESTER_CREDITS)
            }
            if (semester.totalCredits > 0 && semester.totalCredits != SEMESTER_CREDITS) {
                Text(
                    stringResource(R.string.credits_warning, semester.totalCredits),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

@Composable
private fun Credits(earned: Int, total: Int) {
    Text(
        stringResource(R.string.credits_of, earned, total),
        style = MaterialTheme.typography.titleMedium.tabular(),
    )
}

@Composable
private fun ModuleGradeRow(module: ModuleGrades, modifier: Modifier = Modifier, onClick: () -> Unit) {
    PressableCard(onClick, modifier) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    module.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    joinFacts(
                        stringResource(R.string.module_meta, compactNumber(module.coefficient), module.credit),
                        module.weighting.label(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                averageText(module.average),
                style = MaterialTheme.typography.titleLarge.tabular(),
                color = averageColor(module.average),
            )
        }
    }
}

@Composable
private fun LockedPredictor(onUnlocked: () -> Unit) {
    val activity = LocalContext.current.findActivity()
    var loading by remember { mutableStateOf(false) }
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.predictor_body), style = MaterialTheme.typography.bodyLarge)
            Button(
                onClick = {
                    loading = true
                    (activity.application as UniversityApp).ads.showRewarded(activity) { granted ->
                        loading = false
                        if (granted) onUnlocked()
                    }
                },
                enabled = !loading,
            ) {
                Text(stringResource(if (loading) R.string.ad_loading else R.string.predictor_unlock))
            }
        }
    }
}

@Composable
private fun Predictions(modules: List<ModuleGrades>) {
    val semesterGoal = remember(modules) { Calculator.semesterGoal(modules) }
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (semesterGoal) {
                Goal.Reached -> Text(
                    stringResource(R.string.predict_semester_done),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Goal.Impossible -> Text(
                    stringResource(R.string.predict_semester_impossible),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Goal.MissingContinuous -> Text(
                    stringResource(R.string.predict_semester_need_td),
                    style = MaterialTheme.typography.bodyLarge,
                )
                is Goal.Needs -> LabeledRow(
                    stringResource(
                        if (semesterGoal.retake) {
                            R.string.predict_semester_retake
                        } else {
                            R.string.predict_semester_exam
                        },
                    ),
                ) {
                    Text(
                        gradeText(semesterGoal.grade),
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                stringResource(R.string.predict_modules_header),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            modules.forEach { module -> ModulePrediction(module) }
        }
    }
}

@Composable
private fun ModulePrediction(module: ModuleGrades) {
    val goal = remember(module) { Calculator.moduleGoal(module) }
    LabeledRow(module.name) {
        Text(
            when (goal) {
                Goal.Reached -> stringResource(R.string.predict_module_done)
                Goal.Impossible -> stringResource(R.string.predict_module_impossible)
                Goal.MissingContinuous -> stringResource(R.string.predict_module_need_td)
                is Goal.Needs -> stringResource(
                    if (goal.retake) R.string.predict_module_retake else R.string.predict_module_exam,
                ) + " " + gradeText(goal.grade)
            },
            style = MaterialTheme.typography.labelLarge.tabular(),
            color = when (goal) {
                Goal.Reached -> MaterialTheme.colorScheme.primary
                Goal.Impossible -> MaterialTheme.colorScheme.error
                Goal.MissingContinuous -> MaterialTheme.colorScheme.onSurfaceVariant
                is Goal.Needs -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

// U+2068 and U+2069 keep "11,5/20" in this order inside Arabic text.
private fun gradeText(grade: Double) = "\u2068${compactNumber(grade)}/20\u2069"

/** 3 rather than 3,0, but 1,5 and 11,25 in full. */
fun compactNumber(value: Double): String =
    formatNumber(value, 2).trimEnd('0').trimEnd(',')
