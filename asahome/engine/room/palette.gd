## Pastel anime palette for AsaHome placeholders and backdrops.
class_name Palette
extends RefCounted

const BACKGROUND := Color(1.0, 0.94, 0.96)
const FLOOR_A := Color(0.98, 0.91, 0.84)
const FLOOR_B := Color(0.95, 0.86, 0.79)
const FLOOR_EDGE := Color(0.85, 0.72, 0.70)
const WALL_LEFT := Color(0.99, 0.84, 0.88)
const WALL_RIGHT := Color(0.94, 0.78, 0.85)
const WALL_TOP := Color(1.0, 0.96, 0.97)
const WALL_TRIM := Color(0.86, 0.66, 0.74)
const DOOR := Color(0.82, 0.66, 0.55)
const DOOR_FRAME := Color(0.97, 0.93, 0.88)
const WINDOW_GLASS := Color(0.78, 0.90, 0.98)
const WINDOW_FRAME := Color(1.0, 0.98, 0.95)
const OUTLINE := Color(0.45, 0.33, 0.42, 0.55)

const FLOOR_STYLES := {
	"floor_wood_cream": [Color(0.98, 0.91, 0.82), Color(0.95, 0.87, 0.77)],
	"floor_wood_honey": [Color(0.94, 0.80, 0.62), Color(0.90, 0.75, 0.57)],
	"floor_tile_mint": [Color(0.84, 0.95, 0.90), Color(0.78, 0.91, 0.86)],
	"floor_carpet_pink": [Color(0.99, 0.85, 0.89), Color(0.97, 0.81, 0.86)],
	"floor_marble_lavender": [Color(0.91, 0.88, 0.98), Color(0.87, 0.84, 0.95)],
	"floor_tatami_butter": [Color(0.98, 0.95, 0.78), Color(0.94, 0.91, 0.72)],
}
const WALL_STYLES := {
	"wall_plain_cream": Color(0.99, 0.95, 0.88),
	"wall_dots_pink": Color(0.99, 0.84, 0.88),
	"wall_stripe_mint": Color(0.84, 0.95, 0.89),
	"wall_wainscot_sky": Color(0.83, 0.91, 0.99),
	"wall_stars_lavender": Color(0.90, 0.86, 0.99),
	"wall_brick_peach": Color(0.99, 0.86, 0.78),
}
const CATEGORY := {
	"BED": Color(0.98, 0.76, 0.84), "SEATING": Color(0.80, 0.86, 0.99), "TABLE": Color(0.93, 0.82, 0.68),
	"STORAGE": Color(0.86, 0.80, 0.95), "LIGHT": Color(1.0, 0.95, 0.70), "PLANT": Color(0.74, 0.92, 0.78),
	"RUG": Color(0.99, 0.88, 0.92), "DECOR": Color(0.99, 0.84, 0.76), "ELECTRONICS": Color(0.80, 0.84, 0.90),
	"WALL": Color(0.90, 0.95, 0.99),
}
const PASTELS := [Color(0.98, 0.76, 0.84), Color(0.80, 0.86, 0.99), Color(0.74, 0.92, 0.78), Color(1.0, 0.92, 0.70), Color(0.86, 0.80, 0.95), Color(0.99, 0.84, 0.76)]

static func floor_colors(style_id: String) -> Array:
	return FLOOR_STYLES.get(style_id, [FLOOR_A, FLOOR_B])

static func wall_color(style_id: String) -> Color:
	return WALL_STYLES.get(style_id, WALL_LEFT)

static func for_key(category: String, id: String) -> Color:
	if CATEGORY.has(category):
		return CATEGORY[category]
	return PASTELS[absi(hash(id)) % PASTELS.size()]
