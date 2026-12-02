# Own controls below FancyMenu's toolbar

The beta.3 candidate implements the reported overlap fix for Menu Works' heading
and title shortcut beside the retained FancyMenu toolbar. **PASS for the scoped
native click/resize regression:** the existing hosted
[run 46946587728](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46946587728)
completed successfully at harness commit
`32c694045c5b13e719424f3b3f150c60347bf900` on `feature/title-editor`.
All nine targeted checks passed, eight new original in-game captures were
produced, and the client exited with code zero. This result was harvested from
the existing run; no additional trigger, rebuild or runtime exercise was needed.

The exact tested candidate is
`the-menu-works-neoforge-1.21.1-0.3.0-beta.3.jar`, 195141 bytes, SHA-256
`89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e`.
Its product source/build commit remains
`03401e489396894a8f93d75aaed1fffffb80705e`.

## Consolidated original evidence

The successful run's named artifact is
[menu-works-toolbar-evidence-46946587728-32c694045c5b13e719424f3b3f150c60347bf900](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46946587728/artifacts/15643475151).
The original ZIP is 29633096 bytes, SHA-256
`f8cf8d1c1dc35a91868391fcd1246f54d6711ccb7e3b0ac1547a93c1c29cf60d`.
All 479 indexed payload sizes and hashes were verified after download.
`TOOLBAR-INDEX.json` SHA-256 is
`8d2e120983cd1c9bbf667c1a65eab8996a390b4d02591f511c3dcce4c7cdb500`.

The eight new captures are in `toolbar-safe-area/`, each accompanied by a
`.capture.json` identifying the run, harness commit, product commit and JAR hash:

| Original PNG | Actual scenario |
| --- | --- |
| `title-shortcut-windowed.png` | Native title shortcut, 1280x720, GUI scale 3 |
| `editor-heading-windowed.png` | Editor entered through an actual title shortcut click |
| `editor-rotate-after-resize.png` | Native resize to 1024x768 and actual Rotate click, GUI scale 3 |
| `preview-banner-after-resize.png` | Actual Preview click after resize |
| `editor-undo-after-resize.png` | Actual canvas drag followed by Undo click |
| `title-shortcut-after-resize.png` | Native title and usable shortcut after editor exit at 1024x768 |
| `title-shortcut-gui-one.png` | Native Video Settings clicks changed GUI scale to 1 |
| `editor-gui-one-after-resize.png` | Actual shortcut entry and Rotate click at GUI scale 1 |

These are unchanged framebuffer captures after complete `GameRenderer.render`,
without cropping, annotations, synthetic rendering or a separate visual demo.
`outcome.json`, `native-actions.json`, `observer-result.json`, the capture
sidecars and allowlisted logs retain the matching native-input and state evidence.
Archive/headless checks have logs/results and no screenshot. The artifact also
preserves 218 older beta.2 captures, including one explicitly failed diagnostic,
with their original run attribution; they are not new beta.3 runtime evidence.

## Earlier attempts and cancellation cause

The previous record was written before GitHub exposed the two harness runs.
[Run 46946337126](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46946337126)
at `e8e5c7aadd89397ae920b11dbecc80e7cd217d67` was cancelled. Its public workflow
and job annotations state:

> Canceling since a higher priority waiting request for menu-works-refs/heads/feature/title-editor exists

The workflow uses that branch concurrency group with `cancel-in-progress: true`.
The later green run was created at 19:02:28 UTC; the cancelled job logged
`The operation was canceled` at 19:02:41 UTC on 2026-12-02. This is a concurrency
cancellation, not an observed native-click assertion failure.

The cancelled attempt's
[partial artifact 15640762726](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46946337126/artifacts/15640762726)
is 27079209 bytes, SHA-256
`2589ec1680e813567e06bbc2000b6047a5da80962d214229c13c189d18a4a04f`.
All 460 indexed payload sizes and hashes were verified. Its package comparison
passed and its product hash matches the tested candidate, but there are **zero**
new captures, no scenario outcome and no native input events. Its last observer
state still had Drippy's later loading overlay over the title. It is incomplete
diagnostic evidence and is not counted as a passing visual test.

The original build artifact is
[menu-works-toolbar-evidence-46941167643-03401e489396894a8f93d75aaed1fffffb80705e](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46941167643/artifacts/15640510133).
Its ZIP is 27048263 bytes, SHA-256
`d00ed3625560caad7ce265464155e4bfcd4c4415bfe451a502c4af814f38325c`;
all 450 indexed payload sizes/hashes were checked after download. Its 218
original captures are reused beta.2 evidence, including one explicitly failed
diagnostic, with their original run attribution. It contains **zero** new
beta.3 screenshots. Archive/headless checks have logs/results, not screenshots.

## Scope

Only our heading, editor toolbar, preview banner and title chrome receive a top
inset. The editor's existing canvas transform uses the resulting available area;
its layout coordinates, anchors and stored draft are unchanged. No title or
loading backdrop, renderer, early provider, loading overlay, asset or music
engine is edited. FancyMenu, both Drippy components, Konkrete and Melody retain
the exact pins in `DRIPPY_CONTROL_SOURCE.md`.

The inset reads FancyMenu's public `MenuBar.PIXEL_SIZE` and `getRenderScale()`
without a compile-time dependency, registration, mutation or copied code. The
approved source is [FancyMenu 3.9.12 at ad3fa9c](https://github.com/Keksuccino/FancyMenu/blob/ad3fa9c769f92f595ab62eff02ab8db2221b6341/common/src/main/java/de/keksuccino/fancymenu/util/rendering/ui/menubar/v2/MenuBar.java).
Its logical toolbar height is 28; its render scale compensates for Minecraft's
GUI scale. This means the default 35-physical-pixel toolbar needs different GUI
insets at scale 1 and scale 3. Reserving the same space when its toolbar collapses
or hides avoids moving our controls during those operations. With FancyMenu
absent, the inset is zero. If its optional API becomes unavailable, a safe
conservative reservation covers the pinned release's largest UI scale without
preventing title entry. That fallback is not separately runtime-tested here.

## Focused hosted verification

The one installable candidate was built on standard `ubuntu-24.04` in
[run 46941167643](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46941167643),
source `03401e489396894a8f93d75aaed1fffffb80705e`. Its successful package check
records 195141 bytes and SHA-256
`89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e`.
That run stopped at the strict nested-class comparison before starting Minecraft;
it has no new in-game screenshots. The continuation reuses this exact JAR and
compiles only the disposable read-only observer. The target remains Java 21,
Minecraft 1.21.1 and NeoForge 21.1.249, using the existing production `forgeclient`
launcher fixture, with the retained Drippy provider configured. No new provider
selection or cold-window claim is made.

In the successful run, external XTest input actually clicked the title shortcut,
Rotate, Move, Preview and Undo after an X11 resize from 1280x720 to 1024x768.
The editor instance and full draft survived resize. An actual drag in the shifted
canvas changed the original orbit's position; the Undo click restored the full
draft hash `4b5e06b9bf614774442d0faf73bf65c97cd8631eee295b0dd5cb2908eae5cc00`.
The restored orbit retained 16-unit right/bottom reference margins, a 1:1 shape,
safe viewport fit and no overlap with the title buttons. Native Options/Video
Settings clicks changed GUI scale from 3 to 1, followed by successful title
shortcut and Rotate clicks. Actual Quit Game input exited with code zero;
no Menu Works layout was saved.

FancyMenu's toolbar was independently observed as visible and expanded. Its
physical height was approximately 35 pixels. Our heading/shortcut began at
physical Y=51 at GUI scale 3 and Y=40 at GUI scale 1. The original captures
visibly show that clearance. Runtime metadata confirms Minecraft 1.21.1,
NeoForge 21.1.249, Java `21.0.13.1+2-LTS`, FancyMenu 3.9.12,
Drippy Loading Screen 3.1.5, Konkrete 1.9.9 and Melody 1.0.10. The approved
3.1.5 Drippy early-window JAR also remained in the disposable fixture and was
hash-checked. The supported `forgeclient` launcher ran on standard hosted
`ubuntu-24.04`; observation deliberately began at the settled title.

The recorded whole-client peak RSS was 1637068 KiB and the scenario took
44222 milliseconds including observer/input waits. These are not mod-only
allocation or latency measurements. No new cold-provider, reload, audio or
full compatibility matrix was run. Alternate FancyMenu UI sizes, the optional
API fallback and Windows/DPI behavior were not exercised in this targeted case.
Private Unyielding layouts and assets remain outside this fixture; this is not
proof of complete FancyMenu or Drippy replacement/parity.

The packaged comparison allows the three changed control classes, the new
safe-area helper and version metadata to differ from beta.2. For nested classes
of the changed controls only, it parses the classfile and normalizes **only source
line numbers** in `LineNumberTable`; all other bytes must match, including the
executable bytecode and other metadata. This resolves the original over-strict
comparison without overlooking behavioral changes in those nested classes.
Every other unpacked entry must be byte-identical, including bootstrap/loading
classes, shared geometry, renderer and original orbit art. Prior evidence from run
46934142009 is copied unchanged with its beta.2 and original-run attribution;
it is not presented as new beta.3 runtime evidence. No repeated full matrix,
audio or headless suite is scheduled. Headless archive checks have logs/results
and no screenshot.

No private Unyielding configuration/art/music is imported, no user profile is
modified and no existing mod is removed. Hosted artifacts contain the product,
original captures, allowlisted logs and provenance, not dependency/observer
JARs, complete fixture profiles, player data or credentials.
