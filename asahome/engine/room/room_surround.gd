## Owns the sky (screen-space, behind the room) and the garden island (world-space,
## under the floor). Cheap: two extra nodes, one small atlas, a sky shader.
## Hooked from AsaHomeMain / AsaController whenever the house, lighting, or
## reduced-motion flag changes. Never uses a CanvasLayer at or above the HUD (12)
## or the tint overlay (5).
class_name RoomSurround
extends RefCounted

const THEMES := {
	"starter_room": "cottage",
	"cozy_studio": "cottage",
	"dream_villa": "villa",
	"townhouse": "town",
	"modern_apartment": "town",
}

var main: AsaHomeMain
var sky: RoomSky
var garden: RoomGarden

static func theme_of(house_id: String) -> String:
	return THEMES.get(house_id, "cottage")

func setup(p_main: AsaHomeMain) -> void:
	main = p_main
	# Replaces the stock pastel ColorRect on main.tscn "Background" (layer -10).
	var stock := main.get_node_or_null("Background")
	if stock != null:
		var cr := stock.get_node_or_null("ColorRect")
		if cr != null:
			cr.visible = false
	sky = RoomSky.new()
	sky.name = "RoomSky"
	main.add_child(sky)
	garden = RoomGarden.new()
	garden.name = "Garden"
	main.room.add_child(garden)
	# Floor is added in room._ready; make sure the garden stays behind it.
	main.room.move_child(garden, 0)
	sync()

func sync() -> void:
	if main == null:
		return
	var house := "starter_room"
	if main.state != null:
		house = str(main.state.house_id)
		if house == "":
			house = "starter_room"
	var theme := theme_of(house)
	var lighting := "DAY"
	if main.room_ambient != null and str(main.room_ambient.lighting) != "":
		lighting = main.room_ambient.lighting
	var reduced := bool(main.reduced_motion)
	var doors: Array[Vector2i] = []
	if main.room != null:
		doors = main.room.door_tiles()
	if sky != null:
		sky.set_state(lighting, theme, reduced)
	if garden != null and main.room != null:
		garden.setup(main.room.size, theme, doors, lighting, reduced)
	_sync_rain()

func set_weather(kind: String) -> void:
	# round I UX 1: a rain spell beginning is a seasonal moment (quiet cards wait a little)
	if kind.to_lower() == "rain" and garden != null and garden.weather != "rain" and main != null and main.get("overlay") != null:
		main.overlay.season_moment(6.0)
	if garden != null:
		if garden.weather != kind.to_lower():
			UiFade.mark("weather_%s" % kind.to_lower())
		garden.set_weather(kind)
	_sync_rain()

## Round G UX 11: a rainy day greys the sky and its clouds and cools the room's light (the window
## panes follow through RoomLife.raining()).
func _sync_rain() -> void:
	var on: bool = garden != null and garden.has_method("rain_today") and garden.rain_today()
	if sky != null:
		sky.set_rain(on)
	if main != null and main.get("room_ambient") != null:
		main.room_ambient.set_rain(on)

func set_reduced_motion(on: bool) -> void:
	if main != null:
		# main.reduced_motion is the source of truth; sync reads it.
		pass
	if sky != null:
		sky.reduced_motion = on
	if garden != null:
		garden.reduced_motion = on
		garden.queue_redraw()
