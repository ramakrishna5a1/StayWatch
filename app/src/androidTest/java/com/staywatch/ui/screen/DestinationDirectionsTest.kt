package com.staywatch.ui.screen

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DestinationDirectionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun destinationIsRequiredAndTrimmedBeforeNavigation() {
        var selectedDestination: String? = null
        composeRule.setContent {
            DestinationDirectionsDialog(
                onDismiss = {},
                onNavigate = { selectedDestination = it }
            )
        }

        val openButton = composeRule.onNodeWithText("Open directions")
        val input = composeRule.onNodeWithText("Destination")
        openButton.assertIsNotEnabled()
        input.performTextInput("   ")
        openButton.assertIsNotEnabled()
        input.performTextClearance()
        input.performTextInput("  Lonavala, India  ")
        openButton.assertIsEnabled().performClick()

        composeRule.runOnIdle {
            assertEquals("Lonavala, India", selectedDestination)
        }
    }

    @Test
    fun destinationIsEncodedAsOneQueryParameter() {
        val destination = "A & B, पुणे"
        val uri = destinationDirectionsUri(destination)

        assertEquals("https", uri.scheme)
        assertEquals("www.google.com", uri.host)
        assertEquals("/maps/dir/", uri.path)
        assertEquals("1", uri.getQueryParameter("api"))
        assertEquals(destination, uri.getQueryParameter("destination"))
        assertEquals(setOf("api", "destination"), uri.queryParameterNames)
    }
}
