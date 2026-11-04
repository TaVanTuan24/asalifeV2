# Art license

The placeholder artwork is original work created for the AsaLife project.

No downloaded anime references, third-party character art, or generated alarm audio are included in Sprint 0. A future replacement must record its own license in this file. Asset keys stay stable so art can be swapped without changing saved data.

## Character

Drawn with Compose Canvas in shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/art/AsaCharacter.kt. Outfit, base body, face, and accessory are separate drawing layers. The default outfit key is outfit.default.v1. The base key is asa.base.v1. Unknown outfit keys fall back to the default outfit. Unknown accessory keys draw no accessory.

Sprint 1 adds two original Compose layers, also drawn in AsaCharacter.kt:

| Item | Asset key | Drawing |
| --- | --- | --- |
| Váy hoa anh đào | outfit.sakura.v1 | Pink dress with simple flower trim |
| Nơ hồng | accessory.bow.v1 | Pink bow on the hair |

These placeholders are original works created for this project. No downloaded or third-party character art is included.

| Expression | Asset key |
| --- | --- |
| Idle | asa.pose.idle.v1 |
| Happy | asa.pose.happy.v1 |
| Sleepy | asa.pose.sleepy.v1 |
| Talking | asa.pose.talking.v1 |
| Celebrating | asa.pose.celebrating.v1 |

Selection lives in AsaExpression and AssetCatalog in the same package.

## Launcher icon

Original adaptive icon, a simple Asa/star motif, authored for this project:

- androidApp/src/main/res/drawable/ic_launcher_foreground.xml
- androidApp/src/main/res/drawable/ic_launcher_monochrome.xml
- androidApp/src/main/res/mipmap-anydpi-v26/ic_launcher.xml
- androidApp/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml
- androidApp/src/main/res/mipmap-anydpi-v33/ic_launcher.xml
- androidApp/src/main/res/mipmap-anydpi-v33/ic_launcher_round.xml

Tab glyphs in AppNavGraph.kt are the same kind of original vector drawing.


## Sprint 2 item placeholders

Original Compose drawings for the ten shop items and the default room. They are original works created for this project and are selected by stable asset keys so later art can replace the drawing without changing saved data.

| Item | Asset key | Drawing |
| --- | --- | --- |
| Váy hoa anh đào | outfit.sakura.v1 | Pink dress with flower trim, character layer and thumbnail |
| Váy buổi tối | outfit.evening.v1 | Indigo dress with gold trim |
| Nơ hồng | accessory.bow.v1 | Pink hair bow |
| Kẹp sao | accessory.star.v1 | Gold star hair clip |
| Bánh quy | food.cookie.v1 | Brown cookie with chips |
| Cơm nắm | food.onigiri.v1 | Rice triangle with seaweed |
| Trà ấm | food.tea.v1 | Cup with steam |
| Chậu cây nhỏ | decor.plant.v1 | Potted plant in the room |
| Đèn bàn | decor.lamp.v1 | Table lamp in the room |
| Giấy dán tường | decor.wallpaper.v1 | Lavender geometric wallpaper |
| Default room | room.default.v1 | Warm floor and wall behind Asa |

Source files: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/art/AsaCharacter.kt`, `ShopItemArtwork.kt`, and `AsaRoom.kt`.

## Sprint 2.5 asset pack v3

Runtime art is the WebP and OGG subset of `art/asalife_assets_v3/`, copied by `scripts/sync-assets.sh` into Compose resources. Master PNGs, WAVs, and previews stay outside the APK. The only master files copied into the app are the density launcher icons under `master/ui/android_res/`.

License notes for the pack, including the owner's source art and the generated beret, glasses, room patches, and placeholder beeps, are in `art/asalife_assets_v3/LICENSE_NOTES.md`. Do not edit files inside that directory from the app. The free default look is `outfit.default.v1` when no outfit is equipped. Purchasable items use the asset keys in `ShopSeeds`.
