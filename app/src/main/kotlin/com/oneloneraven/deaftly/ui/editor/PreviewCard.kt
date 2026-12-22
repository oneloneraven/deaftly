package com.oneloneraven.deaftly.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.template.RenderedPart
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
internal fun previewExamples() =
    PreviewExamples(
        type =
            PreviewExample(
                stringResource(R.string.editor_example_type),
                listOf(stringResource(R.string.editor_example_type_first), stringResource(R.string.editor_example_type_second)),
            ),
        list =
            PreviewExample(
                stringResource(R.string.editor_example_list),
                listOf(stringResource(R.string.editor_example_list_first), stringResource(R.string.editor_example_list_second)),
            ),
        scan =
            PreviewExample(
                stringResource(R.string.editor_example_scan),
                listOf(stringResource(R.string.editor_example_scan_first), stringResource(R.string.editor_example_scan_second)),
            ),
        nameSentence = stringResource(R.string.editor_example_name),
        names = listOf(PersonalNames("Keisha", "Grant"), PersonalNames("Yusuf", "Ali")),
    )

@Composable
internal fun PreviewCard(parts: List<RenderedPart>) {
    val c = Deaftly.colors
    val value = SpanStyle(background = c.accentSoft, color = c.accentStrong, fontWeight = FontWeight.Bold)
    val text =
        buildAnnotatedString {
            parts.forEach { part ->
                when (part) {
                    is RenderedPart.Text -> append(part.text)
                    is RenderedPart.Value -> withStyle(value) { append(part.text) }
                    is RenderedPart.Unfilled -> append(part.label)
                }
            }
        }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = c.ink,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(c.ground, Deaftly.shapes.cardSmall)
                .padding(horizontal = Deaftly.spacing.space16, vertical = Deaftly.spacing.space14),
    )
}
