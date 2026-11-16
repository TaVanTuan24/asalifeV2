# AsaHome data schema (Room v16)

Status: **FROZEN v1 — approved by Main Orchestrator 2026-11-16.** Owner: Agent 01. Implementers: Agent 07 (persistence: entities, DAOs, migration 15→16, repositories, seeder, `HomeGrid` validation) and Agent 06 (economy: purchase use cases, prices, projects). Changes after freeze need an ADR and Orchestrator approval.

## 1. What exists today (Room v15, `AsaLifeDatabase`, exportSchema = true, `shared/schemas/...AsaLifeDatabase/15.json`)

| Table | Role for AsaHome |
|---|---|
| `user_profiles` | Single local user (`id` = userId). All AsaHome rows FK to it. |
| `wallet_transactions` | **The only currency.** Balance = `SUM(amountSigned)` per user. Unique `idempotencyKey`. Types today: `REWARD` (`QUEST`), `GIFT` (`NEW_USER`, 50), `PURCHASE` (`SHOP_ITEM`), `REFUND` (`CATALOG_V4_MIGRATION`), alarm rewards. AsaHome adds rows here; it never adds a second balance. |
| `shop_items`, `inventory_entries`, `decoration_slots` | Existing Asa Corner shop (outfits, accessories, food, 5 room-slot decorations). **Not reused for furniture** (see ADR-005); left untouched. |
| others | quests, alarms, chat, schedule, nudges, settings, companion — untouched. |

Coin income reference: daily quest budget is 100 coins/day (`DailyQuestPolicy.DAILY_REWARD_BUDGET`, quests 30+20+50), plus alarm rewards and a one-time 50 gift.

Writes use `AsaLifeDatabase.inImmediate { }` (BEGIN IMMEDIATE) like `RoomShopRepository.purchase`, which already gives atomic debit + grant with idempotency keys `purchase:<userId>:<operationId>`.

## 2. New tables (v16) — all additive

Naming: prefix `asahome_`. All timestamps epoch millis UTC. All ids are strings. FKs use `NO_ACTION` like the rest of the schema.

### 2.1 Catalog (seeded from the bundled asset manifest; content, not user data)

```kotlin
@Entity(tableName = "asahome_house_catalog")
data class HouseCatalogEntity(
    @PrimaryKey val id: String,          // "starter_room", "cozy_studio", "modern_apartment", "townhouse", "dream_villa"
    val name: String,                    // display name key or Vietnamese text
    val price: Long,                     // 0, 1500, 6000, 20000, 60000 (placeholders, see open questions)
    val tier: Int,                       // 0..4, sort/unlock order
    val enabled: Boolean,
    val assetKey: String,                // manifest key for exterior/preview art
    val catalogVersion: Int,             // manifest version that last wrote this row
)

@Entity(tableName = "asahome_room_catalog", primaryKeys = ["houseId", "roomId"],
        foreignKeys = [ForeignKey(HouseCatalogEntity::class, ["id"], ["houseId"])],
        indices = [Index("houseId")])
data class RoomCatalogEntity(
    val houseId: String, val roomId: String,
    val name: String,
    val gridWidth: Int, val gridHeight: Int,      // tiles; MVP max 16 x 16
    val blockedTilesJson: String,                 // [[x,y],...] walls/pillars inside the diamond
    val doorTilesJson: String,                    // [[x,y],...]
    val defaultWallStyleId: String, val defaultFloorStyleId: String,
    val unlockedByDefault: Boolean,               // false => needs a project (expansion)
    val sortOrder: Int,
)

@Entity(tableName = "asahome_furniture_catalog")
data class FurnitureCatalogEntity(
    @PrimaryKey val id: String,          // "bed_single_pink", ...
    val name: String,
    val category: String,                // BED, SEATING, TABLE, STORAGE, DECOR, LIGHT, PLANT, RUG, WALL, ELECTRONICS
    val price: Long,                     // > 0 (free starter items are granted, not priced 0)
    val footprintW: Int, val footprintH: Int,
    val allowedRotationsMask: Int,       // bit i => rotation i allowed (0b0001 = fixed, 0b1111 = all 4, 0b0101 = 0/180 mirror)
    val layer: String,                   // FLOOR | WALL | SURFACE
    val hasSurface: Boolean,             // can hold SURFACE items (desk, table, shelf)
    val walkable: Boolean,               // rugs
    val interaction: String?,            // SLEEP | SIT | READ | null
    val interactionSpotsJson: String,    // [{"dx":0,"dy":1,"facing":"N"}] relative at rotation 0
    val spriteKey: String,               // manifest key; 4 rotation frames resolved by the renderer
    val minHouseTier: Int,               // shop gating
    val enabled: Boolean,
    val catalogVersion: Int,
)
```

Seeding: `AsaHomeCatalogSeeder` (shared/commonMain) upserts from `asahome/assets/manifest.json` when `manifest.catalogVersion > asahome_meta.catalogVersion`. Prices of already-owned items never change ownership; removed items become `enabled = false` (never deleted while referenced).

### 2.2 User state

```kotlin
@Entity(tableName = "asahome_owned_houses", primaryKeys = ["userId", "houseId"],
        foreignKeys = [FK(UserProfileEntity, "id"->"userId"), FK(HouseCatalogEntity, "id"->"houseId")],
        indices = [Index("houseId")])
data class OwnedHouseEntity(
    val userId: String, val houseId: String,
    val acquiredAt: Long,
    val purchaseTransactionId: String?,  // wallet_transactions.id; null for the free Starter Room
)

@Entity(tableName = "asahome_state", foreignKeys = [FK(UserProfileEntity, "id"->"userId")])
data class HomeStateEntity(
    @PrimaryKey val userId: String,
    val activeHouseId: String,
    val activeRoomId: String,
    val layoutRevision: Long,            // optimistic concurrency for the bridge (ASAHOME_API_CONTRACT §6)
    val asaRoomId: String?, val asaX: Int?, val asaY: Int?, val asaFacing: String?,  // non-critical
    val updatedAt: Long,
)

@Entity(tableName = "asahome_furniture_inventory", primaryKeys = ["userId", "furnitureId"],
        foreignKeys = [FK(UserProfileEntity), FK(FurnitureCatalogEntity, "id"->"furnitureId")],
        indices = [Index("furnitureId")])
data class FurnitureInventoryEntity(
    val userId: String, val furnitureId: String,
    val quantity: Long,                  // owned copies (placed + stored); CHECK quantity >= 0 enforced in code
)

@Entity(tableName = "asahome_placements",
        foreignKeys = [FK(UserProfileEntity), FK(FurnitureCatalogEntity, "id"->"furnitureId")],
        indices = [Index(value = ["userId", "houseId", "roomId"]), Index("furnitureId"), Index("parentPlacementId")])
data class PlacementEntity(
    @PrimaryKey val id: String,          // UUID
    val userId: String, val houseId: String, val roomId: String,
    val furnitureId: String,
    val gridX: Int, val gridY: Int,      // top tile of the rotated footprint
    val rotation: Int,                   // 0..3
    val layer: String,                   // copied from catalog at placement time
    val parentPlacementId: String?,      // SURFACE items sit on a parent
    val placedAt: Long, val updatedAt: Long,
)

@Entity(tableName = "asahome_room_appearance", primaryKeys = ["userId", "houseId", "roomId"],
        foreignKeys = [FK(UserProfileEntity)])
data class RoomAppearanceEntity(
    val userId: String, val houseId: String, val roomId: String,
    val wallStyleId: String, val floorStyleId: String,
    val updatedAt: Long,
)

@Entity(tableName = "asahome_projects",
        foreignKeys = [FK(UserProfileEntity)],
        indices = [Index(value = ["userId", "houseId"]), Index(value = ["userId", "projectDefId"], unique = true)])
data class HomeProjectEntity(
    @PrimaryKey val id: String,
    val userId: String, val houseId: String,
    val projectDefId: String,            // from manifest: "unlock_room:<roomId>", "renovate:<style>"...
    val status: String,                  // ACTIVE | COMPLETED | CANCELLED
    val startedAt: Long, val completedAt: Long?,
    val purchaseTransactionId: String?,
)

@Entity(tableName = "asahome_purchases",
        foreignKeys = [FK(UserProfileEntity), FK(WalletTransactionEntity, "id"->"transactionId")],
        indices = [Index(value = ["transactionId"], unique = true), Index(value = ["userId", "createdAt"])])
data class HomePurchaseEntity(
    @PrimaryKey val operationId: String, // client UUID, same as in the wallet idempotency key
    val userId: String,
    val kind: String,                    // HOUSE | FURNITURE | PROJECT | APPEARANCE
    val itemId: String,
    val quantity: Long,
    val unitPrice: Long,
    val transactionId: String,           // wallet_transactions.id (amountSigned = -unitPrice*quantity)
    val createdAt: Long,
)

@Entity(tableName = "asahome_meta")
data class HomeMetaEntity(@PrimaryKey val key: String, val value: String)   // catalogVersion, dataVersion
```

### 2.3 Wallet integration (no second currency)

A purchase is one `inImmediate` transaction:
1. Validate catalog item enabled, price > 0, gating (house tier), ownership rules (houses non-stackable, furniture stackable with a per-item cap, default 10).
2. `balance(userId) >= price * quantity`, else `InsufficientFunds`.
3. Insert `wallet_transactions` row: `type = "PURCHASE"`, `sourceType = "ASAHOME_HOUSE" | "ASAHOME_FURNITURE" | "ASAHOME_PROJECT" | "ASAHOME_APPEARANCE"`, `sourceId = itemId`, `amountSigned = -total`, `idempotencyKey = "asahome:purchase:<userId>:<operationId>"`.
4. Insert `asahome_purchases` row and the grant (`asahome_owned_houses` / `asahome_furniture_inventory` upsert / project).
5. Replays with the same `operationId` return `AlreadyPurchased` (unique key), mismatched replays return `InvalidOperation` — same semantics as `RoomShopRepository`.

Existing `PurchaseResult` is reused for results. The Asa Corner coin display keeps working because it reads the same ledger.

## 3. Invariants (unit-tested by Agents 06/07, re-verified by Agent 08)

- I1 balance never negative after any AsaHome write; total spent = `-SUM(amountSigned)` of `ASAHOME_*` rows = `SUM(unitPrice*quantity)` of `asahome_purchases`.
- I2 per user and furniture: `COUNT(placements) <= inventory.quantity`.
- I3 no two placements on the same layer overlap in one room; every placement inside bounds and not on blocked/door tiles.
- I4 `rotation ∈ allowedRotationsMask`.
- I5 Starter Room is always owned (granted idempotently on first AsaHome open, no wallet row).
- I6 `layoutRevision` strictly increases with each accepted layout change.
- I7 Every `asahome_purchases.transactionId` exists and matches amount; every `ASAHOME_*` wallet row has a purchase row.

## 4. Migration 15 → 16 plan

- `Migration15To16 : Migration(15, 16)` in `shared/commonMain/.../data/local/migration/`, registered in `AndroidDatabaseFactory` (and the migration test lists).
- Body: `CREATE TABLE IF NOT EXISTS` for the 11 tables above + their indices, with SQL copied from the generated `16.json` (never hand-written types). No `ALTER` on existing tables, no data rewrite. Seed data (catalog, Starter Room) is **not** written in the migration; the seeder runs after open so the same code path serves fresh installs and upgrades.
- Bump `@Database(version = 16)`, add the entities and DAOs, commit `shared/schemas/.../16.json`.
- Tests (androidHostTest, bundled SQLite like existing migration tests):
  - 15→16 on a populated v15 DB (wallet rows, shop inventory, decoration slots) keeps every existing row and balance identical.
  - Fresh v16 create equals migrated v16 schema (Room validates against `16.json`).
  - Full chain 1→16 still opens.
  - Downgrade is not supported (Room destructive fallback stays disabled; same policy as today).
- Rollback strategy: additive tables only, so a build without AsaHome ignores them; a failed seed leaves the app usable and AsaHome shows an error state.
- Future (v17+): placement coordinate changes must go through an explicit migration with a corruption guard (out-of-bounds placements are moved back to inventory, never deleted).

## 5. Save/load and corruption guards

- Placement writes are single-row inserts/updates inside the validating transaction; no blob layouts, so a crash mid-write cannot corrupt the rest of the room.
- On load, `HomeLayoutLoader` re-validates I2–I4; invalid rows are returned to inventory and logged (never silently dropped). Agent 08 owns a fuzz test for this.
