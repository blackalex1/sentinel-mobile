package com.xprox.sentinel.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.designsystem.theme.XProxTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfilesScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        LanguageManager.init(targetContext)
        SentinelCore.init(targetContext)
    }

    @Test
    fun testAppSplitTunnelingAndNetworkRoutingTabs() {
        // Retrieve dynamic localized text for test assertions
        val profilesTitle = LanguageManager.getString("profiles_title")
        val tabSmartText = LanguageManager.getString("routing_tab_smart")
        val tabAppsText = LanguageManager.getString("routing_tab_apps")
        val tabCustomText = LanguageManager.getString("routing_tab_custom")
        val searchPlaceholder = LanguageManager.getString("search_apps")
        val bypassModeText = LanguageManager.getString("bypass_mode")
        val selectionModeText = LanguageManager.getString("selection_mode")
        val allAppsProxyText = LanguageManager.getString("all_apps_proxy")
        val allAppsDirectText = LanguageManager.getString("all_apps_direct")
        val isRu = LanguageManager.currentLanguage.value.code == "ru"
        val routingTableHeaderText = if (isRu) "ТАБЛИЦА МАРШРУТИЗАЦИИ" else "ROUTING TABLE"

        // 1. Set screen content
        composeTestRule.setContent {
            XProxTheme {
                ProfilesScreen()
            }
        }

        // 2. Verify headers and all 3 segmented routing tabs render correctly
        composeTestRule.onNodeWithText(profilesTitle).assertExists()
        composeTestRule.onNodeWithText(tabSmartText).assertExists()
        composeTestRule.onNodeWithText(tabAppsText).assertExists()
        composeTestRule.onNodeWithText(tabCustomText).assertExists()

        // 3. Switch to the Apps Split Tunneling tab
        composeTestRule.onNodeWithText(tabAppsText).performClick()
        composeTestRule.onNodeWithText(allAppsProxyText).assertExists()
        composeTestRule.onNodeWithText(allAppsDirectText).assertExists()
        composeTestRule.onNodeWithText(bypassModeText, substring = true).assertExists()
        composeTestRule.onNodeWithText(searchPlaceholder).assertExists()

        // 4. Verify switching to Direct-All flips status label cleanly, then switch back to Proxy-All
        composeTestRule.onNodeWithText(allAppsDirectText).performClick()
        composeTestRule.onNodeWithText(selectionModeText, substring = true).assertExists()
        composeTestRule.onNodeWithText(allAppsProxyText).performClick()

        // 5. Perform search query filtering BEFORE waiting so matching app enters LazyColumn viewport cleanly
        composeTestRule.onNodeWithText(searchPlaceholder).performTextInput("com.android.settings")

        // 6. Wait for launcher apps to finish loading & filtering (max 5s), matching the row rather than the search field
        val settingsRowMatcher = hasText("com.android.settings") and !hasSetTextAction()
        composeTestRule.waitUntil(5000) {
            composeTestRule.onAllNodes(settingsRowMatcher).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNode(settingsRowMatcher).assertExists()
        composeTestRule.onNodeWithText("com.android.chrome", substring = true).assertDoesNotExist()

        // 7. Navigate to the Custom Rules / Priority Table tab
        composeTestRule.onNodeWithText(tabCustomText).performClick()

        // 8. Verify routing table priority card is visible
        composeTestRule.onNodeWithText(routingTableHeaderText, substring = true).assertExists()
    }
}
