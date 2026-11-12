# WP5 implementation plan — Góc Asa, mua và dùng đồ

**Status:** Ready for implementation; no implementation or verification run is claimed by this document.

**Planning baseline:** `0b98ef2` (WP4 merged), inspected 2026-11-12.

**Authority:** [approved overhaul](UIUX_V2_PLAN.md), especially §§3, 6.4, 6.18–6.21, 7.9 and 8.5; [owner decisions](UIUX_V2_DECISIONS.md). All recommended decisions are approved.

**Implementation branch:** `uiux/wp5`, followed by a PR to `main`. Creating that branch, committing, pushing and implementing are outside this planning run.

## 1. Goal and scope

WP5 makes **Góc Asa** one coherent place to inspect an item, understand its price, buy it, use it, and see the saved result in the preview and on Hôm nay. The approved WP5 is the shop/inventory/decoration package. The design system and fonts belong to WP1 and already exist; WP5 consumes them.

### In scope

- Finish the WP3 merge of Shop/Inventory/House entry points, preserving their compatibility routes and saved operation IDs.
- A common heading, compact balance, collapsible room preview, Đồ của mình / Cửa hàng choices, and consistent categories: **Tất cả · Trang phục · Đồ ăn · Trang trí**. Trang phục includes outfits, headwear and eyewear.
- Product details before any purchase; explicit `Mua · 80 xu`, available balance, projected balance and exact shortfall.
- Owned-item actions `Mặc`, `Đeo`, `Mời Asa ăn`, `Đặt trong phòng`, with saved-state feedback.
- Safe purchase/food retries, including observation failure, uncertain outcomes, recreation and switching between the two sections.
- Existing sprite/room artwork and five room slots. Explain unsupported Live2D wearables before applying them, then render the saved outfit correctly on Home without changing the saved renderer preference.
- WP5 accessibility, contrast, Vietnamese copy, meaningful tests, screenshots and release/debug size evidence.

### Out of scope and protected contracts

- No root-theme migration, palette/font redesign, global button/chip change, new art pack, night-room treatment, or new UI/animation dependency. WP7 owns broader renderer lifecycle/GL work, bubble work and night-room polish.
- No redesign of onboarding, Home layout, tasks, calendar, alarms, chat, Settings or overlay. The only Home change is the equipment-aware choice of its existing sprite/Live2D branch. A link to Việc nhỏ uses its existing route and rules.
- No new shop items, price/reward changes, hunger/affection meters, drag-and-drop room editor, free placement, rigging, cloud store, analytics, new permissions or network calls.
- Keep the 50-xu gift, 30/20/50 daily rewards, 100-xu daily budget, all item IDs/prices, ledger-derived balance, purchase/consumption receipts, atomic writes and idempotency keys. Keep existing default outfit behavior; it is not a free shop purchase.
- Room remains schema **14**. Selection, expanded preview and item details are presentation state in `SavedStateHandle`/Compose saveable state, not new database columns. No seed rewrite, destructive migration, refund or backfill is needed.
- Keep package `io.github.tavantuan24.asalife`, KMP/Compose Multiplatform/Room/Cubism/Ktor, Vietnamese UI and all §8.5 rules. No Accessibility Service, `USE_EXACT_ALARM`, embedded secrets, public-server deployment or GitHub Release. Exact alarm and overlay consent paths stay untouched.
- Device QA remains separate evidence. A passing host suite or fake Live2D screenshot cannot certify GL rendering or TalkBack on a phone.

## 2. What exists and what must change

| Inspected code | Current behavior | WP5 decision |
| --- | --- | --- |
| `app/AsaCornerHost.kt` | WP3 section chips are V2; child screens still use legacy presentation | Replace its slot-based body with the coherent WP5 host described below; migrate every caller together |
| `app/AppNavGraph.kt`, `TabNavigation.kt` | One `AsaCorner` entry, legacy redirects, two entry-scoped ViewModels and legacy pending-operation transfer | Preserve routes, VM ownership/keys and transfer; connect one WP5 host |
| `feature/shop/ShopScreen.kt` | Plus buys directly; two-column grid inside a scrolling column with `height(340.dp * rows)` | Details first; one naturally measured lazy list; shared item presentation |
| `feature/inventory/InventoryScreen.kt` | A fixed preview above a separate scrolling list; WP1 selected chips already work | Put the collapsible preview in the main scroll; reuse the good chip semantics in both sections |
| `ShopViewModel` | Saved item/operation IDs, explicit reconciliation retry, reaction only for `Purchased` | Keep transaction implementation; expose typed purchase outcome for presentation |
| `InventoryViewModel` | Saved consumption IDs, typed notice, receipt-based replay; busy/eating guards | Keep commands; expose a blocking signal even while observations reload |
| `platform/CharacterRenderer.kt` | `resolveHomeCharacter(stored, available)` ignores equipment | Add a backward-compatible equipment argument and a pure capability predicate |
| `feature/home/HomeScreen.kt` | Home already has both branches and applies room decorations around Live2D | Pass current equipment to the predicate; do not alter room or Home layout |
| `app/theme/*`, `app/components/*` | V2 palette, 400/500/600 fonts, spacing/shapes, buttons, chips and status messages exist | Reuse unchanged; opt in only at the Corner destination and relevant test surfaces |

Paths in the first column are relative to `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/`.

## 3. User flow and behavior contract

### 3.1 Layout and navigation

Use a **single-column `LazyColumn` in both sections**, including at 100%. With twelve catalog entries, a second layout/grid is unnecessary. Each item is a horizontal artwork/content row at normal sizes and a vertical card at large text. This satisfies the approved “list or grid” choice and removes fixed row-height arithmetic entirely.

List order: heading/balance → preview toggle and preview when expanded → section choices → category choices → current operation notice/retry → item rows or loading/empty/error state. All these blocks participate in the same scroll. The existing app bottom bar stays outside it, with insets consumed once by `CornerDestination`.

- Heading is `Góc Asa`; balance is `Số dư: 80 xu`. Use `FlowRow` so balance moves below the heading when needed. Loading never displays a fabricated zero.
- First entry is Owned / ALL. Keep section, category and explicit preview choice on tab switches and recreation. Do not add persistent settings for them.
- One category selection applies to both sections. Switching Owned ↔ Shop retains it. This changes the old independent filters intentionally.
- Section and category controls use `AsaChoiceChip` in separate `selectableGroup()` containers; selected means checkmark + 2dp border + standard selected semantics, in addition to color. Use a wrapping `FlowRow`, not a horizontal-only carousel.
- Preview is a sprite preview even if the saved preference is Live2D. It shows the saved equipment, including headwear, eyewear and all decoration slots. Its caption says `Xem trước đồ đang dùng`; do not imply it is a GL capture.
- Default preview expansion is true only if font scale <1.6 and usable content height ≥600dp. Otherwise start collapsed. An explicit user choice overrides that initial default and survives recreation; never collapse on every recomposition. The visible toggle is `Xem phòng và Asa` / `Thu gọn xem trước`, with expanded/collapsed state semantics.
- Keep independent saveable `LazyListState` for each `(section, category)` combination. Selecting a new category uses that category's remembered position or starts at its header; returning to a section restores its position. Use stable item IDs as list keys and prefixed keys for header/notice rows.
- `Shop` maps to Corner/Shop; `Inventory` maps to Corner/Owned; `House` maps to Corner/Owned/DECORATION. A House request overrides the current category once, without clearing pending operations. Retain `launchSingleTop`, `restoreState` and Back-to-Home behavior.
- Details are a modal sheet, not a new nav destination. It has a visible close button, dismisses on Back before navigation, traps focus in the modal, and restores focus to its invoking item. No drag-only action.
- The detail sheet scrolls its body independently while open; its title/close and action footer remain accessible. This is a modal scroll, not nested scrolling in the underlying list. At 200%, the footer is a vertical stack with a growing button height.

### 3.2 Item and transaction state matrix

| State/trigger | Visible behavior | Command behavior |
| --- | --- | --- |
| Tap `Xem món` or item name/art | Open full title, image, type, saved ownership, price and balance details | Zero writes; no operation ID allocated |
| Buyable item | `Giá: 80 xu`, `Bạn có 100 xu`, `Sau khi mua: 20 xu`, enabled `Mua · 80 xu` | One explicit confirm calls existing `buy(id)` |
| Balance 20, price 80 | `Bạn có 20 xu, còn thiếu 60 xu.`; disabled buy; secondary `Xem việc nhỏ` | No purchase; link closes sheet and opens existing Việc nhỏ tab |
| Owned durable | Check + `Đã có`, or `Đang mặc` / `Đang đeo` / `Đang đặt`; no active buy | `Xem đồ của mình` changes section, retains category, closes sheet and scrolls to the owned row |
| Owned food | `Số lượng: 2`; detail still offers another explicit purchase when funds permit | Food remains repeat-purchasable with a new operation per deliberate purchase |
| Purchase in flight | `Đang mua…`; button width reserved; no success yet | Disable all purchase/equip/consume actions across both sections |
| Throwable/lost acknowledgement/restored pending ID | `Giao dịch chưa được xác nhận. Chọn Thử lại để kiểm tra.`; explicit `Thử lại` | Keep original item/operation pair; no command on open, category change, resume or recreation |
| Explicit reconciliation in flight | `Đang kiểm tra giao dịch.` | Re-observe, then retry only the original operation through existing repository idempotency |
| `Purchased` or `AlreadyPurchased` returned | Check + `Đã thêm vào đồ của mình.`; `Xem đồ của mình` | Enable that link only when the matching observed inventory entry is present; no auto-equip or auto-consume |
| `AlreadyOwned` returned | `Bạn đã có món này.`; `Xem đồ của mình` after observation confirms it | No second debit; no purchase celebration |
| Definite rejection | Exact shortage or `Món này hiện không khả dụng.` / `Chưa xác nhận được giao dịch này. Thử tải lại nhé.` | Clear only the resolved operation; next explicit attempt may allocate a new ID |
| Equip action | Row shows `Đang lưu…`; previous preview remains until observed equipment changes | Existing equip use case only; failure keeps previous saved look and a local retryable error |
| Equip success | Check + `Đang mặc`, `Đang đeo` or `Đang đặt ở …` | Update preview/Home from repository flows, not a speculative UI copy |
| Food use in flight/uncertain | `Đang mời Asa ăn…` / `Lần dùng trước chưa được xác nhận. Chọn Thử lại để kiểm tra.` | Block repeated use and other mutations; explicit retry reconciles the original receipt ID |
| Food commit | `Đã mời Asa ăn Cơm hộp.` and observed quantity 2 → 1 | Existing reaction runs only after `Consumed`; `AlreadyConsumed` does not replay it |
| Out of food | `Đã hết món này.`; link to Shop/FOOD | Do not show an enabled consume button or a success animation |
| Local observation failure | Error in the list; keep last confirmed preview/balance if available and label it as prior data | Only retry observation/reconciliation; no whole-app reload |

Errors and uncertain operations stay in an inline `AsaStatusMessage` with a neighboring retry button; do not make them transient snackbars. Announce newly changed feedback once with a polite live region. Do not announce an old success again on tab return or recreation.

Reading failure must not erase a retained operation lock. Switching to the other section, dismissing details, or leaving/reopening the tab must not create an alternate way to purchase, equip or eat during an unresolved mutation. Browsing filters/details/navigation remains available. An explicitly pending purchase and an explicitly pending consumption restored from older routes both remain blocked; resolve purchase first, then consumption, using their separate retry buttons and IDs.

### 3.3 Owned actions, room slots and renderer honesty

| Type | Action | Saved-state label |
| --- | --- | --- |
| OUTFIT | `Mặc` | `Đang mặc` |
| ACCESSORY, including headwear and eyewear | `Đeo` | `Đang đeo` |
| FOOD | `Mời Asa ăn` | `Số lượng: %1$s` |
| DECORATION | `Đặt trong phòng` | Check + the slot label below |
| Unknown/invalid type | No invented use action | `Món này hiện chưa dùng được.` |

Use `ShopSeeds.roomSlotFor(id)` for catalog slot metadata, with the existing equipment/legacy-art mapping for already equipped legacy data. Never infer a slot from list position, translate the stored enum, or overwrite an unrelated slot.

| Existing stored slot | Visible label when placed |
| --- | --- |
| `LAMP` | `Đang đặt ở bàn · Đèn bàn` |
| `VASE` | `Đang đặt ở bàn · Bình hoa` |
| `NOTEBOOK` | `Đang đặt ở bàn · Sổ` |
| `PILLOW` | `Đang đặt trên giường · Gối` |
| `TEDDY` | `Đang đặt ở kệ · Gấu bông` |

The existing room compositor handles simultaneous slots and the deprecated single-decoration fallback. Keep `RoomSlot` coordinates, draw order, outfit/headwear/eyewear independence and repository validation unchanged. A future same-slot replacement uses the existing equip rule; WP5 does not create a slot editor or a new removal workflow.

Current `Live2DHomeRequest` carries no clothing state. Therefore its supported wearable set is **base outfit with no accessories**. Every shop outfit and both accessories require sprite rendering. Decoration alone does not: the existing `AsaRoom` composition can display it around either renderer.

- Show `Món này hiển thị bằng hình 2D để Asa mặc đúng đồ bạn chọn.` in wearable details and **above the owned row's use action**, before the user can apply it. Keep it visible in both saved renderer modes; users may change preference later.
- For Home's effective mode, explicit non-default outfit IDs/assets, any headwear/eyewear ID/asset, and unknown nonempty wearable metadata require sprite. Null/default base outfit without accessories may use Live2D if available. Be conservative with incomplete/legacy metadata; never silently discard an equipped wearable to select Live2D.
- Pass the same predicate to detail presentation and Home selection. Do not maintain separate UI and renderer allowlists.
- Keep the saved `characterRenderMode` value unchanged. If incompatible equipment is later removed through an existing data path, the next observation may select Live2D again if still available; do not add automatic preference writes.
- Preserve runtime failure handling. An equipment-forced sprite is not a GL failure and must not call `onLive2dFailed`. Check current effective mode in late GL failure callbacks so an obsolete surface cannot mark an unrelated mode as failed.
- Preview motion follows existing system reduced-motion support. Pause unnecessary sprite work when preview is collapsed/offscreen, the modal covers it, or the destination is paused. No new motion effects or lifecycle redesign of the native renderer.

## 4. Exact implementation file set and APIs

This is the future implementation manifest. **Only this plan file is written in the planning run.** Full paths are used so the next engineer can locate every change. Do not modify unrelated files to refresh formatting.

### 4.1 Production files to create

| Exact path | Responsibility |
| --- | --- |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/corner/CornerPresentation.kt` | Saveable selection value, shared category/type projections, safe price projection and detail projection |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/corner/CornerComponents.kt` | Common heading/balance, category filter, collapsible preview, catalog card, owned row and shared lazy-list item builders |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/corner/ItemDetailSheet.kt` | Stateless, scrollable item-details modal and explicit purchase action |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/theme/Wp5Layout.kt` | Only WP5 layout constants; no new color/font token family |

All APIs below live in the package corresponding to their file. New declarations are `internal` unless an existing public wrapper needs the type in its signature; in that case expose that value type and keep its implementation helpers internal. Use existing domain models, `CornerSection`, `ShopCategory`, Compose `Modifier`, `LazyListScope`, `Dp`, `StateFlow` and `@Composable` imports.

```kotlin
// feature/corner/CornerPresentation.kt
data class CornerSelection(
    val section: CornerSection = CornerSection.Owned,
    val category: ShopCategory = ShopCategory.ALL,
    val previewExpanded: Boolean? = null, // null = choose the initial adaptive default
    val detailItemId: String? = null,
)

enum class CornerUseAction { Wear, PutOn, Eat, Place }

data class CornerPrice(
    val price: Long,
    val available: Long,
    val shortfall: Long,
    val afterPurchase: Long?, // null when insufficient or item cannot be sold
)

data class CornerItemDetails(
    val itemId: String,
    val name: String,
    val assetKey: String,
    val type: String,
    val price: CornerPrice?, // null for owned-only/retired items lacking a valid catalog row
    val quantity: Long,
    val equipped: Boolean,
    val useAction: CornerUseAction?,
    val roomSlot: RoomSlot?,
    val requiresSprite: Boolean,
    val canBuy: Boolean,
)

fun ShopCategory.includesItemType(type: String): Boolean
fun restoreCornerCategory(routeRequest: String?, saved: String?, legacy: String?): ShopCategory
fun cornerUseAction(type: String): CornerUseAction?
fun cornerPrice(price: Long, balance: Long, enabled: Boolean): CornerPrice
fun cornerItemDetails(
    itemId: String,
    shop: ShopUiState,
    inventory: InventoryUiState,
    mutationsBlocked: Boolean,
): CornerItemDetails?
```

`cornerPrice` retains the actual balance in `available`; for a valid nonnegative balance and positive price, compute shortage as `price - minOf(price, balance)` and subtract for `afterPurchase` only if balance ≥ price. Invalid/nonpositive prices, negative balances or disabled catalog rows never become buyable and have no `afterPurchase`. For invalid price/balance return `shortfall = 0`, display the unavailable/read-error explanation and Retry instead of a misleading shortage. No `Int` casts, `abs(Long.MIN_VALUE)`, floating-point currency or subtraction that can overflow. Balance and price formatting uses decimal strings from `Long` and resource placeholders.

`includesItemType` maps ALL to all rows (including an unknown type for inspection), WEARABLES to OUTFIT/ACCESSORY, FOOD to FOOD, DECORATION to DECORATION. Unknown category strings restore as ALL. Detail lookup prefers the observed catalog and inventory values, not `ShopSeeds` quantity/price defaults. Keep full titles in detail; if an item disappears, retain its selected ID and show `Món này hiện không khả dụng.` with Close/Retry, never buy a different row at that position.

```kotlin
// feature/corner/CornerComponents.kt
@Composable
fun CornerHeading(balance: Long?, modifier: Modifier = Modifier)

@Composable
fun CornerCategoryFilter(
    selected: ShopCategory,
    onSelect: (ShopCategory) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable
fun CornerPreview(
    equipment: CompanionEquipment?,
    character: AsaPresentationState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onTapAsa: () -> Unit,
    motionAllowed: Boolean,
    modifier: Modifier = Modifier,
)

@Composable
fun CornerShopItemCard(
    item: ShopItem,
    equipment: CompanionEquipment,
    stacked: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable
fun CornerOwnedItemRow(
    item: InventoryItem,
    canUse: Boolean,
    busy: Boolean,
    stacked: Boolean,
    onOpen: (String) -> Unit,
    onUse: (String) -> Unit,
    modifier: Modifier = Modifier,
)

fun LazyListScope.cornerShopItems(
    state: ShopUiState.Content,
    stacked: Boolean,
    onOpen: (String) -> Unit,
)

fun LazyListScope.cornerOwnedItems(
    state: InventoryUiState.Content,
    mutationsBlocked: Boolean,
    stacked: Boolean,
    onOpen: (String) -> Unit,
    onEquip: (String) -> Unit,
    onConsume: (String) -> Unit,
)

// feature/corner/ItemDetailSheet.kt
@Composable
fun ItemDetailSheet(
    details: CornerItemDetails?,
    purchaseState: ShopPurchaseState,
    onBuy: (String) -> Unit,
    onOpenOwned: (String) -> Unit,
    onOpenSmallTasks: (() -> Unit)?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
)
```

`CornerPreview` uses `AsaCharacterStage(stageHeight = …, showDialogue = false)` and the existing `AsaRoom`/sprite assets. Render the existing dialogue/consumption feedback as text outside the illustration so collapse and reduced motion do not hide the saved result. With no observed equipment yet, show a labeled loading/retained preview, not an apparent reset to the default outfit. Item artwork is decorative when the neighboring name already identifies the item. Use row-scoped semantics for ownership and a separately focusable use/details button; do not merge away its click action. Make a name/details target at least 48dp high even when its two-line visual title is short.

### 4.2 Production files to modify

| Exact path | Change |
| --- | --- |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AsaCornerHost.kt` | Replace WP3 owned/shop slot implementation with the state-driven host API below; one main `LazyColumn`, saveable list states and common controls |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AppNavGraph.kt` | Collect both existing VMs, typed purchase/retained-snapshot signals and inventory blocking signal; V2-wrap Corner; preserve legacy adoption; wire guarded commands and existing navigation |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/TabNavigation.kt` | Add Corner selection keys and deterministic category restoration; retain old section/request keys and route behavior |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/shop/ShopScreen.kt` | Preserve existing entry-point arguments; use the common cards/filter/details instead of direct-buy plus/grid; add optional typed purchase state below |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/shop/ShopUiState.kt` | Add `ShopPurchaseState`; make category filtering call `includesItemType`; retain existing state constructors/messages for callers |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/shop/ShopViewModel.kt` | Publish typed purchase states without altering receipt/operation semantics; preserve last confirmed snapshot for presentation during failed reads |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/inventory/InventoryScreen.kt` | Preserve existing entry-point signature; use common list/filter/preview/owned rows and updated type-specific actions |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/inventory/InventoryUiState.kt` | Reuse common category predicate; retain typed notices and existing constructors |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/inventory/InventoryViewModel.kt` | Expose `mutationsBlocked`, including pending/eating/observation reload; retain last confirmed snapshot for preview |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/platform/CharacterRenderer.kt` | Add pure equipment predicate and optional equipment argument to existing resolver |
| `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/HomeScreen.kt` | Supply current observed equipment at all effective-mode checks and guard late failure callback with latest equipment |
| `shared/src/commonMain/composeResources/values/strings.xml` | Add only `wp5_*` resources listed in §6; use approved WP3 section labels; leave unrelated legacy resources unchanged |

```kotlin
// app/AsaCornerHost.kt — replace the slot API; update all repo callers in one commit
@Composable
fun AsaCornerHost(
    selection: CornerSelection,
    shopState: ShopUiState,
    inventoryState: InventoryUiState,
    purchaseState: ShopPurchaseState,
    inventoryMutationsBlocked: Boolean,
    character: AsaPresentationState,
    onSelectionChange: (CornerSelection) -> Unit,
    onBuy: (String) -> Unit,
    onEquip: (String) -> Unit,
    onConsume: (String) -> Unit,
    onRetryShop: () -> Unit,
    onRetryInventory: () -> Unit,
    onTapAsa: () -> Unit,
    onOpenSmallTasks: () -> Unit,
    motionAllowed: Boolean,
    modifier: Modifier = Modifier,
    retainedShop: ShopSnapshot? = null,
    retainedInventory: ShopSnapshot? = null,
)

// feature/shop/ShopUiState.kt
sealed interface ShopPurchaseState {
    data object Idle : ShopPurchaseState
    data class Buying(val itemId: String) : ShopPurchaseState
    data class Checking(val itemId: String) : ShopPurchaseState
    data class Resolved(val itemId: String, val result: PurchaseResult) : ShopPurchaseState
}

// Add to ShopViewModel; existing constructor and buy/retry/category APIs remain
val purchaseState: StateFlow<ShopPurchaseState>
val lastConfirmedShop: StateFlow<ShopSnapshot?>
fun clearResolvedPurchaseFeedback()

// Add to InventoryViewModel; existing constructor and commands remain
val mutationsBlocked: StateFlow<Boolean>
val lastConfirmedShop: StateFlow<ShopSnapshot?>

// feature/shop/ShopScreen.kt — trailing parameter only; existing calls still compile
@Composable
fun ShopScreen(
    state: ShopUiState,
    onBuy: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenInventory: () -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
    purchaseState: ShopPurchaseState = ShopPurchaseState.Idle,
    onOpenSmallTasks: (() -> Unit)? = null,
)

// platform/CharacterRenderer.kt — existing two-argument callers stay valid
fun equipmentRequiresSprite(equipment: CompanionEquipment): Boolean
fun resolveHomeCharacter(
    stored: CharacterRenderMode,
    rendererAvailable: Boolean,
    equipment: CompanionEquipment = CompanionEquipment(),
): CharacterRenderMode
```

`AsaCornerHost` receives presentation signals and callbacks; it is not a new transaction owner or a third ViewModel. It obtains current equipment/balance from active content or its retained snapshot arguments during error presentation. These snapshots are display-only fallbacks and never make failed/loading data buyable. The active observation still controls list/error state. Prefer the active section's newest confirmed snapshot; never combine a price from one row with an index from another.

Lifecycle wiring in `CornerDestination` keeps `InventoryViewModel.onResume/onPause` tied to actual destination visibility, so its existing reaction deadlines still advance while the preview is collapsed. The host separately gates preview motion by visibility/modal state. The wearable explanation is always shown, so Corner needs no new Settings collector. Home keeps its existing renderer-preference observation and missing-Settings sprite fallback; neither path writes defaults.

The standalone Shop/Inventory functions remain useful presentation entry points for their existing tests. They use the same item builders and V2 components, retaining their screen-specific title/back callback where applicable. Relevant callers must supply `AsaV2Theme`; they must not silently install a new theme inside arbitrary children. Production routes all use the unified host. The standalone Shop wrapper omits the task link when its optional callback is absent; production always supplies a functioning task link. Do not leave the old direct-buy implementation behind as a second path.

Typed-state rules:

1. Restore a saved purchase pair as `Checking`, with no automatic command. `Buying` is set synchronously before launching a first attempt. Explicit retry stays `Checking` while observing/reconciling. Every definite `PurchaseResult` becomes `Resolved`; a throwable remains `Checking`. Do not decide success by matching a Vietnamese message string.
2. Existing `ShopUiState` messages and busy flags can remain for compatible callers. The typed signal is authoritative for purchase feedback, including Loading/Error where the old state does not expose pending IDs. An unresolvable/invalid result is not success.
3. Update `InventoryViewModel.mutationsBlocked` whenever busy, pending or eating changes, **before** `publish()` can return early for `loaded == false`. A failed observation does not unlock an uncertain use. Reset only after a definitive result/observed non-eating state according to the existing logic.
4. At the destination, block `buy` if inventory is blocked; block `equip/consume` if purchase is Buying/Checking. Read the latest flow values inside the callback, not only a remembered Composable Boolean. Existing VM guards block duplicates in the same owner. Keep one entry-scoped instance of each VM; do not create owners per category or sheet.
5. Retain `KEY_ITEM`, `KEY_OP`, `KEY_CATEGORY`, `wp3.shop`, `wp3.inventory`, `CORNER_SECTION_KEY`, `CORNER_CATEGORY_REQUEST_KEY`, and legacy operation adoption. No operation is minted by detail open, post-purchase navigation or state restoration.
6. Match typed feedback to the selected item ID. `clearResolvedPurchaseFeedback()` changes only `Resolved` to `Idle`; it cannot clear Buying/Checking or saved operation keys. The destination calls it when starting a new detail visit or leaving the resolved result for Owned. This lets a deliberate second food purchase show a fresh buy decision instead of the previous success. Opening/dismissing details during an uncertain transaction preserves that transaction and its lock.

Add these presentation keys in `TabNavigation.kt`: `CORNER_CATEGORY_KEY = "wp5.corner.category"`, `CORNER_PREVIEW_KEY = "wp5.corner.previewExpanded"`, `CORNER_DETAIL_KEY = "wp5.corner.detailItem"`. Encode enums as their existing names, nullable expansion as key absence, and details as a nullable item ID. Initialization order is: one-shot route category request → existing WP5 category → active legacy VM category → ALL. Synchronize the chosen category into both VMs using `selectCategory`; preserve old saved keys for backward restoration. Explicit route requests close stale details. Save list states with `LazyListState.Saver` under section/category names; do not persist pixel offsets in Room.

No edits to `App.kt`, `LegacyTheme.kt`, `Color.kt`, `Typography.kt`, `AsaButtons.kt`, `AsaChoiceChip.kt`, `AsaRoom.kt`, `RoomSlot.kt`, `ShopSeeds.kt`, repositories/use cases, schema JSON, Gradle files, manifest, native renderer or server are planned. `HouseScreen.kt` may remain unreachable legacy code; the House route must continue to redirect without composing it.

### 4.3 Test, golden and evidence files

Create:

- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/corner/CornerPresentationTest.kt`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/platform/EquipmentRenderPolicyTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerNavigationTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerFlowTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerGoldenTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/fixtures/Wp5Fixtures.kt`
- New PNGs matching exactly `androidApp/src/test/screenshots/wp5_<specimen>_<width>x<height>_<light|dark>_fs<100|200>_<top|action|result>.png`, generated only by §9's matrix.

Modify these shared tests to add the methods in §8:

- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/shop/ShopViewModelTest.kt`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/inventory/InventoryViewModelTest.kt`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/app/theme/AsaColorContrastTest.kt`

Modify these existing Android tests for the details-first flow, V2 wrapping, lazy-list scrolling, shared filter, new copy, or the replacement host API. Keep their current behavioral coverage:

- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/CoreLoopComposeTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint2CoreLoopComposeTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/QuestShopUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ShopInventoryUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ShopNoEquipUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/NavigationTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp3NavigationUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp3TodayUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint5UiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint1RenderTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint2RenderTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint5GoldenTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp3GoldenTest.kt`

Also modify `scripts/required-tests.txt`, `scripts/verify.sh` (only additive required methods / raised floors), `README.md` (WP5 behavior/counts/size), and `docs/KNOWN_ISSUES.md` (actual WP5 device evidence or pending entries). Those documentation changes belong to implementation, not this run. Preserve the existing shared persistence/atomicity/consumption suites and all WP4 tests.

## 5. Tokens and component styling

### 5.1 Reused color tokens: exact light/dark values

Read ordinary tokens from `MaterialTheme.colorScheme` and status tokens from `AsaDesign.colors`, **inside `AsaV2Theme`**. Do not duplicate these as a WP5 palette. No dynamic color is introduced. All text labels/badges use opaque surfaces; no price or CTA is overlaid on product/room artwork.

| Role/API | Light | Dark | WP5 use |
| --- | --- | --- | --- |
| `background` | `#FAF8FC` | `#17131D` | Main list |
| `surface` | `#FFFFFF` | `#211B29` | Cards, modal, unselected chips |
| `AsaDesign.colors.surfaceRaised` | `#F0EBF6` | `#2C2535` | Artwork well |
| `onSurface` / `onBackground` | `#292332` | `#F5EFF8` | Names, balance, details |
| `onSurfaceVariant` | `#655C70` | `#C4B9CE` | Price/supporting text |
| `outline` | `#887B96` | `#988BA5` | Recognizable control border |
| semantic `divider` | `#DED7E6` | `#483F52` | Decoration only |
| `primary` / `onPrimary` | `#6F5AA8` / `#FFFFFF` | `#D4C4FF` / `#351F63` | Buy/use buttons |
| `primaryContainer` / `onPrimaryContainer` | `#E6DEFF` / `#241448` | `#493769` / `#EDE4FF` | Selected category/section |
| `secondary` / `onSecondary` | `#9A4565` / `#FFFFFF` | `#F2B7CE` / `#52243A` | Existing pink identity, restrained accents |
| `secondaryContainer` / `onSecondaryContainer` | `#F8E2EC` / `#54233A` | `#512F40` / `#FFDCE9` | Optional nonessential accent, never error |
| `success.foreground` / `container` / `onContainer` | `#256C51` / `#E2F2E9` / `#256C51` | `#9CDBB8` / `#193D2D` / `#9CDBB8` | Confirmed use/purchase, check badge |
| `warning.foreground` / `container` / `onContainer` | `#805200` / `#FFF0CF` / `#805200` | `#F0CC83` / `#43331A` / `#F0CC83` | Insufficient coins |
| `error.foreground` / `container` / `onContainer` | `#AA3346` / `#FCE4E8` / `#631D2A` | `#FFB2BD` / `#4B2330` / `#FFD9DE` | Definite save/read failure |
| `info.foreground` / `container` / `onContainer` | `#285C90` / `#E4EFFB` / `#285C90` | `#ACCDF5` / `#23374D` / `#ACCDF5` | Renderer explanation, uncertain-operation instructions |
| semantic `scrim` | `#52000000` (32% black) | `#7A000000` (48% black) | Modal backdrop; use semantic alpha, not opaque Material `scrim` |

Disabled primary fill is existing `onSurface` at 12% composited over `surface`; its content is `onSurface` at 38% over that fill. Disabled secondary/chip behavior remains WP1's implementation. Never use disabled-opacity content as the only explanation of a shortage; readable shortage text sits outside the button. Active text must meet 4.5:1; meaningful borders/checks/focus indicators 3:1. Inactive controls are not claimed to meet active-text contrast.

### 5.2 Typography (same in light and dark)

| Material role | Size / line height | Weight | WP5 use |
| --- | --- | --- | --- |
| `headlineLarge` | 26 / 34sp | 600 | Góc Asa |
| `titleLarge` | 20 / 28sp | 600 | Sheet title, section heading |
| `titleMedium` | 18 / 26sp | 600 | Item title |
| `titleSmall` | 16 / 24sp | 500 | Balance |
| `bodyLarge` | 16 / 24sp | 400 | Detail explanation and error |
| `bodyMedium` | 14 / 21sp | 400 | Price, ownership, quantity, slot |
| `labelLarge` | 15 / 22sp | 600 | CTA, chip, preview toggle |
| `labelMedium` | 12 / 18sp | 500 | Nonessential short caption only |

All retain `letterSpacing = 0.sp`, `FontSynthesis.None`. Names allow two lines in a compact row and have a visible details action for the complete name; details use no line cap. At stacked/200% layout, names and all operational explanations may grow without a cap. Never ellipsize a CTA, shortage, operation result or safety/renderer explanation; never reduce font size to fit. Test 100/130/160/200% without assigning a fixed physical height to text.

### 5.3 Existing geometry and new layout constants

Reuse `AsaSpacing` 4/8/12/16/24/32dp; 16dp screen/card padding, 24dp between groups, 8–12dp between related items. Reuse `AsaShapes` button 16dp, field 14dp, card 20dp, sheet top 28dp/bottom 0dp, pill chip 50%; `AsaSizes` minimum touch 48dp, primary minimum height 56dp, secondary 48dp, icon 24dp, check 18dp, ordinary border 1dp, selected/focus border 2dp. Elevation: card 0dp, optional raised 1dp, modal 8dp; tonal elevation 0dp to retain defined colors.

`Wp5Layout.kt` adds exactly this object; values are the same in both themes:

```kotlin
internal object Wp5Layout {
    val rowArtwork: Dp = 80.dp
    val stackedArtwork: Dp = 96.dp
    val detailArtwork: Dp = 144.dp
    val compactDetailArtwork: Dp = 80.dp
    val previewHeight: Dp = 200.dp
    val compactPreviewHeight: Dp = 120.dp
    val shortContentHeight: Dp = 600.dp
    val stackedBelowWidth: Dp = 360.dp // measured content width, after screen padding
    val itemGap: Dp = 12.dp
    val footerPadding: Dp = 16.dp
    const val stackedFontScale: Float = 1.6f
}
```

Use a stacked row if `fontScale >= 1.6f || contentWidth < 360.dp`. Thus 360dp phone/16dp margins stacks even at 100%; 411dp may use horizontal rows at 100%; both stack at 200%. Height is intrinsic; `heightIn(min = …)` applies only to touch targets. At short height/200%, expanded preview uses 120dp and detail art 80dp; otherwise 200dp/144dp. Preview can always be collapsed without losing feedback. No fixed card height, grid row multiplication or nested non-scrolling grid. Layout adaptations are immediate; use installed Material sheet/press behavior and existing motion gates, without custom transitions.

## 6. Vietnamese resource contract

Add these keys to `shared/src/commonMain/composeResources/values/strings.xml`; use `stringResource` and numbered placeholders. Reuse `wp3_tab_corner`, `wp3_corner_owned`, `wp3_corner_shop`, existing `retry`, `back`, `coin_balance` where exact text matches. Keep unrelated old keys to avoid changing other screens.

| Key(s), all prefixed `wp5_` | Value |
| --- | --- |
| `category_all`, `category_wearables`, `category_food`, `category_decor` | `Tất cả`; `Trang phục`; `Đồ ăn`; `Trang trí` |
| `preview_caption`, `preview_expand`, `preview_collapse` | `Xem trước đồ đang dùng`; `Xem phòng và Asa`; `Thu gọn xem trước` |
| `preview_expanded`, `preview_collapsed` | `Đang mở xem trước`; `Đã thu gọn xem trước` |
| `view_item`, `view_item_description`, `close_item` | `Xem món`; `Xem món %1$s`; `Đóng chi tiết món` |
| `price`, `available`, `after_purchase`, `insufficient` | `Giá: %1$s xu`; `Bạn có %1$s xu`; `Sau khi mua: %1$s xu`; `Bạn có %1$s xu, còn thiếu %2$s xu.` |
| `buy`, `buying`, `checking_purchase` | `Mua · %1$s xu`; `Đang mua…`; `Đang kiểm tra giao dịch.` |
| `purchase_pending` | `Giao dịch chưa được xác nhận. Chọn Thử lại để kiểm tra.` |
| `purchase_success`, `already_owned`, `open_owned`, `open_tasks` | `Đã thêm vào đồ của mình.`; `Bạn đã có món này.`; `Xem đồ của mình`; `Xem việc nhỏ` |
| `not_owned`, `owned`, `wear`, `put_on`, `eat`, `place` | `Chưa có`; `Đã có`; `Mặc`; `Đeo`; `Mời Asa ăn`; `Đặt trong phòng` |
| `worn`, `accessory_worn`, `quantity`, `out_of_stock` | `Đang mặc`; `Đang đeo`; `Số lượng: %1$s`; `Đã hết món này.` |
| `using`, `eating`, `consumed`, `consume_pending` | `Đang lưu…`; `Đang mời Asa ăn…`; `Đã mời Asa ăn %1$s.`; `Lần dùng trước chưa được xác nhận. Chọn Thử lại để kiểm tra.` |
| `sprite_explanation` | `Món này hiển thị bằng hình 2D để Asa mặc đúng đồ bạn chọn.` |
| `read_error`, `save_error`, `unavailable`, `invalid_operation`, `unsupported_use` | `Chưa đọc được đồ trên máy. Bạn thử lại nhé.`; `Chưa lưu được. Thử lại nhé.`; `Món này hiện không khả dụng.`; `Chưa xác nhận được giao dịch này. Thử tải lại nhé.`; `Món này hiện chưa dùng được.` |
| `retained_preview` | `Đang hiển thị đồ đã đọc trước đó.` |
| `owned_empty`, `owned_empty_wearables`, `owned_empty_food`, `owned_empty_decor` | `Bạn chưa có món nào. Ghé cửa hàng xem nhé.`; `Bạn chưa có trang phục. Ghé cửa hàng xem nhé.`; `Bạn chưa có đồ ăn. Ghé cửa hàng xem nhé.`; `Bạn chưa có đồ trang trí. Ghé cửa hàng xem một món nhé.` |
| `open_shop`, `open_shop_wearables`, `open_shop_food`, `open_shop_decor` | `Xem cửa hàng`; `Xem trang phục`; `Xem đồ ăn`; `Xem đồ trang trí` |
| `shop_empty`, `shop_category_empty`, `loading` | `Cửa hàng chưa có món nào.`; `Chưa có món trong danh mục này.`; `Đang đọc đồ trên máy…` |
| `placed_lamp`, `placed_vase`, `placed_notebook`, `placed_pillow`, `placed_teddy` | Exactly the five slot labels in §3.3 |

Type labels reuse category names, except ACCESSORY uses a new `wp5_type_accessory = Phụ kiện`. Use-action content descriptions are `%1$s: %2$s` with action then full item name (`wp5_use_description`), e.g. `Đeo: Kính tròn`. This distinguishes repeated buttons without hiding their visible labels. Unknown type displays `wp5_type_other = Món khác`. Error copy follows mình–bạn tone without guilt, slang or invented technical explanations.

## 7. Assets and font packaging

### 7.1 Existing font bundle; zero new font bytes in WP5

The font files are already bundled. Reuse the pinned provenance in [SOURCE.md](../../third_party/fonts/be-vietnam-pro/SOURCE.md). Google Fonts' [pinned metadata](https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/METADATA.pb) lists the static 400/500/600 files and Vietnamese subset; its [pinned OFL](https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/OFL.txt) allows bundling with the copyright and license.

Base download URL, for restoration only:

`https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/`

| Source suffix | Existing destination | Bytes | SHA-256 |
| --- | --- | ---: | --- |
| `BeVietnamPro-Regular.ttf` | `shared/src/commonMain/composeResources/font/be_vietnam_pro_regular.ttf` | 132,948 | `cd1ef6e9d7db28ad5cdb88a65ccbe693870e60d340b791f349d248342b4fe4c3` |
| `BeVietnamPro-Medium.ttf` | `shared/src/commonMain/composeResources/font/be_vietnam_pro_medium.ttf` | 135,980 | `b60832bfa0fcd015158112c64d7e3fdad3b0c6287d1823f85a3103636e845268` |
| `BeVietnamPro-SemiBold.ttf` | `shared/src/commonMain/composeResources/font/be_vietnam_pro_semibold.ttf` | 136,736 | `bd8e27eb02720b9d91e59e4f10a90878643219f25ce6a8d9a4f06a8a88d3bb71` |
| `OFL.txt` | `third_party/fonts/be-vietnam-pro/OFL.txt` and `shared/src/commonMain/composeResources/files/licenses/be_vietnam_pro/OFL.txt` | 4,397 per copy | `6b7f8f73609a25ea78c891e34cf37b06f8a676b7ea986e941e43b009110f2a85` |

If a checkout needs restoration, download these exact suffixes over HTTPS from that pinned revision, verify each hash, copy unmodified TTFs to their existing paths, and make the two OFL files byte-identical. Never download during Gradle build or at runtime; never use a moving `main` URL as the build source. No Android `res/font` duplicate, extra weights, italics, variable font or subsetting.

`rememberBeVietnamProFontFamily()` already maps generated `Res.font` resources to Normal/Medium/SemiBold; `AsaV2Theme(useSystemFont = true)` chooses `FontFamily.Default` with the same declared text styles. Use that explicit fallback for tests and supported environments; do not silently swallow packaging errors. Android's normal glyph fallback handles unsupported characters; mixed Vietnamese–English and combining marks still need layout checks. No new user font preference is added.

Raw TTF total = **405,664 bytes (~396.2 KiB)**; plus one packaged OFL = **410,061 bytes (~400.5 KiB)**. Source-side license/provenance are not a second runtime font bundle. This is existing cost, so WP5's planned font/art delta is **0 bytes**. Compressed APK delta must be measured, not inferred from raw sizes.

### 7.2 Artwork and size evidence

Reuse `ShopItemArtwork`, `artDrawable`, `AsaCharacterStage`, `AsaRoom`, `AssetCatalog`, `ShopSeeds` and current `composeResources/drawable` WebP assets. No generated raster, new icon library or changes under `art/`/`scripts/sync-assets.sh`.

During implementation, save pre/post debug and unsigned release APK sizes using the same build variant/toolchain. Current README's WP4 figures are debug **32,862,146 bytes**, unsigned release **26,902,744 bytes**; remeasure the actual branch base rather than treating historical artifacts as new measurements. `checkApkContents`/`checkApkContentsRelease` must still pass; inspect ZIP entries to confirm exactly three TTFs and one runtime OFL, no duplicate fonts, unlicensed assets or secrets. Explain any material growth in the PR. Test PNGs are not APK assets.

## 8. Behavior and accessibility tests

Use the installed Kotlin test/coroutine test, Robolectric, Compose test, real-file Room fixtures and Roborazzi stack. No testing dependency is added. New method names below are required manifest entries (`shared|app fully.qualified.Class|method` in the existing space-separated file format).

### 8.1 Shared tests: 22 additional methods

`CornerPresentationTest` (8):

1. `categories_matchShopAndOwnedIncludingAccessories` — same membership in both sections; ALL retains unknown type for inspection.
2. `useActions_andSlotLabels_matchExistingItemTypes` — four verbs, five slots and unknown-type unavailable behavior.
3. `priceProjection_reportsExactBalanceAndShortfallWithoutOverflow` — 20/80 → shortage 60; exact balance, zero, `Long.MAX_VALUE`, negative balance and invalid price.
4. `details_preserveFullVietnameseNamesAndObservedQuantity` — use actual observed values, full combining-mark title and mixed Vietnamese/English.
5. `ownedDurableDisablesBuy_butOwnedFoodCanBeBoughtAgain` — no change to durable versus consumable policy.
6. `missingOrDisabledItem_neverBorrowsAnotherRowsAction` — disappeared/retired/invalid row cannot dispatch by list index.
7. `blockedOperation_disablesPurchaseEquipAndConsumptionProjection` — include a pending operation in the other section.
8. `selectionRestoration_prefersRouteThenSavedThenLegacyCategory` — test `restoreCornerCategory` for first-owned default, unknown category and one-shot House override.

Add to `ShopViewModelTest` (4):

1. `detailOpen_doesNotAllocateOrPurchase_untilExplicitConfirm` — opening UI creates no saved operation; confirm creates one.
2. `typedPurchaseState_waitsForCommitAndKeepsResolvedItemIdentity` — held writer/result, changed filter, exact item/result; no early success.
3. `typedPendingState_survivesReadFailureAndReusesOriginalOperation` — restored IDs, failed re-observation, explicit retry only, unchanged operation ID.
4. `alreadyPurchasedAndAlreadyOwned_doNotReplaySuccessEffects` — resolved message allowed, no sound/reaction/debit replay; food's deliberate next purchase uses a new ID.

Add to `InventoryViewModelTest` (3):

1. `mutationBlock_survivesObservationReloadAndUncertainConsumption` — no unlock during Loading/Error/retry.
2. `equipFailure_keepsObservedEquipmentAndDoesNotChangeRendererPreference` — held/failing equip, no optimistic outfit change or settings write.
3. `recreatedConsumption_preservesQuantityReceiptAndSingleReaction` — one confirmed receipt/decrement, no replay animation on `AlreadyConsumed`, reduced-motion still returns feedback.

`EquipmentRenderPolicyTest` (4):

1. `baseEquipment_allowsAvailablePreferredLive2d` — null/default base and no accessories.
2. `everyCatalogWearableAndUnknownMetadata_requiresSprite` — all current outfits, beret/glasses, ID-only/asset-only/unknown metadata.
3. `decorations_doNotForceSpriteAndStoredSpriteStillWins` — all five slots, unavailable renderer, explicit SPRITE.
4. `equipmentRoundTrip_changesEffectiveModeWithoutSettingsWrites` — LIVE2D preference → incompatible equipment → sprite → base equipment → LIVE2D; pure input remains unchanged.

Add to `AsaColorContrastTest` (3), reusing its luminance, composite and installed-ripple helpers:

1. `wp5ItemDetailAndOwnershipPairs_lightAndDark_meetContrast` — actual card/artwork-well/price/name/balance and selected-control combinations, opaque labels.
2. `wp5ShortagePendingAndResultPairs_lightAndDark_meetContrast` — warning/info/error/success text ≥4.5:1 and glyph ≥3:1.
3. `wp5PressedFocusedAndSelectedPairs_lightAndDark_meetContrast` — reuse actual installed ripple alphas and `AsaFeedback`; include primary button/focus, selected chips/checks/borders and secondary actions. Disabled controls tested separately for disabled semantics, not falsely certified at 4.5:1.

Keep existing real-file `PurchaseAtomicityTest`, `ConsumeItemTest`, `EquipmentPersistenceTest`, `WalletLedgerTest`, catalog/migration and reward suites unchanged. Extend their use through UI flow tests below; no redundant new migration is planned.

### 8.2 App tests: 21 additional behavior methods

`Wp5CornerUiTest` (12):

1. `firstEntry_showsOwnedAndConsistentCategories`
2. `shopCardOpensDetails_withoutPurchasing`
3. `detailShowsPriceBalanceAndShortfall_beforeExplicitBuy`
4. `purchaseHeldPendingAndFailure_neverShowFalseSuccess`
5. `confirmedPurchase_opensMatchingOwnedRowWithoutAutoUse`
6. `ownedActions_showTypeSpecificVerbsAndSavedStates`
7. `unsupportedWearable_explainsSpriteBeforeUse`
8. `filters_haveChecksSelectedRolesAnd48DpTargets`
9. `allActions_atWidthsAndFontScales_areReachableUncutAndNonoverlapping`
10. `previewCollapses_withoutHidingResultOrBlockingTheList`
11. `sheetBackCloseAndFocus_restoreTheInvokingItem`
12. `loadingEmptyReadErrorAndRetainedPreview_remainTruthful`

Method 9 loops **360×640 and 411×891dp**, light/dark, font scales **1.0/1.3/1.6/2.0**; scrolls to each action; checks unclipped and visible bounds inside the usable viewport; checks ≥48×48dp with no overlapping interactive bounds; invokes each relevant callback exactly once. Retrieve `GetTextLayoutResult` where Text exposes it and assert no ellipsis/overflow for operational text. For the existing canvas-drawn loading label, compare its measured text layout against its actual allocated bounds; do not infer fit from a screenshot or semantics alone. Include sheet Close, Retry, preview toggle, section/category chips, details, buy, use, empty-state CTA and task link. Test disabled semantics/callback suppression as well as visual size.

Semantics assertions check RadioButton/selected for single-choice groups, visible checkmarks in the unmerged tree, ownership/use state text, action-specific descriptions, headings, expanded state and one polite result announcement. Inspect merged and unmerged trees so `clearAndSetSemantics` on decorative images does not hide controls. Manual TalkBack remains in the device gate.

`Wp5CornerNavigationTest` (4):

1. `legacyShopInventoryAndHouse_selectOneCorrectCornerDestination`
2. `tabAndCategoryRoundTrip_restoresIndependentListPositions`
3. `recreation_restoresDetailsPreviewAndBothPendingOperationsWithoutWrites`
4. `detailBackThenTabBack_returnsHomeWithoutDuplicateEntries`

`Wp5CornerFlowTest` (5), using real-file DB/container fixtures and held/failing writers:

1. `earnBuyWearAndReopen_preservesLedgerEquipmentAndHomeSprite` — gift 50 + wake 30 → beret 80 → balance 0; purchase details, explicit buy, open owned, explanation, equip, Home, reopen. Test with saved LIVE2D and available fake renderer; saved preference stays LIVE2D while effective sprite shows beret.
2. `earnBuyFoodAndEatRapidly_writesOneReceiptAndDecrement` — gift 50 + wake 30 → bento 30 → balance 50; one use despite rapid taps. Reopen preserves quantity/receipt; no hunger or extra reward.
3. `earnBuyDecorAndReopen_keepsOtherFourSlotsAndHomeRoom` — gift 50 + all rewards 100 → lamp 150; start with four fixture-owned decorations, place lamp, confirm all five slots and saved balance after reopen. Fixture grants are test setup, not production seed changes.
4. `unresolvedPurchase_blocksOwnedMutationsUntilExplicitSameOperationRetry` — switch sections/filters, recreate, inject observation failure and retry original item; one debit, no consume/equip bypass.
5. `unresolvedFoodUse_blocksShopMutationsAndReplaysNoReaction` — fail acknowledgement/observation, dismiss details, retry receipt; no extra food purchase or decrement while unresolved.

### 8.3 Existing assertions to migrate deliberately

- Existing direct `buy_<id>` card clicks become `view_<id>` → detail price assertion → `buy_<id>`. Keep `buy_<id>` exclusively on the modal confirmation, so tests cannot pass through the removed direct-buy path.
- Preserve `item_<id>`, `art_<id>`, `owned_<id>`, `equip_<id>`, `consume_<id>`, `category_<ENUM>`, `corner_owned`, `corner_shop`, `coin_balance`, `shop_list`, `shop_pending_retry`, `inventory_pending_retry` tags. Add `corner_root`, `owned_list`, `corner_preview_toggle`, `corner_preview`, `view_<id>`, `wp5_detail`, `wp5_detail_close`, `wp5_detail_body`, `wp5_detail_action` and `wp5_result` for new controls/screenshot anchors. The buy/use buttons still need tags specific to their item; action containers may carry the generic anchor tag.
- Existing scrolling tests must use `performScrollToNode(hasTestTag(...))` on the lazy list for uncomposed rows; update offset comparisons to `LazyListState` semantics/visible item ID plus offset. Do not enlarge the viewport to make every item exist at once.
- `ShopNoEquipUiTest.buyWearableAndDecor_shopHasNoEquip_inventoryStillEquips` remains valid: Shop offers `Xem đồ của mình`, not an equip callback. Preserve that test and name, adding details before each purchase.
- Update accessory `Đang mặc` assertions to `Đang đeo`, decoration `Đang trang trí` to the matching placement label, and `Kho đồ` in changed surfaces to `Đồ của mình`. No unrelated screen strings are globally replaced.
- Replace `ShopInventoryUiTest.eatingFeedback_staysVisibleWhenInventoryScrolls` with **`eatingFeedback_remainsReachableWhenPreviewScrollsOrCollapses`**. The full fixed preview no longer stays above the list. Assert the persisted consumption result remains available as text, can be revisited while scrolling, and the preview can be expanded/reached without losing item actions at 320×480dp. Keep existing rapid-tap, receipt, eating-motion and error tests. Update this one class/method pair in `required-tests.txt`; it is not in `verify.sh`'s legacy required-name set. Do not retain the misleading old name with opposite assertions.
- New UI behavior methods plus eight golden methods below add **29 app tests**. Looped screenshots/scales do not count as separate JUnit tests. All existing non-obsolete tests stay required; any additional necessary rename must update both required-name sources in the same implementation commit.

## 9. Roborazzi fixtures, names and controlled migration

### 9.1 Fixtures and new screenshot tests

Use SDK 36, `RobolectricTestRunner`, native graphics and `RenderHostApplication`, matching existing tests. `fixtures/Wp5Fixtures.kt` reuses `Wp3Viewport`, `Wp3Compact` (360×640), `Wp3Wide` (411×891), and the installed screenshot APIs. It must include the real app bottom bar selected on Corner plus 24dp top/bottom system-chrome reservations, as existing WP3/WP4 samples do. Capture a root tagged `wp5_sample` sized to the exact viewport at mdpi; assert PNG dimensions using BitmapFactory.

Use `RuntimeEnvironment.setQualifiers("w360dp-h640dp[-night]-mdpi")` or the 411×891 equivalent plus `setFontScale(1f|2f)`. Pass the same explicit dark flag to `AsaV2Theme`; do not call `isSystemInDarkTheme()` inside a sample in a way that overrides it. Restore qualifiers, font scale, locale and animator setting in `@After`. Fix locale to vi-VN, time to `2026-11-12T05:00:00Z`, use injected clocks, and disable advancement of sprite/motion clocks. Do not change the test process timezone to UTC; only date-sensitive fixtures use a fixed injected zone. Verify still runs under all three requested process zones.

Fixtures use these named states, all with deterministic IDs:

- `OwnedReady`: pajama owned/equipped, beret and glasses owned, bento quantity 2, all five decorations owned with two placed; matching catalog entries and balance 80.
- `ShopReady`: all twelve current seed items, balance 200; accurate observed ownership and equipment. Include both buyable and already-owned durable rows and a repeat-buyable food row.
- `DetailReady`: unowned beret price 80, balance 100 → projected 20.
- `DetailInsufficient`: same beret, balance 20 → shortage 60; task link.
- `Buying`, `PurchasePending`, `PurchaseSuccess`, `PurchaseFailure`: held command, restored original operation, confirmed receipt plus observed inventory, and definitive invalid-item result respectively. These are separate fixtures; never derive success just from a changed counter in a Composable.
- `OwnedEmpty`, `CategoryEmpty`, `Loading`, `ReadErrorRetained`, `EquipError`, `FoodReady`, `FoodEating`, `FoodPending`, `RoomFiveSlots`, `HouseAlias`, `UnsupportedWearable`.
- `LongName`: `Bộ đồ ngủ mùa đông cùng Asa — phiên bản hoa anh đào`, mixed English and a name with decomposed Vietnamese accents; use stable fixture item ID/asset, no production catalog rename. Test system-font fallback separately.

`Wp5CornerGoldenTest` adds these **eight** JUnit methods. “Full” means both widths × light/dark × 100/200%; “200” means both widths × light/dark at 200%. Do not add irrelevant Cartesian products beyond this table.

| Exact method name | Specimen names | Matrix / anchors |
| --- | --- | --- |
| `ownedAndShop_360And411_lightDark_100And200` | `owned_ready`, `shop_ready` | Full; `top` and `action` after revealing an owned-use / item-details action |
| `itemDetailsAndInsufficient_360And411_lightDark_100And200` | `detail_ready`, `detail_insufficient` | Full; `top` and `action`, with complete price/shortage and footer |
| `buyingPendingSuccessAndFailure_360And411_lightDark_200` | `buying`, `purchase_pending`, `purchase_success`, `purchase_failure` | 200; `action`, plus `result` for confirmed outcome |
| `ownedUseAndError_360And411_lightDark_200` | `owned_empty`, `category_empty`, `loading`, `read_error_retained`, `equip_error` | 200; `top`, and `action` for each retry/empty CTA |
| `foodReadyEatingAndPending_360And411_lightDark_200` | `food_ready`, `food_eating`, `food_pending` | 200; `action`; `result` for quantity/reaction after commit |
| `roomAndHouseAlias_360And411_lightDark_100And200` | `room_five_slots`, `house_alias` | Full; `top` with explicitly expanded preview, `action` at placement row |
| `longNamesAndFallback_360And411_lightDark_200` | `long_name`, `system_font` | 200; `top` and `action`; system-font sample sets `useSystemFont = true` |
| `rendererUnsupportedAndReducedMotion_360And411_lightDark_200` | `unsupported_wearable`, `reduced_motion`, `home_equipped` | 200; `action` with pre-use explanation, `result` for Home sprite with saved LIVE2D |

Example paths:

```text
androidApp/src/test/screenshots/wp5_shop_ready_360x640_light_fs100_top.png
androidApp/src/test/screenshots/wp5_detail_insufficient_360x640_dark_fs200_action.png
androidApp/src/test/screenshots/wp5_room_five_slots_411x891_dark_fs200_top.png
androidApp/src/test/screenshots/wp5_home_equipped_411x891_light_fs200_result.png
```

Capture `top` before scrolling, then reveal the specified target using lazy-list/sheet scroll semantics and capture `action`. Assert that the action, its full label and relevant feedback lie fully inside content bounds before capture. For `home_equipped`, select Today on the real bottom bar, use the actual Home branch with fake Live2D content that must **not** be invoked for incompatible equipment, and capture its sprite result. A fake Live2D surface remains explicitly fake; no GL golden is asserted.

### 9.2 Existing goldens expected to change: exactly 17 files

| Test owner | Existing paths under `androidApp/src/test/screenshots/` to re-record | Why |
| --- | --- | --- |
| `Sprint1RenderTest.shop_lightAndDarkLargeFont_matchGoldens` | `shop_light.png`, `shop_dark_large_font.png` | V2 fonts/colors, list cards/details entry and owned labels |
| `Sprint2RenderTest.shopAllTen_lightAndDark_matchGoldens` | `s2_shop_all_ten_light.png`, `s2_shop_all_ten_dark.png` | Shared catalog layout; retain historical test/file names, assert all **12** current items via lazy scrolling |
| `Sprint2RenderTest.inventory_lightAndDark_matchGoldens` | `s2_inventory_light.png`, `s2_inventory_dark.png` | V2 owned layout, filter, collapsible scrollable preview |
| `Sprint2RenderTest.eating_lightAndDark_matchGoldens` | `s2_eating_light.png`, `s2_eating_dark.png` | New preview/feedback layout; preserve confirmed eating fixture |
| `Sprint5GoldenTest.shopGrid_lightAndDark_matchGoldens`, `shopGridLarge_matchesGolden`, `shopCategoryFood_matchesGolden` | `s5_shop_grid_light.png`, `s5_shop_grid_dark.png`, `s5_shop_grid_large.png`, `s5_shop_category_food.png` | Historical file names remain; content now naturally measured list |
| `Sprint5GoldenTest.houseCompatibilityRoute_showsOwnedDecorationsGolden` | `wp3_house_alias_411x891_light_fs100.png` | Real WP5 owned-decoration host, no placeholder |
| `Wp3GoldenTest.navigationHosts_360And411_200_lightAndDark` | `wp3_corner_decor_360x640_light_fs200_top.png`, `wp3_corner_decor_360x640_dark_fs200_top.png`, `wp3_corner_decor_411x891_light_fs200_top.png`, `wp3_corner_decor_411x891_dark_fs200_top.png` | WP5 Corner theme/layout replaces WP3 transitional child |

Preserve the existing legacy tall-fixture dimensions for those files unless an assertion requires revealing the same anchor differently; use new WP5 real-height screenshots as acceptance evidence. Update the old all-catalog test to scroll each stable item ID, then return to a deterministic top anchor; it must no longer require every virtualized row to be simultaneously composed/visible. Do not delete its test or fake an enormous computed grid height.

Expected unchanged: all `wp1_*`, `wp2_*`, WP3 Home/task/planner/bar images, all `wp4_*`, all legacy alarm/calendar/chat/Settings/overlay images, `s6_home_live2d_placeholder.png`, Home outfit/expression images, `s2_glasses_*` / beret+glasses and `s2_room_decor_*` art tests. Existing Home outfit fixtures already choose sprite; the Live2D placeholder fixture has base equipment and must remain Live2D. Add `wp5_home_equipped_*` for the newly meaningful equipment-plus-Live2D case instead of changing unrelated Home layout goldens.

### 9.3 Predictable migration and recording procedure

1. Start with a clean implementation branch and save an actual baseline `verify.sh` result and APK measurements. Do not infer current green status from README. No verification/build is run while writing this plan.
2. Keep root legacy `AsaTheme` and every global V2 token/component unchanged. Opt the Corner destination into `AsaV2Theme`; update standalone Shop/Inventory fixture wrappers only. This confines intended global-font effects to the 17 listed legacy images plus the new WP5 suite.
3. Migrate host/route callers, assertions, lazy-scroll helpers and labels before recording. A re-record is not a fix for a hidden CTA, false success or disabled retry.
4. Run targeted behavior tests first. Produce a pre-record changed-file list; during implementation, inspect both widths/themes at 200% and the representative 100% pages before accepting new images.
5. Record using the exact README procedure, from repo root:

   ```bash
   ./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
   ```

6. Review every changed/generated PNG and its comparison, including the full text, top/action/result anchors, glyphs, touch-target evidence and dark surfaces. The command runs the whole app test task: **revert unexplained out-of-scope image changes**, diagnose their cause, and rerun the affected tests. No blanket approval of all recorded PNGs and no tolerance increase to hide drift.
7. Run verification without the record flag:

   ```bash
   ./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest -PtestTz=UTC --rerun-tasks
   bash scripts/verify.sh
   ```

   `verify.sh` also builds, runs server tests/lint, assembles debug/release, checks assets/APK contents and reruns shared/app host tests separately in `UTC`, `Asia/Saigon`, `America/Los_Angeles`. Never add `record=true` to verifier or CI. Evidence is under `build/verification/{UTC,Asia_Saigon,America_Los_Angeles}/` and `build/verification/build/`; retain the verifier output and actual counts in the implementation PR.

### 9.4 Test floors and manifest gate

The approved plan's **324 shared / 162 app** is a historical minimum. This checkout already enforces **437 shared / 289 app in every zone**, with zero failures/errors/skips. Preserve the stronger floor.

The specified additions are 22 shared and 29 app JUnit methods, with the one old eating-feedback method replaced rather than deleted. Therefore implementation must target at least **459 shared / 318 app per zone** and raise both `verify.sh` comparisons/messages to those values after actual reports confirm discovery. If the implementation base has acquired more tests, preserve that higher baseline and add these methods on top; never reduce a live floor to these projected numbers. Screenshots and loops are not extra JUnit methods.

Append every new `Class|method` to `scripts/required-tests.txt` (baseline has 417 shared and 287 app manifest pairs; raw executed counts are higher). Preserve those entries and `verify.sh`'s `REQUIRED_SHARED`, `REQUIRED_APP`, `COMMON_CLASSES`. Update the explicit one-for-one rename in §8.3. New names are unique, discovered in all three zones, and may not be skipped/ignored or moved to an unexecuted test source set. Do not set the floors to 324/162, remove required methods or count duplicate XML suites to pass.

## 10. Acceptance checklist mapped to approved WP5

All boxes are implementation acceptance tasks, **not completed claims**.

| ID / source §7.9 criterion | Acceptance evidence |
| --- | --- |
| [ ] WP5-01 — consistent Owned/Shop categories | Four identical labels/membership, accessory included in Trang phục; presentation test + `firstEntry_showsOwnedAndConsistentCategories` |
| [ ] WP5-02 — chips visible and readable as selected | Check + border + RadioButton/selected semantics in both groups; 48dp/200% tests and light/dark goldens |
| [ ] WP5-03 — no grid fixed height by row count | One `LazyColumn`; source review confirms no `rows * height`, disabled nested grid or fixed text/card heights |
| [ ] WP5-04 — large-text adaptation | Stacked cards, wrapping filters, collapsed initial preview and complete modal actions at 360/411dp, 100/130/160/200% |
| [ ] WP5-05 — explicit item/price purchase decision | Card/details opening performs zero writes; `Mua · … xu` only in identified item's detail with price/balance |
| [ ] WP5-06 — numeric shortfall | 20 versus 80 → `còn thiếu 60 xu`; disabled buy plus working existing-task link |
| [ ] WP5-07 — no rapid-tap duplicate purchases | Held writer, UI guard and unchanged repository idempotency tests; real DB shows one debit/owned grant |
| [ ] WP5-08 — no premature purchase success | Buying/Checking/Resolved tested; no success until definite result, no use-link until observed inventory |
| [ ] WP5-09 — equipment matches preview/Home | Outfit, headwear, eyewear, room layers, reopen and flow test with LIVE2D preference retained |
| [ ] WP5-10 — explain unsupported Live2D before apply | Wearable detail/owned row contains explanation before enabled Mặc/Đeo; actual effective sprite test |
| [ ] WP5-11 — saved renderer choice preserved | No Settings write from purchase/equip/effective selection; base/unsupported round-trip tests |
| [ ] WP5-12 — food decreases once | Quantity, receipt, rapid taps, reconciliation and reopen; no animation before commit or replay |
| [ ] WP5-13 — preserve room slots/data | Five existing slot IDs/coordinates and legacy fallback; real-file reopen retains all independent slots |
| [ ] WP5-14 — House route has no placeholder | Existing route aliases one Corner/Owned/DECORATION entry; golden and back-stack assertions |
| [ ] WP5-15 — Roborazzi purchase/owned/use/error states | Eight new golden methods with named fixtures and real-height anchors; 17 controlled legacy re-records reviewed |
| [ ] WP5-16 — verifier green | Full verifier, ≥459/318 or stronger actual floors, all three zones, zero failures/errors/skips and required names present |

Additional inherited §3/§7.3 criteria: purple/pink identity preserved; 400/500/600 Vietnamese typography and system fallback verified; active text/controls meet contrast; all changed actions ≥48dp; no cut primary CTA at 200%; no added UI/animation libraries; no data/rules/permissions/secrets changes. Retain all existing WP1–WP4 tests and out-of-scope goldens.

## 11. Reviewer GO / NO-GO gate

- [ ] Scope diff matches §4; changes outside it have a concrete WP5 dependency explanation. Root theme, Room schema, prices/rewards, manifest and dependencies remain as scoped.
- [ ] Readable interaction review: details precede purchase, exact cost/shortage, one primary decision per item, useful empty/error states, no automatic use after buying.
- [ ] Trace a held/uncertain purchase and consumption through section change, retry and recreation. Confirm the original operation ID and a single durable ledger/receipt result; inspect the cross-section lock in callbacks.
- [ ] Inspect both 360×640 and 411×891dp, light/dark, 100% and 200% top/action/result screenshots. Review the 130/160% layout test assertions. No clipping, overlapping touch targets, hidden error or unusable close/retry.
- [ ] Contrast tests cover the exact opaque text/background and pressed/focused/selected combinations used by components. Selected/use states include text/checks and semantics.
- [ ] Independently complete **“kiếm xu → mua → dùng → về Home”** for an outfit/accessory, food, and decoration, including reopen. Verify correct saved appearance/quantity/slot and unchanged saved renderer preference.
- [ ] Actual `bash scripts/verify.sh` evidence includes new required methods, raised counts, three zone archives, lint/build/APK checks and zero failures/errors/skips. Re-record flag is absent from verification.
- [ ] Every changed PNG is explained by §9.2 or a new WP5 specimen; no blind golden refresh. Font hashes/package entries are unchanged; pre/post APK sizes are reported.
- [ ] On a real supported Android phone, record model/API/build and perform the three item loops, rapid taps, process recreation, airplane mode, 200% text, TalkBack focus/reading/close, reduced motion and Home sprite switching with Live2D enabled. Native renderer startup/fallback must be observed separately from fake host content.
- [ ] Record failures and outstanding hardware checks in `docs/KNOWN_ISSUES.md`. Without a phone, mark this device gate **PENDING / NO-GO**, carry the named tasks to WP8 and do not declare WP5 fully accepted. Do not claim a measured frame rate, device behavior or user-study result from host images.
- [ ] General eight-participant study remains WP8 scope. WP5 supplies its item-loop task/evidence; it does not run a full-app research program or close WP8's study gate.

GO requires all applicable WP5 gates with actual evidence. If only implementation/host review passes, report that limited status and the still-open device gate distinctly, following the existing WP4 convention.

## 12. Risks and mitigations

| Risk | Mitigation / detecting evidence |
| --- | --- |
| Theme opt-in changes unrelated screens/goldens | Keep global theme APIs/tokens untouched; 17-file expected list and diff review |
| A restored operation unlocks during Loading/Error or section switch | Typed purchase signal, inventory blocking flow updated before early returns, synchronous guarded callbacks, failing/held-writer flow tests |
| Purchase result and observation arrive at different times | Resolved result tied to item ID; enable owned navigation/use only after matching observed ownership; no auto-use |
| Detail selection becomes stale or catalog changes | Store item ID only, reproject current data, show unavailable state; repository remains final validator |
| Tall legacy screenshots hide unusable 200% actions | New real-height samples, explicit viewport/bounds/text assertions and action anchors; existing tall tests retained as regression evidence only |
| Virtualized list invalidates old scroll helpers | Migrate to lazy-list node scrolling and stable-ID/offset checks; keep behavioral intent and manifest names |
| Preview collapse hides eating feedback | Keep confirmed feedback as accessible text outside art; explicit replacement test retains receipt/reaction coverage |
| Live2D displays wrong clothes or changes the user's preference | Shared conservative equipment predicate, pre-use explanation, saved/effective separation, no Settings writes |
| Late GL failure callback incorrectly flags a later state | Use latest effective-mode inputs, preserve existing callback/lifecycle safeguards; host routing test plus phone QA |
| Last-confirmed preview is mistaken for fresh data | Retained-data caption on read error; no mutations enabled from fallback snapshots |
| APK grows through font duplication/new art | Reuse existing bundle; ZIP/hash checks; measured debug/release size delta |
| Device unavailable | Keep device acceptance pending; provide exact tasks/build evidence for WP8 instead of asserting completion |

## 13. Ordered implementation steps and small commits

The commits below are instructions for the future implementer; this planning run does not create commits.

1. **Capture baseline and lock the scope.** On `uiux/wp5`, run the existing verifier, retain actual zone counts and pre-change APK sizes. Inventory old route/VM saved keys and the 17 golden paths. Resolve an existing failing baseline before attributing failures to WP5.
2. **Add pure projections and the equipment policy.** Introduce `CornerPresentation.kt`, `Wp5Layout.kt`, optional resolver equipment argument and shared tests. Keep existing two-argument resolver callers valid; do not change production Home selection yet. No global theme changes or goldens expected in this commit.
3. **Expose typed purchase and mutation state.** Add purchase/retained-snapshot signals, inventory blocking/retained signals and VM tests. Keep existing operation keys/guards and result reactions. Verify held/unknown/retry behavior before UI integration. No database migration.
4. **Build the scoped components and integrate Corner atomically.** Add resources/components/details, replace host slot API, migrate all its callers, wire the existing VMs and central category restoration, and convert Shop/Inventory wrappers to the shared presentation. Add UI/navigation tests and migrate existing flow assertions in the same commit so no old direct-buy path remains.
5. **Connect Home's effective renderer and full item loops.** Pass observed equipment to all resolver/callback checks; add real-file cross-section, reopen, food/slot and saved-Live2D tests. Keep native renderer and Home layout unchanged. Verify that base Live2D placeholder and other screens still pass.
6. **Review visuals and record focused evidence.** Add the eight WP5 golden methods/fixtures, migrate the existing renderer test wrappers/anchors, run behavior tests, then run the exact recording command. Inspect every new/changed image and revert unexplained out-of-scope changes. Keep the record/verify phases separate.
7. **Raise required checks and document actual results.** Append new test pairs, make the one explicit renamed-test replacement, raise floors to at least 459/318 (or stronger baseline plus additions), and run full verifier across all zones. Update README with measured counts/size and known issues with device status. Add actual phone evidence when available; otherwise keep PENDING / NO-GO visible.
8. **Review the concrete change against §§10–11.** Run the three item loops, examine saved state/ledger evidence and screenshots, and record a GO/NO-GO decision. Open the implementation PR only when its contents and limitations are reviewable; no release or public deployment is needed.
