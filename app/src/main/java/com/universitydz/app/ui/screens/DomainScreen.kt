package com.universitydz.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.universitydz.app.AppViewModel
import com.universitydz.app.R
import com.universitydz.app.ads.BannerAd
import com.universitydz.app.data.Category
import com.universitydz.app.data.Domain
import com.universitydz.app.data.Level
import com.universitydz.app.data.PdfItem
import com.universitydz.app.ui.components.BackTopBar
import com.universitydz.app.ui.components.EmptyState
import com.universitydz.app.ui.components.PressableCard
import com.universitydz.app.ui.components.Segmented
import com.universitydz.app.ui.theme.isArabic

/** Level and semester pickers above the list of modules. */
@Composable
fun DomainScreen(
    viewModel: AppViewModel,
    domain: Domain,
    onModule: (PdfItem) -> Unit,
    onBack: () -> Unit,
) {
    val all by viewModel.items.collectAsStateWithLifecycle()
    val items = remember(all, domain) { all.orEmpty().filter { it.domain == domain.code } }

    var chosenLevel by rememberSaveable { mutableStateOf<Level?>(null) }
    var second by rememberSaveable { mutableStateOf<Boolean?>(null) }
    // Until the student chooses, start at the first semester that has something to read.
    val level = chosenLevel
        ?: Level.entries.find { entry -> items.any { it.level == entry.code } }
        ?: Level.L1
    val semester = when (second) {
        null -> level.semesters.find { entry -> items.any { it.semester == entry.code } }
            ?: level.semesters.first()
        else -> level.semesters[if (second == true) 1 else 0]
    }
    val modules = remember(items, semester) {
        items.filter { it.semester == semester.code }
            .groupBy { it.module }
            .values
            .sortedBy { it.first().module.lowercase() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackTopBar(
                title = stringResource(domain.label),
                subtitle = pluralStringResource(R.plurals.documents, items.size, items.size),
                onBack = onBack,
            )
        },
        bottomBar = { BannerAd(Modifier.navigationBarsPadding()) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Segmented(
                    options = Level.entries,
                    selected = level,
                    onSelect = {
                        chosenLevel = it
                        second = null
                    },
                    label = { it.code },
                )
                Segmented(
                    options = level.semesters,
                    selected = semester,
                    onSelect = {
                        chosenLevel = level
                        second = it == level.semesters[1]
                    },
                    label = { stringResource(R.string.semester_n, it.number) },
                )
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (modules.isEmpty() && all != null) {
                    item { EmptyState(R.string.empty_semester_title, R.string.empty_semester_body) }
                }
                items(modules, key = { it.first().module }) { documents ->
                    ModuleRow(documents) { onModule(documents.first()) }
                }
            }
        }
    }
}

@Composable
private fun ModuleRow(documents: List<PdfItem>, onClick: () -> Unit) {
    val categories = remember(documents) {
        documents.groupingBy { Category.of(it) }.eachCount().toSortedMap()
    }
    PressableCard(onClick) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    documents.first().moduleName(isArabic),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    categories.map { (category, count) -> "${stringResource(category.label)} ($count)" }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}
