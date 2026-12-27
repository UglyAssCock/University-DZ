package com.universitydz.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.universitydz.app.AppViewModel
import com.universitydz.app.R
import com.universitydz.app.data.Domain
import com.universitydz.app.ui.components.DocumentActions

private enum class Tab(@StringRes val label: Int) {
    BROWSE(R.string.tab_browse),
    FAVORITES(R.string.tab_favorites),
    OFFLINE(R.string.tab_offline),
    CALCULATOR(R.string.tab_calculator),
}

@Composable
private fun Tab.icon(): Painter = when (this) {
    Tab.BROWSE -> rememberVectorPainter(Icons.Default.Home)
    Tab.FAVORITES -> rememberVectorPainter(Icons.Default.Star)
    Tab.OFFLINE -> painterResource(R.drawable.ic_download)
    Tab.CALCULATOR -> painterResource(R.drawable.ic_calculate)
}

/** The four tabs. They switch instantly, because students change tab all the time. */
@Composable
fun MainScreen(
    viewModel: AppViewModel,
    actions: DocumentActions,
    onSearch: () -> Unit,
    onDomain: (Domain) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.BROWSE) }
    val states = rememberSaveableStateHolder()
    BackHandler(enabled = tab != Tab.BROWSE) { tab = Tab.BROWSE }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { entry ->
                    NavigationBarItem(
                        selected = entry == tab,
                        onClick = { tab = entry },
                        icon = { Icon(entry.icon(), contentDescription = null) },
                        label = { Text(stringResource(entry.label), maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            states.SaveableStateProvider(tab) {
                when (tab) {
                    Tab.BROWSE -> BrowseTab(viewModel, onSearch, onDomain)
                    Tab.FAVORITES -> FavoritesTab(viewModel, actions)
                    Tab.OFFLINE -> OfflineTab(viewModel, actions)
                    Tab.CALCULATOR -> CalculatorTab(viewModel)
                }
            }
        }
    }
}
