package com.oneloneraven.deaftly.licences

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LicenceListTest {
    private val list =
        """
        // A comment
        # Okio
        licence: Apache-2.0
        source: https://github.com/square/okio
        notice: okio-notice.txt
        module: com.squareup.okio:okio-jvm

        # ncnn
        licence: BSD-3-Clause
        source: https://github.com/Tencent/ncnn
        """.trimIndent()
    private val texts = setOf("Apache-2.0.txt", "BSD-3-Clause.txt", "okio-notice.txt")

    @Test
    fun readsEachComponent() {
        assertEquals(
            listOf(
                LicensedComponent(
                    "Okio",
                    "Apache-2.0",
                    "https://github.com/square/okio",
                    listOf("okio-notice.txt"),
                    listOf("com.squareup.okio:okio-jvm"),
                ),
                LicensedComponent("ncnn", "BSD-3-Clause", "https://github.com/Tencent/ncnn", emptyList(), emptyList()),
            ),
            parseLicenceList(list),
        )
    }

    @Test
    fun refusesAComponentWithoutALicence() {
        assertFailsWith<IllegalArgumentException> { parseLicenceList("# Okio\nsource: https://example.com") }
    }

    @Test
    fun refusesASourceTheAppWouldNotOpen() {
        assertFailsWith<IllegalArgumentException> { parseLicenceList("# Okio\nlicence: Apache-2.0\nsource: http://example.com") }
    }

    @Test
    fun refusesALineItCannotRead() {
        assertFailsWith<IllegalArgumentException> { parseLicenceList("# Okio\nlicense: Apache-2.0") }
    }

    @Test
    fun aMatchingListHasNoViolations() {
        assertEquals(emptyList(), licenceViolations(parseLicenceList(list), setOf("com.squareup.okio:okio-jvm"), texts))
    }

    @Test
    fun namesALibraryThatIsNotListed() {
        val shipped = setOf("com.squareup.okio:okio-jvm", "org.example:new")
        assertEquals(listOf("Shipped but not listed: org.example:new"), licenceViolations(parseLicenceList(list), shipped, texts))
    }

    @Test
    fun namesALibraryThatIsNoLongerShipped() {
        assertEquals(
            listOf("Listed but not shipped: com.squareup.okio:okio-jvm"),
            licenceViolations(parseLicenceList(list), emptySet(), texts),
        )
    }

    @Test
    fun namesAMissingLicenceText() {
        assertEquals(
            listOf("No licences/texts/BSD-3-Clause.txt for ncnn"),
            licenceViolations(parseLicenceList(list), setOf("com.squareup.okio:okio-jvm"), texts - "BSD-3-Clause.txt"),
        )
    }
}
