# Test plan and evidence requirements

This document describes authored checks and acceptance criteria for The Menu Works beta. **It does not claim that any check has passed.** Final results must be tied to the exact source commit, GitHub Actions run, and downloaded JAR checksum. Compilation, a mathematical layout check, and a real Minecraft client launch are distinct kinds of evidence.

## Execution boundary

All compilation, automated tests, and game launches run on the repository's **free GitHub-hosted Ubuntu runner**. The workflow is restricted to a public repository and uses `ubuntu-24.04`; no paid or self-hosted runner is requested. Local work is source authoring and read-only review only. Do not install into Anya's live/TEST pack, change a server/world, merge the default branch, or publish a release.

The target is Minecraft **1.21.1**, NeoForge **21.1.249**, Java **21**, and the branch's pinned Gradle/tooling versions. Save the complete build log and JUnit XML/HTML reports with the JAR.

## Evidence ledger

The final report should fill in this ledger for the actual run rather than carrying forward an unverified result from a previous commit.

| Field | Required evidence |
| --- | --- |
| Source | Branch and full commit SHA |
| Build | Workflow run URL and job result |
| Deliverable | Exact JAR filename, byte size, raw SHA-256 |
| Unit tests | Passed/failed/skipped counts with report paths |
| Real client scenarios | Scenario name, launch completion, runtime log, screenshots where captured |
| Display matrix | Actual physical window, GUI size/scale, and fullscreen state for each observation |
| Performance | Cold-start/menu-ready latency, retained pixel bytes, measured work-step maximum; measurement context |
| Untested scope | Explicit list of unavailable pack/platform/asset scenarios |

At authoring time the hosted runtime checks are pending. An Xvfb display can demonstrate an actual LWJGL/OpenGL client window under a virtual display, but it does not establish Windows driver behavior or the complete Unyielding pack's compatibility.

## Unit checks

### Anchoring, rotation, and safe fit

`LayoutGeometryTest` exercises reference-coordinate placement over multiple aspect ratios and GUI scales. Its acceptance conditions include:

- A bottom-right animation keeps its normalized right/bottom inset after a windowed → fullscreen-sized → windowed round trip.
- Repeated layout resolution never mutates saved reference values.
- Uniform scaling preserves image shape; rotation uses the full rotated bounding box.
- An oversized rotated element fits the safe viewport.
- Decorative overlays shrink to clear button rectangles or hide if no safe fit remains.
- Background images remain behind controls and are exempt from decoration collision fitting.
- Overlapping controls can trigger the runtime's vanilla fallback.
- Rotated hit testing accepts the visual shape and rejects empty corners of its enclosing rectangle.
- Dragging, reanchoring, and resizing round-trip through reference units correctly.

These are mathematical checks; they must not be reported as an OS fullscreen test.

### Persistence and validation

`LayoutIOTest` checks complete serialization, moved/rotated/resized values, exact last-good backup bytes, missing/corrupt-current recovery, invalid-backup fallback, malformed UTF-8, oversized input, unsafe paths, invalid actions, duplicate/unknown fields, and symlink write protection. Failed loading must not rewrite the original file. Invalid editor state must not replace a valid saved layout.

`UndoHistoryTest` checks gesture snapshots, undo/redo of all transforms, a bounded history, and clearing redo after a new edit. These checks complement actual mouse/keyboard editor interaction; they do not prove those UI controls are wired correctly.

### Bounded image and GIF decoding

`AssetLoaderTest` covers actual PNG pixels, owned-memory release, the source button texture's 2172-pixel width, missing/corrupt/unsupported files, path/symlink escapes, encoded and decoded caps, frame/canvas limits, aggregate retained-byte accounting, GIF frame offsets/transparency/disposal, finite loops, deadline completion, cancellation, bounded queues, and repeated-failure cleanup.

Use synthetic/original fixtures only. GIF memory includes fully composited frame pixels, not just the compressed source file size. A slow-source test must show the future completes by its deadline and the title caller need not wait for the worker. Java ImageIO interruption is cooperative; do not claim an arbitrary provider can always be forcibly stopped at an exact nanosecond.

### Known Unyielding conversion

`UnyieldingImportTest` checks the fixed production title hash cannot be bypassed, a different source causes no destination writes, missing source has no side effects, real-path escapes are rejected, and the observed action/box/color/right-margin mapping is deterministic. Tests call a pure conversion helper to inspect output; production import always performs the fixed known-source verification first.

The actual source artwork is not redistributed to CI. Therefore a successful golden-mapping test does not establish visual equivalence with that artwork or a full successful local-asset import on Anya's machine.

## Real client scenarios under hosted Xvfb

Run an actual Minecraft client in a fresh temporary runtime directory under Xvfb/software rendering, using the branch's CI smoke harness. Keep each scenario separate so a previous successful asset cache or saved layout cannot conceal a cold-start failure. Give the job a finite timeout and retain its exit code/log on failure.

| Scenario | Required observation | Evidence / limits |
| --- | --- | --- |
| Cold start, no saved layout | A working ordinary title exists while assets load; the explicitly labelled demo eventually appears | Menu readiness and elapsed times; actual rendered screenshot if captured |
| Missing image | Missing relative file fails promptly; usable vanilla title remains/returns | Error/status text and actual fallback screen class; do not merely check a thrown exception |
| Corrupt image/GIF | Decode failure returns usable fallback and releases partial ownership | Runtime log plus retained-memory accounting |
| Slow decode | Deadline leaves title usable, queue/thread count remains bounded | Controlled slow-source unit test plus runtime scenario if harness supports it; report which layer was exercised |
| Known original animated fixture | `builtin:orbit.gif` visibly advances frames at bottom right | Screenshots of distinct frames or runtime frame-index evidence |
| Singleplayer | Activating the title button reaches world selection/normal game flow | Real screen transition; do not create or alter a world |
| Multiplayer | Activating the button preserves Minecraft eligibility and warning flow | Actual screen transition or disabled state; no server connection needed |
| Options | Button opens the ordinary options screen and can return | Runtime screen transition |
| Mods | Button opens NeoForge mod list | Runtime screen transition |
| Realms | Optional demo action preserves vanilla account restrictions | Record observed state; an unavailable online service is not a pass |
| Quit | Real action exits the isolated client normally | Final log and process exit, scheduled last |
| HTTPS link | Shows Minecraft's confirmation before navigation | Confirm screen only; no need to contact/open an external destination |
| Keyboard navigation | Tab/Shift+Tab focus and Enter/Space work; visible focus remains | Actual key injection/harness calls and resulting focused/action state |
| Vanilla escape | F6/Vanilla exits custom title; F8 can still reach editor | Screen transition and ability to recover |

Do not mark unavailable scenarios as passing because a related unit test passed. Record account limitations, missing assets, or unsupported harness actions directly.

## Display regression matrix

Use several display proportions, including 16:9, 4:3, ultrawide, and a tall/narrow viewport where available. Exercise GUI Scale Auto and multiple explicit scales supported by each window. Record actual sizes reported by Minecraft; an unsupported requested size is not evidence for that size.

For each case:

1. Capture the current physical window dimensions, scaled GUI dimensions, GUI Scale, and fullscreen flag.
2. Resolve/render the original orbit animation at bottom right and record its actual visible bounds and insets.
3. Check its shape, rotated fit, button separation, and clipping.
4. Perform a **real fullscreen toggle**, wait for resize processing, then return to the original windowed size.
5. Check the normalized margin, shape, and persisted reference values again.

An OS fullscreen toggle and a programmatic change to a fullscreen-sized window must be reported separately. If Xvfb/window manager behavior prevents a true toggle, report that limitation instead of substituting a geometry test. Pixel rounding may produce subpixel/reference tolerance; drift accumulated across repeated round trips is a failure.

The actual Miku animation is missing from the inspected Unyielding title exports. Use the rights-cleared orbit fixture for the mechanism; do not report the original Miku regression as reproduced or fixed until the current affected layout/asset is available.

## Editor interaction and persistence

Exercise the visible editor controls in the running client, not solely their helpers:

| Gesture | Acceptance condition |
| --- | --- |
| Click a decoration | Correct element selected, including rotated hit testing |
| Drag | Element follows the pointer without changing scale/rotation |
| Corner resize | Size changes; aspect lock preserves shape |
| Rotate / R | Rotation changes predictably and selection remains accessible |
| Anchor grid | New anchor preserves current visible placement |
| Snap toggle | Grid alignment changes only when enabled |
| Arrow / Shift+arrow | Reference-unit nudge and ten-unit nudge work |
| Undo / redo | Entire previous gesture restores, including anchor/size/rotation |
| Lock / layers | Locked background is protected; order changes are visible |
| Duplicate / delete | IDs remain unique and essential-action validation remains active |
| Details | Relative asset, label, and supported action changes validate |
| Preview | Editing handles disappear without silently saving |
| Save and reopen | Same layout and transforms reload; backup contains prior valid bytes |
| Invalid save | Useful error; prior valid layout remains intact |

If the in-game local-file list cannot be automated reliably on the hosted desktop, report it as manual-only/unverified rather than claiming mouse/keyboard completeness.

## Resource and latency checks

Record the context of every measurement: standalone development client, virtual GPU/software renderer, display size, and fixture. At minimum, capture time from title availability to demo-ready, decoded retained bytes, largest measured texture work step, and memory behavior across repeated reload/open/close cycles.

Default bounds at this revision are 8 MiB encoded per asset, 120 GIF frames, 32 MiB decoded per asset, and 64 MiB aggregate retained CPU pixels. Static dimensions are capped at 4096, GIF dimensions at 2048, and canvas area at 8,388,608 pixels. There is one decoder worker, a queue of eight, a 1.5-second per-request deadline, an eight-second asset-set deadline, and an eight-second preparation deadline.

Each loaded asset has one current native image and one GPU texture. Animation reuses them. CPU pixel caps bound the aggregate current native-image pixel storage and texture dimensions, but decoder working memory, Java overhead, OpenGL driver allocations, and the rest of Minecraft are outside those counters. A cooperative pixel-copy deadline does not guarantee a hard latency limit on native allocation or GPU upload.

A meaningful memory check should demonstrate that old asset ownership is released after replacement/failure. Heap/RSS measurements without forcing collection can fluctuate; distinguish retained byte counters from whole-process memory. Do not infer broad full-pack performance from a tiny fixture.

## Pack compatibility and explicit untested scope

Before a future full-pack claim, verify a disposable copy of the actual pack—with separate authorization and no live installation—for:

- FancyMenu title coexistence before/after explicit Save, plus loading/multiplayer/universal screens.
- Cobblemon Music Presets and the existing FancyMenu global music setting; The Menu Works itself remains silent.
- Resource-pack reload while an animation is active.
- The current Miku animation and intended fullscreen margins.
- Real user image importer behavior with authorized local assets.
- Windows fullscreen, high-DPI scaling, the in-game asset browser, and target GPU behavior.
- User locale, narration, and keyboard-only editor operation.

These are not established by this standalone hosted run. The mod is a title-screen editor with guarded import, not a verified complete FancyMenu replacement.
