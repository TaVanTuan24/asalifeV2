# Third-party notices

## Live2D Cubism

AsaLife vendors the Cubism SDK for Java and a sample model. The license index,
the publication-exemption note, and the private-repo warning are in
`third_party/live2d/LICENSE.md` and `third_party/live2d/NOTICE.md`.

| Piece | Location | License |
| --- | --- | --- |
| Cubism Core `Live2DCubismCore.aar` | `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/` | [Proprietary Software License](https://www.live2d.com/eula/live2d-proprietary-software-license-agreement_en.html) |
| Cubism Java Framework 5-r.5 | `third_party/live2d/CubismJavaFramework/` | [Open Software License](https://www.live2d.com/eula/live2d-open-software-license-agreement_en.html) |
| Hiyori sample model | `androidApp/src/main/assets/live2d/hiyori/` | [Free Material License](https://www.live2d.com/eula/live2d-free-material-license-agreement_en.html) and [sample model terms](https://www.live2d.com/eula/live2d-sample-model-terms_en.html) |

Settings shows the Live2D copyright line. Original artwork in
`art/asalife_assets_v3/` is separate; see `docs/ART_LICENSE.md`.

How to install Core, switch models, and export Asa is in `docs/live2d.md`.

## Be Vietnam Pro

The design system bundles Be Vietnam Pro 400, 500, and 600. Copyright Be Vietnam Pro Project Authors. The license is the [SIL Open Font License 1.1](../third_party/fonts/be-vietnam-pro/OFL.txt).

| Copy | Location |
| --- | --- |
| Source license and provenance | `third_party/fonts/be-vietnam-pro/OFL.txt`, `third_party/fonts/be-vietnam-pro/SOURCE.md` |
| Runtime license | `shared/src/commonMain/composeResources/files/licenses/be_vietnam_pro/OFL.txt` |
| Runtime fonts | `shared/src/commonMain/composeResources/font/be_vietnam_pro_regular.ttf`, `be_vietnam_pro_medium.ttf`, `be_vietnam_pro_semibold.ttf` |

## Offline Ami voice pack

The optional on-device voice downloads official VieNeu-TTS-v3-Turbo ONNX weights
and MOSS-Audio-Tokenizer-Nano-ONNX decode artifacts. Both are Apache-2.0.
The pinned file list, checksums, and license notes live in
`androidApp/src/main/assets/ami/pack_manifest.json`. The pack itself is not
inside the APK. Settings explains the fallback to the system voice. See
`docs/ami-offline-voice.md`.

## Open-Meteo

AsaLife uses [Open-Meteo](https://open-meteo.com/) for optional alarm forecasts.
The app turns daily forecast values into a spoken summary. Forecast data are
licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
The public API endpoints are subject to the [non-commercial terms](https://open-meteo.com/en/terms).
