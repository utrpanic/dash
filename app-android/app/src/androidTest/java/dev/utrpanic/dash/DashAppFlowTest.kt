package dev.utrpanic.dash

import android.Manifest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import dev.utrpanic.dash.ui.navigation.DashDestination
import dev.utrpanic.dash.ui.navigation.DashNavigationViewModel
import androidx.test.espresso.Espresso.pressBack
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class DashAppFlowTest {
    private val permissionRule = GrantPermissionRule.grant(
        Manifest.permission.POST_NOTIFICATIONS,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(permissionRule).around(composeRule)

    @Test
    fun editingFromHomeReturnsHomeForToolbarAndSystemBack() {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodes(hasContentDescription("현재 탑승 지점 편집") and isEnabled())
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("현재 탑승 지점 편집").performClick()
        assertBackStack(DashDestination.CurrentBoardingPoint::class, DashDestination.EditBoardingPoint::class)
        composeRule.onNodeWithText("탑승 지점 편집").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("뒤로").performClick()
        composeRule.onNodeWithContentDescription("현재 탑승 지점 편집").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("현재 탑승 지점 편집").performClick()
        composeRule.onNodeWithText("정류장 추가").performClick()
        composeRule.onNodeWithTag("add-bus-stop-screen").assertIsDisplayed()
        pressBack()
        composeRule.onNodeWithText("탑승 지점 편집").assertIsDisplayed()
        pressBack()
        composeRule.onNodeWithContentDescription("현재 탑승 지점 편집").assertIsDisplayed()
    }

    @Test
    fun savingFromHomePopsEditorAndRecreationKeepsNestedStack() {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodes(hasContentDescription("현재 탑승 지점 편집") and isEnabled())
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("현재 탑승 지점 편집").performClick()
        composeRule.onNodeWithText("저장").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("현재 탑승 지점 편집").fetchSemanticsNodes().isNotEmpty()
        }
        assertBackStack(DashDestination.CurrentBoardingPoint::class)

        composeRule.onNodeWithContentDescription("현재 탑승 지점 편집").performClick()
        val stopRow = SemanticsMatcher("편집할 정류장") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("edit-stop-") == true
        }
        composeRule.onAllNodes(stopRow)[0].performClick()
        composeRule.onNodeWithTag("select-bus-routes-screen").assertIsDisplayed()
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithTag("select-bus-routes-screen").assertIsDisplayed()
        assertBackStack(DashDestination.CurrentBoardingPoint::class, DashDestination.EditBoardingPoint::class, DashDestination.SelectBusRoutes::class)
        composeRule.onNodeWithText("완료").performClick()
        composeRule.onNodeWithText("탑승 지점 편집").assertIsDisplayed()
        assertBackStack(DashDestination.CurrentBoardingPoint::class, DashDestination.EditBoardingPoint::class)
        pressBack()
        composeRule.onNodeWithContentDescription("현재 탑승 지점 편집").assertIsDisplayed()
        assertBackStack(DashDestination.CurrentBoardingPoint::class)
    }

    @Test
    fun managesBoardingPointsAndNavigatesThroughStopAndRouteSelection() {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithContentDescription("탑승 지점 목록").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("탑승 지점 목록").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("영등포역 편집").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("영등포역 삭제").performClick()
        composeRule.onNodeWithText("탑승 지점을 삭제할까요?").assertIsDisplayed()
        composeRule.onNodeWithText("취소").performClick()

        composeRule.onNodeWithContentDescription("탑승 지점 추가").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("테스트 지점")
        composeRule.onNodeWithText("저장").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("테스트 지점").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("테스트 지점").assertIsDisplayed()
        assertBackStack(DashDestination.CurrentBoardingPoint::class, DashDestination.BoardingPoints::class)

        composeRule.onNodeWithContentDescription("영등포역 편집").performClick()
        composeRule.onNodeWithText("1개 · 5개 노선").assertIsDisplayed()
        composeRule.onNodeWithText("선택 노선").assertIsDisplayed()
        composeRule.onNodeWithTag("edit-stop-seoul-118000005-19005").performClick()
        composeRule.onNodeWithTag("select-bus-routes-screen").assertIsDisplayed()
        composeRule.onNodeWithText("완료").assertIsEnabled()

        pressBack()
        composeRule.onNodeWithText("정류장 추가").performClick()
        composeRule.onNodeWithTag("add-bus-stop-screen").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("정류장 검색").assertIsDisplayed()
        pressBack()
        composeRule.onNodeWithText("탑승 지점 편집").assertIsDisplayed()
        pressBack()
        composeRule.onNodeWithContentDescription("탑승 지점 추가").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("탑승 지점 추가").performClick()
        composeRule.onNodeWithContentDescription("뒤로").performClick()
        composeRule.onNodeWithContentDescription("탑승 지점 추가").assertIsDisplayed()
        assertBackStack(DashDestination.CurrentBoardingPoint::class, DashDestination.BoardingPoints::class)
    }

    private fun assertBackStack(vararg destinations: kotlin.reflect.KClass<out DashDestination>) {
        val expected = destinations.toList()
        val path = expected.joinToString(" → ") { it.simpleName.orEmpty() }
        composeRule.waitUntil("내비게이션 경로 $path", 5_000) {
            composeRule.runOnUiThread {
                val viewModel = ViewModelProvider(composeRule.activity)[DashNavigationViewModel::class.java]
                viewModel.backStack.map { it::class } == expected
            }
        }
        composeRule.waitForIdle()
    }
}
