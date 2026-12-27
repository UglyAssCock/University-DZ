package com.universitydz.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.universitydz.app.AppViewModel
import com.universitydz.app.R
import com.universitydz.app.UniversityApp
import com.universitydz.app.data.Category
import com.universitydz.app.data.Level
import com.universitydz.app.data.PdfItem
import com.universitydz.app.ui.components.BackTopBar
import com.universitydz.app.ui.components.DocumentActions
import com.universitydz.app.ui.components.DocumentRow
import com.universitydz.app.ui.components.EmptyState
import com.universitydz.app.ui.components.SectionTitle
import com.universitydz.app.ui.components.findActivity
import com.universitydz.app.ui.components.formatSize
import com.universitydz.app.ui.components.joinFacts
import com.universitydz.app.ui.theme.isArabic

@Composable
fun ModuleScreen(
    viewModel: AppViewModel,
    domain: String,
    semester: String,
    module: String,
    actions: DocumentActions,
    onBack: () -> Unit,
) {
    val all by viewModel.items.collectAsStateWithLifecycle()
    val groups = remember(all, domain, semester, module) {
        all.orEmpty()
            .filter { it.domain == domain && it.semester == semester && it.module == module }
            .sortedWith(compareByDescending<PdfItem> { it.year.orEmpty() }.thenBy { it.title })
            .groupBy { Category.of(it) }
            .toSortedMap()
    }
    val documents = groups.values.flatten()
    var chosen by rememberSaveable { mutableStateOf<Category?>(null) }
    val filter = chosen?.takeIf { it in groups }
    val missing = documents.filter { it.id !in actions.downloaded }
    val level = Level.entries.find { entry -> entry.semesters.any { it.code == semester } }
    val number = level?.semesters?.find { it.code == semester }?.number ?: 1

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackTopBar(
                title = documents.firstOrNull()?.moduleName(isArabic) ?: module,
                subtitle = joinFacts(domain, level?.code, stringResource(R.string.semester_n, number)),
                onBack = onBack,
            )
        },
        bottomBar = {
            if (missing.size > 1) {
                DownloadAllBar(
                    size = formatSize(missing.sumOf { it.size }),
                    busy = missing.any { it.id in actions.progress },
                    onUnlocked = { viewModel.download(missing) },
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (groups.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (listOf(null) + groups.keys).forEach { category ->
                        FilterChip(
                            selected = category == filter,
                            onClick = { chosen = category },
                            label = { Text(stringResource(category?.label ?: R.string.all)) },
                        )
                    }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (groups.isEmpty() && all != null) {
                    item { EmptyState(R.string.empty_semester_title, R.string.empty_semester_body) }
                }
                groups.filterKeys { filter == null || it == filter }.forEach { (category, entries) ->
                    item(key = category.name) { SectionTitle(stringResource(category.label)) }
                    items(entries, key = { it.id }) { DocumentRow(it, actions) }
                }
            }
        }
    }
}

@Composable
private fun DownloadAllBar(size: String, busy: Boolean, onUnlocked: () -> Unit) {
    val activity = LocalContext.current.findActivity()
    var asking by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }

    FilledTonalButton(
        onClick = { asking = true },
        enabled = !busy && !loading,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(stringResource(if (loading) R.string.ad_loading else R.string.download_all, size))
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.download_all_title)) },
            text = { Text(stringResource(R.string.download_all_body, size)) },
            confirmButton = {
                Button(
                    onClick = {
                        asking = false
                        loading = true
                        (activity.application as UniversityApp).ads.showRewarded(activity) { granted ->
                            loading = false
                            if (granted) onUnlocked()
                        }
                    },
                ) {
                    Text(stringResource(R.string.watch_ad))
                }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
