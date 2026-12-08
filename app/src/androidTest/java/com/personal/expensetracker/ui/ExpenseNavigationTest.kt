package com.personal.expensetracker.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.personal.expensetracker.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun fiveDestinationsAndBlankFormValidation() {
        compose.onNodeWithText("Overview").assertIsDisplayed()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Transactions", substring = false)
            .assertExists()
        compose.onNodeWithText("Add", substring = false).performClick()
        compose.onNodeWithText("Add Transaction").assertIsDisplayed()
        compose.onNodeWithText("Save Transaction").assertIsNotEnabled()
        compose.onNodeWithText("Analytics", substring = false).performClick()
        compose.onNodeWithText("Total expenditure").assertIsDisplayed()
        compose.onNodeWithText("Settings", substring = false).performClick()
        compose.onNodeWithText("Dark theme").assertIsDisplayed()
        compose.onNodeWithText("Home", substring = false).performClick()
        compose.onNodeWithText("Overview").assertIsDisplayed()
    }
}
