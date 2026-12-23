package com.oneloneraven.deaftly.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.withChatName
import com.oneloneraven.deaftly.ui.components.CheckRow
import com.oneloneraven.deaftly.ui.components.NameFields
import com.oneloneraven.deaftly.ui.components.Section
import com.oneloneraven.deaftly.ui.conversation.ChatNameLabel
import com.oneloneraven.deaftly.ui.conversation.ChatPreview
import com.oneloneraven.deaftly.ui.conversation.ChatSettings
import com.oneloneraven.deaftly.ui.conversation.ColourChoices
import com.oneloneraven.deaftly.ui.conversation.NameField
import com.oneloneraven.deaftly.ui.conversation.PARTICIPANT_NAME_MAX_LENGTH
import com.oneloneraven.deaftly.ui.theme.BrandMist
import com.oneloneraven.deaftly.ui.theme.BrandWhite
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.DeaftlyColors

private val ContentMaxWidth = 560.dp

class SetupActions(
    val onNames: ((PersonalNames) -> PersonalNames) -> Unit,
    val onProfile: ((ChatProfile) -> ChatProfile) -> Unit,
    val onNext: () -> Unit,
    val onBack: () -> Unit,
    val onFinish: () -> Unit,
    val onSkip: () -> Unit,
)

@Composable
fun SetupScreen(
    viewModel: SetupViewModel,
    onLeave: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ready = state as? SetupState.Ready
    if (ready == null) {
        OnPurple {}
        return
    }
    SetupContent(
        ready,
        SetupActions(
            onNames = viewModel::changeNames,
            onProfile = viewModel::changeProfile,
            onNext = viewModel::next,
            onBack = viewModel::back,
            onFinish = { viewModel.finish(onLeave) },
            onSkip = onLeave,
        ),
    )
}

@Composable
fun SetupContent(
    state: SetupState.Ready,
    actions: SetupActions,
) {
    val themeColours = Deaftly.colors
    val chats = state.step == SetupStep.Chats
    BackHandler(enabled = chats, onBack = actions.onBack)
    OnPurple {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(modifier = Modifier.weight(1f).widthIn(max = ContentMaxWidth)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = Deaftly.spacing.space20, end = Deaftly.spacing.space8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.setup_step, state.step.ordinal + 1, SetupStep.entries.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandMist,
                        modifier = Modifier.weight(1f),
                    )
                    QuietTextButton(stringResource(R.string.setup_skip), actions.onSkip)
                }
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space16),
                    verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
                ) {
                    Text(
                        text = stringResource(if (chats) R.string.setup_chats_title else R.string.setup_about_you_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = BrandWhite,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (chats) {
                        ChatChoices(state, actions, themeColours)
                    } else {
                        NameFields(state.names, actions.onNames)
                    }
                }
                Column(
                    modifier = Modifier.padding(Deaftly.spacing.space20),
                    verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
                ) {
                    ProgressDots(SetupStep.entries.size, state.step.ordinal, Modifier.fillMaxWidth())
                    YellowPillButton(
                        text = stringResource(if (chats) R.string.setup_finish else R.string.setup_next),
                        onClick = if (chats) actions.onFinish else actions.onNext,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatChoices(
    state: SetupState.Ready,
    actions: SetupActions,
    themeColours: DeaftlyColors,
) {
    ChatSettings(
        profile = state.profile,
        names = state.names,
        sidesSwapped = state.sidesSwapped,
        onProfile = actions.onProfile,
        onNames = actions.onNames,
        halo = BrandWhite,
        preview = { ThemeColours(themeColours, it) },
    )
}
