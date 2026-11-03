# iosApp

This directory is a skeleton only. It is not an Xcode project and it is not built on this Linux host.

shared registers two Kotlin/Native targets unconditionally:

- iosArm64 (device)
- iosSimulatorArm64 (Apple silicon simulator)

iosX64 is not registered. Compose Multiplatform 1.12.2 UI and Navigation 2.10.0 do not publish Intel iOS variants, so that target cannot be linked against the libraries this app uses. That is the fixed decision's "if supported" exception.

On Linux, native cross-compilation is disabled (kotlin.native.enableKlibsCrossCompilation=false) and Apple compile, link, cinterop, test, and KSP tasks are turned off. A skipped Apple task is not an Apple build. A real iOS binary requires a Mac with Xcode.

Sprint 0's iOS database opener, createIosDatabase(), returns DatabaseOpenResult.Unsupported. It does not open SQLite and it does not crash. Platform adapters in IosPlatformAdapters return PLATFORM_UNSUPPORTED for alarms, overlay, speech, and remote chat.

Later Mac work: create an Xcode app that embeds the shared framework, replace the database stub with a bundled-SQLite opener under the app support directory, and run the UI on a simulator or device.

