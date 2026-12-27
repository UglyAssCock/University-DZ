package com.universitydz.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.universitydz.app.AppViewModel
import com.universitydz.app.R
import com.universitydz.app.data.PdfItem
import com.universitydz.app.ui.components.DocumentActions
import com.universitydz.app.ui.components.DocumentRow
import com.universitydz.app.ui.components.EmptyState
import com.universitydz.app.ui.components.ScreenTitle
import com.universitydz.app.ui.components.formatSize

@Composable
fun FavoritesTab(viewModel: AppViewModel, actions: DocumentActions) {
    val library by viewModel.library.collectAsStateWithLifecycle()
    SavedList(
        title = R.string.tab_favorites,
        emptyTitle = R.string.empty_favorites_title,
        emptyBody = R.string.empty_favorites_body,
        items = library.favorites,
        actions = actions,
        canDelete = false,
    )
}

@Composable
fun OfflineTab(viewModel: AppViewModel, actions: DocumentActions) {
    val library by viewModel.library.collectAsStateWithLifecycle()
    SavedList(
        title = R.string.tab_offline,
        emptyTitle = R.string.empty_offline_title,
        emptyBody = R.string.empty_offline_body,
        items = library.downloads,
        actions = actions,
        canDelete = true,
    )
}

@Composable
private fun SavedList(
    @StringRes title: Int,
    @StringRes emptyTitle: Int,
    @StringRes emptyBody: Int,
    items: List<PdfItem>,
    actions: DocumentActions,
    canDelete: Boolean,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ScreenTitle(title) }
        if (items.isEmpty()) {
            item { EmptyState(emptyTitle, emptyBody) }
        } else if (canDelete) {
            item {
                Text(
                    pluralStringResource(R.plurals.documents, items.size, items.size) +
                        " · " + formatSize(items.sumOf { it.size }),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(items, key = { it.id }) { item ->
            DocumentRow(item, actions, Modifier.animateItem(), showModule = true, canDelete = canDelete)
        }
    }
}
