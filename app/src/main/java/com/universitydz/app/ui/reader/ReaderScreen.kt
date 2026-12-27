package com.universitydz.app.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.universitydz.app.AppViewModel
import com.universitydz.app.R
import com.universitydz.app.data.PdfItem
import com.universitydz.app.ui.components.BackButton
import com.universitydz.app.ui.components.DocumentActions
import com.universitydz.app.ui.components.FavoriteButton
import com.universitydz.app.ui.components.findActivity

private val BarHeight = 56.dp

private sealed interface ReaderState {
    data object Loading : ReaderState
    data object DownloadFailed : ReaderState
    data object Unreadable : ReaderState
    class Ready(val document: PdfDocument) : ReaderState
}

/** Hides the system bars together with the title bar, and brings them back on exit. */
@Composable
private fun FullScreen(enabled: Boolean) {
    val view = LocalView.current
    val window = LocalContext.current.findActivity().window
    DisposableEffect(enabled) {
        val controller = WindowCompat.getInsetsController(window, view)
        if (enabled) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@Composable
fun ReaderScreen(
    viewModel: AppViewModel,
    id: String,
    actions: DocumentActions,
    onBack: () -> Unit,
) {
    var item by remember { mutableStateOf<PdfItem?>(null) }
    var state by remember { mutableStateOf<ReaderState>(ReaderState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    var showBars by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(id, attempt) {
        state = ReaderState.Loading
        val found = viewModel.find(id)
        item = found
        val file = found?.let { viewModel.open(it) }
        state = if (file == null) {
            ReaderState.DownloadFailed
        } else {
            PdfDocument.open(file)?.let { ReaderState.Ready(it) } ?: ReaderState.Unreadable
        }
    }

    FullScreen(enabled = !showBars && state is ReaderState.Ready)
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        when (val current = state) {
            ReaderState.Loading -> Loading(actions.progress[id], Modifier.align(Alignment.Center))
            ReaderState.DownloadFailed -> Failure(
                stringResource(R.string.download_failed),
                Modifier.align(Alignment.Center),
                onRetry = { attempt++ },
            )
            ReaderState.Unreadable -> Failure(
                stringResource(R.string.open_failed),
                Modifier.align(Alignment.Center),
                onRetry = null,
            )
            is ReaderState.Ready -> {
                DisposableEffect(current) { onDispose { current.document.close() } }
                Document(current.document, showBars, onTap = { showBars = !showBars })
            }
        }
        AnimatedVisibility(
            visible = showBars || state !is ReaderState.Ready,
            enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { -it / 3 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 },
        ) {
            ReaderBar(item, actions, onBack)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderBar(item: PdfItem?, actions: DocumentActions, onBack: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 3.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .height(BarHeight)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onBack)
            Text(
                item?.title.orEmpty(),
                Modifier.weight(1f).padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item != null) {
                FavoriteButton(item.id in actions.favorites) { actions.onFavorite(item) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Document(document: PdfDocument, showBars: Boolean, onTap: () -> Unit) {
    val viewer = rememberPdfViewerState(document)
    val page by remember(viewer) { derivedStateOf { viewer.currentPage + 1 } }
    var choosing by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        // Fixed insets, so the page does not move when the bars hide.
        val statusBar = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues()
        PdfViewer(
            document,
            viewer,
            onTap,
            PaddingValues(top = statusBar.calculateTopPadding() + BarHeight, bottom = 88.dp),
        )
        AnimatedVisibility(
            visible = showBars,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                .padding(bottom = 20.dp),
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
        ) {
            Surface(
                onClick = { choosing = true },
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = 4.dp,
            ) {
                Text(
                    stringResource(R.string.page_of, page, document.pageCount),
                    Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
    if (choosing) {
        PageDialog(
            pageCount = document.pageCount,
            onDismiss = { choosing = false },
            onGo = {
                choosing = false
                viewer.jumpTo(it - 1)
            },
        )
    }
}

@Composable
private fun PageDialog(pageCount: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val page = text.toIntOrNull()?.takeIf { it in 1..pageCount }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.go_to_page)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { input -> text = input.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.page_range, pageCount)) },
                isError = text.isNotEmpty() && page == null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { page?.let(onGo) }),
            )
        },
        confirmButton = {
            Button(onClick = { page?.let(onGo) }, enabled = page != null) {
                Text(stringResource(R.string.go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun Loading(progress: Float?, modifier: Modifier = Modifier) {
    Column(
        modifier.widthIn(max = 220.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.opening), style = MaterialTheme.typography.bodyMedium)
        if (progress != null) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Failure(message: String, modifier: Modifier, onRetry: (() -> Unit)?) {
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge)
        if (onRetry != null) {
            Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}
