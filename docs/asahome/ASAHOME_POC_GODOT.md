# AsaHome Wave 0 — baseline and Godot embedding PoC

Author: Agent 01. Base: `main` @ `6fec447`. Box: Linux x86_64, 8 cores, 16 GB, JDK 21.0.13, Android SDK build-tools 37.0.0. No emulator: `/dev/kvm` exists but the build user has no access and no sudo, so nothing below ran on an Android device.

## 1. Baseline (`scripts/verify.sh` on unmodified 6fec447)

Command (run in worktree `/workspace/asahome-01`, before any AsaHome change was applied to tracked files):

```
JAVA_HOME=/workspace/jdk/jdk-21.0.13+9 ANDROID_HOME=/workspace/android-sdk scripts/verify.sh
```

| Step | Result |
|---|---|
| `./gradlew --no-daemon build :server:test :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:checkApkContents :androidApp:checkApkContentsRelease` | **BUILD SUCCESSFUL in 30m 50s** → `BUILD + LINT + ASSEMBLE DEBUG: PASS` |
| Host tests UTC / Asia/Saigon / America/Los_Angeles | see §1.1 (filled when the run ends) |

Baseline APK sizes (6fec447, from that build):

| APK | bytes |
|---|---|
| debug arm64-v8a | 70,526,275 |
| debug x86_64 | 77,055,460 |
| debug universal | 112,854,908 |
| release arm64-v8a (unsigned) | 64,918,197 |
| release x86_64 (unsigned) | 71,447,382 |
| release universal (unsigned) | 107,246,830 |

### 1.1 Host test results

- `TZ UTC: shared=497, androidApp=436, failures=0, errors=0, skipped=0` (verify.sh parser output)
- Asia/Saigon: running
- America/Los_Angeles: pending

No baseline failures so far.

## 2. What the PoC contains

| Piece | Path |
|---|---|
| Godot 4.7.2 project (GL Compatibility renderer, portrait 720×1280), bridge protocol + client in GDScript, PoC scene drawing an 8×8 isometric floor with FPS + message log | `asahome/engine/` |
| Headless GDScript bridge test | `asahome/engine/tests/test_bridge.gd` |
| Export script (only needs the official Linux editor binary, no Android templates) | `scripts/asahome-export-engine.sh` |
| Exported engine pack (8,136 bytes, sha256 `8e494826…cad46`) | `asahome-godot/src/main/assets/asahome/asahome.pck` |
| Android library module, gated by `-Pasahome.godot=true`: `AsaHomeEngineActivity` (extends `GodotActivity`, process `:asahome`), `AsaHomeBridgePlugin` (Godot singleton `AsaHomeBridge`, method `sendToHost`, signal `host_message`), `AsaHomeHostService` (main process, `Messenger`), `BridgeEnvelope` codec, `PocHostHandler` | `asahome-godot/` |
| App glue (gated source dir): installs the handler (reads the coin balance read-only), provides the launcher | `androidApp/src/asahomeGodot/`, no-op twin in `androidApp/src/asahomeOff/` |
| Entry point (Wave 3): the Settings PoC button was removed; Home header button "AsaHome" → AsaHome hub → "Vào phòng" (shown only when the launcher is non-null) | `HomeScreen.kt`, `AsaHomeHost.kt`, `AppContainer.asaHomeLauncher` |
| Main-process guard: `AsaLifeApplication.onCreate` returns early in `:asahome` / `:phoenix` | `AsaLifeApplication.kt` |

Downloads used (official sources, free):
- `org.godotengine:godot:4.7.2.stable` from Maven Central (Gradle resolves it; AAR 103,251,267 bytes, sha256 `8791eecf…8e8629` matches the published `.sha256`). Not committed.
- `Godot_v4.7.2-stable_linux.x86_64.zip` from github.com/godotengine/godot releases (editor, used headless for import/test/export). Not committed; path passed via `GODOT=`.

## 3. Verified on the box (with commands)

| Check | Command | Result |
|---|---|---|
| GDScript bridge (encode/decode, ping→pong correlation, payload echo, rejects v2 and malformed JSON) | `godot --headless --path asahome/engine --script res://tests/test_bridge.gd` | **8/8 PASS**, `BRIDGE_TEST failures=0` |
| PoC scene boots and emits a v1 `engine.ready` | `godot --headless --path asahome/engine --quit-after 90` | prints `ASAHOME_BRIDGE_OUT {"id":"e-1",...,"type":"engine.ready","v":1}` |
| Exported PCK is self-contained | `godot --headless --main-pack asahome-godot/src/main/assets/asahome/asahome.pck --quit-after 60` (empty cwd) | same `engine.ready` output |
| Kotlin codec + host handler (round-trip, decodes the exact JSON Godot printed, rejects v2/garbage/oversize, full ready→hello+ping→pong→ack flow, nonce mismatch) | `./gradlew -Pasahome.godot=true :asahome-godot:testDebugUnitTest` | **5/5 PASS** |
| Module lint (abortOnError) | `./gradlew -Pasahome.godot=true :asahome-godot:lintDebug` | PASS |
| **Builds with the existing Gradle/AGP 9.3.1/Kotlin 2.4.21 config** | `./gradlew --no-daemon -Pasahome.godot=true :asahome-godot:testDebugUnitTest :asahome-godot:lintDebug :androidApp:assembleDebug` | `:androidApp:assembleDebug` OK. One integration fix was needed: Godot's AAR declares `androidx.fragment` as runtime-only, so the module adds `androidx.fragment:fragment:1.8.6` at compile scope. |
| Packaged APK content | `unzip -l`, `aapt2 dump xmltree`, `scripts/check-apk-contents.py --require-core` | `lib/arm64-v8a/libgodot_android.so` (71,114,944 B) + `libc++_shared.so` (1,374,336 B), `assets/asahome/asahome.pck`; manifest has `AsaHomeEngineActivity` with `process=":asahome"`, `AsaHomeHostService` (main process), Godot's `ProcessPhoenix` (`:phoenix`) and `${applicationId}.fileprovider` (no clash: the app had no FileProvider). APK content check PASS. No native-lib name conflicts with ONNX Runtime/Live2D/SQLite. |
| Default build unaffected (flag off) | see §6 | see §6 |

## 4. NOT verified (needs a device)

- Godot actually initialising and rendering inside AsaLife on Android (GL Compatibility on the POCO F5's Adreno GPU / HyperOS).
- `--main-pack res://asahome/asahome.pck` resolving from APK assets on Android (works on desktop with a file path; Godot's own Android code loads `res://assets.sparsepck` the same way, but not tested here).
- Kotlin ↔ GDScript round trip through the real plugin + `Messenger` across processes (each half is tested separately; the joint path is not).
- Navigation AsaLife → AsaHome → back; background/foreground; process kill of `:asahome` leaving AsaLife intact; FPS; memory.

## 5. Manual test on the POCO F5 (HyperOS)

Drive (tatuan, AsaLife APK folder): `asalife-asahome-godot-poc-05f731c-arm64-debug.zip`, file id `1Mk6w5FzEJ4BXPbCsIJ50vK6b1z0k5ICl` (zip sha256 `406c46f2…4b5258`), containing the APK (143,511,168 B, sha256 `f9592340b3925128fc0753a08d1d59eb18b58bfe0329321ba20028454e2a4652`), debug-signed with the same debug keystore as earlier test builds, so it installs over them and keeps data. Build it yourself with:

```
./gradlew --no-daemon -Pasahome.godot=true :androidApp:assembleDebug
# androidApp/build/outputs/apk/debug/androidApp-arm64-v8a-debug.apk
```

Steps (pass criteria in bold):
1. Install, open AsaLife, note the coin balance on Home.
2. Settings → scroll to "Giới thiệu/About" → tap **"Mở AsaHome (bản thử engine)"**. **A pink screen with an isometric checkered floor appears within ~3 s; top-left shows `FPS nn` and log lines.**
3. **Log shows `engine.ready sent (bridge=true)`, then `host -> host.hello {"authoritative":"kotlin","coins":<your balance>,"protocol":1}`, `host -> host.ping {...}`, `host -> host.ack {"ok":true,"rttMs":n}`.** (`bridge=false` means the plugin was not found; no `host.hello` means the cross-process link failed.)
4. Press Home, wait 30 s, reopen AsaLife from recents. **No crash; AsaHome screen resumes (or AsaLife if HyperOS killed the engine process).**
5. Press Back. **Returns to AsaLife Settings; a toast "AsaHome PoC: Kotlin ↔ Godot OK (n ms)" may already have appeared at step 3. AsaLife still works (open Today, Small tasks); coin balance unchanged.**
6. Repeat steps 2 and 5 three times. **Each entry starts cleanly (the engine process is killed on exit).**
7. Optional with adb: `adb logcat -s AsaHomePoC godot GodotActivity` and `adb shell ps -A | grep asalife` (expect `io.github.tavantuan24.asalife:asahome` only while AsaHome is open).
8. Report FPS shown, time to first frame, and anything odd.

## 6. Default build with the gated wiring (flag off)

Source = commit `05f731c` (wiring committed; built from the identical working tree). Clean APK output dir first (AGP incremental packaging otherwise leaves the deleted Godot entries' space in the file).

```
rm -rf androidApp/build/outputs/apk androidApp/build/intermediates/apk
./gradlew --no-daemon :androidApp:assembleDebug :androidApp:checkApkContents :androidApp:lintDebug
```

Result: **BUILD SUCCESSFUL in 53s**; APK content check PASS; `lintDebug` PASS (abortOnError = true; 56 warnings, 0 errors in `lint-results-debug.xml`).

| APK (debug) | baseline 6fec447 | flag off @ 05f731c | delta |
|---|---|---|---|
| arm64-v8a | 70,526,275 | 70,526,323 | +48 B |
| x86_64 | 77,055,460 | 77,055,508 | +48 B |
| universal | 112,854,908 | 112,854,956 | +48 B |

`unzip -l` shows no `libgodot_android.so`, no `libc++_shared.so`, no `assets/asahome/` in the flag-off APK. The +48 B is the Settings string/code for the (hidden) PoC entry. Not re-run with the flag off: the full `verify.sh` host-test suite (an interrupted run reached `androidApp:testDebugUnitTest` but was stopped to free CPU; no failures had been reported before it was stopped).

## 7. APK size delta (debug, flag on vs baseline)

| APK | baseline | with Godot PoC | delta |
|---|---|---|---|
| arm64-v8a | 70,526,275 | 143,511,168 | **+72,984,893 B (≈ +69.6 MiB)** |
| x86_64 | 77,055,460 | 152,956,699 | +75,901,239 B |
| universal | 112,854,908 | 261,255,502 | +148,400,594 B |

The delta is almost entirely `libgodot_android.so` (template_release, already stripped) stored uncompressed (AsaLife uses `useLegacyPackaging = false`). Compressed it is ≈ 24.0 MB (gzip) / 14.9 MB (xz) for arm64, so a Play download would grow ≈ 24 MB, but on-device install size grows ≈ 73 MB. A custom Godot build with 3D/unused modules disabled would shrink it, but that needs the Godot source build toolchain (SCons + NDK) and is extra work not done here.
