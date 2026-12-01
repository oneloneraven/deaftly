package com.oneloneraven.deaftly.ui.typeshow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.DeaftlyTopBar
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val ClearButtonMinHeight = 48.dp

@Composable
fun TypeShowScreen(
    onShow: (String) -> Unit,
    onClose: () -> Unit,
) {
    TypeShowContent(rememberTextFieldState(), onShow, onClose)
}

@Composable
fun TypeShowContent(
    field: TextFieldState,
    onShow: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (field.text.isEmpty()) focus.requestFocus() }
    val message = field.text.toString()
    val screenName = stringResource(R.string.hub_start_typing)
    Surface(modifier = modifier.fillMaxSize().semantics { paneTitle = screenName }) {
        Column(modifier = Modifier.safeDrawingPadding().imePadding()) {
            DeaftlyTopBar(
                title = null,
                onNavigate = onClose,
                navigationIcon = DeaftlyIcons.Close,
                navigationLabel = stringResource(R.string.close),
                trailing = { ClearButton(onClick = field::clearText, enabled = message.isNotEmpty()) },
            )
            MessageField(field, focus, Modifier.weight(1f).padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space8))
            PrimaryButton(
                text = stringResource(R.string.fill_show),
                onClick = { onShow(message.trim()) },
                enabled = message.isNotBlank(),
                icon = DeaftlyIcons.Expand,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = Deaftly.spacing.space20,
                            top = Deaftly.spacing.space14,
                            end = Deaftly.spacing.space20,
                            bottom = Deaftly.spacing.space24,
                        ),
            )
        }
    }
}

@Composable
private fun ClearButton(
    onClick: () -> Unit,
    enabled: Boolean,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = ClearButtonMinHeight),
        shape = Deaftly.shapes.controlSmall,
        colors = ButtonDefaults.textButtonColors(contentColor = Deaftly.colors.accentStrong),
    ) {
        Text(text = stringResource(R.string.type_show_clear), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun MessageField(
    field: TextFieldState,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.type_show_label)
    val style = MaterialTheme.typography.displaySmall.copy(color = Deaftly.colors.ink)
    BasicTextField(
        state = field,
        modifier =
            modifier
                .fillMaxWidth()
                .focusRequester(focus)
                .semantics { contentDescription = label },
        textStyle = style,
        cursorBrush = SolidColor(Deaftly.colors.accent),
        lineLimits = TextFieldLineLimits.MultiLine(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorator = { inner ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Deaftly.colors.surface, Deaftly.shapes.cardLarge)
                        .padding(Deaftly.spacing.space22),
            ) {
                if (field.text.isEmpty()) {
                    Text(text = stringResource(R.string.type_show_placeholder), style = style, color = Deaftly.colors.inkMuted)
                }
                inner()
            }
        },
    )
}
