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

