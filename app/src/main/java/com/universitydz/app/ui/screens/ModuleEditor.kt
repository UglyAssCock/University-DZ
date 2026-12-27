package com.universitydz.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.universitydz.app.R
import com.universitydz.app.calc.MAX_GRADE
import com.universitydz.app.calc.ModuleGrades
import com.universitydz.app.calc.SEMESTER_CREDITS
import com.universitydz.app.calc.Weighting
import com.universitydz.app.ui.components.Segmented
import java.util.UUID
import kotlinx.coroutines.launch

/** Accepts 12.5 and 12,5, and digits typed with an Arabic keyboard. */
internal fun parseNumber(text: String): Double? =
    text.trim()
        .map { c -> if (c.isDigit()) '0' + c.digitToInt() else if (c == ',' || c == '٫') '.' else c }
        .joinToString("")
        .toDoubleOrNull()

private fun isValidGrade(text: String) =
    text.isBlank() || parseNumber(text)?.let { it in 0.0..MAX_GRADE } == true

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleEditor(
    module: ModuleGrades?,
    defaultWeighting: Weighting,
    onSave: (ModuleGrades) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    fun text(value: Double?) = value?.let(::compactNumber).orEmpty()
    var name by rememberSaveable { mutableStateOf(module?.name.orEmpty()) }
    var coefficient by rememberSaveable { mutableStateOf(text(module?.coefficient)) }
    var credit by rememberSaveable { mutableStateOf(module?.credit?.toString().orEmpty()) }
    var weighting by rememberSaveable { mutableStateOf(module?.weighting ?: defaultWeighting) }
    var continuous by rememberSaveable { mutableStateOf(text(module?.continuous)) }
    var exam by rememberSaveable { mutableStateOf(text(module?.exam)) }
    var retake by rememberSaveable { mutableStateOf(text(module?.retake)) }

    val coefficientValue = parseNumber(coefficient)?.takeIf { it > 0 && it <= 20 }
    val creditValue = parseNumber(credit)?.takeIf { it % 1 == 0.0 && it in 0.0..SEMESTER_CREDITS.toDouble() }?.toInt()
    val valid = name.isNotBlank() && coefficientValue != null && creditValue != null &&
        isValidGrade(continuous) && isValidGrade(exam) && isValidGrade(retake)

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // The sheet slides away before it leaves the screen.
    fun close(action: () -> Unit) {
        action()
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (module == null) R.string.add_module else R.string.edit_module),
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.module_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(
                    coefficient, { coefficient = it }, stringResource(R.string.coefficient),
                    isError = coefficient.isNotEmpty() && coefficientValue == null, Modifier.weight(1f),
                )
                NumberField(
                    credit, { credit = it }, stringResource(R.string.credit),
                    isError = credit.isNotEmpty() && creditValue == null, Modifier.weight(1f),
                )
            }
            Segmented(
                options = Weighting.entries,
                selected = weighting,
                onSelect = { weighting = it },
                label = { it.label() },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (weighting != Weighting.EXAM_ONLY) {
                    NumberField(
                        continuous, { continuous = it }, stringResource(R.string.td_grade),
                        isError = !isValidGrade(continuous), Modifier.weight(1f),
                    )
                }
                NumberField(
                    exam, { exam = it }, stringResource(R.string.exam_grade),
                    isError = !isValidGrade(exam), Modifier.weight(1f),
                )
            }
            NumberField(
                retake, { retake = it }, stringResource(R.string.retake_grade),
                isError = !isValidGrade(retake), Modifier.fillMaxWidth(), last = true,
            )
            Text(
                stringResource(R.string.grade_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (module != null) {
                    TextButton(onClick = { close { onDelete(module.id) } }) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                Button(
                    onClick = {
                        close {
                            onSave(
                                ModuleGrades(
                                    id = module?.id ?: UUID.randomUUID().toString(),
                                    name = name.trim(),
                                    coefficient = coefficientValue ?: 1.0,
                                    credit = creditValue ?: 0,
                                    weighting = weighting,
                                    continuous = parseNumber(continuous),
                                    exam = parseNumber(exam),
                                    retake = parseNumber(retake),
                                ),
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = valid,
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    last: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(6)) },
        modifier = modifier,
        label = { Text(label, maxLines = 1) },
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
    )
}
