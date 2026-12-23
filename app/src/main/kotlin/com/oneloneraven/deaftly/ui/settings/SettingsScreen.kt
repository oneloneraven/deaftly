package com.oneloneraven.deaftly.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.CheckRow
import com.oneloneraven.deaftly.ui.components.ConfirmDialog
import com.oneloneraven.deaftly.ui.components.ConfirmSpec
import com.oneloneraven.deaftly.ui.components.DeaftlyTopBar
import com.oneloneraven.deaftly.ui.components.Hint
import com.oneloneraven.deaftly.ui.components.NameFields
import com.oneloneraven.deaftly.ui.components.NavigationCard
import com.oneloneraven.deaftly.ui.components.PageTitle
import com.oneloneraven.deaftly.ui.components.SecondaryButton
import com.oneloneraven.deaftly.ui.components.Section
import com.oneloneraven.deaftly.ui.conversation.ChatSettings
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.LocalDarkTheme
import com.oneloneraven.deaftly.ui.theme.defaultShowScheme

@Composable
fun SettingsScreen(
    version: String?,
    onClose: () -> Unit,
    onOpen: (SettingsSection) -> Unit,
    developer: DeveloperSettingsPage? = null,
    onOpenDeveloper: () -> Unit = {},
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            DeaftlyTopBar(
                title = null,
                onNavigate = onClose,
                navigationIcon = DeaftlyIcons.Close,
                navigationLabel = stringResource(R.string.close),
            )
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space8),
                verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
            ) {
                Box(modifier = Modifier.padding(bottom = Deaftly.spacing.space12)) { PageTitle(stringResource(R.string.route_settings)) }
                SettingsSection.entries.forEach { section ->
                    NavigationCard(title = stringResource(section.title), icon = section.icon, onClick = { onOpen(section) })
                }
                developer?.let { NavigationCard(title = stringResource(it.title), icon = DeaftlyIcons.Settings, onClick = onOpenDeveloper) }
            }
            version?.let {
                Text(
                    text = stringResource(R.string.settings_version, it),
                    style = MaterialTheme.typography.bodySmall,
                    color = Deaftly.colors.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(Deaftly.spacing.space12),
                )
            }
        }
    }
}

@Composable
fun SettingsPageScreen(
    section: SettingsSection,
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            DeaftlyTopBar(title = null, onNavigate = onBack)
            val ready = state as? SettingsUiState.Ready ?: return@Column
            Column(
                modifier =
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space8),
                verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
            ) {
                PageTitle(stringResource(section.title))
                SectionContent(section, ready, viewModel)
            }
        }
    }
}

@Composable
private fun SectionContent(
    section: SettingsSection,
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
) {
    when (section) {
        SettingsSection.Templates -> {
            NameFields(state.names, viewModel::changeNames)
            if (state.hiddenBuiltIns > 0 || state.editedBuiltIns > 0) RestoreBuiltIns(state, viewModel)
        }

        SettingsSection.Chat -> {
            ChatSection(state, viewModel)
        }

        SettingsSection.Show -> {
            ShowSection(state, viewModel)
        }

        SettingsSection.Appearance -> {
            AppearanceSection(state, viewModel)
        }

        SettingsSection.VoiceTyping -> {}
    }
}

@Composable
private fun ShowSection(
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
) {
    Section(stringResource(R.string.settings_show_colours_heading)) {
        Text(
            text = stringResource(R.string.settings_show_colours_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
        Box(modifier = Modifier.padding(vertical = Deaftly.spacing.space12)) {
            ShowSchemePicker(
                selected = state.showScheme ?: defaultShowScheme(LocalDarkTheme.current),
                onSelect = viewModel::setShowScheme,
            )
        }
        Hint(stringResource(R.string.settings_show_size_hint))
    }
}

@Composable
private fun AppearanceSection(
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
) {
    Section(stringResource(R.string.settings_theme_heading)) {
        ThemePicker(selected = state.themeMode, highContrast = state.highContrast, onSelect = viewModel::setThemeMode)
    }
    Section(stringResource(R.string.settings_display_heading)) {
        CheckRow(
            checked = state.highContrast,
            label = stringResource(R.string.settings_high_contrast),
            onChange = viewModel::setHighContrast,
        )
        CheckRow(
            checked = state.rotateWithPhone,
            label = stringResource(R.string.settings_rotate_with_phone),
            hint = stringResource(R.string.settings_rotate_with_phone_hint),
            onChange = viewModel::setRotateWithPhone,
        )
        CheckRow(
            checked = state.welcomeHidden,
            label = stringResource(R.string.settings_hide_welcome),
            onChange = viewModel::setWelcomeHidden,
        )
    }
}

@Composable
private fun RestoreBuiltIns(
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
) {
    Section(stringResource(R.string.settings_templates_heading)) {
        var askingAboutEdits by rememberSaveable { mutableStateOf(false) }
        Text(
            text = stringResource(R.string.settings_restore_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
        SecondaryButton(
            text = stringResource(R.string.settings_restore_builtins),
            onClick = { if (state.editedBuiltIns > 0) askingAboutEdits = true else viewModel.restoreBuiltInTemplates() },
            modifier = Modifier.fillMaxWidth(),
        )
        if (askingAboutEdits) {
            ConfirmDialog(
                spec =
                    ConfirmSpec(
                        title = stringResource(R.string.settings_restore_edited_title),
                        text = stringResource(R.string.settings_restore_edited_text),
                        confirm = stringResource(R.string.settings_restore_all),
                        dismiss = stringResource(R.string.settings_restore_keep_changes),
                        destructive = true,
                    ),
                onConfirm = {
                    askingAboutEdits = false
                    viewModel.restoreAllBuiltInTemplates()
                },
                onDismiss = {
                    askingAboutEdits = false
                    viewModel.restoreBuiltInTemplates()
                },
                onCancel = { askingAboutEdits = false },
            )
        }
    }
}

@Composable
private fun ChatSection(
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
) {
    ChatSettings(state.profile, state.names, state.sidesSwapped, viewModel::changeProfile, viewModel::changeNames)
}
