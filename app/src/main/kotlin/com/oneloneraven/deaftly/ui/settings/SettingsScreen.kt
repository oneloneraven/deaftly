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
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.ui.chat.ColourChoices
import com.oneloneraven.deaftly.ui.chat.LabelledTextField
import com.oneloneraven.deaftly.ui.chat.NameField
import com.oneloneraven.deaftly.ui.chat.PARTICIPANT_NAME_MAX_LENGTH
import com.oneloneraven.deaftly.ui.components.DeaftlyTopBar
import com.oneloneraven.deaftly.ui.components.NavigationLink
import com.oneloneraven.deaftly.ui.components.SecondaryButton
import com.oneloneraven.deaftly.ui.editor.ConfirmDialog
import com.oneloneraven.deaftly.ui.editor.ConfirmSpec
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.show.labelRes
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.LocalDarkTheme
import com.oneloneraven.deaftly.ui.theme.colours
import com.oneloneraven.deaftly.ui.theme.defaultShowScheme

private val SwatchWidth = 48.dp
private val SwatchHeight = 36.dp

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onClose: () -> Unit,
    onOpenVoiceTyping: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            DeaftlyTopBar(
                title = stringResource(R.string.route_settings),
                onNavigate = onClose,
                navigationIcon = DeaftlyIcons.Close,
                navigationLabel = stringResource(R.string.close),
            )
            when (val current = state) {
                SettingsUiState.Loading -> Unit
                is SettingsUiState.Ready -> SettingsContent(current, viewModel, onOpenVoiceTyping)
            }
        }
    }
}

@Composable
private fun SettingsContent(
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
    onOpenVoiceTyping: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space8),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
    ) {
        NamesSection(state, viewModel)
        ChatSection(state, viewModel)
        Section(stringResource(R.string.settings_scheme_heading)) {
            val current = state.showScheme ?: defaultShowScheme(LocalDarkTheme.current)
            ShowScheme.entries.forEach { scheme ->
                ChoiceRow(
                    selected = scheme == current,
                    label = stringResource(scheme.labelRes()).replaceFirstChar { it.uppercase() },
                    hint = null,
                    onClick = { viewModel.setShowScheme(scheme) },
                    leading = { SchemeSwatch(scheme) },
                )
            }
        }
        Section(stringResource(R.string.settings_voice_heading)) {
            NavigationLink(text = stringResource(R.string.settings_voice_open), onClick = onOpenVoiceTyping)
        }
        Section(stringResource(R.string.settings_appearance_heading)) {
            ThemeMode.entries.forEach { mode ->
                ChoiceRow(
                    selected = mode == state.themeMode,
                    label = stringResource(mode.labelRes()),
                    hint = if (mode == ThemeMode.System) stringResource(R.string.settings_appearance_system_hint) else null,
                    onClick = { viewModel.setThemeMode(mode) },
                )
            }
            CheckRow(
                checked = state.welcomeHidden,
                label = stringResource(R.string.settings_hide_welcome),
                onChange = viewModel::setWelcomeHidden,
            )
        }
        RestoreBuiltIns(state, viewModel)
    }
}

@Composable
private fun RestoreBuiltIns(
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
) {
    Section(stringResource(R.string.settings_templates_heading)) {
        var askingAboutEdits by rememberSaveable { mutableStateOf(false) }
        if (state.hiddenBuiltIns > 0 || state.editedBuiltIns > 0) {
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
        } else {
            Text(
                text = stringResource(R.string.settings_restore_nothing),
                style = MaterialTheme.typography.bodyMedium,
                color = Deaftly.colors.inkSecondary,
            )
        }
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
private fun NamesSection(
    state: SettingsUiState.Ready,
    viewModel: SettingsViewModel,
) {
    Section(stringResource(R.string.settings_names_heading)) {
        Text(
            text = stringResource(R.string.settings_names_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
        NameInput(state.names.firstName, stringResource(R.string.settings_first_name_label)) { value ->
            viewModel.changeNames { it.copy(firstName = value) }
        }
        NameInput(state.names.lastName, stringResource(R.string.settings_last_name_label)) { value ->
            viewModel.changeNames { it.copy(lastName = value) }
        }
        CheckRow(
            checked = state.names.legalNameDiffers,
            label = stringResource(R.string.settings_legal_name_differs),
            onChange = { value -> viewModel.changeNames { it.copy(legalNameDiffers = value) } },
        )
        if (state.names.legalNameDiffers) {
            NameInput(state.names.legalName, stringResource(R.string.settings_legal_name_label)) { value ->
                viewModel.changeNames { it.copy(legalName = value) }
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
    Section(stringResource(R.string.settings_chat_heading)) {
        CheckRow(
            checked = state.names.useFirstNameInChats,
            label = stringResource(R.string.settings_use_first_name),
            onChange = { value -> viewModel.changeNames { it.copy(useFirstNameInChats = value) } },
        )
        when {
            !state.names.useFirstNameInChats -> {
                NameField(
                    value = name,
                    placeholder = stringResource(R.string.chat_name_me),
                    onValueChange = {
                        name = it.take(PARTICIPANT_NAME_MAX_LENGTH)
                        viewModel.setName(name)
                    },
                )
            }

            state.names.chatName == null -> {
                Text(
                    text = stringResource(R.string.settings_first_name_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = Deaftly.colors.inkSecondary,
                )
            }
        }
        ColourChoices(selected = state.profile.colour, onChoose = viewModel::setColour)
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

@Composable
private fun SchemeSwatch(scheme: ShowScheme) {
    val colours = scheme.colours
    Box(
        modifier =
            Modifier
                .size(width = SwatchWidth, height = SwatchHeight)
                .background(colours.background, Deaftly.shapes.controlSmall)
                .border(RowBorder, Deaftly.colors.outline, Deaftly.shapes.controlSmall),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = stringResource(R.string.settings_swatch_glyph), style = MaterialTheme.typography.labelLarge, color = colours.text)
    }
}

private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.System -> R.string.settings_appearance_system
        ThemeMode.Light -> R.string.settings_appearance_light
        ThemeMode.Dark -> R.string.settings_appearance_dark
    }
