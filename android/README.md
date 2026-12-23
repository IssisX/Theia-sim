# THEIA • Native Android / v0.1.0 source

A native Android observation deck and OpenGL ES 3 renderer for IssisX/Theia-sim. This is a first native implementation, **not a verified APK or a claim of scientific validation**. There is no WebView or browser UI. Original web project remains untouched.

## Build

Requirements: Android Studio with SDK 35, JDK 17, Gradle 8.11.1, Node 22+, Git, and internet access on the build machine for the initial dependency download. Android 10+; arm64-v8a (Galaxy Z Fold6) or x86_64 emulator.

1. Extract the ZIP and open `Theia-Android` in Android Studio, selecting Gradle 8.11.1 (or run `gradle :app:assembleDebug` from the project with that installed Gradle version). No Gradle wrapper binary is included. If using an existing checkout of the web app, set `THEIA_UPSTREAM` to its Git root; otherwise the prep task clones the public repo into `.upstream`.
2. Gradle invokes `scripts/prepare.mjs`. It reads the exact commit `d9aa864e747240322a86575bdace3faf64d7681d`, compiles the original TypeScript SPH model and recorder, and extracts nine original GLSL shaders. It runs `scripts/verify.mjs` against the resulting real simulation before packaging. The ZIP contains the Android implementation and the build-time source retrieval script, not a copy of the upstream TS files. The build fails rather than substituting a different source if retrieval fails. Set `THEIA_TSC` to an installed `tsc` binary if desired; otherwise npx obtains TypeScript 5.8.3.
3. Install `app/build/outputs/apk/debug/app-debug.apk` only once the build and verification succeed. The installed app works offline and requests no network permissions.

## Architecture and decisions

* **Rendering:** purpose-built native GLES 3 shader pipeline rather than a general-purpose game engine. The existing WebGL2 renderer already contains GLSL ES 3.00 shaders for astronomical space, depth-sculpted particles, molten crust, thermal energy, transparent vapor, cutaway, sparks, separable bloom and filmic tone mapping. Android ports the draw passes and buffer layout directly. HDR RGBA16F with RGBA8 fallback; half-resolution bloom; scene capped to 1600 px on its longest side to reduce fill-rate cost, then composited at native viewport resolution. This is a chosen starting configuration, not a measured optimum.
* **Physics:** Javet embedded native V8 runs the unmodified upstream deterministic 3D SPH/Barnes–Hut solver and existing experiment recorder on a single background thread. No rigid-body substitution, no duplicated scientific formulas. A packed typed array crosses to the GL thread; telemetry is read from the same solver. Fixed simulation timestep, bounded catch-up, rendering decoupled from physics. The 1200-particle starting count is configurable up to 3600. Performance, memory and thermal limits require measurement on Fold6.
* **Native interface:** adaptive dark observation deck with no permanent desktop side panel; full-width stage, touch orbit/pinch, frame/wide camera, cutaway and six scientific views, setup sheet with six scenarios plus impact angle/velocity/mass/resolution, pause/step/reset/speed and recorded timeline seek/branch. Live temperatures, pressures, disk mass, escaping percentage and angular-momentum drift come from the solver. Compact landscape hides the header and metric cards to preserve viewport space.
* **Replay:** original snapshot store; captured samples are not interpolated; resuming a replay frame truncates its future as in the original. Spark trails are hidden on replay because upstream snapshots do not include their state. `Latest` means the newest recorded snapshot, not a separately fabricated frame.

## Verification and boundaries

Observed here: the GitHub connector read the pinned upstream engine, scenario types, recorder, renderer, camera and tests. All nine expected GLSL template constants were found in the pinned renderer with no interpolation; all 32 referenced engine member names were found. Three native Java sources were syntax-parsed by the JDK compiler; three XML resources and all three JavaScript files parsed. The bridge packing test exercises deliberately synthetic known inputs, not the real physics. The actual source preparation was attempted and failed at GitHub DNS resolution in the isolated build container. Android SDK/Gradle/device are unavailable here. **No Android compilation, installation, shader execution, real-source bridge tests, frame-rate measurements or screenshots have been performed.**

Remaining feature parity: web overlays (Roche/escape contours and orbital trails), touch launch/probe, named bookmarks and A–B looping, experiment JSON import/export and persistence, finer physical parameter controls, 2D mode and camera clump tracking are not yet ported. No claim is made that the native graphics exceed the original in measured fidelity or speed. The existing SPH model is an exploratory approximation, not an independently validated research solver. Its physics are deliberately not modified in this first port; impactor spread should be diagnosed against published benchmarks before changing forces or material response.

## Device acceptance before calling this complete

- Build successfully, run all upstream tests and the new bridge verification; compare real deterministic frames and measured angular momentum drift against the web model.
- Install on Fold6; verify unfolded, cover display, rotation, fold/unfold mid-run, and gesture/camera behavior. Capture the actual staged, impact, disk, cutaway and replay screens.
- Verify shader compile/link and framebuffer capabilities on Adreno. Measure render and simulation rates independently for 600/1200/2400/3600 particles during a sustained collision, including thermal throttling. Tune scene resolution and density only from observed results.
- Validate replay seeks/branching, source-generated shaders, no stale particles, native lifecycle, and the absence of fake scientific outputs. Keep working web version available.

## Technical sources

- Upstream repository: https://github.com/IssisX/Theia-sim/tree/d9aa864e747240322a86575bdace3faf64d7681d
- Android GLES API: https://developer.android.com/develop/ui/views/graphics/opengl/about-opengl
- Javet Android dependencies and ABI support: https://www.caoccao.com/Javet/tutorial/basic/installation.html
- Filament alternative: https://google.github.io/filament/ (excellent for PBR scene rendering; not chosen because the upstream custom particle shaders need their own passes).
