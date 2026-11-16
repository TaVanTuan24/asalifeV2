## UI strings for the furniture editor (vi default, en fallback via host.hello.locale).
class_name EditorStrings
extends RefCounted

const VI := {
	"edit": "Sắp xếp", "done": "Xong", "add": "+ Thêm đồ", "rotate": "Xoay", "confirm": "Đặt",
	"move_confirm": "Chuyển", "cancel": "Hủy", "remove": "Cất đi", "saving": "Đang lưu…",
	"placed": "Đã đặt", "moved": "Đã chuyển", "removed": "Đã cất vào kho",
	"hint_edit": "Nhấn giữ một món đồ để nhấc lên, hoặc chọn đồ trong kho",
	"hint_drag": "Kéo để di chuyển, rồi nhấn Đặt", "ok_here": "Đặt được ở đây",
	"remove_with_children": "Cất đi (cả %d món trên mặt)",
	"overlap": "Chỗ này đã có đồ khác", "blocked_tile": "Ô này bị chặn", "door_tile": "Không được chắn cửa",
	"needs_surface": "Cần đặt lên bàn hoặc kệ", "outside_parent": "Đồ phải nằm gọn trên mặt bàn",
	"blocks_path": "Lưu ý: Asa có thể không tới được một số đồ",
	"out_of_bounds": "Ra ngoài phòng rồi", "rotation_unsupported": "Đồ này không xoay được hướng này",
	"not_on_wall": "Đồ treo phải sát tường phía sau", "has_surface_items": "Hãy cất đồ trên mặt trước khi di chuyển",
	"quantity_exceeded": "Bạn đã đặt hết số đồ này", "not_owned": "Bạn chưa sở hữu món hoặc phòng này",
	"stale_revision": "Phòng vừa thay đổi, đang tải lại…", "unknown_furniture": "Không tìm thấy món đồ này",
	"unknown_room": "Không tìm thấy phòng", "unknown_placement": "Món đồ không còn trong phòng",
	"invalid_operation": "Không thực hiện được thao tác này", "invalid_placement": "Không đặt được ở đây",
	"collision": "Bị vướng đồ khác", "no_response": "Không có phản hồi, thử lại nhé", "rejected": "Không đặt được",
	"unchanged": "Kéo đồ tới chỗ mới hoặc xoay",
}

const EN := {
	"edit": "Arrange", "done": "Done", "add": "+ Add item", "rotate": "Rotate", "confirm": "Place",
	"move_confirm": "Move", "cancel": "Cancel", "remove": "Store", "saving": "Saving…",
	"placed": "Placed", "moved": "Moved", "removed": "Back in inventory",
	"hint_edit": "Long-press an item to pick it up, or choose one from inventory",
	"hint_drag": "Drag to move, then tap Place", "ok_here": "Fits here",
	"remove_with_children": "Store (with %d items on top)",
	"overlap": "Something is already here", "blocked_tile": "This tile is blocked", "door_tile": "Don't block the door",
	"needs_surface": "Needs a table or shelf", "outside_parent": "Must fit on the surface",
	"blocks_path": "Note: Asa may not reach some items",
	"out_of_bounds": "Outside the room", "rotation_unsupported": "Can't face this way",
	"not_on_wall": "Wall items go on a back wall", "has_surface_items": "Clear the items on top first",
	"quantity_exceeded": "All of these are placed", "not_owned": "You don't own this yet",
	"stale_revision": "Room changed, reloading…", "unknown_furniture": "Unknown item",
	"unknown_room": "Unknown room", "unknown_placement": "Item is no longer here",
	"invalid_operation": "Can't do that", "invalid_placement": "Can't place here",
	"collision": "Blocked by another item", "no_response": "No response, try again", "rejected": "Can't place",
	"unchanged": "Drag to a new spot or rotate",
}

var table: Dictionary = VI

func set_locale(locale: String) -> void:
	table = EN if locale.begins_with("en") else VI

func t(key: String) -> String:
	return str(table.get(key, VI.get(key, key)))

## Human text for {reason, detail}: detail first (more specific), then reason.
func reason_text(reason: String, detail := "") -> String:
	if detail != "" and table.has(detail):
		return t(detail)
	if table.has(reason):
		return t(reason)
	return "%s (%s)" % [t("rejected"), reason]
