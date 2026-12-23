# THEIA Lab · Android v0.4.0

A native scientific workbench for the Galaxy Z Fold6. This is an interface release: the original SPH/Barnes–Hut equations, integration time step, shader assets and graphics renderer are unchanged. It has a separate debug application ID (`com.issisx.theia.lab4`) so the two previous versions need not be uninstalled.

## Workflow

- **Observe:** unobstructed viewport by default; compact transport and navigation, active color field and interpretive legend. Focus hides the chrome and has a visible exit. Camera fit, wide view, cutaway, follow, orbit and pinch remain available.
- **Experiment:** at 560dp and wider the inspector sits beside the viewport, occupying at most 44% of its width (340dp maximum). On narrower displays it opens below the viewport, with a separate Expand/Split control. In the expanded editor the viewport is deliberately hidden, not covered by an overlay. The inspector has a fixed action footer and a separately scrollable body.
- **Precise inputs:** scenario, angle, impact speed in escape-speed units, impactor mass ratio, requested particle count, deterministic seed, target iron-core fraction, target spin, EOS stiffness and shock viscosity. Sliders provide fast changes for eight bounded parameters, with exact validated entry preserved for all nine fields. A new-seed button and preset-specific recommended starting values support reproducibility and exploration. The latter four are existing upstream solver inputs passed through without changing the model. The preset updates geometry, composition and spin; other solver options and seed remain unchanged. Draft changes do not touch the running experiment. Discard restores current parameters; Stage starts a new experiment and asks before replacing a run with history.
- **Timeline:** inspect recorded snapshots, first/latest, previous/next, exact replay position; distinguish a recorded snapshot from a solver step. Continuing from replay explicitly acknowledges branching.
- **Data:** temperature, pressure, vapor fraction, disk mass, escaping fraction, disk iron, angular momentum, energy/angular momentum drift, particle count, render rate, CPU solver capacity, render resolution and graphics backend, with labels and units.
- **Rendering:** all seven v0.2 observation modes and render-quality controls remain available. The cinematic palette is illustrative, not a calibrated radiance measurement. The solver time step is unchanged. Playback calibrates 1× once per run against measured CPU capacity, with headroom for 0.5×–4× rates, with an unrestricted Max option. The compact inline rate slider and ± controls do not open a modal dialog. The UI distinguishes requested from measured rates and labels CPU-limited playback; calibration can make 1× slower than the previously saturated nominal rate.

## Verification and build

Use SDK 35, JDK 17, Gradle 8.11.1 and Node 22+. Run `gradle :app:assembleDebug` in `android`. The pinned upstream source is `d9aa864e747240322a86575bdace3faf64d7681d`; its bridge fixture and actual compiled solver regression test include explicit-default equivalence and non-default parameter routing. CI assembles and verifies both ABI signatures, uploads the arm64 phone APK, runs deterministic playback clock tests and an installed x86_64 instrumentation test exercising sliders, recommendations, staging, measured simulation-time progression, pause, step, camera, focus, data, replay and reset. It saves runtime logs and a final capture. Prior external two-size UI smoke test is retained but not the release gate. Actual Fold6 visual and touch acceptance remain separate from emulator testing.

## Limits

CPU physics and native GLES 3.0 remain as in v0.2.0. This release makes no Vulkan, GPU-compute or astrophysical validation claims. It exposes existing model parameters, not new physics. Earlier APKs and the upstream web application are preserved.
