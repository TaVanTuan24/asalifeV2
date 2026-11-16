package io.github.tavantuan24.asalife.app

import kotlinx.serialization.Serializable

@Serializable
data object Home

@Serializable
data object Quests

@Serializable
data object Shop

@Serializable
data object Inventory

@Serializable
data object Schedule

@Serializable
data object House

@Serializable
data object Planner

@Serializable
data object AsaCorner

/**
 * Kept so older call sites still compile. Sprint 5 does not put Chat on a tab;
 * the home chat button opens a local "coming soon" sheet and does not navigate here.
 */
@Serializable
data object Chat

@Serializable
data object Alarms

@Serializable
data object Settings

@Serializable
data object OverlayConsent

@Serializable
data object Startup

@Serializable
data object Onboarding

@Serializable
data object ProfileWizard

@Serializable
data object ProfileEditor

/** AsaHome hub (Wave 3). [tab] = [io.github.tavantuan24.asalife.feature.asahome.AsaHomeTab] name. */
@Serializable
data class AsaHomeHub(val tab: String = "Houses")
