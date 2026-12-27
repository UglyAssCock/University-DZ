package com.universitydz.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.universitydz.app.R
import com.universitydz.app.data.Category
import com.universitydz.app.data.Domain
import com.universitydz.app.data.PdfItem
import com.universitydz.app.data.badge
import com.universitydz.app.ui.theme.isArabic
import com.universitydz.app.ui.theme.tint

/** What every document list needs to know and do. */
class DocumentActions(
    val favorites: Set<String>,
    val downloaded: Set<String>,
    val progress: Map<String, Float>,
    val onOpen: (PdfItem) -> Unit,
    val onFavorite: (PdfItem) -> Unit,
    val onDownload: (PdfItem) -> Unit,
    val onDelete: (PdfItem) -> Unit,
)

@Composable
fun DocumentRow(
    item: PdfItem,
    actions: DocumentActions,
    modifier: Modifier = Modifier,
    showModule: Boolean = false,
    canDelete: Boolean = false,
) {
    PressableCard(onClick = { actions.onOpen(item) }, modifier = modifier) {
        Row(
            Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // Inside a module the heading already names the category, except for exams,
                // where papers and corrections are listed together.
                if (showModule || Category.of(item) == Category.EXAMS) {
                    Text(
                        joinFacts(
                            stringResource(item.badge()),
                            item.moduleName(isArabic).takeIf { showModule },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = Domain.of(item.domain).tint().content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    joinFacts(
                        item.university,
                        item.year,
                        item.pages.takeIf { it > 0 }?.let { stringResource(R.string.page_count, it) },
                        formatSize(item.size),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canDelete) {
                IconButton(onClick = { actions.onDelete(item) }) {
                    Icon(
                        Icons.Default.Delete,
                        stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                DownloadButton(item, actions)
            }
            FavoriteButton(item.id in actions.favorites) { actions.onFavorite(item) }
        }
    }
}

@Composable
private fun DownloadButton(item: PdfItem, actions: DocumentActions) {
    val progress = actions.progress[item.id]
    when {
        progress != null -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
            )
        }
        item.id in actions.downloaded -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(
                Icons.Default.Check,
                stringResource(R.string.downloaded),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        else -> IconButton(onClick = { actions.onDownload(item) }) {
            Icon(
                painterResource(R.drawable.ic_download),
                stringResource(R.string.download),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun FavoriteButton(favorite: Boolean, onToggle: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptics.performHapticFeedback(
                if (favorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
            )
            onToggle()
        },
    ) {
        Icon(
            Icons.Default.Star,
            stringResource(if (favorite) R.string.favorite_remove else R.string.favorite_add),
            tint = if (favorite) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            },
        )
    }
}
