## C5 visitors tied to items (procedural, no Asa art, no art files). A cat comes to nap on the
## front-left grass when the room has a rug and a cushioned seat; a rabbit comes to nibble the
## grass when there are 3 or more plants.
## Review r4: the rules are data (GUEST_DEFS, replaced by Kotlin's life.guestRules when present):
## the cat comes indoors in the rain (only the bunny and bird stay away); with reduced motion the
## guests still come but are shown still; the bunny keeps to DAWN / DAY lighting. New species
## (puppy, hamster, squirrel) are ready from data and stay hidden until a guest sheet exists.
## Round F (t286u): the puppy (p8 v6) and the hamster (p8 v8) ship; then the squirrel (p8 v9, md5 568147eb).
## Guest sheets (review r4, no art in this round): res://assets/guests/guest_sheets.json lists
## strips named guest_<kind>_<anim>_<E|S>_<n>f_144 (anim walk / idle / sleep / pet, 144 px cells);
## a missing sheet falls back to the code-drawn cat and rabbit.
## Purely decorative: no coins, no ledger, nothing sent to Kotlin. The first visit of each guest
## is remembered on device (user://guests.json) for the album's "Khách ghé chơi" row.
class_name RoomGuests
extends Node2D

const KINDS := ["cat", "rabbit"]                 # code-drawn guests (always have a look)
const ALBUM_KINDS := ["bird", "cat", "rabbit"]   # the bird (RoomVisitor) is remembered here too
## Review r4: the same rules as Kotlin's AsaHomeLifeExtras.GUESTS (needs, lighting hours, rain).
const DAYLIGHT := ["DAWN", "DAY"]
const GUEST_DEFS := {
	"cat": {"needs": [{"prefixes": ["rug_"], "min": 1, "exclude": ["rug_doormat"]}, {"prefixes": ["sofa_", "armchair_", "bench_cushion", "chair_cushion"], "min": 1}],
		"hours": ["DAWN", "DAY", "DUSK", "NIGHT"], "rainOk": true, "sprite": true},
	"rabbit": {"needs": [{"prefixes": ["plant_"], "min": 3}], "hours": DAYLIGHT, "rainOk": false, "sprite": true},
	"bird": {"hours": ["DAY", "DUSK"], "rainOk": false, "sprite": true},
	"puppy": {"needs": [{"prefixes": ["rug_doormat"], "min": 1}, {"prefixes": ["bench_"], "min": 1}], "hours": ["DAWN", "DAY", "DUSK"], "rainOk": true, "sprite": true},
	"hamster": {"needs": [{"prefixes": ["bookshelf_"], "min": 1}, {"prefixes": ["books_"], "min": 1}], "hours": ["DUSK", "NIGHT"], "rainOk": true, "sprite": true},
	"squirrel": {"needs": [{"prefixes": ["window_"], "min": 1}, {"prefixes": ["plant_"], "min": 2}], "hours": DAYLIGHT, "rainOk": false, "sprite": true},
}
const RAIN_PCT := 32
## Review r4: the rug decides how long the cat naps and where on it.
const RUG_STAY := {"rug_round_pink": 1.4, "rug_rounded_lavender": 1.2, "rug_rect_mint": 1.0}
const RUG_EDGE := ["rug_rect_mint"]          # long rugs: the cat naps at the edge, not the middle
const RABBIT_PLANT := "plant_potted"         # this plant makes the bunny come twice as often
const SEAT_NAP := ["sofa_", "armchair_"]
const BED_NAP := ["bed_"]
const SHEETS_PATH := "res://assets/guests/guest_sheets.json"
const SHEET_CELL := 144
const SHEET_ANIMS := ["walk", "idle", "sleep", "pet"]
const SHEET_KINDS := ["cat", "rabbit", "bird", "puppy", "hamster", "squirrel"]
const FIRST_DELAY := Vector2(40.0, 70.0)
const GAP := Vector2(240.0, 360.0)
## Review r3: while today's guest task or "pet the kitty" wish is open, guests come sooner.
const EAGER_FIRST := Vector2(20.0, 40.0)
const EAGER_GAP := Vector2(120.0, 200.0)
const SUMMON_S := 3.0
const STAY := {"cat": Vector2(45.0, 70.0), "rabbit": Vector2(22.0, 32.0)}
const WALK_TIME := 3.2
const SCALE := 2.0              # wave 2: guests come inside, drawn bigger (was 1.4 in the garden)
const FIRST_CAT_S := 15.0       # wave 2: the very first cat visit is guaranteed ~15 s after entering
const INSIDE := true
const SEEN_PATH := "user://guests.json"
const RUG_PREFIX := "rug_"
const CUSHION := ["sofa_", "armchair_", "bench_cushion", "chair_cushion"]
const NOT_RUG := ["rug_doormat"]   # a doormat is not a rug to nap on
const PLANT_PREFIX := "plant_"
const CAT_FUR := Color(0.96, 0.7, 0.42)
const CAT_STRIPE := Color(0.86, 0.54, 0.3)
const RABBIT_FUR := Color(0.97, 0.95, 0.93)
const PINK := Color(1.0, 0.72, 0.76)
const INK := Color(0.22, 0.16, 0.18)

var room                    # AsaRoom
var garden                  # RoomGarden (weather)
var ambient                 # RoomAmbient (lighting)
var reduced_motion := false
var on_arrived: Callable    # f(kind, first_time) -> Asa notices it, album photo (optional)
var on_left: Callable       # wave 2: f(kind) -> Asa says goodbye
var stay_id := ""            # review round J T3: this stay's id (kind + arrival)
var stay_serial := 0
var on_seen: Callable       # wave 2: f(kind, date) -> mirrored to Kotlin (LOCAL_SET guests)
var spot_tile := Vector2i(-1, -1)
var on_rug := false
var seen_path := SEEN_PATH  # tests point this at a scratch file

var kind := ""              # guest on screen now
var phase := "idle"         # idle | in | stay | out
var visits := {"cat": 0, "rabbit": 0}
var seen := {}              # kind -> first date (YYYY-MM-DD)
var _wait := 0.0
var _t := 0.0
var _anim := 0.0
var _stay := 30.0
var _hop := 0.0
var _face := 1.0
var pos := Vector2.ZERO
var _from := Vector2.ZERO
var _to := Vector2.ZERO
var _next := 0              # alternates kinds when both qualify
var rng := RandomNumberGenerator.new()
var eager := false          # review r3: a guest task / wish is open today
var night_nap := false      # review r3: the cat came at night and sleeps on the rug
var summons := 0
var rules: Dictionary = GUEST_DEFS.duplicate(true)   # review r4: Kotlin's life.guestRules win
var weather := ""            # review r4: "rain" / "clear" from Kotlin (life.weather), "" = date hash
var nap_on := ""             # review r4: rug | seat | bed | floor (where the cat sleeps this visit)
var nap_lift := 0.0          # review r4: px up when napping on a seat or bed
var sheets := {}             # review r4: kind -> anim -> dir -> {tex, frames}
var sheets_path := SHEETS_PATH
var facing := "S"            # round E: AsaFacing letter of the guest (W / N = mirrored E / S strips)
var napping_live := false    # round E: Kotlin's guaranteed live meeting (sleeps where it is)
var _pet_anim := 0.0         # round E: time into the one-shot pet strip

func _ready() -> void:
	z_index = AsaRoom.Z_ENTITIES + 5
	z_as_relative = true
	# review round N tech P1 1: ASAHOME_SEED (tests / captures) makes the guests deterministic
	var seed_s := OS.get_environment("ASAHOME_SEED")
	if seed_s.is_valid_int():
		rng.seed = hash(seed_s + "|guests")
	else:
		rng.randomize()
	visible = false
	_load_seen()
	load_sheets()
	_wait = FIRST_CAT_S if not has_seen("cat") else rng.randf_range(FIRST_DELAY.x, FIRST_DELAY.y)

# ---------------------------------------------------------------- review r4: rules, weather, sheets

## Kotlin's rules (life.guestRules): {kind: {needs, hours, rainOk, sprite}}.
func set_rules(r: Dictionary) -> void:
	if r.is_empty():
		return
	var out := {}
	for k in r:
		if typeof(r[k]) == TYPE_DICTIONARY:
			out[str(k)] = r[k]
	if not out.is_empty():
		rules = out

## FNV-1a 32 over the chars of [s] (same as Kotlin's AsaHomeLifeExtras.fnv1a).
static func fnv1a(s: String) -> int:
	var h := 0x811C9DC5
	for i in s.length():
		h = h ^ s.unicode_at(i)
		h = (h * 0x01000193) & 0xFFFFFFFF
	return h

## Round I TECH: June to September the rain comes in short spells, like Kotlin's weatherFor
## (AsaHomeLifeRoundH.spellDay): 4-day blocks, 45% of them open with 2-4 rainy days.
const RAIN_SEASON_FROM := "06-01"
const RAIN_SEASON_TO := "09-30"
const SPELL_BLOCK := 4
const SPELL_PCT := 45

static func in_rain_season(date: String) -> bool:
	var md := date.substr(5, 5)
	return md >= RAIN_SEASON_FROM and md <= RAIN_SEASON_TO

static func _epoch_day(date: String) -> int:
	return int(floor(Time.get_unix_time_from_datetime_string(date.substr(0, 10)) / 86400.0))

## Day index inside today's rainy spell (0 = its first day), -1 when not in one.
static func spell_day(date: String) -> int:
	if not in_rain_season(date):
		return -1
	var e := _epoch_day(date)
	var block := int(floor(float(e) / SPELL_BLOCK))
	var h := fnv1a("spell|%d" % block) % 100
	if h >= SPELL_PCT:
		return -1
	var length := 2 + h % 3
	var i := e - block * SPELL_BLOCK
	var start := Time.get_date_string_from_unix_time(block * SPELL_BLOCK * 86400)
	if not in_rain_season(start):
		return -1   # a spell never starts before the season does
	return i if i < length else -1

static func weather_for(date: String) -> String:
	if in_rain_season(date):
		return "rain" if spell_day(date) >= 0 else "clear"
	return "rain" if fnv1a(date) % 100 < RAIN_PCT else "clear"

## Today's weather for the guests: Kotlin's value, else the garden's forced one, else the date hash.
func raining_today() -> bool:
	if weather != "":
		return weather == "rain"
	if garden != null and garden.has_method("rain_today"):
		return garden.rain_today()
	return weather_for(HomeClock.date_string()) == "rain"

## A kind may appear only when it has a look: the code-drawn cat / rabbit or a loaded sheet.
func has_look(k: String) -> bool:
	if k in KINDS:
		return true
	return sheets.has(k) and bool((rules.get(k, {}) as Dictionary).get("sprite", true))

## Kinds lured by furniture (the bird is a garden visitor).
func lure_kinds() -> Array:
	var out: Array = []
	for k in rules:
		var d: Dictionary = rules[k]
		if d.has("needs") and has_look(str(k)):
			out.append(str(k))
	out.sort()
	return out

static func needs_met(needs: Array, ids: Array) -> bool:
	for n in needs:
		var prefixes: Array = n.get("prefixes", [])
		var exclude: Array = n.get("exclude", [])
		var c := 0
		for pid in ids:
			if not pid in exclude and _starts(str(pid), prefixes):
				c += 1
		if c < int(n.get("min", 1)):
			return false
	return true

## Round E: the approved P8 strips (cat, rabbit, bird) through GuestSheets; anything missing stays
## code-drawn. [sheets] keeps the kind -> anim -> dir map for callers and tests.
var drained_on_exit := 0     # review round J T5
var playing := false         # review round J U1: an in-room play is running with this guest
var play_prop: GuestPlayProp = null
var play_off := Vector2.ZERO
var gs: GuestSheets
## Round F TECH 4: per-kind lazy loading (threaded), released when the guest leaves.
var lazy_sheets := true
func load_sheets() -> void:
	gs = GuestSheets.new().load_from(sheets_path, lazy_sheets)
	sheets = gs.sheets

static func parse_strip(name: String) -> Dictionary:
	return GuestSheets.parse_strip(name)

func sheet_anim() -> String:
	if walking():
		return "walk"
	if _pet_t > 0.0:
		return "pet"
	if playing:
		return "idle"   # review round J U1 / G3: the guest is awake while it plays (the cat wakes)
	if phase == "stay" and (kind == "cat" or napping_live):
		return "sleep"
	return "idle"

# ---------------------------------------------------------------- who may come

static func _starts(pid: String, prefixes: Array) -> bool:
	for p in prefixes:
		if pid.begins_with(p):
			return true
	return false

func placed_ids() -> Array:
	var out: Array = []
	if room == null:
		return out
	for n in room.placement_nodes():
		if n is FurnitureNode and is_instance_valid(n) and not n.is_queued_for_deletion():
			out.append(str(n.furniture_id))
	return out

## Kinds whose items are in the room right now.
func eligible() -> Array:
	var ids := placed_ids()
	var out: Array = []
	for k in lure_kinds():
		if needs_met((rules[k] as Dictionary).get("needs", []), ids):
			out.append(k)
	return out

## Review r4: rain keeps away only the guests that stay outside (bunny, bird); the kitty comes in.
## Reduced motion no longer hides guests (they are shown still). k = "" asks "can anyone come".
func weather_ok(k := "") -> bool:
	if room == null:
		return false
	if not raining_today():
		return true
	if k == "":
		for kk in rules:
			if bool((rules[kk] as Dictionary).get("rainOk", false)):
				return true
		return false
	return bool((rules.get(k, {}) as Dictionary).get("rainOk", false))

## Review r4: one hour rule shared with Kotlin: the guest's lighting list (bunny = DAWN or DAY).
func time_ok(k: String) -> bool:
	var hours: Array = (rules.get(k, {}) as Dictionary).get("hours", ["DAWN", "DAY", "DUSK", "NIGHT"])
	var l := _lighting()
	if l.begins_with("NIGHT"):
		l = "NIGHT"
	return l in hours

func _lighting() -> String:
	return str(ambient.lighting).to_upper() if ambient != null else "DAY"

func _can_come(k: String) -> bool:
	return time_ok(k) and weather_ok(k)

var last_kind := ""
var _nap_seed := 0

## Review r4: who comes next. Guests take turns (never the same one twice in a row when another
## may come); the big potted plant doubles the bunny's weight among the rest and shortens the wait
## after a visit while the bunny may come (rabbit_boost()).
func _pick(opts: Array) -> String:
	var rest := opts.filter(func(k): return k != last_kind)
	if rest.is_empty():
		rest = opts
	if rest.size() == 1:
		return rest[0]
	var boost := RABBIT_PLANT in placed_ids()
	var total := 0.0
	for k in rest:
		total += 2.0 if (k == "rabbit" and boost) else 1.0
	var r := rng.randf() * total
	for k in rest:
		r -= 2.0 if (k == "rabbit" and boost) else 1.0
		if r <= 0.0:
			return k
	return rest[rest.size() - 1]

## Review r4: the potted plant raises the bunny's rate (shorter gaps while it may come).
func rabbit_boost() -> float:
	if RABBIT_PLANT in placed_ids() and "rabbit" in eligible() and _can_come("rabbit"):
		return 0.7
	return 1.0

func is_night() -> bool:
	return _lighting().begins_with("NIGHT")

## Review r3: guests come sooner while the guest task or the pet wish is open (20-40 s, then 120-200 s).
func set_eager(on: bool) -> void:
	if on == eager:
		return
	eager = on
	if on and phase == "idle":
		_wait = minf(_wait, rng.randf_range(EAGER_FIRST.x, EAGER_FIRST.y))

## Review r3: "Làm ngay" with the lure met: a guest that may come now arrives in a few seconds.
func summon() -> bool:
	if phase != "idle" or room == null:
		return false
	var opts := (eligible() as Array).filter(func(k): return _can_come(k))
	if opts.is_empty():
		return false
	_wait = minf(_wait, SUMMON_S)
	summons += 1
	return true

func can_summon() -> bool:
	return phase == "idle" and room != null and not (eligible() as Array).filter(func(k): return _can_come(k)).is_empty()

func allowed(k: String) -> bool:
	return _can_come(k) and k in eligible()

# ---------------------------------------------------------------- where

func spot(k: String) -> Vector2:
	if INSIDE and room != null:
		var t := inside_tile(k)
		if t.x >= 0:
			spot_tile = t
			return Iso.grid_to_local(Vector2(t) + Vector2(0.5, 0.5))
	var s: Vector2 = Vector2(room.size) if room != null else Vector2(6, 6)
	if k == "cat":
		return Iso.grid_to_local(Vector2(-0.55, s.y + 0.75))
	return Iso.grid_to_local(Vector2(1.1, s.y + 1.05))

## Wave 2: the cat naps on a rug (its middle tile), the rabbit sits next to a plant; any free floor
## tile otherwise. Never on a tile with standing furniture or where Asa stands.
func inside_tile(k: String) -> Vector2i:
	on_rug = false
	var blocked := {}
	var rugs: Array = []
	var plants: Array = []
	for n in room.placement_nodes():
		if not (n is FurnitureNode) or n.layer != "FLOOR":
			continue
		var fid := str(n.furniture_id)
		if fid.begins_with(RUG_PREFIX) and not fid in NOT_RUG:
			rugs.append(n)
			continue
		if n.is_walkable():
			continue
		if fid.begins_with(PLANT_PREFIX):
			plants.append(n)
		var r: Rect2i = n.tile_rect
		for x in range(r.position.x, r.end.x):
			for y in range(r.position.y, r.end.y):
				blocked[Vector2i(x, y)] = true
	var asa_t := Vector2i(-9, -9)
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room.get("asa_layer") != null else null
	if ctl != null and ctl.asa != null:
		asa_t = ctl.asa.tile
	var free := func(t: Vector2i) -> bool:
		return t.x >= 0 and t.y >= 0 and t.x < room.size.x and t.y < room.size.y and not blocked.has(t) and t != asa_t and not occluded(t)
	# review round M UX 4: a guest never spawns on the wall rows / corner (the puppy clipped into
	# the corner) or on the door tile; edge tiles are only a fallback
	var doors: Array = room.door_tiles() if room.has_method("door_tiles") else []
	var inner := func(t: Vector2i) -> bool:
		if not free.call(t) or t.x < 1 or t.y < 1:   # x / y = 0 are the wall rows
			return false
		for d in doors:   # ...and not on / beside the door (the guest stood in front of it)
			if absi(t.x - d.x) <= 1 and absi(t.y - d.y) <= 1:
				return false
		return true
	nap_on = ""
	nap_lift = 0.0
	if k == "cat":
		# review r4: the cat's nap spot varies with the furniture: a rug, a sofa / armchair or a bed,
		# picked per date + visit so it changes from visit to visit
		var opts: Array = []
		for rug in rugs:
			opts.append(["rug", rug])
		for n in room.placement_nodes():
			if n is FurnitureNode and n.layer == "FLOOR":
				var fid := str(n.furniture_id)
				if _starts(fid, SEAT_NAP):
					opts.append(["seat", n])
				elif _starts(fid, BED_NAP) and not fid.ends_with("__front"):
					opts.append(["bed", n])
		if not opts.is_empty():
			var start := _nap_seed % opts.size()
			for i in opts.size():
				var o: Array = opts[(start + i) % opts.size()]
				var r: Rect2i = o[1].tile_rect
				if o[0] == "rug":
					var c := r.position + r.size / 2
					var order: Array = [r.position, c, c + Vector2i(-1, 0)] if str(o[1].furniture_id) in RUG_EDGE else [c, c + Vector2i(-1, 0), c + Vector2i(0, -1), r.position]
					for t in order:
						if free.call(t):
							on_rug = true
							nap_on = "rug"
							return t
				else:
					# on top of the seat / bed: its own tile (blocked for walking, fine for a cat)
					var t2: Vector2i = r.position + r.size / 2
					var by_door := false   # review round N: not on a seat beside the door (its box covered the door)
					for d in doors:
						by_door = by_door or (absi(t2.x - d.x) <= 1 and absi(t2.y - d.y) <= 1)
					if t2 != asa_t and not by_door:
						nap_on = o[0]
						nap_lift = 22.0 if o[0] == "seat" else 18.0
						return t2
	if k == "rabbit":
		for pass_ok in [inner, free]:
			for pl in plants:
				var r: Rect2i = pl.tile_rect
				for t in [r.position + Vector2i(r.size.x, 0), r.position + Vector2i(0, r.size.y), r.position + Vector2i(-1, 0), r.position + Vector2i(0, -1)]:
					if pass_ok.call(t):
						return t
	for pass_ok in [inner, free]:
		for y in range(room.size.y - 1, -1, -1):
			for x in range(room.size.x):
				if pass_ok.call(Vector2i(x, y)):
					return Vector2i(x, y)
	# round E: a packed room with no uncovered tile: any free tile rather than the garden
	for y in range(room.size.y - 1, -1, -1):
		for x in range(room.size.x):
			var t3 := Vector2i(x, y)
			if not blocked.has(t3) and t3 != asa_t:
				return t3
	return Vector2i(-1, -1)

## Round E UX: a tile where furniture standing in front would cover the guest is not "clear floor".
## Front = a deeper tile sum; covered = the furniture's drawn box hides over 12% of the guest's box.
func occluded(t: Vector2i, lift := 0.0) -> bool:
	if room == null:
		return false
	var at := Iso.grid_to_local(Vector2(t) + Vector2(0.5, 0.5)) + Vector2(0, -lift)
	var g := guest_rect_at(at)
	var area := maxf(1.0, g.get_area())
	for n in room.placement_nodes():
		if not (n is FurnitureNode) or n.layer != "FLOOR" or n.is_walkable():
			continue
		var r: Rect2i = n.tile_rect
		if r.has_point(t):
			continue
		if r.end.x - 1 + r.end.y - 1 <= t.x + t.y:
			continue
		if furniture_rect(n).intersection(g).get_area() > area * 0.12:
			return true
	return false

## Drawn box of a furniture node in room-local coordinates (sprite region, else its iso box).
static func furniture_rect(n) -> Rect2:
	if n.uses_sprite():
		var reg: Rect2 = n.frame["region"]
		return Rect2(n.position - n.frame["anchor"], reg.size)
	var r := Rect2(n.tile_rect)
	var top := Iso.grid_to_local(r.position)
	var left := Iso.grid_to_local(Vector2(r.position.x, r.end.y))
	var right := Iso.grid_to_local(Vector2(r.end.x, r.position.y))
	var bottom := Iso.grid_to_local(r.end)
	return Rect2(Vector2(left.x, top.y - n.box_height), Vector2(right.x - left.x, bottom.y - top.y + n.box_height))

func _entry_point(to: Vector2) -> Vector2:
	if INSIDE and room != null and room.has_method("door_tiles"):
		var doors: Array = room.door_tiles()
		if not doors.is_empty():
			return Iso.grid_to_local(Vector2(doors[0]) + Vector2(0.5, 0.5))
	return to + Vector2(-170.0, -85.0)

var depth_over := 0   # tests: the z the guest drew at
## Depth for an inside guest: just above the rug it lies on, else sorted like a floor item.
func _apply_depth() -> void:
	if not INSIDE or room == null or spot_tile.x < 0:
		z_index = AsaRoom.Z_ENTITIES + 5
		return
	var z := AsaRoom.Z_ENTITIES
	for n in room.placement_nodes():
		if n is FurnitureNode and n.layer == "FLOOR" and n.tile_rect.has_point(spot_tile):
			z = maxi(z, n.z_index + 1)
		elif n is FurnitureNode and n.layer == "FLOOR":
			# review round O UX P1 A: furniture wholly behind the guest's tile (a smaller depth sum) is
			# drawn under it: the puppy at (2, 5) was covered by the sofa arm and leg at (1..2, 3..4)
			var r: Rect2i = n.tile_rect
			if r.end.x - 1 + r.end.y - 1 < spot_tile.x + spot_tile.y and r.end.x - 1 <= spot_tile.x and r.end.y - 1 <= spot_tile.y:
				z = maxi(z, n.z_index + 1)
	depth_over = z
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room.get("asa_layer") != null else null
	if ctl != null and ctl.asa != null and spot_tile.x + spot_tile.y > ctl.asa.tile.x + ctl.asa.tile.y:
		z = maxi(z, ctl.asa.z_index + 1)
	z_index = z

## Review round N UX P1 3: the arrival waits for the guest's strip (at most HOLD_MAX_S, then a
## blocking load); the cause of the flat tan puppy was a budget deferral (another species resident)
## drawing the code placeholder for the whole visit.
const HOLD_MAX_S := 1.5
var draw_off := false   # captures (on / off pixel diffs of the body only)
var holding_sheet := false
var _hold_t := 0.0
var holds := 0           # tests
var hold_syncs := 0      # tests
func sheet_ready() -> bool:
	return gs == null or kind == "" or gs.has_kind(kind) or not gs.known(kind)

func _hold_for_sheet(delta: float) -> bool:
	if sheet_ready():
		if holding_sheet:
			holding_sheet = false
			queue_redraw()
		return false
	if not holding_sheet:
		holding_sheet = true
		_hold_t = 0.0
		holds += 1
	if gs.deferred.has(kind) or not gs.pending_kind(kind):
		gs.request(kind, false, true)
	_hold_t += delta
	if _hold_t >= HOLD_MAX_S or reduced_motion:   # reduced motion: shown at its spot at once
		# review round P tech P1 1: collect what is done, never block on a load in flight (the code
		# body shows until poll() brings the strip in)
		gs.finish(kind, false)
		if not gs.has_kind(kind):
			gs.request(kind, true, true)
		hold_syncs += 1
		holding_sheet = false
		queue_redraw()
		return false
	return true

## Review round N UX P1 5: the guests a line talks about (by their names in vi / en).
const NAME_TOKENS := {
	"cat": ["bé mèo", "mèo con", "kitty", " cat"], "rabbit": ["bé thỏ", "thỏ con", "bunny", "rabbit"],
	"bird": ["bạn chim", "chim nhỏ", "the bird", "little bird"], "puppy": ["cún", "puppy"],
	"hamster": ["hamster"], "squirrel": ["bé sóc", "sóc con", "squirrel"],
}
static func named_kinds(line: String) -> Array:
	var l := " " + line.to_lower()
	var out: Array = []
	for k in NAME_TOKENS:
		for tok in NAME_TOKENS[k]:
			if l.contains(tok):
				out.append(k)
				break
	return out

func arrive(k: String) -> void:
	if room == null:
		return
	UiFade.mark("guest_arrive_%s" % k)
	if kind != "" and kind != k and gs != null and phase != "idle":
		gs.release(kind)   # review round N UX P1 3: a replaced guest gives its budget back
	kind = k
	holding_sheet = false
	if gs != null:
		gs.request(k)
		if not sheet_ready():
			_hold_for_sheet(0.0)   # held from this very frame (no code body before the first step)   # round F: this guest's strips load now (code-drawn until they land)
	_nap_seed = fnv1a("%s|%d" % [HomeClock.date_string(), int(visits.get(k, 0))])
	_to = spot(k)
	_from = _entry_point(_to)
	_apply_depth()
	pos = _from
	_face = 1.0
	phase = "in"
	_t = 0.0
	var st: Vector2 = STAY.get(k, Vector2(25.0, 40.0))
	_stay = rng.randf_range(st.x, st.y)
	# review r4: the rug sets the stay length (a round pink rug is the comfiest)
	if k == "cat" and nap_on == "rug":
		_stay *= rug_stay_factor()
	night_nap = k == "cat" and is_night()
	if night_nap:
		_stay *= 2.0   # a night nap lasts longer
	visits[k] = int(visits.get(k, 0)) + 1
	visible = true
	if reduced_motion:
		# review r4: reduced motion shows the guest at its spot, no walking
		pos = _to
		_t = WALK_TIME

## Round E: Kotlin's guaranteed live meeting. The guest that visited while you were away is still
## napping in the room when it opens (no walk in); it stays until [until_ms] (capped), then leaves.
var nap_shown := ""
func arrive_napping(k: String, until_ms: int, now_ms: int) -> bool:
	if room == null or phase != "idle" or nap_shown == k or not has_look(k):
		return false
	nap_shown = k
	arrive(k)
	napping_live = true
	pos = _to
	_t = 0.0
	phase = "stay"
	_stay = clampf(float(until_ms - now_ms) / 1000.0, 60.0, 300.0) if until_ms > 0 else 120.0
	var first := mark_seen(k)
	if on_arrived.is_valid():
		on_arrived.call(k, first)
	queue_redraw()
	return true

func rug_stay_factor() -> float:
	if room == null or spot_tile.x < 0:
		return 1.0
	for n in room.placement_nodes():
		if n is FurnitureNode and n.tile_rect.has_point(spot_tile) and str(n.furniture_id).begins_with(RUG_PREFIX):
			return float(RUG_STAY.get(str(n.furniture_id), 1.0))
	return 1.0

func leave() -> void:
	if phase == "idle" or phase == "out":
		return
	_from = pos
	_to = _entry_point(pos) if INSIDE else pos + Vector2(-170.0, -85.0)
	_face = -1.0
	phase = "out"
	_t = 0.0
	if reduced_motion:
		_t = WALK_TIME   # review r4: gone at once, no walk out

func _process(delta: float) -> void:
	# review round N UX P1 3: a strip dropped / deferred mid-visit loads again (over the cap)
	if phase == "stay" and gs != null and not sheet_ready() and (gs.deferred.has(kind) or not gs.pending_kind(kind)):
		gs.request(kind, false, true)
	if lean_t > 0.0:
		lean_t = maxf(0.0, lean_t - delta)
		queue_redraw()
	if gs != null and (not gs.pending.is_empty() or not gs.deferred.is_empty() or not gs._grave.is_empty()) and gs.poll() > 0:
		queue_redraw()
	step(delta)

## Round F juice: on arrival the guest squashes and settles (SETTLE_S), particles come from main.
const SETTLE_S := 0.5
var settle_t := -1.0
var settles := 0
func settle_scale() -> Vector2:
	if settle_t < 0.0 or settle_t >= SETTLE_S:
		return Vector2.ONE
	var u := settle_t / SETTLE_S
	var q := sin(u * PI * 2.5) * (1.0 - u) * 0.16
	return Vector2(1.0 + q, 1.0 - q)

func step(delta: float) -> void:
	if settle_t >= 0.0:
		settle_t += delta
		if settle_t >= SETTLE_S:
			settle_t = -1.0
	if not reduced_motion:
		_anim += delta   # review r4: reduced motion keeps the guest still
	match phase:
		"idle":
			if room == null:
				return
			_wait -= delta
			if _wait > 0.0:
				return
			var opts := (eligible() as Array).filter(func(k): return _can_come(k))
			if not has_seen("cat") and not "cat" in opts:
				opts = ["cat"]   # wave 2: the first cat visit is guaranteed (review r4: whatever the weather)
			if opts.is_empty():
				_wait = 20.0
				return
			var who := _pick(opts)
			last_kind = who
			arrive(who)
			_next += 1
		"in":
			# review round N UX P1 3: the guest waits outside (not drawn) until its strip lands, so its
			# flat code-drawn body never walks in; a budget deferral loads over the cap
			if _hold_for_sheet(delta):
				return
			_t += delta
			var u := clampf(_t / WALK_TIME, 0.0, 1.0)
			pos = _from.lerp(_to, u)
			if u >= 1.0:
				pos = _to
				phase = "stay"
				_t = 0.0
				settle_t = 0.0 if not reduced_motion else -1.0   # round F juice: squash + settle
				settles += 1
				# review round R tech 2: the landing (walk sprite -> nap / stay pose, the bar and the clue
				# start the same frame) is a real scene change, ~3 s after guest_arrive_*. Mark it here.
				UiFade.mark("guest_settle")
				var first := mark_seen(kind)
				stay_serial += 1
				stay_id = "%s-%d-%d" % [kind, int(Time.get_unix_time_from_system()), stay_serial]
				if on_seen.is_valid():
					# review round J T3: "date|stayId": Kotlin keeps presence on the live stay (across midnight)
					on_seen.call(kind, "%s|%s" % [HomeClock.date_string(), stay_id])
				if on_arrived.is_valid():
					on_arrived.call(kind, first)
		"stay":
			_t += delta
			_pet_t = maxf(0.0, _pet_t - delta)
			_pet_anim += delta
			_hop = maxf(0.0, _hop - delta)
			if kind == "rabbit" and not reduced_motion and _hop <= 0.0 and rng.randf() < delta * 0.5:
				_hop = 0.4
				_face = -_face if rng.randf() < 0.4 else _face
				var home := spot("rabbit")
				var nx := clampf(pos.x + _face * 12.0, home.x - 36.0, home.x + 36.0)
				pos = Vector2(nx, home.y - (nx - home.x) * 0.5)
			if _t >= _stay or (not allowed(kind) and not (INSIDE and weather_ok(kind))):
				leave()
		"out":
			_t += delta
			var u := clampf(_t / WALK_TIME, 0.0, 1.0)
			pos = _from.lerp(_to, u)
			if u >= 1.0:
				phase = "idle"
				var gone := kind
				if gs != null and kind != "":
					gs.release(kind)   # round F: back out of the shared texture budget
				kind = ""
				napping_live = false
				visible = false
				var gap: Vector2 = EAGER_GAP if eager else GAP
				_wait = rng.randf_range(gap.x, gap.y) * rabbit_boost()
				# review round M UX 3: the goodbye ("Khách nhỏ về rồi") only once the guest has really gone
				if on_left.is_valid() and gone != "":
					on_left.call(gone)
	queue_redraw()

func walking() -> bool:
	return phase == "in" or phase == "out"

## Review r2: tap to pet. True when a viewport point is on the guest that is staying.
func hits(viewport_pos: Vector2) -> bool:
	if phase != "stay" or kind == "" or not visible:
		return false
	var at: Vector2 = get_global_transform_with_canvas() * (pos + Vector2(0, -10.0 * SCALE))
	var k: float = get_global_transform_with_canvas().get_scale().x
	return at.distance_to(viewport_pos) <= 30.0 * SCALE * k + ScreenLayout.dp(8.0)

var pets := 0
var _pet_t := 0.0

## A little happy bounce when petted (and it stays a bit longer).
func pet() -> bool:
	if phase != "stay":
		return false
	pets += 1
	_pet_t = 0.35
	_pet_anim = 0.0
	if gs != null and gs.has_anim(kind, "pet"):
		var ps: Dictionary = gs.strip_for(kind, "pet", facing)
		if not ps.is_empty():
			_pet_t = GuestSheets.duration(ps["strip"])
	_stay += 6.0
	queue_redraw()
	return true

func head_point() -> Vector2:
	# round L UX P2 5: a guest napping on a seat is drawn nap_lift higher; so is its head
	return get_global_transform_with_canvas() * (pos + Vector2(0, -24.0 * SCALE * kind_scale() - nap_lift))

## Round L UX P2 5: where a marker over the guest points: the top of its visible body (never its face).
func mark_point() -> Vector2:
	var b := body_rect()
	return Vector2(head_point().x, b.position.y) if b.has_area() else head_point()

## Round K wrap-up: the guest's visible BODY on screen. The strip rect (screen_rect) is padded, the
## body is about a third of its width either side of the head, from just above the head to the feet.
func body_rect() -> Rect2:
	var r := screen_rect()
	if not r.has_area():
		return r
	var hp := head_point()
	var half := r.size.x * 0.32
	var top := maxf(r.position.y, hp.y - r.size.y * 0.15)
	return Rect2(Vector2(hp.x - half, top), Vector2(half * 2.0, r.end.y - top))

## Round G UX 6: the guest's drawn box on screen (sprite strip, else the code-drawn size).
func screen_rect() -> Rect2:
	if phase == "idle" or kind == "" or not visible:
		return Rect2()
	var r := guest_rect_at(pos)
	r.position.y -= nap_lift   # round L UX P2 5: the drawn box moves up with the nap lift
	var xf := get_global_transform_with_canvas()
	var a: Vector2 = xf * r.position
	var b: Vector2 = xf * r.end
	return Rect2(a.min(b), (b - a).abs())

## Round G UX 6: just above the real sprite (top centre of [screen_rect]).
func top_point() -> Vector2:
	var r := screen_rect()
	return Vector2(r.get_center().x, r.position.y) if r.has_area() else head_point()

# ---------------------------------------------------------------- remembered on device

## Review r2: the engine no longer writes guests.json. `seen` lives in memory, seeded from Kotlin
## (life.guests via HomeLife) and mirrored with LOCAL_SET; an old file is read once, pushed by
## HomeLife and then deleted (drop_legacy()).
func _load_seen() -> void:
	seen = {}
	if not FileAccess.file_exists(seen_path):
		return
	var d = JSON.parse_string(FileAccess.get_file_as_string(seen_path))
	if typeof(d) == TYPE_DICTIONARY:
		for k in ALBUM_KINDS:
			if d.has(k):
				seen[k] = str(d[k])

func has_legacy() -> bool:
	return FileAccess.file_exists(seen_path)

func drop_legacy() -> void:
	if FileAccess.file_exists(seen_path):
		DirAccess.remove_absolute(ProjectSettings.globalize_path(seen_path))

## Seen dates from Kotlin (host is authoritative for the album row).
func take_host(host: Dictionary) -> void:
	for k in host:
		if str(k) in ALBUM_KINDS and not seen.has(k):
			seen[k] = str(host[k])

func reload_seen() -> void:
	_load_seen()

func has_seen(k: String) -> bool:
	return seen.has(k)

## Returns true the first time this guest is ever seen on this device.
func mark_seen(k: String) -> bool:
	if seen.has(k):
		return false
	_mark_seen(k)
	return true

func _mark_seen(k: String) -> void:
	if seen.has(k):
		return
	seen[k] = HomeClock.date_string()
	save_seen()

func save_seen() -> void:
	pass   # review r2: memory only; Kotlin keeps the record (on_seen -> LOCAL_SET guests)

# ---------------------------------------------------------------- drawing

## Review round J G4: a short lean + sniff toward a floor point (room-local), [secs] long.
var lean_to := Vector2.ZERO
var lean_t := 0.0
var lean_len := 1.0
var leans := 0
func lean_toward(at: Vector2, secs := 1.2) -> void:
	lean_to = at
	lean_t = secs
	lean_len = secs
	leans += 1
	queue_redraw()

func lean_offset() -> Vector2:
	if lean_t <= 0.0 or reduced_motion:
		return Vector2.ZERO
	var u := 1.0 - lean_t / maxf(0.01, lean_len)
	var d := (lean_to - pos)
	return d.normalized() * minf(10.0, d.length() * 0.4) * sin(PI * u) + Vector2(0, -1.5 * absf(sin(u * TAU * 3.0)))

func _draw() -> void:
	if phase == "idle" or kind == "":
		return
	if holding_sheet and phase == "in":
		last_draw = "held"
		return
	if draw_off:
		return   # captures: the body alone off (the bar / markers that follow the visit stay)
	# review round J U1: the in-room play moves the guest (chase / paw / hops) without moving its stay spot
	var home := pos
	if playing and play_prop != null and is_instance_valid(play_prop):
		play_off = play_prop.offset()
		pos = home + play_off
	elif lean_t > 0.0:
		pos = home + lean_offset()
	_draw_at()
	pos = home

func _draw_at() -> void:
	draw_set_transform(pos + Vector2(0, 2), 0.0, Vector2(1.0, 0.32))
	draw_circle(Vector2.ZERO, 14.0 * SCALE, Color(0, 0, 0, 0.16))
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	if _draw_sheet():
		last_draw = "sheet"
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
		return
	last_draw = "code"
	if kind == "cat":
		_draw_cat()
	elif kind == "rabbit":
		_draw_rabbit()
	else:
		_draw_generic()   # review round L: every species has a code body until its strip lands
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

## Round E: a frame from the guest's strip. Walking faces the way it moves (grid direction ->
## AsaFacing, W / N mirrored), staying faces the camera (S, or W after a hop to the left). The walk
## plays whole loops over WALK_TIME, the pet strip is a one-shot. False when no strip is loaded.
func _draw_sheet() -> bool:
	if gs == null or not gs.has_kind(kind):
		return false
	var a := sheet_anim()
	if not gs.has_anim(kind, a):
		a = "idle" if gs.has_anim(kind, "idle") else ("walk" if gs.has_anim(kind, "walk") else "")
	if a == "":
		return false
	facing = guest_facing()
	var sel: Dictionary = gs.strip_for(kind, a, facing)
	if sel.is_empty():
		return false
	var st: Dictionary = sel["strip"]
	var f := 0
	if not reduced_motion:
		if a == "walk":
			f = GuestSheets.frame_at(st, _t, GuestSheets.walk_fps(int(st["frames"]), float(st["fps"]), WALK_TIME))
		elif a == "pet":
			f = GuestSheets.frame_at(st, _pet_anim)
		else:
			f = GuestSheets.frame_at(st, _anim)
	gs.draw(self, st, f, pos + Vector2(0, -nap_lift), bool(sel["flip"]), kind_scale(), Color.WHITE, settle_scale())
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	return true

## Round E: facing letter. Walking: the dominant grid axis of the move; staying: toward the camera.
func guest_facing() -> String:
	if walking():
		return AsaFacing.from_vector(Iso.local_to_grid(_to) - Iso.local_to_grid(_from), "S")
	return "S" if _face >= 0.0 else "W"

## Review round M UX 8: the guest bird is drawn at the garden bird's scale (a small bird beside
## Asa, not puppy-sized); its box, head and marker follow.
const KIND_SCALE := {"bird": 0.68}
func kind_scale() -> float:
	return float(KIND_SCALE.get(kind, 1.0))

## Round E: the guest's drawn box (room-local) for "never behind furniture" checks.
func guest_rect_at(at: Vector2) -> Rect2:
	if gs != null and gs.has_kind(kind if kind != "" else "cat"):
		var k := kind if kind != "" else "cat"
		var sel: Dictionary = gs.strip_for(k, "idle" if gs.has_anim(k, "idle") else "walk", "S")
		if not sel.is_empty():
			return gs.local_rect(sel["strip"], at, kind_scale())
	return Rect2(at + Vector2(-20, -30) * SCALE * kind_scale(), Vector2(40, 32) * SCALE * kind_scale())

func _oval(c: Vector2, r: Vector2, col: Color, rot := 0.0) -> void:
	var pts := PackedVector2Array()
	for i in 20:
		var a := TAU * float(i) / 20.0
		pts.append(c + Vector2(cos(a) * r.x, sin(a) * r.y).rotated(rot))
	draw_colored_polygon(pts, col)

func _draw_cat() -> void:
	var step_b := sin(_anim * 10.0) * 1.5 if walking() else 0.0
	var at := pos + Vector2(0, -nap_lift)
	draw_set_transform(at, 0.0, Vector2(_face, 1.0) * SCALE)
	if phase == "stay":
		# curled up napping: body loaf, tail wrapped, slow breathing, ear twitch now and then
		var br := 1.0 + sin(_anim * 1.6) * 0.03
		var tail := sin(_anim * 0.9) * 0.25
		draw_set_transform(at, 0.0, Vector2(_face * br, br) * SCALE)
		_oval(Vector2(0, -8), Vector2(14, 8), CAT_FUR)
		_oval(Vector2(-3, -10), Vector2(3, 6), CAT_STRIPE, 0.2)
		_oval(Vector2(4, -10), Vector2(3, 6), CAT_STRIPE, 0.2)
		_oval(Vector2(-2, -2), Vector2(13, 3), CAT_FUR.darkened(0.08), tail)
		_oval(Vector2(11, -10), Vector2(7, 6), CAT_FUR)
		var tw := -2.0 if fmod(_anim, 6.0) < 0.25 else 0.0
		draw_colored_polygon(PackedVector2Array([Vector2(7, -14), Vector2(8, -20 + tw), Vector2(11, -15)]), CAT_FUR)
		draw_colored_polygon(PackedVector2Array([Vector2(12, -15), Vector2(15, -20), Vector2(16, -13)]), CAT_FUR)
		draw_line(Vector2(10, -10), Vector2(12, -9.4), INK, 1.0)
		draw_line(Vector2(14, -10), Vector2(16, -9.4), INK, 1.0)
		draw_circle(Vector2(14, -7.5), 0.9, PINK)
		if night_nap:
			# review r3: a sleepy "z z" drifting up at night (code-drawn)
			var f := ThemeDB.fallback_font
			for i in 2:
				var u := fmod(_anim * 0.4 + float(i) * 0.5, 1.0)
				draw_string(f, Vector2(16 + u * 8.0, -22 - u * 14.0), "z", HORIZONTAL_ALIGNMENT_LEFT, -1, 8 + i * 2, Color(0.45, 0.4, 0.7, 1.0 - u))
		return
	# walking: body, head, legs, raised tail
	_oval(Vector2(0, -12), Vector2(12, 6.5), CAT_FUR)
	for lx in [-8.0, -4.0, 5.0, 9.0]:
		var o: float = step_b if int(lx) % 2 == 0 else -step_b
		draw_line(Vector2(lx, -8), Vector2(lx + o, 0), CAT_FUR.darkened(0.1), 2.6)
	draw_line(Vector2(-11, -13), Vector2(-16, -24), CAT_FUR.darkened(0.05), 3.0)
	_oval(Vector2(-3, -13), Vector2(2.5, 5), CAT_STRIPE, 0.2)
	_oval(Vector2(13, -17), Vector2(6.5, 5.5), CAT_FUR)
	draw_colored_polygon(PackedVector2Array([Vector2(9, -21), Vector2(10, -27), Vector2(13, -22)]), CAT_FUR)
	draw_colored_polygon(PackedVector2Array([Vector2(14, -22), Vector2(17, -27), Vector2(18, -20)]), CAT_FUR)
	draw_circle(Vector2(16, -17), 1.1, INK)
	draw_circle(Vector2(19, -15), 0.9, PINK)

func _draw_rabbit() -> void:
	var p := pos
	if _hop > 0.0:
		p.y -= sin(_hop / 0.4 * PI) * 7.0
	elif walking():
		p.y -= absf(sin(_anim * 7.0)) * 6.0
	draw_set_transform(p, 0.0, Vector2(_face, 1.0) * SCALE)
	_oval(Vector2(0, -8), Vector2(10, 7.5), RABBIT_FUR)
	draw_circle(Vector2(-10, -8), 3.2, Color.WHITE)
	var nib := sin(_anim * 14.0) * 0.6 if phase == "stay" and _hop <= 0.0 else 0.0
	var hy := -2.0 if phase == "stay" and _hop <= 0.0 else 0.0
	_oval(Vector2(8, -14 - hy), Vector2(6, 5.2), RABBIT_FUR)
	_oval(Vector2(5, -24 - hy), Vector2(2.2, 7), RABBIT_FUR, -0.25)
	_oval(Vector2(9, -24 - hy), Vector2(2.2, 7), RABBIT_FUR, 0.2)
	_oval(Vector2(5, -24 - hy), Vector2(1.0, 5), PINK, -0.25)
	_oval(Vector2(9, -24 - hy), Vector2(1.0, 5), PINK, 0.2)
	draw_circle(Vector2(11, -15 - hy), 1.1, INK)
	draw_circle(Vector2(13.6, -13 - hy + nib), 0.9, PINK)

## Review round L UX P1-1: a soft code-drawn body for species without one (puppy, bird, hamster,
## squirrel) so a guest is never invisible while its strip loads (or the cap defers it).
const GENERIC_FUR := {"puppy": Color(0.86, 0.68, 0.48), "bird": Color(0.55, 0.75, 0.95), "hamster": Color(0.95, 0.8, 0.6), "squirrel": Color(0.74, 0.48, 0.3)}
func _draw_generic() -> void:
	var p := pos
	if walking():
		p.y -= absf(sin(_anim * 7.0)) * 4.0
	var fur: Color = GENERIC_FUR.get(kind, Color(0.8, 0.7, 0.6))
	draw_set_transform(p, 0.0, Vector2(_face, 1.0) * SCALE * kind_scale())
	var small := kind == "bird" or kind == "hamster"
	var b := 0.7 if small else 1.0
	_oval(Vector2(0, -8 * b), Vector2(11, 8) * b, fur.darkened(0.25))
	_oval(Vector2(0, -8 * b), Vector2(10, 7) * b, fur)
	_oval(Vector2(8, -15 * b), Vector2(6.5, 6) * b, fur)
	if kind == "bird":
		draw_colored_polygon(PackedVector2Array([Vector2(13, -11) * b, Vector2(17, -10) * b, Vector2(13, -9) * b]), Color(0.98, 0.72, 0.3))
	elif kind == "squirrel":
		_oval(Vector2(-11, -16), Vector2(5, 10), fur.lightened(0.1), -0.4)
	elif kind == "puppy":
		_oval(Vector2(4, -20), Vector2(2.6, 4.5), fur.darkened(0.3), -0.3)
	draw_circle(Vector2(10, -16) * b, 1.1, INK)

## Review round L UX P1-1: what was drawn last ("sheet" / "code" / "" = nothing) and whether the
## guest can be seen at all (tests: never invisible while its play gauge shows).
var last_draw := ""
func sprite_visible() -> bool:
	if kind == "" or phase == "idle" or (holding_sheet and phase == "in") or not is_visible_in_tree():
		return false
	var n: Node = self
	while n is CanvasItem:
		if (n as CanvasItem).modulate.a < 0.05 or (n as CanvasItem).self_modulate.a < 0.05:
			return false
		n = n.get_parent()
	if last_draw == "sheet":
		var sel: Dictionary = gs.strip_for(kind, sheet_anim(), guest_facing()) if gs != null else {}
		if sel.is_empty():
			sel = gs.strip_for(kind, "idle", "S") if gs != null else {}
		return not sel.is_empty() and sel["strip"].get("tex") != null
	return last_draw == "code"

## Review round J T5: drain this node's in-flight threaded strip loads on leaving the tree.
func _exit_tree() -> void:
	if gs != null:
		drained_on_exit += gs.drain()
