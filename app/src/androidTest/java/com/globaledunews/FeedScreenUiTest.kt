package com.globaledunews

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.globaledunews.ui.screens.FeedScreen
import com.globaledunews.ui.theme.GlobalEducationNewsTheme
import com.globaledunews.ui.viewmodel.FeedUiState
import org.junit.Rule
import org.junit.Test

class FeedScreenUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyFeedShowsNoRecentNewsInsteadOfFiller() {
        composeRule.setContent {
            GlobalEducationNewsTheme {
                FeedScreen(
                    uiState = FeedUiState(articles = emptyList()),
                    onSelectTab = {},
                    onSearchChange = {},
                    onRefresh = {},
                    onLoadMore = {},
                    onArticleClick = {},
                    onToggleBookmark = {},
                    onApplyFilters = { _, _, _, _, _ -> }
                )
            }
        }
        composeRule.onNodeWithText("No recent news").assertIsDisplayed()
    }
}
