package com.oneloneraven.deaftly.guard

import kotlin.test.Test
import kotlin.test.assertEquals

class LongCommentsTest {
    @Test
    fun oneLineCommentsAreFine() {
        assertEquals(emptyList(), longComments("// why\nval a = 1\n/** why */\nval b = 2 // why\n// why", "//"))
    }

    @Test
    fun commentsOverSeveralLinesAreReportedOnce() {
        assertEquals(listOf(2), longComments("val a = 1\n// one\n// two\n// three\nval b = 2", "//"))
    }

    @Test
    fun blockCommentsThatContinueAreReported() {
        assertEquals(listOf(1, 5), longComments("/**\n * why\n */\nval a = 1\n    <!-- one\n two -->", "//"))
    }

    @Test
    fun eachLanguageHasItsOwnMarker() {
        assertEquals(listOf(1), longComments("# one\n# two", "#"))
        assertEquals(emptyList(), longComments("# one\n# two", "//"))
    }

    @Test
    fun pathsWithStarsAreNotComments() {
        assertEquals(emptyList(), longComments("target(\"*/src/**/*.kt\")", "//"))
    }
}
