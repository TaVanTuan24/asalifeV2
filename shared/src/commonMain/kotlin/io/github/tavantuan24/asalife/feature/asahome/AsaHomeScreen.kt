package io.github.tavantuan24.asalife.feature.asahome

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaEmptyState
import io.github.tavantuan24.asalife.app.components.AsaErrorState
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.asahome.catalog.StyleSurface
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.asahome.economy.Offer
import io.github.tavantuan24.asalife.asahome.economy.OfferStatus
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement
import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * AsaHome hub (Wave 3): houses, shop, inventory, projects and styles, plus the entry to the 2.5D room.
 * [onOpenRoom] is null when the build has no engine; the economy still works.
 */
@Composable
fun AsaHomeScreen(
    state: AsaHomeUiState,
    onBack: () -> Unit,
    onTab: (AsaHomeTab) -> Unit,
    onRetry: () -> Unit,
    onBuyHouse: (String) -> Unit,
    onSelectHouse: (String) -> Unit,
    onSelectRoom: (String) -> Unit = {},
    onBuyFurniture: (String) -> Unit,
    onStartProject: (String) -> Unit,
    onCompleteProject: (String) -> Unit,
    onApplyStyle: (String) -> Unit,
    onOpenRoom: ((String?) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("asahome_hub")) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            AsaTextButton(label = stringResource(Res.string.asahome_back), onClick = onBack)
            Text(
                stringResource(Res.string.asahome_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(Res.string.asahome_balance, state.balance),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("asahome_balance"),
            )
        }
        when {
            state.loading -> Text(stringResource(Res.string.asahome_loading), Modifier.padding(16.dp))
            state.failed -> AsaErrorState(message = stringResource(Res.string.asahome_error), onRetry = onRetry)
            else -> {
                if (onOpenRoom != null) {
                    AsaPrimaryButton(
                        label = stringResource(Res.string.asahome_open_room),
                        onClick = { onOpenRoom(null) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("asahome_open_room"),
                    )
                } else {
                    Text(
                        stringResource(Res.string.asahome_room_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsaHomeTab.entries.forEach { tab ->
                        AsaChoiceChip(label = stringResource(tab.label()), selected = state.tab == tab, onClick = { onTab(tab) })
                    }
                }
                state.notice?.let { notice ->
                    val (text, tone) = noticeText(notice)
                    AsaStatusMessage(text = text, tone = tone, announce = true, modifier = Modifier.padding(top = 8.dp).testTag("asahome_notice"))
                }
                LazyColumn(
                    Modifier.fillMaxSize().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (state.tab) {
                        AsaHomeTab.Houses -> items(state.houses, key = { it.item.id }) { offer ->
                            HouseCard(
                                offer = offer,
                                active = offer.item.id == state.activeHouseId,
                                busy = state.busy,
                                rooms = if (offer.item.id == state.activeHouseId) state.rooms else emptyList(),
                                onBuy = onBuyHouse,
                                onSelect = onSelectHouse,
                                onSelectRoom = onSelectRoom,
                            )
                        }
                        AsaHomeTab.Shop -> items(state.shop, key = { it.item.id }) { offer ->
                            ItemCard(
                                title = offer.item.name,
                                subtitle = stringResource(Res.string.asahome_owned_count, offer.owned),
                                offer = offer,
                                busy = state.busy,
                                buyLabel = stringResource(Res.string.asahome_buy_price, offer.price),
                                onBuy = { onBuyFurniture(offer.item.id) },
                                tag = "asahome_shop_${offer.item.id}",
                            )
                        }
                        AsaHomeTab.Inventory -> if (state.inventory.isEmpty()) {
                            item {
                                AsaEmptyState(
                                    title = stringResource(Res.string.asahome_inventory_empty_title),
                                    body = stringResource(Res.string.asahome_inventory_empty_body),
                                )
                            }
                        } else {
                            items(state.inventory, key = { it.def.id }) { row ->
                                AsaCard(Modifier.fillMaxWidth().testTag("asahome_inv_${row.def.id}")) {
                                    Text(row.def.name, style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(Res.string.asahome_inventory_row, row.quantity, row.placed), style = MaterialTheme.typography.bodyMedium)
                                    if (onOpenRoom != null && row.stored > 0L) {
                                        AsaSecondaryButton(
                                            label = stringResource(Res.string.asahome_place_in_room),
                                            onClick = { onOpenRoom(row.def.id) },
                                            modifier = Modifier.padding(top = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                        AsaHomeTab.Projects -> if (state.projects.isEmpty()) {
                            item { Text(stringResource(Res.string.asahome_projects_empty)) }
                        } else {
                            items(state.projects, key = { it.offer.item.id }) { row -> ProjectCard(row, state.busy, onStartProject, onCompleteProject) }
                        }
                        AsaHomeTab.Styles -> items(state.styles, key = { it.style.id }) { row ->
                            AsaCard(Modifier.fillMaxWidth()) {
                                Text(row.style.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(if (row.style.surface == StyleSurface.WALL) Res.string.asahome_style_wall else Res.string.asahome_style_floor),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                when {
                                    row.applied -> Text(stringResource(Res.string.asahome_style_applied), color = MaterialTheme.colorScheme.primary)
                                    !row.unlocked -> Text(stringResource(Res.string.asahome_style_locked), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    else -> AsaSecondaryButton(
                                        label = stringResource(Res.string.asahome_style_apply),
                                        onClick = { onApplyStyle(row.style.id) },
                                        enabled = !state.busy,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.width(1.dp).padding(bottom = 24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun HouseCard(
    offer: Offer<io.github.tavantuan24.asalife.asahome.catalog.HouseDef>,
    active: Boolean,
    busy: Boolean,
    rooms: List<AsaHomeRoomChoice>,
    onBuy: (String) -> Unit,
    onSelect: (String) -> Unit,
    onSelectRoom: (String) -> Unit,
) {
    AsaCard(Modifier.fillMaxWidth().testTag("asahome_house_${offer.item.id}")) {
        Text(offer.item.name, style = MaterialTheme.typography.titleMedium)
        Text(offer.item.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.padding(top = 8.dp))
        when (val status = offer.status) {
            OfferStatus.Owned -> if (active) {
                Text(stringResource(Res.string.asahome_house_active), color = MaterialTheme.colorScheme.primary)
                if (rooms.size > 1) {
                    Spacer(Modifier.padding(top = 8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rooms.filter { it.unlocked }.forEach { room ->
                            AsaChoiceChip(
                                label = room.name,
                                selected = room.active,
                                onClick = { if (!room.active && !busy) onSelectRoom(room.roomId) },
                                modifier = Modifier.testTag("asahome_room_${room.roomId}"),
                            )
                        }
                    }
                }
            } else {
                AsaSecondaryButton(label = stringResource(Res.string.asahome_house_select), onClick = { onSelect(offer.item.id) }, enabled = !busy)
            }
            OfferStatus.Available -> AsaPrimaryButton(
                label = stringResource(Res.string.asahome_buy_price, offer.price),
                onClick = { onBuy(offer.item.id) },
                enabled = !busy,
            )
            is OfferStatus.TooExpensive -> Text(
                stringResource(Res.string.asahome_buy_price, offer.price) + " · " + stringResource(Res.string.asahome_missing_coins, status.missing),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is OfferStatus.Locked -> LockLines(status.reason)
            is OfferStatus.InProgress -> Unit
        }
    }
}

@Composable
private fun <T> ItemCard(
    title: String,
    subtitle: String,
    offer: Offer<T>,
    busy: Boolean,
    buyLabel: String,
    onBuy: () -> Unit,
    tag: String,
) {
    AsaCard(Modifier.fillMaxWidth().testTag(tag)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.padding(top = 8.dp))
        when (val status = offer.status) {
            OfferStatus.Available -> AsaPrimaryButton(label = buyLabel, onClick = onBuy, enabled = !busy)
            is OfferStatus.TooExpensive -> Text(
                buyLabel + " · " + stringResource(Res.string.asahome_missing_coins, status.missing),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is OfferStatus.Locked -> LockLines(status.reason)
            OfferStatus.Owned -> Text(stringResource(Res.string.asahome_lock_owned), color = MaterialTheme.colorScheme.primary)
            is OfferStatus.InProgress -> Unit
        }
    }
}

@Composable
private fun ProjectCard(row: AsaHomeProjectRow, busy: Boolean, onStart: (String) -> Unit, onComplete: (String) -> Unit) {
    val offer = row.offer
    AsaCard(Modifier.fillMaxWidth().testTag("asahome_project_${offer.item.id}")) {
        Text(offer.item.name, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.padding(top = 8.dp))
        when (val status = offer.status) {
            OfferStatus.Owned -> Text(stringResource(Res.string.asahome_project_done), color = MaterialTheme.colorScheme.primary)
            is OfferStatus.InProgress -> if (row.remainingMinutes <= 0L) {
                AsaPrimaryButton(label = stringResource(Res.string.asahome_project_complete), onClick = { onComplete(status.record.id) }, enabled = !busy)
            } else {
                Text(stringResource(Res.string.asahome_project_wait, row.remainingMinutes), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OfferStatus.Available -> AsaPrimaryButton(
                label = stringResource(Res.string.asahome_project_start, offer.price),
                onClick = { onStart(offer.item.id) },
                enabled = !busy,
            )
            is OfferStatus.TooExpensive -> Text(
                stringResource(Res.string.asahome_project_start, offer.price) + " · " + stringResource(Res.string.asahome_missing_coins, status.missing),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is OfferStatus.Locked -> LockLines(status.reason)
        }
    }
}

@Composable
private fun LockLines(reason: HomePurchaseResult) {
    lockTexts(reason).forEach { line ->
        Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun lockTexts(reason: HomePurchaseResult): List<String> {
    val catalog = AsaHomeCatalog.default
    return when (reason) {
        is HomePurchaseResult.TierTooLow -> listOf(stringResource(Res.string.asahome_lock_tier, reason.requiredTier, reason.currentTier))
        is HomePurchaseResult.NeedsProject -> listOf(stringResource(Res.string.asahome_lock_project, catalog.project(reason.projectId)?.name ?: reason.projectId))
        HomePurchaseResult.HouseNotOwned -> listOf(stringResource(Res.string.asahome_lock_house))
        HomePurchaseResult.AlreadyOwned -> listOf(stringResource(Res.string.asahome_lock_owned))
        is HomePurchaseResult.QuantityCapReached -> listOf(stringResource(Res.string.asahome_lock_cap, reason.max))
        is HomePurchaseResult.Locked -> reason.unmet.map { p ->
            when (val r = p.requirement) {
                is UnlockRequirement.LifetimeEarned -> stringResource(Res.string.asahome_req_earned, r.coins, p.current, p.target)
                is UnlockRequirement.QuestCompletions -> stringResource(Res.string.asahome_req_quest, r.questId, r.count, p.current, p.target)
                is UnlockRequirement.ActiveDays -> stringResource(Res.string.asahome_req_active, r.days, p.current, p.target)
                is UnlockRequirement.StreakDays -> stringResource(Res.string.asahome_req_streak, r.days, p.current, p.target)
                is UnlockRequirement.ProjectCompleted -> stringResource(Res.string.asahome_req_project, catalog.project(r.projectId)?.name ?: r.projectId)
            }
        }
        else -> listOf(stringResource(Res.string.asahome_msg_locked))
    }
}

@Composable
private fun noticeText(notice: AsaHomeNotice): Pair<String, AsaMessageTone> = when (notice) {
    is AsaHomeNotice.Bought -> stringResource(Res.string.asahome_msg_bought, notice.name) to AsaMessageTone.Success
    is AsaHomeNotice.Insufficient -> stringResource(Res.string.asahome_msg_insufficient, notice.missing) to AsaMessageTone.Warning
    is AsaHomeNotice.Locked -> lockTexts(notice.reason).joinToString(" · ") to AsaMessageTone.Warning
    is AsaHomeNotice.Selected -> stringResource(Res.string.asahome_msg_selected, notice.name) to AsaMessageTone.Success
    is AsaHomeNotice.ProjectStarted -> stringResource(Res.string.asahome_msg_project_started, notice.name) to AsaMessageTone.Success
    is AsaHomeNotice.ProjectDone -> stringResource(Res.string.asahome_msg_project_done, notice.name) to AsaMessageTone.Success
    is AsaHomeNotice.ProjectWait -> stringResource(Res.string.asahome_msg_project_wait, notice.minutes) to AsaMessageTone.Info
    AsaHomeNotice.StyleApplied -> stringResource(Res.string.asahome_msg_style) to AsaMessageTone.Success
    AsaHomeNotice.Failed -> stringResource(Res.string.asahome_msg_failed) to AsaMessageTone.Error
}

private fun AsaHomeTab.label(): StringResource = when (this) {
    AsaHomeTab.Houses -> Res.string.asahome_tab_houses
    AsaHomeTab.Shop -> Res.string.asahome_tab_shop
    AsaHomeTab.Inventory -> Res.string.asahome_tab_inventory
    AsaHomeTab.Projects -> Res.string.asahome_tab_projects
    AsaHomeTab.Styles -> Res.string.asahome_tab_styles
}
