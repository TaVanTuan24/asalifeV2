# Live2D on Home

Home can draw an official Cubism model (idle, blink, breath) with Cubism SDK for Java 5-r.5. The sprite from Sprint 5 stays the fallback. Chat is a text sheet on Home. The floating bubble stays a sprite.

The character is a `TextureView` with its own EGL thread (`Live2DTextureView`), not a `SurfaceView`. A full-size `SurfaceView` using `setZOrderMediaOverlay(true)` is a separate window layer and covers the Compose menu, scrim, chat button, and translucent tab bar. The texture stays in the view tree, so those controls paint above it. The stage is padded by the Home bottom inset so the model sits above the tab bar; the room still draws edge to edge. Frames are capped at 30 fps and the loop waits while motion is off. Leaving Home deletes GL textures on that thread before the view is detached. A GL failure, including `OutOfMemoryError` while decoding textures, is remembered for the session and Home stays on the sprite. If the Asa model fails at runtime after it was selected (GL error, Core failure, or a load error), Home draws the sprite. It does not switch to Hiyori. Hiyori is chosen only when `Asa.model3.json` is missing or `asalife.live2d.preferAsa` is false. `assets/live2d/asa/README.md` is excluded from the APK.

Cubism Core is `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar`. The native library inside it is `libLive2DCubismCoreJNI.so` (`arm64-v8a`, `x86`, `x86_64`). The app packages `arm64-v8a` and `x86_64` only. `armeabi-v7a` is not added, and 32-bit x86 is not packaged. A 32-bit device cannot install this APK. There is no sprite fallback on that device, because the package is not installed. The sprite fallback applies only after install, on arm64-v8a or x86_64, when Core or GL fails or Settings selects the sprite. Both packaged builds are ELF-aligned to 16 KB. `packaging.jniLibs.useLegacyPackaging` is false so the APK stores them uncompressed on a 16 KB zip boundary.

There is no CMake, JNI source, or NDK project. Core's `.so` comes from the AAR.

## If Core is missing

`settings.gradle.kts` and `:androidApp:verifyLive2DCore` stop the build. Put the AAR you downloaded from Live2D, after accepting the license, at the path above. Do not fetch Core from anywhere else. Licenses: `third_party/live2d/LICENSE.md`, `third_party/live2d/NOTICE.md`, `docs/THIRD_PARTY_NOTICES.md`.

This repository is private. Before it becomes public, remove the AAR from git history.

`gradle.properties`:

- `asalife.live2d=true` draws Live2D when Core loads. `false` keeps the sprite.
- `asalife.live2d.preferAsa=true` (the default) uses `assets/live2d/asa/Asa.model3.json`. Home uses Hiyori when that file is missing or the flag is false.

Settings → Nhân vật Live2D stores `SPRITE` or `LIVE2D` on `app_settings.characterRenderMode` (added in Room schema 8, still present in schema 9). Turning it off returns to the sprite immediately and keeps that choice. Gate 1 outfit checks stay on the sprite. If Core fails to load, Home still draws the sprite.

## Asa model

The natural-v5 Cubism runtime export is in `androidApp/src/main/assets/live2d/asa/`. With `asalife.live2d.preferAsa=true` (the default), Home loads `Asa.model3.json`. Hiyori stays in the APK as the fallback when that json is removed or the flag is false. A runtime failure of the Asa model falls back to the sprite, not to Hiyori. The Asa notice is `androidApp/src/main/assets/live2d/asa/LICENSE_NOTICE.md`. Hiyori's notice is `androidApp/src/main/assets/live2d/hiyori/LICENSE_NOTICE.md`.

The entry file is `Asa.model3.json` (capital A), matching `Live2DModelRegistry.ASA_MODEL_JSON`. The Editor export is `asa.model3.json`; rename that file on install and keep the relative paths inside it: `asa.moc3`, `textures/texture_0.png`, `asa.physics3.json`, `asa.cdi3.json`, `motions/`, and `expressions/`. Replace the whole export together. Natural-v5 motions belong on this moc. `AsaLive2DModel` preloads every motion group and plays `Idle` index 0 (`motions/idle_01.motion3.json`) and `TapBody` index 0. When that reaction finishes, the same loop starts Idle again. `Idle` also lists `motions/idle_02.motion3.json`. Other groups in the json (`Blink`, `Greeting`, `Wave`, `Nod`, `LookLeft`, `LookRight`, `Happy`, `Shy`) stay in the export. Home does not start them. The atlas is 2048 RGBA. Hit areas are `Body` and `Head`. The moc defaults `ParamPosture` and `ParamAsaBalance` to 1 and `ParamPalmL` to 0. The palm is already mirrored in the deformer, so the texture is not flipped again.

`assets/live2d/asa/README.md` is excluded from the APK. Do not commit `asa.cmo3`, `source/`, or QA screenshots into this assets folder.

## Re-export (artist)

1. Align layers to `00_guide_front`. Split the kit sheet into separate layers. Merge line and fill for each part.
2. Paint the hidden regions that deform will reveal.
3. Import the PSD into Cubism Editor.
4. Build ArtMeshes, deformers, and the standard parameters: `ParamAngleX`, `ParamAngleY`, `ParamAngleZ`, `ParamEyeLOpen`, `ParamEyeROpen`, `ParamMouthOpenY`, `ParamBreath`, `ParamBodyAngleX`.
5. Add physics for hair, the bow, and the skirt. Add motions in groups `Idle` and `TapBody`.
6. Export moc3 for Cubism SDK 5.x and a 2048 texture. The Editor may name the json `asa.model3.json`. Rename that entry to `Asa.model3.json` and keep the relative paths inside it.
7. Copy only the runtime export into `androidApp/src/main/assets/live2d/asa/` and leave `asalife.live2d.preferAsa` true.
8. Confirm motion groups `Idle` and `TapBody` before replacing the files. Hiyori remains the fallback if `Asa.model3.json` is absent.

## What was not run on a device

Idle, blink, breath, transparent room, menu z-order, rotation, and tab switches need an arm64 or x86_64 device or emulator. This environment did not run that pass. With Live2D on and `preferAsa` true, Home should show natural-v5 Asa: Idle index 0, then TapBody on a tap, then Idle again. Host tests use the sprite or a fake Live2D composable. Roborazzi does not capture the GL surface.

## Bubble

`FloatingAsaBubble` is unchanged. A GL surface inside the overlay window is not part of this sprint.
