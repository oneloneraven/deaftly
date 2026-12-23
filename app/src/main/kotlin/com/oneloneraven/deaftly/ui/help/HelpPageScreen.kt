package com.oneloneraven.deaftly.ui.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.mikepenz.markdown.compose.LazyMarkdownSuccess
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownPadding
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.help.HelpRepository
import com.oneloneraven.deaftly.ui.components.DeaftlyTopBar
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.components.rememberExternalLinks
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
fun HelpPageScreen(
    slug: String,
    repository: HelpRepository,
    onOpenTopic: (slug: String) -> Unit,
    onReport: (message: String) -> Unit,
    onBack: () -> Unit,
) {
    val topics = rememberHelpTopics(repository)
    val topic = topics?.firstOrNull { it.slug == slug }
    val external = rememberExternalLinks()
    val links = remember(external, onOpenTopic) { HelpLinkHandler(external, onOpenTopic) }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            DeaftlyTopBar(title = stringResource(R.string.route_help), onNavigate = onBack)
            if (topic != null) {
                CompositionLocalProvider(LocalUriHandler provides links) {
                    Markdown(
                        content = topic.body,
                        colors =
                            markdownColor(
                                text = Deaftly.colors.ink,
                                dividerColor = Deaftly.colors.line,
                                codeBackground = Deaftly.colors.surfaceSunken,
                            ),
                        typography =
                            markdownTypography(
                                h1 = MaterialTheme.typography.headlineMedium,
                                h2 = MaterialTheme.typography.headlineSmall,
                                h3 = MaterialTheme.typography.titleLarge,
                                h4 = MaterialTheme.typography.titleMedium,
                                h5 = MaterialTheme.typography.titleSmall,
                                h6 = MaterialTheme.typography.titleSmall,
                            ),
                        padding = markdownPadding(block = Deaftly.spacing.space8),
                        modifier = Modifier.fillMaxWidth(),
                        success = { state, components, modifier ->
                            LazyMarkdownSuccess(
                                state,
                                components,
                                modifier,
                                contentPadding = PaddingValues(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space8),
                            )
                        },
                    )
                }
            } else if (topics != null) {
                MissingPage(slug, onReport)
            }
        }
    }
}

@Composable
private fun MissingPage(
    slug: String,
    onReport: (message: String) -> Unit,
) {
    val report = stringResource(R.string.help_page_missing_report, slug)
    Column(
        modifier = Modifier.padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space8),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
    ) {
        Text(
            text = stringResource(R.string.help_page_missing),
            style = MaterialTheme.typography.bodyLarge,
            color = Deaftly.colors.ink,
        )
        PrimaryButton(text = stringResource(R.string.feedback_issue_title), onClick = { onReport(report) })
    }
}
