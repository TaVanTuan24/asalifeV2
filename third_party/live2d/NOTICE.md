# Live2D notice

This file records who accepted the Live2D terms, which SDK is vendored, and
why Cubism Core is in the tree. It is not a new acceptance.

- Accepted by: the human owner of this private repository (not the coding agent).
- Date recorded: 2026-11-05.
- Agreements the owner said they accepted:
  - Live2D Proprietary Software License Agreement
    https://www.live2d.com/eula/live2d-proprietary-software-license-agreement_en.html
  - Live2D Open Software License Agreement
    https://www.live2d.com/eula/live2d-open-software-license-agreement_en.html
- Framework: Cubism SDK for Java, tag **5-r.5** (2026-06-04), git
  `c2d420012d004b8e61d4c589bd5c34513122f0ea`, under
  `CubismJavaFramework/`.
- Core: `CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar`, placed in
  the workspace by the owner and committed from that file. The agent did not
  download it from the Live2D site. The AAR contains
  `libLive2DCubismCoreJNI.so` for `arm64-v8a`, `x86`, and `x86_64`.
  The app packages `arm64-v8a` and `x86_64` only. `armeabi-v7a` is not added.
  A 32-bit device cannot install the APK.
- Sample model: Hiyori from Cubism Java Samples tag **5-r.5**
  (`3a379181fd2be590a2afaaa382f9592091c79b8f`), Free Material License.
  See `androidApp/src/main/assets/live2d/hiyori/LICENSE_NOTICE.md`.

## Publication License

The owner's understanding, recorded with the 2026-11-05 decision, is that
AsaLife is a personal or small-enterprise project and is not an Expandable
Application, so the SDK Release License (Publication License) fee does not
apply. Live2D's own page describes that exemption:

https://www.live2d.com/en/sdk/license/

Before a commercial release, the owner must confirm that understanding with
Live2D. If the project is not exempt, the Publication License has to be signed
at least one month before release.

## Private repository

Cubism Core is committed only because this repository is private. Publishing
the repository, or otherwise redistributing the Core AAR outside the
Proprietary Software License, is not allowed. Before this repository becomes
public, delete `Live2DCubismCore.aar` from the git history (`git filter-repo`
or an equivalent rewrite) and keep Core outside the public tree.

The agent did not agree to any Live2D license.
