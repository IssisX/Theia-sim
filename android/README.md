# THEIA Cinema · Android v0.2.0

Native touch-first planetary impact lab for the Galaxy Z Fold6. No WebView. The Android debug build has a distinct application ID (`com.issisx.theia.cinema`) so it can install alongside v0.1.0 without requiring the previous debug signing key or uninstalling anything. The arm64-v8a APK is the phone build; x86_64 is built separately for emulator use.

## Changes from v0.1.0
- The viewport always has its own layout region. Setup, View, Replay and Data panels are non-modal and occupy at most 250dp or approximately 40% of the space remaining after the compact header and controls. All principal controls remain available; cinema mode hides the deck and system bars, with an always-visible exit. Panel contents scroll independently. Opening setup does not pause the experiment; Apply explicitly stages a fresh run.
- Cinematic rendering: instanced spherical particle impostors replace hardware-limited point sprites, with consistent depth reconstruction and world-space surface shading. Impact illumination uses actual shock/temperature fields, not a timed animation. Directional lighting, two-scale HDR bloom, edge-adaptive antialiasing, and dither are visual treatments. Six original scientific views remain selectable. Native-resolution compositing with Auto/Detail/Eco render resolution; Auto responds to observed render frame rate. The camera automatically frames both staged bodies, while touch orbit and pinch remain available.
- Exact Latest replay capture: if the running engine is between recorded samples, capture the current frame before selecting the latest. Replay mode is reported by the actual bridge frame rather than inferred from the UI.

## Build

Android Studio / Gradle 8.11.1, Android SDK 35, JDK 17, Node 22+, Git and initial dependency network access. Run `gradle :app:assembleDebug` from `android`. The build retrieves the pinned upstream commit `d9aa864e747240322a86575bdace3faf64d7681d`, compiles its real 3D SPH/Barnes–Hut engine and recorder into the embedded V8 bundle, and applies explicit anchored patches to the original shader assets. Build assets are verified with `scripts/verify.mjs`. Use `THEIA_UPSTREAM` to point at an existing Git checkout and `THEIA_TSC` for an installed TypeScript compiler.

The CI job builds both ABI splits, verifies each APK signature, and uploads the ARM64 phone APK. The web application remains untouched. No network permission is required by the installed app.

## Scientific and graphics limits

The renderer is still native GLES 3.0; the physics solver still executes on a CPU worker. Vulkan is the preferred next-generation native Android graphics/compute target, but no Vulkan or GPU-SPH claim is made here. The solver is unchanged except for replay capture routing. Cinematic shading is interpretive (not calibrated radiance or scientific validation). The six scientific channels are separate from the cinematic palette. Real Fold6 visual quality, FPS, thermal behavior, touch and fold/unfold remain device acceptance requirements. The existing upstream solver is exploratory, not a validated research-grade collision prediction.

Reference: https://developer.android.com/games/develop/vulkan/overview
