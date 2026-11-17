package io.github.tavantuan24.asalife.app

import androidx.navigation.NavHostController
import androidx.navigation.NavDestination.Companion.hasRoute
import io.github.tavantuan24.asalife.feature.shop.ShopCategory

enum class AppTab { Today, SmallTasks, Planner, AsaHome, Corner }

enum class PlannerSection { Schedule, Alarms }

enum class CornerSection { Owned, Shop }

internal const val PLANNER_SECTION_KEY = "wp3.planner.section"
internal const val PLANNER_PERSIST_KEY = "wp4.planner.persist"
internal const val CORNER_SECTION_KEY = "wp3.corner.section"
internal const val CORNER_CATEGORY_REQUEST_KEY = "wp3.corner.categoryRequest"

// WP5 presentation choices; enums are stored by name, "unset" as a null value.
internal const val CORNER_CATEGORY_KEY = "wp5.corner.category"
internal const val CORNER_PREVIEW_KEY = "wp5.corner.previewExpanded"
internal const val CORNER_SCROLL_KEY_PREFIX = "wp8.corner.scroll."
internal const val CORNER_DETAIL_KEY = "wp5.corner.detailItem"

internal fun plannerSectionOrDefault(raw: String?): PlannerSection =
    raw?.let { runCatching { PlannerSection.valueOf(it) }.getOrNull() } ?: PlannerSection.Schedule

internal fun cornerSectionOrDefault(raw: String?): CornerSection =
    raw?.let { runCatching { CornerSection.valueOf(it) }.getOrNull() } ?: CornerSection.Owned

internal fun NavHostController.openTab(
    tab: AppTab,
    plannerSection: PlannerSection? = null,
    cornerSection: CornerSection? = null,
    inventoryCategory: ShopCategory? = null,
) {
    val destination = currentBackStackEntry?.destination
    val already = when (tab) {
        AppTab.Today -> destination?.hasRoute<Home>() == true
        AppTab.SmallTasks -> destination?.hasRoute<Quests>() == true
        AppTab.Planner -> destination?.hasRoute<Planner>() == true
        AppTab.AsaHome -> destination?.hasRoute<AsaHomeHub>() == true
        AppTab.Corner -> destination?.hasRoute<AsaCorner>() == true
    }
    val explicit = plannerSection != null || cornerSection != null || inventoryCategory != null
    if (already && !explicit) return
    val route = when (tab) {
        AppTab.Today -> Home
        AppTab.SmallTasks -> Quests
        AppTab.Planner -> Planner
        AppTab.AsaHome -> AsaHomeHub()
        AppTab.Corner -> AsaCorner
    }
    navigate(route) {
        popUpTo<Home> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    if (plannerSection != null) {
        getBackStackEntry<Planner>().savedStateHandle[PLANNER_SECTION_KEY] = plannerSection.name
        getBackStackEntry<Planner>().savedStateHandle[PLANNER_PERSIST_KEY] = true
    }
    if (cornerSection != null) {
        getBackStackEntry<AsaCorner>().savedStateHandle[CORNER_SECTION_KEY] = cornerSection.name
    }
    if (inventoryCategory != null) {
        getBackStackEntry<AsaCorner>().savedStateHandle[CORNER_CATEGORY_REQUEST_KEY] = inventoryCategory.name
    }
}
