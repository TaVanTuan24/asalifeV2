#!/usr/bin/env python3
"""Writes catalog.json (the hand-authored item list). Kept as code so the list is easy to diff/review."""
import json
from pathlib import Path

K = "kenney"
P = "procedural"
items = []
def add(id, nameVi, model, category, price, variant="pink", src=K, layer="FLOOR", interaction=None, sym=4,
        hasSurface=False, walkable=False, tier=0, tags=(), footprint=None, mountZ=None, overrides=None, floorAlign=False):
    items.append(dict(id=id, nameVi=nameVi, source=src, model=model, variant=variant, category=category,
                      price=price, layer=layer, interaction=interaction, symmetry=sym, hasSurface=hasSurface,
                      walkable=walkable, minHouseTier=tier, tags=list(tags), footprint=footprint,
                      mountZ=mountZ, overrides=overrides or {}, floorAlign=floorAlign))

# BED (SLEEP)
add("bed_single_pink", "Giường đơn hồng", "bedSingle", "BED", 300, "pink", interaction="SLEEP")
add("bed_single_mint", "Giường đơn bạc hà", "bedSingle", "BED", 300, "mint", interaction="SLEEP")
add("bed_double_lavender", "Giường đôi oải hương", "bedDouble", "BED", 650, "lavender", interaction="SLEEP", tier=1)
add("bed_bunk_sky", "Giường tầng xanh trời", "bedBunk", "BED", 800, "sky", interaction="SLEEP", tier=2)
# SEATING (SIT)
add("sofa_pink", "Sofa hồng", "loungeSofa", "SEATING", 350, "pink", interaction="SIT")
add("sofa_mint", "Sofa bạc hà", "loungeSofa", "SEATING", 350, "mint", interaction="SIT")
add("sofa_long_lavender", "Sofa dài oải hương", "loungeSofaLong", "SEATING", 520, "lavender", interaction="SIT", tier=1)
add("sofa_corner_peach", "Sofa góc đào", "loungeSofaCorner", "SEATING", 600, "peach", interaction="SIT", tier=2)
add("armchair_peach", "Ghế bành đào", "loungeChair", "SEATING", 220, "peach", interaction="SIT")
add("armchair_relax_sky", "Ghế thư giãn xanh trời", "loungeChairRelax", "SEATING", 260, "sky", interaction="SIT", tier=1)
add("chair_desk_lavender", "Ghế bàn học oải hương", "chairDesk", "SEATING", 120, "lavender", interaction="SIT")
add("chair_cushion_pink", "Ghế đệm hồng", "chairCushion", "SEATING", 100, "pink", interaction="SIT")
add("stool_bar_mint", "Ghế quầy bạc hà", "stoolBar", "SEATING", 90, "mint", interaction="SIT", sym=1, tags=["kitchen"])
add("bench_cushion_butter", "Băng ghế đệm vàng bơ", "benchCushion", "SEATING", 180, "butter", interaction="SIT")
# TABLE
add("desk_wood", "Bàn học gỗ", "desk", "TABLE", 200, "cream", hasSurface=True)
add("table_round_wood", "Bàn tròn gỗ", "tableRound", "TABLE", 160, "cream", hasSurface=True, sym=1)
add("table_cloth_pink", "Bàn khăn hồng", "tableCloth", "TABLE", 210, "pink", hasSurface=True, sym=2)
add("table_coffee_wood", "Bàn trà gỗ", "tableCoffee", "TABLE", 150, "cream", hasSurface=True, sym=2)
add("table_coffee_glass", "Bàn trà kính", "tableCoffeeGlassSquare", "TABLE", 240, "cream", hasSurface=True, sym=1, tier=1)
add("side_table_drawers", "Tủ đầu giường", "sideTableDrawers", "TABLE", 130, "cream", hasSurface=True)
# STORAGE (READ on bookshelves)
add("bookshelf_open", "Kệ sách", "bookcaseOpen", "STORAGE", 240, "pink", interaction="READ")
add("bookshelf_wide", "Kệ sách rộng", "bookcaseClosedWide", "STORAGE", 380, "mint", interaction="READ", tier=1)
add("bookshelf_low", "Kệ sách thấp", "bookcaseOpenLow", "STORAGE", 170, "lavender", interaction="READ", hasSurface=True)
add("cabinet_tv", "Kệ TV", "cabinetTelevision", "STORAGE", 260, "cream", hasSurface=True)
# KITCHEN (category per schema enum; tagged)
add("kitchen_fridge", "Tủ lạnh", "kitchenFridge", "ELECTRONICS", 450, "mint", tags=["kitchen"], tier=1)
add("kitchen_stove", "Bếp nấu", "kitchenStove", "ELECTRONICS", 380, "cream", tags=["kitchen"], tier=1)
add("kitchen_cabinet", "Tủ bếp", "kitchenCabinetDrawer", "STORAGE", 220, "cream", hasSurface=True, tags=["kitchen"])
add("kitchen_sink", "Bồn rửa", "kitchenSink", "STORAGE", 300, "cream", tags=["kitchen"], tier=1)
add("coffee_machine", "Máy pha cà phê", "kitchenCoffeeMachine", "ELECTRONICS", 140, "cream", layer="SURFACE", tags=["kitchen"])
# LIGHT
add("lamp_round_floor", "Đèn cây tròn", "lampRoundFloor", "LIGHT", 140, "butter", sym=1)
add("lamp_square_floor", "Đèn cây vuông", "lampSquareFloor", "LIGHT", 150, "butter", sym=1)
add("lamp_round_table", "Đèn bàn", "lampRoundTable", "LIGHT", 80, "butter", layer="SURFACE", sym=1)
add("lamp_wall", "Đèn tường", "lampWall", "WALL", 110, "butter", layer="WALL", sym=4, mountZ=0.62)
# PLANT
add("plant_potted", "Chậu cây lớn", "pottedPlant", "PLANT", 120, "cream", sym=1)
add("plant_small_a", "Chậu cây nhỏ", "plantSmall1", "PLANT", 50, "cream", layer="SURFACE", sym=1)
add("plant_small_b", "Chậu sen đá", "plantSmall2", "PLANT", 50, "cream", layer="SURFACE", sym=1)
# RUG (walkable)
add("rug_round_pink", "Thảm tròn hồng", "rugRound", "RUG", 120, "pink", walkable=True, sym=1)
add("rug_rect_mint", "Thảm chữ nhật bạc hà", "rugRectangle", "RUG", 160, "mint", walkable=True, sym=2)
add("rug_rounded_lavender", "Thảm bo góc oải hương", "rugRounded", "RUG", 160, "lavender", walkable=True, sym=2)
add("rug_doormat", "Thảm chùi chân", "rugDoormat", "RUG", 40, "peach", walkable=True, sym=2)
# DECOR / ELECTRONICS
add("teddy_bear", "Gấu bông", "teddy", "DECOR", 90, "pink", src=P, sym=4, floorAlign=True)
add("books_stack", "Chồng sách", "books", "DECOR", 40, "pink", layer="SURFACE")
add("radio_retro", "Radio cổ", "radio", "ELECTRONICS", 110, "mint", layer="SURFACE")
add("tv_modern", "TV", "televisionModern", "ELECTRONICS", 420, "cream", layer="SURFACE", tier=1)
add("laptop", "Laptop", "laptop", "ELECTRONICS", 300, "cream", layer="SURFACE")
# WALL items / windows / doors (procedural, own work)
add("window_curtain_pink", "Cửa sổ rèm hồng", "window_curtain", "WALL", 200, "pink", src=P, layer="WALL", footprint=[1, 2])
add("window_small_mint", "Cửa sổ nhỏ bạc hà", "window_small", "WALL", 140, "mint", src=P, layer="WALL", footprint=[1, 1])
add("door_pastel_wood", "Cửa gỗ pastel", "door", "FIXTURE", 0, "cream", src=P, layer="WALL", footprint=[1, 1], tags=["door", "fixture"])
add("painting_sakura", "Tranh hoa anh đào", "painting_sakura", "WALL", 150, "pink", src=P, layer="WALL", footprint=[1, 1])
add("clock_round", "Đồng hồ tròn", "clock_round", "WALL", 120, "pink", src=P, layer="WALL", footprint=[1, 1])
add("mirror_wall", "Gương treo tường", "bathroomMirror", "WALL", 130, "cream", layer="WALL", mountZ=0.55)

Path(__file__).with_name("catalog.json").write_text(json.dumps({"tileUnits": 0.6, "items": items}, ensure_ascii=False, indent=1))
print(len(items), "items")
