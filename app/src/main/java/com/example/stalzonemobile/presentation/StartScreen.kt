package com.example.stalzonemobile.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.example.stalzonemobile.R
import com.example.stalzonemobile.ui.components.RadioOption
import com.example.stalzonemobile.ui.components.SwitchOption
import com.example.stalzonemobile.ui.components.TitleBar
import com.example.stalzonemobile.ui.theme.Dimensions
import com.example.stalzonemobile.ui.theme.StalZoneMobileTheme
import com.example.stalzonemobile.ui.theme.supportsDynamicColor

/** Режим оформления стартового экрана. */
internal enum class ThemeMode(
    @get:StringRes val label: Int,
) {
    System(R.string.theme_system),
    Light(R.string.theme_light),
    Dark(R.string.theme_dark),
}

@Composable
internal fun StartScreen(
    appName: String,
    mode: ThemeMode,
    onModeChange: (ThemeMode) -> Unit,
    dynamicColor: Boolean,
    onDynamicChange: (Boolean) -> Unit,
) {
    Scaffold(
        topBar = { TitleBar(appName) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val margin = if (maxWidth >= Dimensions.tablet) Dimensions.section else Dimensions.normal
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = Dimensions.tablet)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = margin, vertical = Dimensions.section),
            ) {
                Text(
                    stringResource(R.string.theme_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.selectableGroup()) {
                    ThemeMode.entries.forEach { option ->
                        RadioOption(stringResource(option.label), mode == option) { onModeChange(option) }
                    }
                }
                if (supportsDynamicColor) {
                    HorizontalDivider(Modifier.padding(vertical = Dimensions.small))
                    SwitchOption(stringResource(R.string.dynamic_colors), dynamicColor, onDynamicChange)
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun StartScreenPreview() {
    StalZoneMobileTheme {
        StartScreen(stringResource(R.string.app_name), ThemeMode.System, {}, false, {})
    }
}
