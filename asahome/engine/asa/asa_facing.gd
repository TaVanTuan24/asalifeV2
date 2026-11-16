## Facing letters (ADR-014): E = +x, S = +y, W = -x, N = -y (screen SE, SW, NW, NE).
## Clockwise order N -> E -> S -> W (ADR-011).
class_name AsaFacing
extends RefCounted

const ALL := ["E", "S", "W", "N"]
const CLOCKWISE := ["N", "E", "S", "W"]
## Screen direction each facing looks at (for art naming and the placeholder).
const SCREEN := {"E": "SE", "S": "SW", "W": "NW", "N": "NE"}

static func vec(f: String) -> Vector2i:
	return Iso.facing_vector(f)

static func is_valid(f: String) -> bool:
	return f in ALL

## One clockwise quarter turn per step (N->E->S->W). Negative steps turn counter-clockwise.
static func rotate(f: String, steps: int) -> String:
	var i := CLOCKWISE.find(f)
	if i < 0:
		return f
	return CLOCKWISE[posmod(i + steps, 4)]

static func opposite(f: String) -> String:
	return rotate(f, 2)

## Facing of a movement vector in grid space. The dominant axis wins; exact ties prefer x (E/W).
## A zero vector returns `fallback`.
static func from_vector(d: Vector2, fallback := "S") -> String:
	if d.length_squared() < 1e-12:
		return fallback
	if absf(d.x) >= absf(d.y):
		return "E" if d.x > 0.0 else "W"
	return "S" if d.y > 0.0 else "N"

## Facing from tile `a` toward tile `b` (fallback when equal).
static func toward(a: Vector2i, b: Vector2i, fallback := "S") -> String:
	return from_vector(Vector2(b - a), fallback)
