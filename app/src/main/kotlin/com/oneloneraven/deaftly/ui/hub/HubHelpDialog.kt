package com.oneloneraven.deaftly.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.ActionLink
import com.oneloneraven.deaftly.ui.components.DeaftlyIconButton
import com.oneloneraven.deaftly.ui.components.HubIconDisc
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HubHelpDialog(
    title: String,
    help: AnnotatedString,
    icon: ImageVector,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
    onAddToHomeScreen: (() -> Unit)? = null,
) {
    val c = Deaftly.colors
    val s = Deaftly.spacing
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = c.surface) {
            Column {
                Column(modifier = Modifier.weight(1f, fill = false).padding(s.space24)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(s.space12)) {
                            HubIconDisc(icon)
                            Text(
                                title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = c.ink,
                                modifier = Modifier.semantics { heading() },
                            )
                        }
                        DeaftlyIconButton(
                            DeaftlyIcons.Close,
                            stringResource(R.string.hub_help_close),
                            onDismiss,
                            modifier = Modifier.offset(x = s.space12, y = -s.space12),
                        )
                    }
                    Text(
                        help,
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.inkSecondary,
                        modifier = Modifier.padding(top = s.space16).weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    )
                    Box(modifier = Modifier.fillMaxWidth().padding(top = s.space24), contentAlignment = Alignment.CenterEnd) {
                        PrimaryButton(stringResource(R.string.hub_help_start), onClick = onStart)
                    }
                }
                if (onAddToHomeScreen != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth().background(c.accentSoft).padding(horizontal = s.space24, vertical = s.space12),
                    ) {
                        ActionLink(
                            text = stringResource(R.string.hub_help_add_to_home),
                            icon = DeaftlyIcons.Plus,
                            onClick = onAddToHomeScreen,
                        )
                    }
                }
            }
        }
    }
}
