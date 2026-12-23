package com.oneloneraven.deaftly.core.template

import com.oneloneraven.deaftly.core.text.withStraightApostrophes
import com.oneloneraven.deaftly.core.text.withoutAccents
import java.util.Locale

public object TemplateSearch {
    public fun matches(
        template: Template,
        query: String,
    ): Boolean {
        val needle = fold(query)
        if (needle.isEmpty()) return true
        val text = TemplateRenderer.render(template, TemplateFill()).text
        return needle in fold(template.title) || needle in fold(text)
    }

    public fun fold(text: String): String =
        withStraightApostrophes(withoutAccents(text.trim())).lowercase(Locale.ROOT)
}
