package io.github.tavantuan24.asalife.asahome.catalog

import io.github.tavantuan24.asalife.asahome.catalog.Facing.N
import io.github.tavantuan24.asalife.asahome.catalog.Facing.W
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.BED
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.DECOR
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.ELECTRONICS
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.LIGHT
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.PLANT
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.RUG
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.SEATING
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.STORAGE
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.TABLE
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory.WALL
import io.github.tavantuan24.asalife.asahome.catalog.InteractionKind.READ
import io.github.tavantuan24.asalife.asahome.catalog.InteractionKind.SIT
import io.github.tavantuan24.asalife.asahome.catalog.InteractionKind.SLEEP
import io.github.tavantuan24.asalife.asahome.catalog.Rotation.MASK_ALL
import io.github.tavantuan24.asalife.asahome.projects.ProjectDef
import io.github.tavantuan24.asalife.asahome.projects.ProjectEffect
import io.github.tavantuan24.asalife.asahome.projects.ProjectKind
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.ActiveDays
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.LifetimeEarned
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.ProjectCompleted
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.QuestCompletions
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePrices

/** A full catalog snapshot. The bundled one is [AsaHomeCatalog.default]; tests may build smaller ones. */
data class HomeCatalog(
    val version: Int,
    val houses: List<HouseDef>,
    val rooms: List<RoomDef>,
    val furniture: List<FurnitureDef>,
    val styles: List<StyleDef>,
    val projects: List<ProjectDef>,
) {
    private val housesById = houses.associateBy { it.id }
    private val furnitureById = furniture.associateBy { it.id }
    private val projectsById = projects.associateBy { it.id }
    private val stylesById = styles.associateBy { it.id }

    fun house(id: String): HouseDef? = housesById[id]
    fun furniture(id: String): FurnitureDef? = furnitureById[id]
    fun project(id: String): ProjectDef? = projectsById[id]
    fun style(id: String): StyleDef? = stylesById[id]
    fun rooms(houseId: String): List<RoomDef> = rooms.filter { it.houseId == houseId }.sortedBy { it.sortOrder }
    fun room(houseId: String, roomId: String): RoomDef? = rooms.firstOrNull { it.houseId == houseId && it.roomId == roomId }
    fun projects(houseId: String): List<ProjectDef> = projects.filter { it.houseId == houseId }
}

/**
 * Bundled AsaHome catalog. Prices and project gates live in [AsaHomePrices] (vc21 rebalance;
 * see `docs/asahome/ASAHOME_PRICES.md`). Daily quest income is at most 100 coins/day.
 * Furniture/style/house ids and sprite keys match Agent 02's `asahome/assets/manifest.json` v1
 * (AsaHomeManifestParityTest); rooms are owned here (ADR-012 global ids) and listed for Agent 02 in
 * docs/asahome/notes/AGENT06_MANIFEST_RECONCILIATION.md.
 */
object AsaHomeCatalog {
    const val VERSION = AsaHomePrices.CATALOG_VERSION

    const val STARTER_ROOM = "starter_room"
    const val COZY_STUDIO = "cozy_studio"
    const val MODERN_APARTMENT = "modern_apartment"
    const val TOWNHOUSE = "townhouse"
    const val DREAM_VILLA = "dream_villa"

    // ---- styles -------------------------------------------------------------------------
    val styles: List<StyleDef> = listOf(
        StyleDef("floor_wood_cream", "Sàn gỗ kem", StyleSurface.FLOOR, "floor_wood_cream", unlockedByDefault = true),
        StyleDef("floor_wood_honey", "Sàn gỗ mật ong", StyleSurface.FLOOR, "floor_wood_honey", unlockedByDefault = false),
        StyleDef("floor_tile_mint", "Sàn gạch bạc hà", StyleSurface.FLOOR, "floor_tile_mint", unlockedByDefault = false),
        StyleDef("floor_carpet_pink", "Thảm trải sàn hồng", StyleSurface.FLOOR, "floor_carpet_pink", unlockedByDefault = false),
        StyleDef("floor_marble_lavender", "Sàn đá oải hương", StyleSurface.FLOOR, "floor_marble_lavender", unlockedByDefault = false),
        StyleDef("floor_tatami_butter", "Sàn chiếu vàng bơ", StyleSurface.FLOOR, "floor_tatami_butter", unlockedByDefault = false),
        StyleDef("wall_plain_cream", "Tường kem trơn", StyleSurface.WALL, "wall_plain_cream", unlockedByDefault = true),
        StyleDef("wall_dots_pink", "Giấy dán chấm bi hồng", StyleSurface.WALL, "wall_dots_pink", unlockedByDefault = false),
        StyleDef("wall_stripe_mint", "Giấy dán sọc bạc hà", StyleSurface.WALL, "wall_stripe_mint", unlockedByDefault = false),
        StyleDef("wall_wainscot_sky", "Ốp gỗ xanh trời", StyleSurface.WALL, "wall_wainscot_sky", unlockedByDefault = false),
        StyleDef("wall_stars_lavender", "Giấy dán sao oải hương", StyleSurface.WALL, "wall_stars_lavender", unlockedByDefault = false),
        StyleDef("wall_brick_peach", "Tường gạch đào", StyleSurface.WALL, "wall_brick_peach", unlockedByDefault = false),
    )

    /** House default floor/wall (same as manifest houses[].default*StyleId); always available in that house. */
    private val houseStyles: Map<String, Pair<String, String>> = mapOf(
        STARTER_ROOM to ("floor_wood_cream" to "wall_dots_pink"),
        COZY_STUDIO to ("floor_tatami_butter" to "wall_plain_cream"),
        MODERN_APARTMENT to ("floor_tile_mint" to "wall_wainscot_sky"),
        TOWNHOUSE to ("floor_wood_honey" to "wall_brick_peach"),
        DREAM_VILLA to ("floor_marble_lavender" to "wall_stars_lavender"),
    )

    // ---- houses -------------------------------------------------------------------------
    val houses: List<HouseDef> = listOf(
        HouseDef(STARTER_ROOM, "Phòng khởi đầu", AsaHomePrices.house(STARTER_ROOM), 0, "house_starter_room", "Căn phòng nhỏ đầu tiên của Asa, miễn phí."),
        HouseDef(COZY_STUDIO, "Studio ấm cúng", AsaHomePrices.house(COZY_STUDIO), 1, "house_cozy_studio", "Studio rộng hơn, có thể làm thêm ban công."),
        HouseDef(MODERN_APARTMENT, "Căn hộ hiện đại", AsaHomePrices.house(MODERN_APARTMENT), 2, "house_modern_apartment", "Phòng khách và phòng ngủ riêng."),
        HouseDef(TOWNHOUSE, "Nhà phố", AsaHomePrices.house(TOWNHOUSE), 3, "house_townhouse", "Ba phòng, có thể mở rộng và làm vườn."),
        HouseDef(DREAM_VILLA, "Biệt thự mơ ước", AsaHomePrices.house(DREAM_VILLA), 4, "house_dream_villa", "Biệt thự bốn phòng, có thể xây phòng hồ bơi."),
    )

    // ---- rooms (ids globally unique; max 16 x 16; doors on the back wall x = 0 so growth toward +x/+y keeps them valid)
    val rooms: List<RoomDef> = listOf(
        room(STARTER_ROOM, "starter_main", "Phòng chính", 6, 6, doors = setOf(GridPos(0, 4)), sort = 0),
        room(COZY_STUDIO, "studio_main", "Studio", 8, 7, doors = setOf(GridPos(0, 5)), sort = 0),
        room(COZY_STUDIO, "studio_balcony", "Ban công", 4, 3, doors = setOf(GridPos(0, 1)), sort = 1, unlocked = false),
        room(MODERN_APARTMENT, "apt_living", "Phòng khách", 10, 8, doors = setOf(GridPos(0, 6)), sort = 0),
        room(MODERN_APARTMENT, "apt_bedroom", "Phòng ngủ", 7, 6, doors = setOf(GridPos(0, 1)), sort = 1),
        room(MODERN_APARTMENT, "apt_study", "Phòng làm việc", 6, 5, doors = setOf(GridPos(0, 2)), sort = 2, unlocked = false),
        room(MODERN_APARTMENT, "apt_balcony", "Ban công", 6, 3, doors = setOf(GridPos(0, 1)), sort = 3, unlocked = false),
        room(TOWNHOUSE, "town_living", "Phòng khách", 12, 10, doors = setOf(GridPos(0, 8)), blocked = setOf(GridPos(6, 5)), sort = 0),
        room(TOWNHOUSE, "town_bedroom", "Phòng ngủ", 9, 8, doors = setOf(GridPos(0, 2)), sort = 1),
        room(TOWNHOUSE, "town_kitchen", "Bếp", 8, 7, doors = setOf(GridPos(0, 3)), sort = 2),
        room(TOWNHOUSE, "town_garden", "Vườn sau", 10, 6, doors = setOf(GridPos(0, 2)), sort = 3, unlocked = false),
        room(
            DREAM_VILLA, "villa_living", "Đại sảnh", 16, 12, doors = setOf(GridPos(0, 9), GridPos(0, 10)),
            blocked = setOf(GridPos(8, 4), GridPos(8, 8)), sort = 0,
        ),
        room(DREAM_VILLA, "villa_bedroom", "Phòng ngủ chính", 12, 10, doors = setOf(GridPos(0, 2)), sort = 1),
        room(DREAM_VILLA, "villa_study", "Thư phòng", 9, 8, doors = setOf(GridPos(0, 3)), sort = 2),
        room(DREAM_VILLA, "villa_balcony", "Ban công lớn", 10, 4, doors = setOf(GridPos(0, 1)), sort = 3),
        room(DREAM_VILLA, "villa_pool", "Phòng hồ bơi", 14, 10, doors = setOf(GridPos(0, 4)), sort = 4, unlocked = false),
    )

    // ---- furniture (50 items) -------------------------------------------------------------
    // Ids, names, footprints, layers, rotation masks, surfaces, walkability, interactions, spots and sprite
    // keys mirror Agent 02's asahome/assets/manifest.json v1 (checked by AsaHomeManifestParityTest).
    // Prices come from AsaHomePrices (vc21); the manifest's own price/minHouseTier are not used.
    val furniture: List<FurnitureDef> = listOf(
        f("bed_single_pink", "Giường đơn hồng", BED, 2, 1, interaction = SLEEP, spots = listOf(InteractionSpot(0, 1, N))),
        f("bed_single_mint", "Giường đơn bạc hà", BED, 2, 1, interaction = SLEEP, spots = listOf(InteractionSpot(0, 1, N))),
        f("bed_double_lavender", "Giường đôi oải hương", BED, 2, 2, interaction = SLEEP, spots = listOf(InteractionSpot(0, 2, N)), tier = 1),
        f("bed_bunk_sky", "Giường tầng xanh trời", BED, 2, 1, interaction = SLEEP, spots = listOf(InteractionSpot(0, 1, N)), project = UPGRADE_STARTER_BED),
        f("sofa_pink", "Sofa hồng", SEATING, 1, 2, interaction = SIT, spots = listOf(InteractionSpot(1, 0, W))),
        f("sofa_mint", "Sofa bạc hà", SEATING, 1, 2, interaction = SIT, spots = listOf(InteractionSpot(1, 0, W))),
        f("sofa_long_lavender", "Sofa dài oải hương", SEATING, 2, 2, interaction = SIT, spots = listOf(InteractionSpot(2, 0, W)), tier = 1),
        f("sofa_corner_peach", "Sofa góc đào", SEATING, 2, 2, interaction = SIT, spots = listOf(InteractionSpot(2, 0, W)), tier = 2, project = UPGRADE_APARTMENT_LOUNGE),
        f("armchair_peach", "Ghế bành đào", SEATING, 1, 1, interaction = SIT, spots = listOf(InteractionSpot(1, 0, W))),
        f("armchair_relax_sky", "Ghế thư giãn xanh trời", SEATING, 1, 1, interaction = SIT, spots = listOf(InteractionSpot(1, 0, W)), tier = 2, project = UPGRADE_APARTMENT_LOUNGE),
        f("chair_desk_lavender", "Ghế bàn học oải hương", SEATING, 1, 1, interaction = SIT, spots = listOf(InteractionSpot(1, 0, W))),
        f("chair_cushion_pink", "Ghế đệm hồng", SEATING, 1, 1, interaction = SIT, spots = listOf(InteractionSpot(1, 0, W))),
        f("stool_bar_mint", "Ghế quầy bạc hà", SEATING, 1, 1, interaction = SIT, spots = listOf(InteractionSpot(1, 0, W))),
        f("bench_cushion_butter", "Băng ghế đệm vàng bơ", SEATING, 1, 1, interaction = SIT, spots = listOf(InteractionSpot(1, 0, W))),
        f("desk_wood", "Bàn học gỗ", TABLE, 1, 2, surface = true),
        f("table_round_wood", "Bàn tròn gỗ", TABLE, 2, 2, surface = true),
        f("table_cloth_pink", "Bàn khăn hồng", TABLE, 1, 2, surface = true),
        f("table_coffee_wood", "Bàn trà gỗ", TABLE, 1, 1, surface = true),
        f("table_coffee_glass", "Bàn trà kính", TABLE, 1, 1, surface = true, tier = 1),
        f("side_table_drawers", "Tủ đầu giường", TABLE, 1, 1, surface = true),
        f("bookshelf_open", "Kệ sách", STORAGE, 1, 1, interaction = READ, spots = listOf(InteractionSpot(1, 0, W))),
        f("bookshelf_wide", "Kệ sách rộng", STORAGE, 1, 2, interaction = READ, spots = listOf(InteractionSpot(1, 0, W)), tier = 1),
        f("bookshelf_low", "Kệ sách thấp", STORAGE, 1, 1, surface = true, interaction = READ, spots = listOf(InteractionSpot(1, 0, W))),
        f("cabinet_tv", "Kệ TV", STORAGE, 1, 2, surface = true, tier = 1),
        f("kitchen_fridge", "Tủ lạnh", ELECTRONICS, 1, 1, tier = 2),
        f("kitchen_stove", "Bếp nấu", ELECTRONICS, 1, 1, tier = 2),
        f("kitchen_cabinet", "Tủ bếp", STORAGE, 1, 1, surface = true, tier = 1),
        f("kitchen_sink", "Bồn rửa", STORAGE, 1, 1, tier = 2),
        f("coffee_machine", "Máy pha cà phê", ELECTRONICS, 1, 1, layer = PlacementLayer.SURFACE, tier = 1),
        f("lamp_round_floor", "Đèn cây tròn", LIGHT, 1, 1),
        f("lamp_square_floor", "Đèn cây vuông", LIGHT, 1, 1),
        f("lamp_round_table", "Đèn bàn", LIGHT, 1, 1, layer = PlacementLayer.SURFACE),
        f("lamp_wall", "Đèn tường", WALL, 1, 1, layer = PlacementLayer.WALL, mask = 0b0011),
        f("plant_potted", "Chậu cây lớn", PLANT, 1, 1),
        f("plant_small_a", "Chậu cây nhỏ", PLANT, 1, 1, layer = PlacementLayer.SURFACE),
        f("plant_small_b", "Chậu sen đá", PLANT, 1, 1, layer = PlacementLayer.SURFACE),
        f("rug_round_pink", "Thảm tròn hồng", RUG, 2, 2, walkable = true),
        f("rug_rect_mint", "Thảm chữ nhật bạc hà", RUG, 2, 3, walkable = true),
        f("rug_rounded_lavender", "Thảm bo góc oải hương", RUG, 2, 3, walkable = true, tier = 1),
        f("rug_doormat", "Thảm chùi chân", RUG, 1, 1, walkable = true),
        f("teddy_bear", "Gấu bông", DECOR, 1, 1),
        f("books_stack", "Chồng sách", DECOR, 1, 1, layer = PlacementLayer.SURFACE),
        f("radio_retro", "Radio cổ", ELECTRONICS, 1, 1, layer = PlacementLayer.SURFACE),
        f("tv_modern", "TV", ELECTRONICS, 1, 1, layer = PlacementLayer.SURFACE, tier = 4, project = UPGRADE_VILLA_MEDIA),
        f("laptop", "Laptop", ELECTRONICS, 1, 1, layer = PlacementLayer.SURFACE, tier = 2),
        f("window_curtain_pink", "Cửa sổ rèm hồng", WALL, 2, 1, layer = PlacementLayer.WALL, mask = 0b0011, tier = 1),
        f("window_small_mint", "Cửa sổ nhỏ bạc hà", WALL, 1, 1, layer = PlacementLayer.WALL, mask = 0b0011),
        f("painting_sakura", "Tranh hoa anh đào", WALL, 1, 1, layer = PlacementLayer.WALL, mask = 0b0011),
        f("clock_round", "Đồng hồ tròn", WALL, 1, 1, layer = PlacementLayer.WALL, mask = 0b0011),
        f("mirror_wall", "Gương treo tường", WALL, 1, 1, layer = PlacementLayer.WALL, mask = 0b0011),
    )

    // ---- renovation projects ----------------------------------------------------------------
    // Room ids are globally unique and room-unlock projects are named `unlock_room:<roomId>`: persistence
    // (RoomHomeRepository.isRoomUnlocked / setActive) recognises unlocked rooms by exactly that projectDefId,
    // and `asahome_projects` is unique on (userId, projectDefId).
    const val UPGRADE_STARTER_BED = "upgrade:starter_room:cozy_bed"
    const val UPGRADE_APARTMENT_LOUNGE = "upgrade:modern_apartment:lounge"
    const val UPGRADE_VILLA_MEDIA = "upgrade:dream_villa:media"
    const val EXPAND_TOWNHOUSE_LIVING = "expand_room:town_living"

    val projects: List<ProjectDef> = listOf(
        // Starter Room
        ProjectDef(
            "expand_room:starter_main", STARTER_ROOM, ProjectKind.EXPAND_ROOM, "Nới rộng phòng chính (6×6 → 8×8)",
            cost = AsaHomePrices.project("expand_room:starter_main"), durationMinutes = 60, requirements = listOf(ActiveDays(3)),
            effects = listOf(ProjectEffect.ExpandRoom("starter_main", 2, 2)),
        ),
        ProjectDef(
            "wallpaper:starter_room:stripe_mint", STARTER_ROOM, ProjectKind.WALLPAPER, "Dán giấy tường sọc bạc hà",
            cost = AsaHomePrices.project("wallpaper:starter_room:stripe_mint"), durationMinutes = 0, requirements = listOf(QuestCompletions("wake", 2)),
            effects = listOf(ProjectEffect.UnlockStyle("wall_stripe_mint", StyleSurface.WALL)),
        ),
        ProjectDef(
            "floor:starter_room:carpet_pink", STARTER_ROOM, ProjectKind.FLOOR, "Trải thảm sàn hồng",
            cost = AsaHomePrices.project("floor:starter_room:carpet_pink"), durationMinutes = 0, requirements = listOf(QuestCompletions("start_day", 2)),
            effects = listOf(ProjectEffect.UnlockStyle("floor_carpet_pink", StyleSurface.FLOOR)),
        ),
        ProjectDef(
            UPGRADE_STARTER_BED, STARTER_ROOM, ProjectKind.FURNITURE_UPGRADE, "Nâng cấp giường tầng",
            cost = AsaHomePrices.project(UPGRADE_STARTER_BED), durationMinutes = 30, requirements = listOf(QuestCompletions("personal_goal", 3)),
            effects = listOf(ProjectEffect.UnlockFurniture(listOf("bed_bunk_sky"))),
        ),
        // Cozy Studio
        ProjectDef(
            "unlock_room:studio_balcony", COZY_STUDIO, ProjectKind.BALCONY, "Làm ban công nhỏ",
            cost = AsaHomePrices.project("unlock_room:studio_balcony"), durationMinutes = 120, requirements = listOf(ActiveDays(AsaHomePrices.Gates.STUDIO_BALCONY_DAYS, AsaHomePrices.Gates.STUDIO_BALCONY_STREAK)),
            effects = listOf(ProjectEffect.UnlockRoom("studio_balcony")),
        ),
        ProjectDef(
            "expand_room:studio_main", COZY_STUDIO, ProjectKind.EXPAND_ROOM, "Nới rộng studio (8×7 → 10×7)",
            cost = AsaHomePrices.project("expand_room:studio_main"), durationMinutes = 120, requirements = listOf(ActiveDays(AsaHomePrices.Gates.STUDIO_EXPAND_DAYS)),
            effects = listOf(ProjectEffect.ExpandRoom("studio_main", 2, 0)),
        ),
        ProjectDef(
            "wallpaper:cozy_studio:dots_pink", COZY_STUDIO, ProjectKind.WALLPAPER, "Dán giấy tường chấm bi hồng",
            cost = AsaHomePrices.project("wallpaper:cozy_studio:dots_pink"), durationMinutes = 0, requirements = listOf(LifetimeEarned(AsaHomePrices.Gates.STUDIO_WALL_EARNED)),
            effects = listOf(ProjectEffect.UnlockStyle("wall_dots_pink", StyleSurface.WALL)),
        ),
        ProjectDef(
            "floor:cozy_studio:wood_honey", COZY_STUDIO, ProjectKind.FLOOR, "Lát sàn gỗ mật ong",
            cost = AsaHomePrices.project("floor:cozy_studio:wood_honey"), durationMinutes = 0, requirements = listOf(QuestCompletions("personal_goal", AsaHomePrices.Gates.STUDIO_FLOOR_GOALS)),
            effects = listOf(ProjectEffect.UnlockStyle("floor_wood_honey", StyleSurface.FLOOR)),
        ),
        // Modern Apartment
        ProjectDef(
            "unlock_room:apt_study", MODERN_APARTMENT, ProjectKind.EXTRA_ROOM, "Xây thêm phòng làm việc",
            cost = AsaHomePrices.project("unlock_room:apt_study"), durationMinutes = 240,
            requirements = listOf(ActiveDays(AsaHomePrices.Gates.APT_STUDY_DAYS), QuestCompletions("personal_goal", AsaHomePrices.Gates.APT_STUDY_GOALS)),
            effects = listOf(ProjectEffect.UnlockRoom("apt_study")),
        ),
        ProjectDef(
            "unlock_room:apt_balcony", MODERN_APARTMENT, ProjectKind.BALCONY, "Làm ban công căn hộ",
            cost = AsaHomePrices.project("unlock_room:apt_balcony"), durationMinutes = 180, requirements = listOf(ActiveDays(AsaHomePrices.Gates.APT_BALCONY_DAYS, AsaHomePrices.Gates.APT_BALCONY_STREAK)),
            effects = listOf(ProjectEffect.UnlockRoom("apt_balcony")),
        ),
        ProjectDef(
            UPGRADE_APARTMENT_LOUNGE, MODERN_APARTMENT, ProjectKind.FURNITURE_UPGRADE, "Nâng cấp sofa góc và ghế thư giãn",
            cost = AsaHomePrices.project(UPGRADE_APARTMENT_LOUNGE), durationMinutes = 60, requirements = listOf(QuestCompletions("start_day", AsaHomePrices.Gates.APT_LOUNGE_DAYS)),
            effects = listOf(ProjectEffect.UnlockFurniture(listOf("sofa_corner_peach", "armchair_relax_sky"))),
        ),
        ProjectDef(
            "wallpaper:modern_apartment:stars_lavender", MODERN_APARTMENT, ProjectKind.WALLPAPER, "Dán giấy tường sao oải hương",
            cost = AsaHomePrices.project("wallpaper:modern_apartment:stars_lavender"), durationMinutes = 0, requirements = listOf(LifetimeEarned(AsaHomePrices.Gates.APT_WALL_EARNED)),
            effects = listOf(ProjectEffect.UnlockStyle("wall_stars_lavender", StyleSurface.WALL)),
        ),
        // Townhouse
        ProjectDef(
            EXPAND_TOWNHOUSE_LIVING, TOWNHOUSE, ProjectKind.EXPAND_ROOM, "Nới rộng phòng khách (12×10 → 14×12)",
            cost = AsaHomePrices.project(EXPAND_TOWNHOUSE_LIVING), durationMinutes = 360, requirements = listOf(ActiveDays(AsaHomePrices.Gates.TOWN_EXPAND_DAYS)),
            effects = listOf(ProjectEffect.ExpandRoom("town_living", 2, 2)),
        ),
        ProjectDef(
            "unlock_room:town_garden", TOWNHOUSE, ProjectKind.EXTRA_ROOM, "Làm vườn sau nhà",
            cost = AsaHomePrices.project("unlock_room:town_garden"), durationMinutes = 480,
            requirements = listOf(ActiveDays(AsaHomePrices.Gates.TOWN_GARDEN_DAYS, AsaHomePrices.Gates.TOWN_GARDEN_STREAK), ProjectCompleted(EXPAND_TOWNHOUSE_LIVING)),
            effects = listOf(ProjectEffect.UnlockRoom("town_garden")),
        ),
        ProjectDef(
            "floor:townhouse:marble_lavender", TOWNHOUSE, ProjectKind.FLOOR, "Lát sàn đá oải hương",
            cost = AsaHomePrices.project("floor:townhouse:marble_lavender"), durationMinutes = 0, requirements = listOf(LifetimeEarned(AsaHomePrices.Gates.TOWN_FLOOR_EARNED)),
            effects = listOf(ProjectEffect.UnlockStyle("floor_marble_lavender", StyleSurface.FLOOR)),
        ),
        ProjectDef(
            "wallpaper:townhouse:wainscot_sky", TOWNHOUSE, ProjectKind.WALLPAPER, "Ốp gỗ xanh trời",
            cost = AsaHomePrices.project("wallpaper:townhouse:wainscot_sky"), durationMinutes = 0, requirements = listOf(QuestCompletions("wake", AsaHomePrices.Gates.TOWN_WALL_WAKES)),
            effects = listOf(ProjectEffect.UnlockStyle("wall_wainscot_sky", StyleSurface.WALL)),
        ),
        // Dream Villa
        ProjectDef(
            "unlock_room:villa_pool", DREAM_VILLA, ProjectKind.EXTRA_ROOM, "Xây phòng hồ bơi",
            cost = AsaHomePrices.project("unlock_room:villa_pool"), durationMinutes = 720, requirements = listOf(ActiveDays(AsaHomePrices.Gates.VILLA_POOL_DAYS, AsaHomePrices.Gates.VILLA_POOL_STREAK)),
            effects = listOf(ProjectEffect.UnlockRoom("villa_pool")),
        ),
        ProjectDef(
            "floor:dream_villa:carpet_pink", DREAM_VILLA, ProjectKind.FLOOR, "Trải thảm hồng toàn nhà",
            cost = AsaHomePrices.project("floor:dream_villa:carpet_pink"), durationMinutes = 0, requirements = listOf(LifetimeEarned(AsaHomePrices.Gates.VILLA_FLOOR_EARNED)),
            effects = listOf(ProjectEffect.UnlockStyle("floor_carpet_pink", StyleSurface.FLOOR)),
        ),
        ProjectDef(
            "wallpaper:dream_villa:stripe_mint", DREAM_VILLA, ProjectKind.WALLPAPER, "Dán giấy tường sọc bạc hà",
            cost = AsaHomePrices.project("wallpaper:dream_villa:stripe_mint"), durationMinutes = 0, requirements = emptyList(),
            effects = listOf(ProjectEffect.UnlockStyle("wall_stripe_mint", StyleSurface.WALL)),
        ),
        ProjectDef(
            UPGRADE_VILLA_MEDIA, DREAM_VILLA, ProjectKind.FURNITURE_UPGRADE, "Nâng cấp phòng giải trí",
            cost = AsaHomePrices.project(UPGRADE_VILLA_MEDIA), durationMinutes = 120, requirements = listOf(QuestCompletions("personal_goal", AsaHomePrices.Gates.VILLA_MEDIA_GOALS)),
            effects = listOf(ProjectEffect.UnlockFurniture(listOf("tv_modern"))),
        ),
    )

    val default: HomeCatalog = HomeCatalog(VERSION, houses, rooms, furniture, styles, projects)

    private fun room(
        house: String,
        id: String,
        name: String,
        w: Int,
        h: Int,
        doors: Set<GridPos>,
        sort: Int,
        blocked: Set<GridPos> = emptySet(),
        unlocked: Boolean = true,
    ) = RoomDef(
        houseId = house, roomId = id, name = name, gridWidth = w, gridHeight = h,
        blockedTiles = blocked, doorTiles = doors,
        defaultWallStyleId = houseStyles.getValue(house).second, defaultFloorStyleId = houseStyles.getValue(house).first,
        unlockedByDefault = unlocked, sortOrder = sort,
    )

    private fun f(
        id: String,
        name: String,
        category: FurnitureCategory,
        w: Int,
        h: Int,
        layer: PlacementLayer = PlacementLayer.FLOOR,
        mask: Int = MASK_ALL,
        surface: Boolean = false,
        walkable: Boolean = false,
        interaction: InteractionKind? = null,
        spots: List<InteractionSpot> = emptyList(),
        tier: Int = 0,
        project: String? = null,
        sprite: String = id,
    ) = FurnitureDef(
        id = id, name = name, category = category, price = AsaHomePrices.furniture(id), footprint = Footprint(w, h),
        allowedRotationsMask = mask, layer = layer, hasSurface = surface, walkable = walkable,
        interaction = interaction, interactionSpots = spots, spriteKey = sprite,
        minHouseTier = tier, requiresProjectId = project,
    )
}
