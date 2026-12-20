package com.oneloneraven.deaftly.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.core.settings.withChatName
import com.oneloneraven.deaftly.ui.chat.ChatPreview
import com.oneloneraven.deaftly.ui.chat.ColourChoices
import com.oneloneraven.deaftly.ui.chat.LabelledTextField
import com.oneloneraven.deaftly.ui.chat.NameField
import com.oneloneraven.deaftly.ui.chat.PARTICIPANT_NAME_MAX_LENGTH
import com.oneloneraven.deaftly.ui.components.DeaftlyTopBar
import com.oneloneraven.deaftly.ui.components.NavigationCard
import com.oneloneraven.deaftly.ui.components.PageTitle
import com.oneloneraven.deaftly.ui.components.SecondaryButton
import com.oneloneraven.deaftly.ui.editor.ConfirmDialog
import com.oneloneraven.deaftly.ui.editor.ConfirmSpec
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.LocalDarkTheme
import com.oneloneraven.deaftly.ui.theme.defaultShowScheme

@Composable
fun SettingsScreen(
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

        // Voice typing has its own screen and view model, reached through Route.VoiceTyping.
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
internal fun NameFields(
    names: PersonalNames,
    onChange: ((PersonalNames) -> PersonalNames) -> Unit,
) {
    Section(stringResource(R.string.settings_your_name_heading)) {
        Text(
            text = stringResource(R.string.settings_names_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
        NameInput(names.firstName, stringResource(R.string.settings_first_name_label)) { value ->
            onChange { it.copy(firstName = value) }
        }
        NameInput(names.lastName, stringResource(R.string.settings_last_name_label)) { value ->
            onChange { it.copy(lastName = value) }
        }
        CheckRow(
            checked = names.legalNameDiffers,
            label = stringResource(R.string.settings_legal_name_differs),
            onChange = { value -> onChange { it.copy(legalNameDiffers = value) } },
        )
        if (names.legalNameDiffers) {
            NameInput(names.legalName, stringResource(R.string.settings_legal_name_label)) { value ->
                onChange { it.copy(legalName = value) }
            }
        }
    }
}

@Composable
private fun ChatSection(
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
) {
    var name by rememberSaveable { mutableStateOf(state.profile.name.orEmpty()) }
    Section(stringResource(R.string.settings_preview_heading)) {
        ChatPreview(state.profile.withChatName(state.names), state.sidesSwapped)
    }
    Section(stringResource(R.string.participants_you)) {
        CheckRow(
            checked = state.names.useFirstNameInChats,
            label = stringResource(R.string.settings_use_first_name),
            onChange = { value -> viewModel.changeNames { it.copy(useFirstNameInChats = value) } },
        )
        if (!state.names.useFirstNameInChats) {
            NameField(
                value = name,
                placeholder = stringResource(R.string.chat_name_me),
                onValueChange = {
                    name = it.take(PARTICIPANT_NAME_MAX_LENGTH)
                    viewModel.changeProfile { profile -> profile.copy(name = name) }
                },
            )
        }
        ColourChoices(selected = state.profile.colour, onChoose = { colour -> viewModel.changeProfile { it.copy(colour = colour) } })
    }
    Section(stringResource(R.string.participants_other)) {
        Text(
            text = stringResource(R.string.settings_other_colour_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
        ColourChoices(selected = state.profile.otherColour, onChoose = { colour ->
            viewModel.changeProfile { it.copy(otherColour = colour) }
        })
    }
}

@Composable
private fun NameInput(
    initial: String,
    label: String,
    onChange: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    LabelledTextField(
        value = text,
        label = label,
        supporting = null,
        onValueChange = {
            text = it
            onChange(it)
        },
    )
}
