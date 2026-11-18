# AsaHome prices (vc21 rebalance)

Single source of truth: `shared/.../asahome/economy/AsaHomePrices.kt`.

The bundled catalog (`AsaHomeCatalog`) reads house, furniture and renovation-project
costs — and the project unlock gates — from that table. After you change a **price**,
bump `AsaHomePrices.CATALOG_VERSION` so existing installs upsert the new numbers
(`applyCatalog` is a no-op when the stored version is already current). Gate-only
changes do not need a version bump (project defs are not versioned in Room).

Manifest `price` fields are display/legacy only (ADR-013). Do not edit prices in
`asahome/assets/manifest.json` and expect the app to follow.

## Assumption

Daily quest income is at most **100 coins/day**
(`DailyQuestPolicy.DAILY_REWARD_BUDGET`). The user has not picked a custom curve,
so vc21 uses this default:

- starter furniture: a few days (30–200 coins)
- mid furniture / mid projects: about a week (400–700)
- expensive items (TV, corner sofa): ~1–1.5 weeks (900–1 000)
- paid houses: a few days → a few weeks (400 / 800 / 1 500 / 2 100)

## Houses

| Id | Name | Coins | Days at 100/day |
| --- | --- | ---: | ---: |
| `starter_room` | Phòng khởi đầu | 0 | free |
| `cozy_studio` | Studio ấm cúng | 400 | 4 |
| `modern_apartment` | Căn hộ hiện đại | 800 | 8 |
| `townhouse` | Nhà phố | 1 500 | 15 |
| `dream_villa` | Biệt thự mơ ước | 2 100 | 21 |

## Furniture (50)

Cheap (30–200, a few days of quests): plants, small chairs, lamps, rugs, starter bed,
desk, windows, most decor.

Mid (~400–700, about a week): sofas, double bed, bunk, fridge, stove, cabinet TV, laptop.

Upper mid (900–1 000): corner sofa, modern TV.

| Band | Ids | Coins |
| --- | --- | ---: |
| Cheap small | `plant_small_a`, `plant_small_b`, `books_stack`, `rug_doormat` | 30 |
| Cheap seating | `chair_cushion_pink` 50; `chair_desk_lavender`, `stool_bar_mint` 60; `bench_cushion_butter` 80 | 50–80 |
| Cheap tables / lights / decor | `lamp_round_table` 50; `clock_round` 60; coffee/side table, floor/wall lamps, radio, `plant_potted`, `rug_round_pink`, `window_small_mint`, `mirror_wall` 80; `painting_sakura` 100; `table_round_wood`, `bookshelf_low`, `rug_rect_mint` 120; `table_cloth_pink`, `bookshelf_open`, `kitchen_cabinet`, `teddy_bear`, `bed_single_mint` 150; `rug_rounded_lavender` 180 | 50–180 |
| Starter / mid furniture | `bed_single_pink`, `armchair_peach`, `desk_wood`, `table_coffee_glass`, `window_curtain_pink` 200; `bookshelf_wide` 250; `kitchen_sink` 300; `cabinet_tv`, `kitchen_stove` 400; `sofa_pink`, `sofa_mint`, `bed_bunk_sky`, `kitchen_fridge` 500; `sofa_long_lavender`, `laptop` 600; `bed_double_lavender`, `armchair_relax_sky` 700 | 200–700 |
| Expensive | `sofa_corner_peach` 900; `tv_modern` 1 000 | 900–1 000 |

Exact numbers live in `AsaHomePrices.furniture`.

## Renovation projects

Costs follow the same “days / week / few weeks” bands (80–1 000). Unlock gates were
scaled down from the old 1 500–60 000 house-price era so a villa pool is “three
weeks of play”, not months:

| Project | Coins | Gate (summary) |
| --- | ---: | --- |
| `expand_room:starter_main` | 200 | ActiveDays 3 |
| `wallpaper:starter_room:stripe_mint` | 80 | wake × 2 |
| `floor:starter_room:carpet_pink` | 80 | start_day × 2 |
| `upgrade:starter_room:cozy_bed` | 200 | personal_goal × 3 |
| `unlock_room:studio_balcony` | 300 | Streak 3 |
| `expand_room:studio_main` | 400 | ActiveDays 5 |
| `wallpaper:cozy_studio:dots_pink` | 150 | LifetimeEarned 400 |
| `floor:cozy_studio:wood_honey` | 150 | personal_goal × 4 |
| `unlock_room:apt_study` | 600 | ActiveDays 10 + goals × 8 |
| `unlock_room:apt_balcony` | 500 | Streak 7 |
| `upgrade:modern_apartment:lounge` | 500 | start_day × 8 |
| `wallpaper:modern_apartment:stars_lavender` | 200 | LifetimeEarned 800 |
| `expand_room:town_living` | 700 | ActiveDays 14 |
| `unlock_room:town_garden` | 800 | Streak 7 + town living expanded |
| `floor:townhouse:marble_lavender` | 300 | LifetimeEarned 1 200 |
| `wallpaper:townhouse:wainscot_sky` | 250 | wake × 10 |
| `unlock_room:villa_pool` | 1 000 | Streak 14 + ActiveDays 21 |
| `floor:dream_villa:carpet_pink` | 400 | LifetimeEarned 2 000 |
| `wallpaper:dream_villa:stripe_mint` | 200 | none |
| `upgrade:dream_villa:media` | 700 | personal_goal × 15 |

## Debug “+coins” cheat

In a **debug** app build (`BuildConfig.DEBUG` / `host.hello.appDebug`), the in-room
HUD shows **“+500 xu (debug)”** next to “Đổi đồ (debug)”. Each tap inserts a wallet
row (`type=GRANT`, `sourceType=ASAHOME_DEBUG`, +500). It is:

- ignored when `appDebug` is false (release APK)
- ignored by progression (only `type=REWARD` + `sourceType=QUEST` count)
- ignored by integrity I7 (only `ASAHOME_HOUSE` / `_FURNITURE` / `_PROJECT` / `_APPEARANCE` purchase rows are audited)
- not written through `WalletRepository` (that API stays read-only)

Amount: `AsaHomePrices.DEBUG_GRANT`.

## How to retune

1. Edit the constants / maps in `AsaHomePrices.kt`.
2. Bump `CATALOG_VERSION` if any house or furniture price changed.
3. Run `:shared:testAndroidHostTest` (asahome) and update any assertion that used a literal.
4. No APK is required just to change the table; the next debug build picks it up.

## P1 companion rewards (2026-11-18, defaults pending user confirmation)

| Source | Amount | Key | Notes |
|---|---|---|---|
| Gift box (daily, tap to open) | 15 / 20 / 30 / 50 xu at 50 / 30 / 15 / 5 % | `asahome:daily_gift:{uid}:{date}` | EV about 20.5, replaces the fixed 20 |
| Wish fulfilled | 10 xu each, 1 a day (2 from bond level 3) | `asahome:wish:{uid}:{date}:{id}` | |
| Welcome back after 3+ days away | 30 xu once per return | `asahome:welcome_back:{uid}:{date}` | never a penalty |
| Bond level 2..7 | 10 / 20 / 30 / 40 / 50 / 80 xu, once each | `asahome:bond:{uid}:{level}` | thresholds 5/15/30/50/80/120 points |

Constants: `AsaHomePrices.GIFT_BOX_*`, `WISH_REWARD`, `WELCOME_BACK`, `AsaHomeCompanion.BOND_LEVELS`.

## Phase 2 rewards (2026-11-18, defaults pending user confirmation)

| Reward | Coins | Rule | Key |
| --- | ---: | --- | --- |
| Walk souvenir (C4 + R4) | 15 | First AsaLife task reward of the day sends Asa out for 60 min; she comes back once with one of 7 souvenirs | `asahome:walk:{uid}:{date}` |
| Themed set complete (C2 + P3) | 40 | Once per set when every item of the set is owned (inventory or placed); also lights fairy lights | `asahome:set:{uid}:{setId}` |
| Today's shop picks (P4) | 0 | 4 items a day, missing pieces of the closest set first; listed first, prices unchanged (no discount) | none |

Constants: `AsaHomePrices.WALK_SOUVENIR`, `SET_COMPLETE`, `AsaHomePhase2.WALK_MINUTES`. Rewards only, never penalties; derived from the ledger, schema v16 unchanged.

