# Verified same-JAR loading and Drippy coexistence: 0.3.0-beta.2

The exact **0.3.0-beta.2** Menu Works JAR passed standalone cold boots, title/editor
regressions, and the two previously unfinished comparisons with the original Drippy
pair installed on **Minecraft 1.21.1 / NeoForge 21.1.249 / FML 4.0.44 / Java 21**.
The actual `menuworks_early` provider rendered before handoff from that same JAR;
the later resource overlay and real resource reload also completed. No separately
installed product component is required by this verified packaging on the pinned stack.

**Current Unyielding migration remains partial.** These are disposable hosted fixtures,
using original geometric artwork. They do not establish the current active pack's
composition, the unavailable Miku asset, audio coexistence, or removal of FancyMenu or
either Drippy component. Those boundaries remain explicit below.

## Exact deliverable and evidence

| Identity | Value |
| --- | --- |
| Repository / isolated branch | `WeepingAngeIs/zThe-menu-Works` / `feature/title-editor` |
| Product source commit | [`f6f48a930d44d2d2b7336e6f466fe3e7b03f3236`](https://github.com/WeepingAngeIs/zThe-menu-Works/commit/f6f48a930d44d2d2b7336e6f466fe3e7b03f3236) |
| Exact product JAR | `the-menu-works-neoforge-1.21.1-0.3.0-beta.2.jar` |
| Product bytes | **193,690** |
| Product SHA-256 | `d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404` |
| Product build / standalone checks | [Run 46814811232](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46814811232): required standalone steps passed; the later CI coexistence observer failed |
| Completed coexistence run | **[46816977913, attempt 1 — success](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46816977913)** |
| Coexistence observer/workflow commit | [`2eb4d019f64835cd443ad1091ae11b6358b795e3`](https://github.com/WeepingAngeIs/zThe-menu-Works/commit/2eb4d019f64835cd443ad1091ae11b6358b795e3) |
| Completed job / full hosted log | [143240941277](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46816977913/job/143240941277) |
| One consolidated evidence artifact | [menu-works-batch-evidence-46816977913-2eb4d019f64835cd443ad1091ae11b6358b795e3](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46816977913/artifacts/15572493872) |
| Original artifact ZIP bytes | **13,299,720** |
| Original artifact ZIP SHA-256 | `d4e9eed156019a87eb77ae831daefd524f0d93f4a968becd76899931017855f4` |
| Runtime | Java **21.0.13.1**, standard free GitHub-hosted Ubuntu 24.04, Xvfb / Mesa software rendering |

The final continuation rebuilt only its disposable observer. It did **not** rebuild the
product or rerun completed standalone checks or the original Drippy baseline. The two new
production processes both loaded the same physical, hash-verified beta.2 archive above.
The branch's later documentation commits do not change that tested product identity.

The downloaded original ZIP was retained unchanged. Its CRC and all **275 indexed
payload sizes and SHA-256 hashes** were independently checked. It contains **176 original
captures**: 28 new coexistence captures, 137 unchanged standalone captures, and 11 unchanged
original-Drippy baseline captures. Two additional PNGs are explicitly labelled source
fixtures, not screenshots. No image was cropped, retouched, annotated, or regenerated.

All **209 standalone files** match the original beta.2 artifact byte for byte, and all
**17 baseline files** match their original control artifact byte for byte. The final index
preserves each source run, commit, JAR or provider hash, scenario, phase, and reuse status.
The nested standalone index names its original staging scope; it was never a separately
uploaded artifact. The downloadable container is the final batch artifact linked above.

## The product change and one-file boundary

The original beta.1 standalone suite was green, but the original-Drippy comparison exposed
a real ordering defect. After a loading layout was explicitly enabled, Drippy could draw
its red native/Mojang composition over the saved Menu Works scene. The completed-frame
capture in [run 46813159889](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46813159889)
recorded a fresh product callback and zero visible fixture pixels, and visibly showed that
overdraw. This finding justified a changed beta.2 product and fresh standalone regressions.

Beta.2 replaces the two overlay render-tail hooks with one wrapper around GameRenderer's
actual `Overlay.render` invocation. It calls the original operation once with unchanged
arguments, then decorates after that complete overlay call, including Drippy's internal
callbacks. A read-only accessor supplies the genuine native `ReloadInstance`. Native
progress, completion, errors, and dismissal remain in the native overlay's control.
The existing opt-in, asynchronous bounds, fallback, title, and editor behavior remain.

The package still has one installed product file and one product mod ID, `themenuworks`.
Its outer early service/library contains the independently authored bootstrap provider and
shared bounded code; a public discovery locator registers the fixed embedded ordinary game
module. The embedded `META-INF/themenuworks/game.jar` is **90,695 bytes**, SHA-256
`d22dcc68ef3c6581349cd3c0d1656f127c8dedbb9416a923971f3b71f8b0b28f`.
Package checks and actual loaded origins establish this structure. No observer, Drippy,
FancyMenu, Konkrete, Melody, imported artwork, or audio is included in the product.

The early provider is independent of Minecraft's not-yet-ready font, texture, and audio
services. It retains the native FML window/context/handoff and commits a complete custom
frame from an offscreen buffer only after successful drawing. Its checked early-render
adapter is specific to **FML 4.0.44 / NeoForge 21.1.249**; future loader versions are not
covered. See [the packaging analysis](BOOTSTRAP_CANDIDATE.md).

## Actual original-provider comparison

All five original dependencies were downloaded unchanged from their author's official
Modrinth releases into disposable CI storage and checked against exact size/SHA-256/SHA-512
locks. No latest-version substitution was used.

| Dependency | Exact tested release |
| --- | --- |
| Drippy Early Loading Module | `drippyloadingscreen-earlywindow_neoforge_3.1.5_MC_1.21.1.jar` |
| Drippy Loading Screen | `drippyloadingscreen_neoforge_3.1.5_MC_1.21.1.jar` |
| FancyMenu | `fancymenu_neoforge_3.9.12_MC_1.21.1.jar` |
| Konkrete | `konkrete_neoforge_1.9.9_MC_1.21.jar` |
| Melody | `melody_neoforge_1.0.10_MC_1.21.jar` |

The exact official URLs, complete hashes, actual binary metadata, required dependency
ranges, source pins, and nonredistributing test-use boundary are in
[DRIPPY_CONTROL_SOURCE.md](DRIPPY_CONTROL_SOURCE.md) and `dependencies.lock.json`.
These release bytes were not asserted to equal CurseForge bytes without that comparison.

| Case | Actual selected provider | Evidence and result |
| --- | --- | --- |
| Original Drippy baseline, Menu Works absent | `drippy_early_window` / `DrippyEarlyWindowProvider` | **8 checks passed**, original early capture and handoff, reload, Options/Done/Quit; unchanged reuse from run **46811958782** |
| `drippy-menuworks`, exact beta.2 alongside all five originals | `drippy_early_window` / `DrippyEarlyWindowProvider` | **11 checks passed** in run **46816977913**; Drippy remained selected, custom loading stayed off initially, then actual F8/editor/save opt-in and visible resource reload passed |
| `menuworks-with-drippy`, same five originals still installed | `menuworks_early` / `dev.anya.themenuworks.bootstrap.BootstrapWindow` | **8 checks passed** in run **46816977913**; custom early rendering before handoff, persisted later loading on cold launch, real reload, and native title actions passed |

The original Drippy provider's originating SHA-256 was
`7ea6fd30ccb87a6532c66af5472e7d8dccd1d66da944081fda8050701e232870`.
The Menu Works provider's originating hash was the exact beta.2 product hash above.
Both new captures have matching process ID, native-window ID/title, provider name/class,
object identity, and source hash in observations immediately before and after the original
X11 capture. Drippy's own early thread was alive and its frame timestamp advanced; Menu
Works reported phase `early`, successful custom frames, and no started/completed handoff.
Later reports confirm actual handoff and unchanged selection after reload and Options.
There was no artificial client pause to obtain an early picture.

Within the comparison, only the disposable provider-competition fixture explicitly selected `menuworks_early` in
its own `fml.toml`. The mod and editor did not rewrite any provider selection. The title
remained under the native/FancyMenu path in both coexistence cases.

### The actual editor entry point and persisted loading choice

The Drippy-selected case used the registered **F8** input handler, then the real
**More → Choose screen → Resource loading → Save → Yes** controls. That sequence wrote only
the loading-phase opt-in. Protected title/bootstrap/FML/upstream configuration fingerprints
remained unchanged. The saved loading layout SHA-256 was
`3f374cebfc82422444bd787aa5a6333c1399ae82255312fc65022159b0ea0b8b`.
The next, separate provider-competition process reused that exact saved layout.

The native Options button opened Minecraft's Options screen, Done returned to settled
title controls, and the genuine Quit callback ended both processes successfully. The
normal Singleplayer/Multiplayer/Mods/Options and keyboard matrix is covered separately by
the development suite below; no world was created, server joined, external link accepted,
or Realms account signed into.

**Visible UI limitation:** when FancyMenu's global toolbar is displayed, it partly covers
the extra Menu Works shortcut at the top right of the native title. F8 remains the verified
editor entry path in this combination. The essential native title controls and the editor's
own primary controls were accessible. This report does not claim perfect mouse visibility
of that extra title shortcut or complete toolbar integration.

### Final resource-frame proof

The final observer captures after Minecraft's complete `GameRenderer.render` call returns,
outside the product's overlay wrapper. Every measured native frame has a fresh product
callback from the same frame; pending-frame identity and callback-count guards reject stale
metadata. The native reload future must complete normally and the overlay must dismiss.

| New case / phase | Observed frames | Before first client tick | Custom frames / before completion | Final visible fixture proof |
| --- | ---: | ---: | ---: | --- |
| Drippy selected / cold | 121 | 8 | 0 / 0 | Expected default opt-out; original loading path retained |
| Drippy selected / actual reload after Save | 147 | 0 | 143 / 31 | PASS; clean Menu Works scene, screenshot at 63% |
| Menu Works selected / cold resource phase | 124 | 9 | 122 / 7 | PASS; clean saved scene before native completion |
| Menu Works selected / actual reload | 150 | 0 | 147 / 31 | PASS; clean Menu Works scene, screenshot at 60% |

Each of the three enabled pre-completion visual gates recorded **528 original fixture
pixels**, above the required 10, after at least three custom frames. The gate captures each
have a fresh callback delta from 3 to 4. All **542 counted loading frames** and all **15
captured loading frames** have fresh callbacks; each capture has exactly one callback in
its frame. The cold provider-competition image displays 100% from the product's actual
`1.0` sample, while the observer's later sample in that frame is `0.95` and
`ReloadInstance.isDone()` remains false. This changing native estimate can reach its display
maximum before the native future finishes; completion is checked independently.
The final session summary resets its last-frame freshness flags when the overlay dismisses;
the capture records and cumulative counts provide the fresh-frame proof.

### Observer correction and reuse boundaries

The first beta.2 run completed all standalone checks, then failed in the new coexistence
observer before evaluating its saved loading scene. NeoForge's game event bus starts shut
down and is enabled inside initial-loading completion, so a first frame Post event can arrive
without a delivered Pre. The failed report recorded 20 genuine callbacks and frame sequence
zero. The final continuation changes only the observer to bracket the actual renderer call;
it leaves beta.2 byte-identical and preserves all progress, freshness, pixel, and lifecycle
gates. [The pinned bus lifecycle and source links](LOADING_SOURCE.md) document the cause.

The baseline reuse is similarly precise. In
[run 46811958782](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46811958782),
the independent original Drippy baseline passed while a different coexistence case failed.
Only the passing baseline is carried forward. Its early external capture and native lifecycle
checks are valid; its three cold resource images were taken inside the old overlay observation
boundary and are flat red. They do **not** establish final native resource drawing or visible
progress. The new coexistence images use the completed-render boundary. No failed scenario
is silently relabelled as passing evidence.

## Preserved standalone regression evidence

These results belong to product commit **f6f48a93…**, source run **46814811232**, and the exact
beta.2 JAR. They were carried unchanged into `standalone-verification/` in the final artifact.

| Scope | Passing results | Evidence boundary |
| --- | --- | --- |
| Headless JUnit | **52 tests, 7 suites, zero failures/errors/skips** | XML/HTML results; **no screenshots** |
| Development client | **9 scenarios**: normal, restart, missing, corrupt, slow, bad-layout, loading-missing, loading-corrupt, loading-bad-layout | Compiled development classes; editor/input/display and fallback matrix |
| Packaged production | **6 scenarios, 42 assertions**: normal, restart, missing, corrupt, bad-layout, stock-control | Official `forgeclient` launch with the exact distributed outer JAR and separate CI observer |

| Packaged early case | Native early callbacks / custom draws | Result |
| --- | ---: | --- |
| normal | 188 / 186 | Actual `menuworks_early`, all 12 animation frames observed before handoff |
| restart | 184 / 182 | Edited bootstrap layout persisted to a new JVM; all 12 animation frames |
| missing | 161 / 0 | `NoSuchFileException`; native early fallback, working later title/reload |
| corrupt | 165 / 0 | `IIOException`; native early fallback, working later title/reload |
| bad-layout | 178 / 0 | `IllegalArgumentException`; native early fallback, working later title/reload |
| stock-control | Custom provider gate false | Actual `fmlearlywindow` / `DisplayWindow`; explicit negative control |

Native and custom counts overlap because the custom draw follows retained native rendering.
The normal/restart external images have before/after early-phase snapshots, successful
custom frames, exact product origin, and no started/completed handoff. Stock and fallback
pictures are never treated as successful custom-provider proof.

The development display matrix has **18 passing observations**: 1280×720, 1024×768,
1600×900 and 1280×1024 at requested GUI scales 1–4, actual 1920×1080 fullscreen, then a
1280×1024 return. Minecraft's actual clamped GUI dimensions are recorded. The original
square orbit fixture retained its **16-reference-unit right and bottom margins**, aspect
ratio 1, safe fit, and control clearance. All 12 uploaded animation frames were observed.
This exercises the Miku drift mechanism using an independently original fixture; the
unavailable Miku file itself was not tested.

Shared editor interactions were exercised across the title, resource, and bootstrap phases,
including selection, dragging, corner resizing, rotation, keyboard nudges, preview, undo,
save, and separate-process persistence. This is collective coverage across the phases;
headless geometry checks additionally cover anchor conversion and snapping.
Bootstrap Save preserves other phase files and states that it applies on the next launch.
Preview's labelled 42% is an example; actual loading uses its live progress source.
Missing/corrupt/slow title input retains usable native controls. Missing/corrupt/invalid
resource layouts retain native loading without invalidating the title. All six production
cases complete a real resource reload and native Options/return/Quit. Eighteen settled title
pixel checks preserve the fixture, and six opaque reload probes report zero bright leaked
pixels in the underlying Edit/Vanilla control regions.

## Original capture map

Paths below are relative to the final batch artifact. Every capture is original. New
coexistence rows use observer commit **2eb4d019…**, run **46816977913**, and beta.2 hash
**d8a03c63…e3404**. Standalone rows retain **f6f48a93… / 46814811232**. The baseline retains
**c375a83b… / 46811958782**, with Menu Works absent.

| Scenario / source run | Original path | Scope |
| --- | --- | --- |
| Original Drippy baseline / 46811958782 | `drippy-baseline/original-drippy-early.png` | Original provider before handoff, original procedural fixture |
| Drippy selected with beta.2 / 46816977913 | `drippy-menuworks/original-drippy-early.png` | Original provider still selected with Menu Works present |
| Editor entry / 46816977913 | `drippy-menuworks/resource-editor-before-save.png` | Real F8 resource editor; 42% is explicitly preview |
| Explicit loading opt-in / 46816977913 | `drippy-menuworks/resource-opt-in-confirmation.png` | Actual Save confirmation |
| Fixed reload / 46816977913 | `drippy-menuworks/reload-resource-2-menuworks-settled.png` | Visible saved scene after the complete renderer call; actual 63% |
| Menu Works selected with both Drippy files / 46816977913 | `menuworks-with-drippy/menuworks-early-with-drippy.png` | Genuine custom early window before handoff |
| Following cold resource phase / 46816977913 | `menuworks-with-drippy/cold-resource-menuworks-settled.png` | Saved scene, real progress, before native completion |
| Following actual reload / 46816977913 | `menuworks-with-drippy/reload-resource-2-menuworks-settled.png` | Actual 60% reload, clear fixture and progress |
| Settled preserved title / 46816977913 | `menuworks-with-drippy/native-title-after-reload.png` | Native/Fancy title retained; toolbar shortcut limitation visible |
| Bootstrap editor persistence / 46814811232 | `standalone-verification/production-smoke/normal/bootstrap-editor-saved.png` | Real shared editor handles and next-launch Save state |
| Missing early asset / 46814811232 | `standalone-verification/production-smoke/missing/early-native-fallback.png` | Working native fallback; not custom-scene proof |
| Fullscreen title / 46814811232 | `standalone-verification/client-smoke/normal/fullscreen.png` | Development-client display regression with original orbit |
| Windowed return / 46814811232 | `standalone-verification/client-smoke/normal/windowed-after-fullscreen.png` | Actual return after fullscreen |

`INDEX.json` lists all 176 images and their complete hashes/dimensions/provenance. Each new
scenario includes `drippy-result.json`, `bootstrap-capture.json`, `provider-selection.json`,
`provider-live.json`, and labelled diagnostic extracts. Reuse manifests record the original
overall failures separately from the passing subsets. Full hosted job logs remain on GitHub.

## Memory and latency observations

These are hosted software-rendered observations with first-use, screenshot, and observer
overhead. They are not controlled cross-mod benchmarks, mod-only memory measurements,
time-to-title claims, or guarantees for hardware GPUs.

| Standalone beta.2 observation, run 46814811232 | Value |
| --- | --- |
| Provider initialization to first custom early frame | 1,080 ms normal; 714 ms restart |
| Largest observed early render call | 118.091843 ms normal; 34.089948 ms restart; no strict per-frame latency bound is established |
| Early decoded / native pixel / estimated GPU balances at capture | 786,432 / 163,840 / 1,803,524 bytes; driver/object/decoder overhead excluded |
| Closed selected-provider accounting | All five cases: decoded/native/GPU/queued balances zero, one initialization |
| Whole-client sampled peak RSS across six production cases | 1,287,632–1,736,196 KiB, about 1,257.45–1,695.50 MiB |
| Whole production scenario duration | 23.925–26.617 seconds, including checks, reload and menu actions |

The two new coexistence processes sampled **1,556,952 KiB** RSS / **27.213 s** for the
Drippy-selected case and **1,490,704 KiB** / **22.221 s** for the Menu Works-selected case.
These different scenarios are not an A/B performance comparison. Short-run cleanup
accounting does not establish long-duration leak freedom.

With the original Drippy stack present, the Menu Works early provider recorded **138 custom
early frames** and all 12 animation frame IDs, with its first custom frame **844 ms** after
initialization and a largest observed early render call of **60.869833 ms**. Its optional
built-in CI writer rejects the `run-drippy` path by design; the independently recorded
premain/X11 evidence establishes this scenario, and rendering reports `failed=false`.

The existing asset ceilings remain: 8 MiB encoded per file, 120 GIF frames, 32 MiB decoded
per asset, 64 MiB aggregate decoded storage, a 1.5-second request deadline, bounded queue,
and one decoding worker. Early rendering also bounds framebuffer pixels and texture storage.
Cooperative preparation budgets cannot guarantee a graphics-driver call's duration.

## Remaining scope and exact current-pack inputs

No current active instance or full current Unyielding pack was launched. The inspected
1.0.14/1.0.15 exports identify their actual title/loading/layout/dependency configurations,
but neither contains the reported current Miku title animation. The generic editors and
original demonstration are usable independently; exact current-pack fidelity requires:

- `config/fml.toml` and the complete `config/drippyloadingscreen/` directory.
- Complete `config/fancymenu/`, including customization, assets, options, registry, universal
  layouts, and any externally referenced/resource-pack assets.
- The actual current Miku GIF/animation directory and its enabled layout reference.
- Current mod filenames/manifest and exact hashes for both Drippy files, FancyMenu,
  Konkrete, Melody, and Cobblemon Music Presets.
- A current cold-start/windowed/fullscreen capture with physical dimensions, display scale,
  and GUI scale, to establish current composition and universal-layout precedence.
- Permission/licence for any artwork intended to be redistributed.

This is an exact future-input inventory, not a request to interrupt the owner now. No private
asset is needed to deliver the verified original demonstration. The exported `spac.gif`
remains outside current bounds: 20,620,000 encoded bytes, 201 frames, about 397.5 MiB of full
RGBA frames. It was neither bundled nor silently substituted as an exact migration.

| Component | Removal status |
| --- | --- |
| Drippy Early Loading Module | Keep in the current pack; the disposable alternative-provider test does not migrate the active `fml.toml` selection |
| Normal Drippy Loading Screen | Keep while the original Drippy provider is selected; its handoff resolves this JAR's `CustomLoadingOverlay` |
| FancyMenu | Keep; the exports also use multiplayer layouts, universal backgrounds, window branding/icons, GUI-scale settings, and global music |
| Konkrete / Melody | No removal recommendation; they remain required by the retained upstream stack |

No audio engine was added or replaced. Cobblemon Music Presets remains separate. Its
runtime pairing was not tested, and the inspected FancyMenu options still configure
`menu.ogg`; existing duplicate-playback risk is unresolved. The custom title extends
`Screen`, so compatibility with an unknown Music Presets title-detection implementation
cannot be assumed. Hosted sound output was disabled.

Also untested: Windows/macOS, actual live/TEST profiles, hardware GPUs, multi-monitor/DPI
transitions, full-pack interactions, narrator/screen-reader output, arbitrary Unicode loading
text, long stress/soak behavior, and future NeoForge/FML versions. The original orbit tests
do not establish the unavailable Miku asset's own decode or visual fidelity.

Practical future editor affordances include optional alignment guides, a compact numerical
edge-margin field, and a reset-transform action. These are suggestions, not implemented or
verified claims in this candidate. Existing direct manipulation, anchors, snap, preview,
history, keyboard controls, and phase isolation remain covered by the recorded checks.

All execution stayed on the existing free hosted workflow and isolated branch. No live or
Windows TEST file was edited, no local mod build/test/game launch occurred, no paid runner
was used, no upstream component was removed, and no default-branch merge or release was made.
