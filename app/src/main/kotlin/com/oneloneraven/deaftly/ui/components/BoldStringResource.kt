package com.oneloneraven.deaftly.ui.components

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.StyleSpan
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

@Composable
internal fun boldStringResource(
    @StringRes id: Int,
): AnnotatedString = LocalResources.current.getText(id).withBoldSpans()

private fun CharSequence.withBoldSpans(): AnnotatedString =
    buildAnnotatedString {
        val source = this@withBoldSpans
        append(source.toString())
        if (source is Spanned) {
            source
                .getSpans(0, source.length, StyleSpan::class.java)
                .filter { it.style == Typeface.BOLD }
                .forEach { addStyle(SpanStyle(fontWeight = FontWeight.Bold), source.getSpanStart(it), source.getSpanEnd(it)) }
        }
    }
