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
import io.github.tavantuan24.asalife.asahome.catalog.Rotation.MASK_FIXED
import io.github.tavantuan24.asalife.asahome.catalog.Rotation.MASK_MIRROR
import io.github.tavantuan24.asalife.asahome.projects.ProjectDef
import io.github.tavantuan24.asalife.asahome.projects.ProjectEffect
import io.github.tavantuan24.asalife.asahome.projects.ProjectKind
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.ActiveDays
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.LifetimeEarned
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.ProjectCompleted
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.QuestCompletions
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement.StreakDays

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
 * Bundled AsaHome catalog v1. Prices are the user's placeholders (t257u) and are tunable:
 * daily quest income is 100 coins/day (`DailyQuestPolicy.DAILY_REWARD_BUDGET`).
 * Sprite keys are placeholders equal to the item id, to be matched with Agent 02's manifest.
 */
object AsaHomeCatalog {
    const val VERSION = 1

    const val STARTER_ROOM = "starter_room"
    const val COZY_STUDIO = "cozy_studio"
    const val MODERN_APARTMENT = "modern_apartment"
    const val TOWNHOUSE = "townhouse"
    const val DREAM_VILLA = "dream_villa"

    // ---- styles -------------------------------------------------------------------------
    val styles: List<StyleDef> = listOf(
        StyleDef("wall_cream", "Giấy dán tường kem", StyleSurface.WALL, "style_wall_cream", unlockedByDefault = true),
        StyleDef("wall_sakura", "Giấy dán tường hoa anh đào", StyleSurface.WALL, "style_wall_sakura", unlockedByDefault = false),
        StyleDef("wall_mint", "Giấy dán tường bạc hà", StyleSurface.WALL, "style_wall_mint", unlockedByDefault = false),
        StyleDef("wall_starry", "Giấy dán tường trời sao", StyleSurface.WALL, "style_wall_starry", unlockedByDefault = false),
        StyleDef("wall_wood", "Ốp tường gỗ", StyleSurface.WALL, "style_wall_wood", unlockedByDefault = false),
        StyleDef("floor_oak", "Sàn gỗ sồi", StyleSurface.FLOOR, "style_floor_oak", unlockedByDefault = true),
        StyleDef("floor_pastel_tile", "Sàn gạch pastel", StyleSurface.FLOOR, "style_floor_pastel_tile", unlockedByDefault = false),
        StyleDef("floor_tatami", "Sàn chiếu tatami", StyleSurface.FLOOR, "style_floor_tatami", unlockedByDefault = false),
        StyleDef("floor_marble", "Sàn đá cẩm thạch", StyleSurface.FLOOR, "style_floor_marble", unlockedByDefault = false),
        StyleDef("floor_carpet_lilac", "Sàn thảm tím nhạt", StyleSurface.FLOOR, "style_floor_carpet_lilac", unlockedByDefault = false),
    )

    // ---- houses -------------------------------------------------------------------------
    val houses: List<HouseDef> = listOf(
        HouseDef(STARTER_ROOM, "Phòng khởi đầu", 0L, 0, "house_starter_room", "Căn phòng nhỏ đầu tiên của Asa, miễn phí."),
        HouseDef(COZY_STUDIO, "Studio ấm cúng", 1_500L, 1, "house_cozy_studio", "Studio rộng hơn, có thể làm thêm ban công."),
        HouseDef(MODERN_APARTMENT, "Căn hộ hiện đại", 6_000L, 2, "house_modern_apartment", "Phòng khách và phòng ngủ riêng."),
        HouseDef(TOWNHOUSE, "Nhà phố", 20_000L, 3, "house_townhouse", "Ba phòng, có thể mở rộng và làm vườn."),
        HouseDef(DREAM_VILLA, "Biệt thự mơ ước", 60_000L, 4, "house_dream_villa", "Biệt thự bốn phòng, có thể xây phòng hồ bơi."),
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

    // ---- furniture (45 items) -------------------------------------------------------------
    val furniture: List<FurnitureDef> = listOf(
        // BED (SLEEP)
        f("bed_single_pink", "Giường đơn hồng", BED, 300, 1, 2, interaction = SLEEP, spots = listOf(InteractionSpot(1, 0, W))),
        f("bed_futon_mint", "Nệm futon bạc hà", BED, 220, 1, 2, interaction = SLEEP, spots = listOf(InteractionSpot(1, 1, W))),
        f("bed_double_cream", "Giường đôi kem", BED, 900, 2, 2, interaction = SLEEP, spots = listOf(InteractionSpot(2, 1, W)), tier = 1),
        f(
            "bed_single_deluxe", "Giường đơn cao cấp", BED, 650, 1, 2, interaction = SLEEP,
            spots = listOf(InteractionSpot(1, 0, W)), project = UPGRADE_STARTER_BED,
        ),
        f(
            "bed_canopy_royal", "Giường màn công chúa", BED, 3_500, 2, 3, interaction = SLEEP,
            spots = listOf(InteractionSpot(2, 1, W)), tier = 4, project = UPGRADE_VILLA_BED,
        ),
        // SEATING (SIT)
        f("chair_wood_pastel", "Ghế gỗ pastel", SEATING, 80, 1, 1, interaction = SIT, spots = front(1, 1)),
        f("sofa_two_seat_peach", "Sofa đôi màu đào", SEATING, 450, 2, 1, interaction = SIT, spots = front(2, 1)),
        f("armchair_bunny", "Ghế bành tai thỏ", SEATING, 280, 1, 1, interaction = SIT, spots = front(1, 1)),
        f("beanbag_lilac", "Ghế lười tím nhạt", SEATING, 150, 1, 1, interaction = SIT, spots = front(1, 1)),
        f("pouf_strawberry", "Ghế đôn quả dâu", SEATING, 60, 1, 1, interaction = SIT, spots = front(1, 1)),
        f("bench_garden", "Ghế băng ngoài vườn", SEATING, 350, 2, 1, interaction = SIT, spots = front(2, 1), tier = 1),
        f(
            "sofa_deluxe", "Sofa góc cao cấp", SEATING, 1_600, 3, 2, interaction = SIT, spots = front(3, 2),
            tier = 2, project = UPGRADE_APARTMENT_LOUNGE,
        ),
        // TABLE
        f("desk_study_white", "Bàn học màu trắng", TABLE, 260, 2, 1, surface = true, interaction = READ, spots = listOf(InteractionSpot(0, 1, N))),
        f("table_low_round", "Bàn trà tròn", TABLE, 180, 1, 1, surface = true),
        f("kotatsu_sakura", "Bàn kotatsu hoa anh đào", TABLE, 420, 2, 2, surface = true, interaction = SIT, spots = listOf(InteractionSpot(0, 2, N)), tier = 1),
        f("table_dining_oak", "Bàn ăn gỗ sồi", TABLE, 600, 2, 2, surface = true, tier = 2),
        f(
            "desk_deluxe", "Bàn làm việc cao cấp", TABLE, 1_100, 3, 1, surface = true, interaction = READ,
            spots = listOf(InteractionSpot(1, 1, N)), tier = 2, project = UPGRADE_APARTMENT_LOUNGE,
        ),
        // STORAGE
        f("bookshelf_tall", "Kệ sách cao", STORAGE, 320, 2, 1, interaction = READ, spots = listOf(InteractionSpot(0, 1, N))),
        f("wardrobe_cream", "Tủ quần áo màu kem", STORAGE, 500, 2, 1),
        f("drawer_small_mint", "Tủ ngăn kéo nhỏ", STORAGE, 140, 1, 1, surface = true),
        f("shelf_cube", "Kệ ô vuông", STORAGE, 200, 2, 1, surface = true),
        f("fridge_retro", "Tủ lạnh retro", STORAGE, 700, 1, 1, tier = 2),
        // LIGHT
        f("lamp_floor_cloud", "Đèn cây hình mây", LIGHT, 160, 1, 1),
        f("lamp_paper_lantern", "Đèn lồng giấy", LIGHT, 110, 1, 1),
        f("lamp_desk_bunny", "Đèn bàn tai thỏ", LIGHT, 90, 1, 1, layer = PlacementLayer.SURFACE),
        f("lamp_string_fairy", "Dây đèn lấp lánh", LIGHT, 120, 2, 1, layer = PlacementLayer.WALL, mask = MASK_MIRROR),
        // PLANT
        f("plant_monstera", "Cây trầu bà lá xẻ", PLANT, 140, 1, 1),
        f("plant_sakura_bonsai", "Bonsai hoa anh đào", PLANT, 380, 1, 1, tier = 1),
        f("plant_succulent_pot", "Chậu sen đá", PLANT, 50, 1, 1, layer = PlacementLayer.SURFACE),
        f("plant_hanging_ivy", "Chậu thường xuân treo", PLANT, 120, 1, 1, layer = PlacementLayer.WALL, mask = MASK_MIRROR),
        // RUG (walkable, under other floor items)
        f("rug_round_pink", "Thảm tròn hồng", RUG, 120, 2, 2, walkable = true, mask = MASK_FIXED),
        f("rug_rect_cream", "Thảm chữ nhật kem", RUG, 200, 3, 2, walkable = true, mask = MASK_MIRROR),
        f("rug_cloud_blue", "Thảm đám mây xanh", RUG, 260, 3, 3, walkable = true, mask = MASK_FIXED, tier = 1),
        // WALL
        f("wall_clock_cat", "Đồng hồ mèo", WALL, 100, 1, 1, layer = PlacementLayer.WALL, mask = MASK_MIRROR),
        f("wall_painting_sunset", "Tranh hoàng hôn", WALL, 180, 2, 1, layer = PlacementLayer.WALL, mask = MASK_MIRROR),
        f("wall_shelf_floating", "Kệ treo tường", WALL, 150, 2, 1, layer = PlacementLayer.WALL, mask = MASK_MIRROR),
        f("wall_window_round", "Cửa sổ tròn", WALL, 300, 2, 1, layer = PlacementLayer.WALL, mask = MASK_MIRROR, tier = 1),
        // ELECTRONICS
        f("speaker_radio", "Đài radio cổ", ELECTRONICS, 130, 1, 1, layer = PlacementLayer.SURFACE),
        f("tv_retro", "TV retro", ELECTRONICS, 550, 2, 1, tier = 1),
        f("pc_gaming_desk", "Bàn máy tính", ELECTRONICS, 900, 2, 1, interaction = READ, spots = listOf(InteractionSpot(0, 1, N)), tier = 2),
        // DECOR
        f("decor_vase_flower", "Bình hoa nhỏ", DECOR, 70, 1, 1, layer = PlacementLayer.SURFACE),
        f("decor_teddy_big", "Gấu bông khổng lồ", DECOR, 240, 1, 1),
        f("decor_aquarium", "Bể cá mini", DECOR, 450, 1, 1, tier = 2),
        f("decor_piano_upright", "Đàn piano", DECOR, 2_400, 2, 1, interaction = SIT, spots = front(2, 1), tier = 3),
        f("decor_fountain_garden", "Đài phun nước", DECOR, 2_800, 2, 2, tier = 3),
    )

    // ---- renovation projects ----------------------------------------------------------------
    // Room ids are globally unique and room-unlock projects are named `unlock_room:<roomId>`: persistence
    // (RoomHomeRepository.isRoomUnlocked / setActive) recognises unlocked rooms by exactly that projectDefId,
    // and `asahome_projects` is unique on (userId, projectDefId).
    const val UPGRADE_STARTER_BED = "upgrade:starter_room:cozy_bed"
    const val UPGRADE_APARTMENT_LOUNGE = "upgrade:modern_apartment:lounge"
    const val UPGRADE_VILLA_BED = "upgrade:dream_villa:royal_bed"
    const val EXPAND_TOWNHOUSE_LIVING = "expand_room:town_living"

    val projects: List<ProjectDef> = listOf(
        // Starter Room
        ProjectDef(
            "expand_room:starter_main", STARTER_ROOM, ProjectKind.EXPAND_ROOM, "Nới rộng phòng chính (6×6 → 8×8)",
            cost = 400, durationMinutes = 60, requirements = listOf(ActiveDays(3)),
            effects = listOf(ProjectEffect.ExpandRoom("starter_main", 2, 2)),
        ),
        ProjectDef(
            "wallpaper:starter_room:sakura", STARTER_ROOM, ProjectKind.WALLPAPER, "Dán giấy tường hoa anh đào",
            cost = 150, durationMinutes = 0, requirements = listOf(QuestCompletions("wake", 2)),
            effects = listOf(ProjectEffect.UnlockStyle("wall_sakura", StyleSurface.WALL)),
        ),
        ProjectDef(
            "floor:starter_room:pastel_tile", STARTER_ROOM, ProjectKind.FLOOR, "Lát sàn gạch pastel",
            cost = 150, durationMinutes = 0, requirements = listOf(QuestCompletions("start_day", 2)),
            effects = listOf(ProjectEffect.UnlockStyle("floor_pastel_tile", StyleSurface.FLOOR)),
        ),
        ProjectDef(
            UPGRADE_STARTER_BED, STARTER_ROOM, ProjectKind.FURNITURE_UPGRADE, "Nâng cấp giường êm hơn",
            cost = 250, durationMinutes = 30, requirements = listOf(QuestCompletions("personal_goal", 3)),
            effects = listOf(ProjectEffect.UnlockFurniture(listOf("bed_single_deluxe"))),
        ),
        // Cozy Studio
        ProjectDef(
            "unlock_room:studio_balcony", COZY_STUDIO, ProjectKind.BALCONY, "Làm ban công nhỏ",
            cost = 800, durationMinutes = 120, requirements = listOf(StreakDays(3)),
            effects = listOf(ProjectEffect.UnlockRoom("studio_balcony")),
        ),
        ProjectDef(
            "expand_room:studio_main", COZY_STUDIO, ProjectKind.EXPAND_ROOM, "Nới rộng studio (8×7 → 10×7)",
            cost = 900, durationMinutes = 120, requirements = listOf(ActiveDays(10)),
            effects = listOf(ProjectEffect.ExpandRoom("studio_main", 2, 0)),
        ),
        ProjectDef(
            "wallpaper:cozy_studio:mint", COZY_STUDIO, ProjectKind.WALLPAPER, "Dán giấy tường bạc hà",
            cost = 300, durationMinutes = 0, requirements = listOf(LifetimeEarned(1_000)),
            effects = listOf(ProjectEffect.UnlockStyle("wall_mint", StyleSurface.WALL)),
        ),
        ProjectDef(
            "floor:cozy_studio:tatami", COZY_STUDIO, ProjectKind.FLOOR, "Trải chiếu tatami",
            cost = 300, durationMinutes = 0, requirements = listOf(QuestCompletions("personal_goal", 7)),
            effects = listOf(ProjectEffect.UnlockStyle("floor_tatami", StyleSurface.FLOOR)),
        ),
        // Modern Apartment
        ProjectDef(
            "unlock_room:apt_study", MODERN_APARTMENT, ProjectKind.EXTRA_ROOM, "Xây thêm phòng làm việc",
            cost = 2_500, durationMinutes = 240,
            requirements = listOf(ActiveDays(30), QuestCompletions("personal_goal", 20)),
            effects = listOf(ProjectEffect.UnlockRoom("apt_study")),
        ),
        ProjectDef(
            "unlock_room:apt_balcony", MODERN_APARTMENT, ProjectKind.BALCONY, "Làm ban công căn hộ",
            cost = 1_800, durationMinutes = 180, requirements = listOf(StreakDays(7)),
            effects = listOf(ProjectEffect.UnlockRoom("apt_balcony")),
        ),
        ProjectDef(
            UPGRADE_APARTMENT_LOUNGE, MODERN_APARTMENT, ProjectKind.FURNITURE_UPGRADE, "Nâng cấp sofa và bàn làm việc",
            cost = 1_200, durationMinutes = 60, requirements = listOf(QuestCompletions("start_day", 15)),
            effects = listOf(ProjectEffect.UnlockFurniture(listOf("sofa_deluxe", "desk_deluxe"))),
        ),
        ProjectDef(
            "wallpaper:modern_apartment:starry", MODERN_APARTMENT, ProjectKind.WALLPAPER, "Dán giấy tường trời sao",
            cost = 600, durationMinutes = 0, requirements = listOf(LifetimeEarned(5_000)),
            effects = listOf(ProjectEffect.UnlockStyle("wall_starry", StyleSurface.WALL)),
        ),
        // Townhouse
        ProjectDef(
            EXPAND_TOWNHOUSE_LIVING, TOWNHOUSE, ProjectKind.EXPAND_ROOM, "Nới rộng phòng khách (12×10 → 14×12)",
            cost = 5_000, durationMinutes = 360, requirements = listOf(ActiveDays(60)),
            effects = listOf(ProjectEffect.ExpandRoom("town_living", 2, 2)),
        ),
        ProjectDef(
            "unlock_room:town_garden", TOWNHOUSE, ProjectKind.EXTRA_ROOM, "Làm vườn sau nhà",
            cost = 7_000, durationMinutes = 480,
            requirements = listOf(StreakDays(14), ProjectCompleted(EXPAND_TOWNHOUSE_LIVING)),
            effects = listOf(ProjectEffect.UnlockRoom("town_garden")),
        ),
        ProjectDef(
            "floor:townhouse:marble", TOWNHOUSE, ProjectKind.FLOOR, "Lát sàn đá cẩm thạch",
            cost = 1_500, durationMinutes = 0, requirements = listOf(LifetimeEarned(15_000)),
            effects = listOf(ProjectEffect.UnlockStyle("floor_marble", StyleSurface.FLOOR)),
        ),
        ProjectDef(
            "wallpaper:townhouse:wood", TOWNHOUSE, ProjectKind.WALLPAPER, "Ốp tường gỗ",
            cost = 1_200, durationMinutes = 0, requirements = listOf(QuestCompletions("wake", 30)),
            effects = listOf(ProjectEffect.UnlockStyle("wall_wood", StyleSurface.WALL)),
        ),
        // Dream Villa
        ProjectDef(
            "unlock_room:villa_pool", DREAM_VILLA, ProjectKind.EXTRA_ROOM, "Xây phòng hồ bơi",
            cost = 15_000, durationMinutes = 720, requirements = listOf(StreakDays(30), ActiveDays(120)),
            effects = listOf(ProjectEffect.UnlockRoom("villa_pool")),
        ),
        ProjectDef(
            "floor:dream_villa:carpet_lilac", DREAM_VILLA, ProjectKind.FLOOR, "Trải thảm tím nhạt toàn nhà",
            cost = 3_000, durationMinutes = 0, requirements = listOf(LifetimeEarned(40_000)),
            effects = listOf(ProjectEffect.UnlockStyle("floor_carpet_lilac", StyleSurface.FLOOR)),
        ),
        ProjectDef(
            "wallpaper:dream_villa:sakura", DREAM_VILLA, ProjectKind.WALLPAPER, "Dán giấy tường hoa anh đào",
            cost = 1_000, durationMinutes = 0, requirements = emptyList(),
            effects = listOf(ProjectEffect.UnlockStyle("wall_sakura", StyleSurface.WALL)),
        ),
        ProjectDef(
            UPGRADE_VILLA_BED, DREAM_VILLA, ProjectKind.FURNITURE_UPGRADE, "Nâng cấp giường công chúa",
            cost = 5_000, durationMinutes = 120, requirements = listOf(QuestCompletions("personal_goal", 60)),
            effects = listOf(ProjectEffect.UnlockFurniture(listOf("bed_canopy_royal"))),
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
        defaultWallStyleId = "wall_cream", defaultFloorStyleId = "floor_oak",
        unlockedByDefault = unlocked, sortOrder = sort,
    )

    /** One spot in front (+y side) of each tile of the front row, facing the item (N). */
    private fun front(w: Int, h: Int): List<InteractionSpot> = (0 until w).map { InteractionSpot(it, h, N) }

    private fun f(
        id: String,
        name: String,
        category: FurnitureCategory,
        price: Long,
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
    ) = FurnitureDef(
        id = id, name = name, category = category, price = price, footprint = Footprint(w, h),
        allowedRotationsMask = mask, layer = layer, hasSurface = surface, walkable = walkable,
        interaction = interaction, interactionSpots = spots, spriteKey = id,
        minHouseTier = tier, requiresProjectId = project,
    )
}
