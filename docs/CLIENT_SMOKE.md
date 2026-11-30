# Hosted client acceptance

See [Screenshot evidence](SCREENSHOT_EVIDENCE.md) for the original capture index, exact tested commit/JAR/run, and the screenshot requirements for every later verification batch. Reuse the existing completed evidence when no substantive verification is needed.

`ClientSmoke` runs only with `-Dthemenuworks.ci=true` in the NeoForge development client.
All `ClientSmoke*.class` entries must be excluded from the delivered mod JAR. Production runtime
hooks use reflection behind that property, so the client test code is absent from the test artifact.

The normal scenario uses the original animated orbit fixture, native Minecraft menu callbacks,
native GLFW resize/fullscreen operations, and the actual editor's pointer and keyboard handlers.
It requests four window sizes at GUI scales 1–4. Minecraft may clamp a requested GUI scale when
its minimum GUI dimensions require that; each result records the actual GUI and framebuffer size.
The harness checks the corner margins, preserved aspect ratio, safe bounds, button non-overlap,
and unchanged stored transform after all viewport operations.

It also exercises Tab/Enter title navigation, Singleplayer's world-selection screen, the native
Multiplayer warning/list when account permissions allow it, Mods, Options, link confirmation
without accepting it, editor move/rotate/resize/undo/preview/save, an independent disk reload,
and finally the native Quit callback. It never creates a world, joins a server, or opens a URL.

Failure scenarios are `missing`, `corrupt`, `slow`, and `bad-layout`. They require that the real
vanilla title remains usable, open its Options screen, return to vanilla, and quit normally.
The slow scenario uses the exact nine ASCII bytes `TMW-SLOW\n` in `slow.fixture`. A CI-only ImageIO
provider registered before startup recognizes that marker and delays decoding on the asset
worker for 1,800 ms, until the ordinary 1,500 ms loader deadline interrupts it. This is a deliberate
test injection, not evidence about the decode time of any user artwork.

Each process writes `run-ci/menuworks-smoke/<scenario>/result.json` and screenshots. A passing
process writes `status: PASS` only after completing every required phase and invoking Quit.
Failures include a stack trace and exit code 1. A 150-second timeout starts at the first client
tick. Heap usage and maximum texture-step duration are observations, not controlled benchmarks.

Not covered by this harness: the user's current Miku file, exact installed pack, Realms login,
world/server entry, actual browser launches, or a full FancyMenu replacement.

## Loading phases added in 0.2

The current branch adds a passive later-resource-overlay renderer and a separate loading editor.
The new hosted checks must capture the stock FML bootstrap window externally before its exact
native title changes at handoff, and capture the actual Minecraft resource overlay from its
framebuffer. The bootstrap image documents the unchanged stock provider; it is not proof of
Drippy bootstrap replacement. The loading frame observer is CI-only and excluded from the JAR.

The normal sequence checks actual initial loading, loading-editor gestures and phase-isolated
Save, then calls Minecraft's real resource reload and waits for its future and overlay dismissal.
Restart checks both saved phases in a fresh JVM. Separate missing/corrupt/invalid-loading-layout
scenarios retain a native loading overlay and a working title. The fixture uses original assets.
The editor's example 42% preview must be labelled separately from actual reload progress.

Future artifacts use `menu-works-evidence-<run-id>-<commit>` and contain an index with source/run,
JAR checksums, original captures and headless results. No local build or test run is allowed.
These authored checks only become passing evidence when the identified hosted run succeeds.
The runtime checks use the development client's compiled classes from that commit. The attached
ordinary mod JAR is packaged from the same output, with both smoke observers excluded, and its
archive contents/integrity are checked independently. This is not a packaged-JAR installation test.

## Fresh-process persistence and rendering checks

The `normal` scenario records at least two actually uploaded animation frame indices and checks recovery/editor controls through every tested viewport. It writes a canonical saved-layout SHA-256 and its process ID. The following `restart` scenario preserves that saved configuration, starts a new JVM, requires a different process ID, verifies the prior normal scenario passed, and checks both the loaded runtime layout and independent disk reload against that hash. It captures the restarted title before invoking native Quit. These checks remain subject to the exact hosted run result.
