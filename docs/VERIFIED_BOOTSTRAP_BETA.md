# Verified bootstrap beta: 0.3.0-beta.1

**Historical standalone result.** The later [0.3.0-beta.2 report](VERIFIED_DRIPPY_BETA.md)
records the original-Drippy coexistence finding, its same-JAR drawing-order correction,
fresh beta.2 regressions, and completed provider-competition checks. The values below
continue to identify only beta.1 and its original run.

The same installable Menu Works JAR now supplies a verified early bootstrap provider on
**Minecraft 1.21.1 / NeoForge 21.1.249 / FML 4.0.44 / Java 21**. The final hosted batch
selected that provider during real production cold launches, captured its original early
frames before handoff, and continued through resource loading, title editing and actual
resource reloads. This closes the standalone same-JAR bootstrap gap. It does **not** establish
an exact current Unyielding migration or permission to remove either Drippy JAR or FancyMenu.

## Exact deliverable

| Identity | Value |
| --- | --- |
| Repository / isolated branch | `WeepingAngeIs/zThe-menu-Works` / `feature/title-editor` |
| Tested source commit | [`d68c9ba8bea14d8fb6ac6107ca5d7f9349dd6f3c`](https://github.com/WeepingAngeIs/zThe-menu-Works/commit/d68c9ba8bea14d8fb6ac6107ca5d7f9349dd6f3c) |
| Successful hosted run | [46610192794, attempt 1](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46610192794) |
| Hosted job / logs | [142513130268](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46610192794/job/142513130268) |
| Exact JAR | `the-menu-works-neoforge-1.21.1-0.3.0-beta.1.jar` |
| JAR bytes | 193,666 |
| JAR SHA-256 | `241aa08b7de1cd66ff69e2927f7adb61aec645425419ab46ac25a382925e1868` |
| One evidence artifact | [menu-works-evidence-46610192794-d68c9ba8bea14d8fb6ac6107ca5d7f9349dd6f3c](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46610192794/artifacts/15467454615) |
| Downloaded artifact ZIP bytes | 6,932,158 |
| Downloaded artifact ZIP SHA-256 | `5d950ca1e390157a456e7a64eca2a71f7bb967483242a129ec1e59c96f513942` |
| Runtime | Java 21.0.13.1, free GitHub-hosted Ubuntu 24.04, Xvfb / Mesa software rendering |

The delivered ZIP was retained unchanged. Its CRC and every one of the **206 indexed file
sizes and SHA-256 hashes** were independently checked after download. It contains **137
original PNG captures**, the exact product JAR, package structure report, scenario results,
labelled production log extracts, JUnit results and `INDEX.md` / `INDEX.json` provenance.
No screenshot was cropped, retouched, annotated or regenerated.

This report is a documentation-only follow-up to the tested commit. A later documentation
commit does not change the tested JAR identity and does not require repeating completed jobs.

## What the one-file package does

The outer archive is an early FML service/library module. It contains the independently
authored `menuworks_early` provider and the shared bounded layout/asset code. Its candidate
locator registers the fixed embedded `META-INF/themenuworks/game.jar` through FML's public
discovery API. The embedded module contains the existing ordinary `themenuworks` mod,
title/editor and later resource-overlay behavior. There is one installed product file and
one product mod ID, with no extracted helper, runtime download or separate product mod.

The embedded game archive is **90,685 bytes**, SHA-256
`40716b598f534f0028d09681ad03277358dcf04ff81a50c701a4c711a7e46519`.
Both archive structure and runtime loaded-class origins were checked. The production cases
launched `forgeclient` using the official NeoForge installation and the exact distributed
outer JAR. A separate CI-only observer existed in the disposable hosted profiles; it and all
observer classes are excluded from the delivered product and evidence artifact.

The early provider keeps FML's native window creation, callbacks, context and game-window
handoff. A checked adapter attaches to FML 4.0.44's actual early render loop. It does not
depend on Minecraft fonts, texture services or audio before those services exist. Custom
rendering is committed from an offscreen buffer only after the complete frame succeeds.
Missing/bad custom input leaves the native early frame available.

This is a version-sensitive integration with a checked private render attachment, not a
claim of compatibility with arbitrary future FML versions. The packaging and source pins
are described in [BOOTSTRAP_CANDIDATE.md](BOOTSTRAP_CANDIDATE.md).

## Actual provider selection and cold-boot evidence

Each production report records the launcher, exact stack, outer JAR hash, loaded provider
and core origins, complete embedded game archive hash, and actual selected provider object.
The selected custom provider was:

```text
name:  menuworks_early
class: dev.anya.themenuworks.bootstrap.BootstrapWindow
```

The early frame counter stops when game-window handoff begins. The external observer kept
the original X11 early window, checked its title both before and after capture, and required
the custom provider to have rendered at least three successful pre-handoff frames. Both
normal and restart captures report `handoffStarted=false`, `handedOff=false`, `failed=false`
and phase `early` in their surrounding provider snapshots. No artificial client delay was
inserted to obtain those captures.

| Production case | Observed early result | Native / custom pre-handoff frames | Result |
| --- | --- | ---: | --- |
| `normal` | Actual custom provider and original scene | 120 / 119 | PASS |
| `restart` | Same provider; saved edited bootstrap layout in a fresh JVM | 124 / 123 | PASS |
| `missing` | Custom provider selected; `NoSuchFileException` retained native rendering | 122 / 0 | PASS |
| `corrupt` | Custom provider selected; `IIOException` retained native rendering | 118 / 0 | PASS |
| `bad-layout` | Custom provider selected; invalid layout retained native rendering | 122 / 0 | PASS |
| `stock-control` | Actual `fmlearlywindow` / native `DisplayWindow`; custom-provider gate false | Custom provider not selected | PASS negative control |

Normal and restart each observed **all 12 original animation frame indices before handoff**.
Their screenshots show the clearly labelled early demonstration, real FML status and an
original geometric orbit fixture. The first screenshot occurred while FML had no determinate
meter; the empty bar represents that actual state, not fabricated progress. Later meter
samples follow FML startup tasks; they are not advertised as one overall launch percentage.

The stock-control image and the preserved development-client stock bootstrap capture are
explicitly labelled controls. Neither is used as proof of the custom provider. Likewise,
native fallback images prove recovery, not successful custom drawing.

## Preserved later loading and title behavior

All six production processes reached a working custom title after cold loading, completed
a real `Minecraft.reloadResourcePacks()` future, dismissed the native overlay normally,
opened native Options, returned to a working title and invoked Quit. There were **42 passing
production assertions**: 11 normal, 7 restart and 6 in each of the four other cases.

In the normal production case, the cold `NeoForgeLoadingOverlay` recorded **163 frames**,
including **49 before the first client tick** and **159 custom frames**. Its observed actual
progress ranged from approximately 45.16% to 100%. The subsequent native `LoadingOverlay`
reload recorded **166 frames**, including **162 custom frames**, with observed actual
progress from approximately 44.83% to 100%. These are observation windows after the observer
becomes available, not a claim that resource loading starts at those percentages.

The final run includes stronger visual gates prompted by inspection of the preceding
candidate. That inspection found title labels leaking through an opaque reload frame and
title screenshots captured before enough actual title renders. The product now clears
stale GUI depth immediately before its ready custom loading draw, retaining the native
color, progress, lifecycle and fade behavior. The observer waits for actual settled title
render events instead of treating client ticks alone as proof that the title was drawn.

The final artifact has **18 title pixel observations**: after cold loading, reload and return
from Options in every production case. Each contains **528–565 original fixture pixels**
inside the resolved animation region, comfortably above the required 10. Samples follow
7–16 actual title renders over 3–6 settled ticks. All **six opaque-reload probes** found
**zero bright title-label pixels** in both underlying Edit and Vanilla control regions while
the reload was still incomplete. Original final images were also visually reviewed: the
62% reload capture is clean, and the post-reload title visibly contains the corner animation.

### Existing development-client regression matrix

The nine preserved scenarios also passed at the same tested commit: `normal`, `restart`,
`missing`, `corrupt`, `slow`, `bad-layout`, `loading-missing`, `loading-corrupt` and
`loading-bad-layout`. These use compiled development-client classes; their viewport/editor
matrix must not be mislabelled as additional packaged production cases.

The normal sequence exercised Singleplayer, Multiplayer, Mods, Options, Language,
Accessibility and URL confirmation, plus Tab/Enter and Tab/Space. It created no world,
joined no server, accepted no external URL and performed no Realms login. F6 title recovery
and F8 editor entry used the registered key-event path.

The viewport matrix contains **18 observations**: four window sizes (1280×720, 1024×768,
1600×900 and 1280×1024), each requesting GUI scales 1–4, followed by actual 1920×1080 GLFW
fullscreen and return to 1280×1024. Actual GUI dimensions are recorded when Minecraft clamps
a requested scale. The original square animation maintained its 16-reference-unit right and
bottom margins, shape and safe fit without covering controls. All 12 uploaded animation
frames were observed. This exercises the placement mechanism for the reported Miku drift;
it does not test the unavailable actual Miku asset.

Missing/corrupt title assets, invalid JSON and the controlled slow decoder retained a usable
vanilla title with native Options/Quit. Missing/corrupt/invalid later-loading inputs retained
native loading with zero custom loading frames and a usable independent title.

### Shared editor and persistence

The compact editor now offers **More → Choose screen → Early bootstrap** alongside Title
and Resource loading. It reuses selection, direct dragging, corner handles, R rotation,
aspect lock, nine-point anchoring, snap, keyboard nudges, preview and undo/redo.

The packaged normal case used the real bootstrap editor handlers to select, nudge, undo,
drag, rotate and resize the fixture, then save. The saved bootstrap layout was independently
read from disk; title and later-loading layouts remained unchanged. The restart case used
only those saved files in a new JVM and verified the same bootstrap layout before rendering
its visibly moved/rotated fixture. Save stays in the editor and states:
**“Saved bootstrap layout; applies on next launch.”** It does not change provider selection.

The existing title and later-loading edit/save sequences and their independent restart
checks remain passing. Preview's **42%** is explicitly labelled as an example; actual
bootstrap and resource-loading progress come from their respective live loader sources.

### Headless checks

**52 JUnit tests passed across seven suites**, with zero failures, errors or skips. They cover
the shared geometry, bounded assets, layout validation/recovery, phase separation, import
mapping and edit history. Their XML/HTML results are in `unit-tests/`.
**These headless tests have no screenshots.** No separate visual-demo run is substituted
for their results.

## Original capture map

All paths below are relative to the one final artifact and belong to run **46610192794** /
commit **d68c9ba8bea14d8fb6ac6107ca5d7f9349dd6f3c**. Production rows bind to the exact
**241aa08b…25e1868** JAR above. Development rows identify their narrower execution scope.

| Scenario / scope | Original PNG | Meaning |
| --- | --- | --- |
| Production normal / early | `production-smoke/normal/early-custom.png` | Actual custom early provider before handoff |
| Production restart / early | `production-smoke/restart/early-custom.png` | Edited saved early layout after a new process launch |
| Production normal / cold resource load | `production-smoke/normal/cold-resource-custom-settled.png` | Actual later resource-loading overlay |
| Production normal / title | `production-smoke/normal/title-after-cold.png` | Settled title after real cold handoff |
| Production normal / bootstrap editor | `production-smoke/normal/bootstrap-editor-saved.png` | Shared handles/controls and next-launch save status; 42% is preview |
| Production normal / real reload | `production-smoke/normal/reload-resource-2-custom-settled.png` | Actual 62% resource reload, with no leaked title labels |
| Production normal / title after reload | `production-smoke/normal/title-after-reload.png` | Original corner animation and familiar title controls after reload |
| Production normal / Options return | `production-smoke/normal/title-after-options.png` | Title restored after native Options |
| Production missing / early recovery | `production-smoke/missing/early-native-fallback.png` | Native early fallback after missing asset; not custom-scene proof |
| Production corrupt / early recovery | `production-smoke/corrupt/early-native-fallback.png` | Native fallback after corrupt animation |
| Production stock / negative control | `production-smoke/stock-control/stock-negative-control.png` | Stock FML, explicitly excluded from custom-provider proof |
| Development normal / fullscreen | `client-smoke/normal/fullscreen.png` | Actual fullscreen title with anchored original fixture |
| Development normal / fullscreen return | `client-smoke/normal/windowed-after-fullscreen.png` | Windowed title after the round trip |

`INDEX.json` gives every original capture's dimensions, hash, scenario, phase, run and JAR
binding. Each production scenario includes `production-result.json`, `bootstrap-capture.json`
and a labelled `production-log-extract.txt`; selected custom providers also include their
asynchronous `bootstrap.json` milestones. The full hosted job log remains linked above.
Not every asserted action or GUI-scale combination has a dedicated PNG.

## Memory and latency: observed limits

These are software-rendered hosted observations with screenshot/observer overhead, not a
controlled benchmark or a total-process memory guarantee.

| Final-run observation | Measured value and boundary |
| --- | --- |
| First successful custom early frame after provider initialization | 728 ms normal; 529 ms restart |
| Maximum measured custom early render-tail duration | 62.717 ms normal; 35.437 ms restart; includes first-use/driver work and disproves a strict 3 ms worst-case claim |
| Early retained decoded frames at capture | 786,432 bytes (0.75 MiB) |
| Early native pixel buffers at capture | 163,840 bytes (0.15625 MiB) |
| Early GPU pixel-storage estimate at capture | 1,803,524 bytes (about 1.72 MiB); excludes driver overhead |
| Tracked early resources after close | Decoded/native/GPU counters and queued requests all zero in every selected-provider case |
| Whole production-process peak sampled RSS | 1,337,164–2,152,976 KiB, about 1,305.8–2,102.5 MiB across six cases; includes Minecraft, Java and renderer |
| Entire production scenario durations | 18.002–19.994 seconds; includes cold launch, checks, reload and Options, and editor work in normal; **not time-to-title** |
| Development normal shared decoded-frame peak | 1,572,864 bytes (1.5 MiB); excludes decoder scratch, native/GPU copies and object overhead |
| Development normal title texture step maximum | 675,974 ns (about 0.676 ms); not the early render measurement |

The shared loader retains the 8 MiB encoded-per-asset, 120-frame, 32 MiB decoded-per-asset,
64 MiB aggregate decoded, 1.5-second per-request and bounded-worker/queue limits. Early
rendering also limits its framebuffer to 4,194,304 pixels and texture storage to 64 MiB.
Cooperative preparation budgets do not bound an individual graphics-driver call. Short-run
zeroed accounting is useful cleanup evidence but is not a long-duration leak/soak test.

## Remaining limits and current-pack inputs

- **Current Unyielding migration remains partial.** The audited 1.0.14/1.0.15 exports are
  available evidence, not a read of the current active instance. They contain Teto loading
  art, not the reported newer bottom-right Miku title setup. The generic provider is fully
  usable with original/authorized local assets; current Unyielding visual fidelity is unverified.
- **Neither Drippy JAR is cleared for removal.** The existing exported selection is
  `drippy_early_window`, whose handoff resolves a class in the normal Drippy JAR. Exact installed
  binary pairs and full-pack behavior have not been tested independently. FancyMenu also owns
  multiplayer/universal layouts, branding/icons and configured global music. See the
  [loading inventory](LOADING_SOURCE.md) and [title/FancyMenu inventory](UNYIELDING_SOURCE.md).
- **Provider activation is unchanged.** The product/editor never rewrites `fml.toml`. The CI
  profiles explicitly selected `menuworks_early`; an existing Drippy selection continues to
  select Drippy. No live/TEST activation or installation is part of this delivery.
- **No third-party art is shipped.** The only bundled animation is the original orbit fixture.
  Uploaded pack art does not itself establish redistribution rights. The unmodified
  `spac.gif` is 20,620,000 encoded bytes / 201 frames / approximately 397.5 MiB decoded and
  exceeds the bounded loader. It was not silently substituted or imported.
- **Audio coexistence is unverified.** The mod adds no music engine and does not replace
  Cobblemon Music Presets. Hosted tests used null audio; the existing FancyMenu global track
  and presets mod were not exercised together. Linux's missing native narrator library also
  means spoken narration was not verified, although keyboard checks passed.
- **Platform and stress coverage is limited.** No Windows/macOS/hardware-GPU matrix,
  multi-monitor/DPI changes, exhaustive fullscreen/GUI-scale changes during the early or
  resource overlay, long memory soak, or deliberately slow early-provider decoder case was
  run. The existing controlled slow-title case exercises the shared decoder deadline.
- **Exceptional native reload and version drift remain unverified.** Missing/corrupt custom
  assets are covered; deliberately failed/cancelled Minecraft resource reloads, the loading
  F6 shortcut, and an arbitrary changed FML private/native API are not separately exercised.
  Loading/early labels use bounded original ASCII glyphs, not full Unicode/narration support.

For the exact current migration, provide a read-only relative-path archive of
`config/fml.toml`, complete `config/drippyloadingscreen/`, complete `config/fancymenu/`
(including assets, customization, universal layouts, menu registry and options), and any
externally referenced files. Include the actual current Miku asset/layout, current mod
filenames/manifest, and preferably exact JARs/hashes for both Drippy files, FancyMenu,
Konkrete, Melody and Cobblemon Music Presets. A current cold-start/windowed/fullscreen capture
with display and GUI scales resolves composition questions. Supply redistribution permission
only for art intended to ship; local user references need not be bundled. These are inputs
for further pack integration, not blockers for this original-fixture same-JAR deliverable.

Practical future editor additions would be a visible safe-margin guide and a one-click
“Fit inside this corner” command, plus align/distribute for multiple selected decorations.
They are suggestions, not features claimed by this verified build.

Earlier title and loading evidence remains linked in [SCREENSHOT_EVIDENCE.md](SCREENSHOT_EVIDENCE.md)
and was not rerun merely to repeat its captures. The final run was required for the new
bootstrap implementation and the concrete depth/capture fixes found during visual review.
All compilation, tests and game execution used the existing free hosted workflow. There was
no local build/test/client execution, paid runner, live/TEST edit or installation, mod removal,
default-branch merge, release or asset publication. The chat model was not changed.
