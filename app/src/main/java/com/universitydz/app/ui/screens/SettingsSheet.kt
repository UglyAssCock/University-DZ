package com.universitydz.app.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.universitydz.app.AppViewModel
import com.universitydz.app.BuildConfig
import com.universitydz.app.R
import com.universitydz.app.data.ThemeMode
import com.universitydz.app.ui.components.SectionTitle
import com.universitydz.app.ui.components.Segmented
import com.universitydz.app.ui.theme.isArabic

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(viewModel: AppViewModel, onDismiss: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val links = LocalUriHandler.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall)
            SectionTitle(stringResource(R.string.language))
            Segmented(
                options = listOf(false, true),
                selected = isArabic,
                onSelect = { arabic ->
                    // ar-DZ rather than ar, so that numbers keep Latin digits.
                    AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(if (arabic) "ar-DZ" else "fr"),
                    )
                },
                label = { arabic -> if (arabic) "العربية" else "Français" },
            )
            SectionTitle(stringResource(R.string.theme))
            Segmented(
                options = ThemeMode.entries,
                selected = settings?.theme ?: ThemeMode.SYSTEM,
                onSelect = viewModel::setTheme,
                label = { theme ->
                    stringResource(
                        when (theme) {
                            ThemeMode.SYSTEM -> R.string.theme_system
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.DARK -> R.string.theme_dark
                        },
                    )
                },
            )
            TextButton(
                onClick = { links.openUri(BuildConfig.REPORT_URL) },
                modifier = Modifier.padding(top = 16.dp),
            ) {
                Text(stringResource(R.string.report))
            }
        }
    }
}
