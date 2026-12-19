package com.oneloneraven.deaftly.l10n

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.components.DeaftlyBottomSheet
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class LayoutDirectionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val seen = mutableMapOf<String, Pair<LayoutDirection, Int>>()

    @Composable
    private fun Probe(place: String) {
        seen[place] = LocalLayoutDirection.current to LocalView.current.layoutDirection
        Text(place)
    }

    private fun assertLeftToRightEverywhere() {
        composeRule.setContent {
            AppTheme {
                Probe("screen")
                AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { Probe("dialog") })
                DeaftlyBottomSheet(title = "Sheet", onDismiss = {}) { Probe("sheet") }
            }
        }
        composeRule.waitForIdle()
        val leftToRight = LayoutDirection.Ltr to View.LAYOUT_DIRECTION_LTR
        assertEquals(mapOf("screen" to leftToRight, "dialog" to leftToRight, "sheet" to leftToRight), seen.toMap())
    }

    @Test
    @Config(qualifiers = "ar")
    fun anArabicDeviceLaysOutLeftToRight() = assertLeftToRightEverywhere()

    @Test
    @Config(qualifiers = "en-rGB-ldrtl")
    fun forcedRightToLeftLaysOutLeftToRight() = assertLeftToRightEverywhere()
}
