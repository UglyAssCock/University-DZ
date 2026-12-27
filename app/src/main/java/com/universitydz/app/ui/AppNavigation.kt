package com.universitydz.app.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.universitydz.app.AppViewModel
import com.universitydz.app.UniversityApp
import com.universitydz.app.data.Domain
import com.universitydz.app.ui.components.DocumentActions
import com.universitydz.app.ui.components.findActivity
import com.universitydz.app.ui.reader.ReaderScreen
import com.universitydz.app.ui.screens.DomainScreen
import com.universitydz.app.ui.screens.MainScreen
import com.universitydz.app.ui.screens.ModuleScreen
import com.universitydz.app.ui.screens.SearchScreen

private val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
private const val ENTER_MILLIS = 280
private const val EXIT_MILLIS = 220

@Composable
fun AppNavigation(viewModel: AppViewModel) {
    val navigation = rememberNavController()
    val activity = LocalContext.current.findActivity()
    val ads = (activity.application as UniversityApp).ads
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(activity.getString(it)) }
    }

    val library by viewModel.library.collectAsStateWithLifecycle()
    val progress by viewModel.downloads.collectAsStateWithLifecycle()
    val favorites = remember(library) { library.favorites.mapTo(HashSet()) { it.id } }
    val downloaded = remember(library) { library.downloads.mapTo(HashSet()) { it.id } }
    val actions = DocumentActions(
        favorites = favorites,
        downloaded = downloaded,
        progress = progress,
        onOpen = { item ->
            ads.beforePdfOpens(activity) {
                navigation.navigate("reader/${item.id}") { launchSingleTop = true }
            }
        },
        onFavorite = viewModel::toggleFavorite,
        onDownload = { viewModel.download(listOf(it)) },
        onDelete = viewModel::delete,
    )
    val back = dropUnlessResumed { navigation.popBackStack() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Start and End follow the reading direction, so pages slide the right way in Arabic.
        NavHost(
            navController = navigation,
            startDestination = "main",
            enterTransition = {
                slideIntoContainer(SlideDirection.Start, tween(ENTER_MILLIS, easing = EaseOut)) { it / 4 } +
                    fadeIn(tween(ENTER_MILLIS, easing = EaseOut))
            },
            exitTransition = {
                slideOutOfContainer(SlideDirection.Start, tween(ENTER_MILLIS, easing = EaseOut)) { it / 8 } +
                    fadeOut(tween(EXIT_MILLIS / 2))
            },
            popEnterTransition = {
                slideIntoContainer(SlideDirection.End, tween(EXIT_MILLIS, easing = EaseOut)) { it / 8 } +
                    fadeIn(tween(EXIT_MILLIS, easing = EaseOut))
            },
            popExitTransition = {
                slideOutOfContainer(SlideDirection.End, tween(EXIT_MILLIS, easing = EaseOut)) { it / 4 } +
                    fadeOut(tween(EXIT_MILLIS / 2))
            },
        ) {
            composable("main") {
                MainScreen(
                    viewModel = viewModel,
                    actions = actions,
                    onSearch = dropUnlessResumed { navigation.navigate("search") },
                    onDomain = { navigation.navigate("domain/${it.code}") { launchSingleTop = true } },
                )
            }
            composable("search") {
                SearchScreen(viewModel, actions, onBack = back)
            }
            composable("domain/{domain}") { entry ->
                DomainScreen(
                    viewModel = viewModel,
                    domain = Domain.of(entry.arguments?.getString("domain").orEmpty()) ?: Domain.MI,
                    onModule = { item ->
                        navigation.navigate(
                            "module/${item.domain}/${item.semester}/${Uri.encode(item.module)}",
                        ) { launchSingleTop = true }
                    },
                    onBack = back,
                )
            }
            composable("module/{domain}/{semester}/{module}") { entry ->
                ModuleScreen(
                    viewModel = viewModel,
                    domain = entry.arguments?.getString("domain").orEmpty(),
                    semester = entry.arguments?.getString("semester").orEmpty(),
                    module = entry.arguments?.getString("module").orEmpty(),
                    actions = actions,
                    onBack = back,
                )
            }
            composable("reader/{id}") { entry ->
                ReaderScreen(
                    viewModel = viewModel,
                    id = entry.arguments?.getString("id").orEmpty(),
                    actions = actions,
                    onBack = back,
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}
