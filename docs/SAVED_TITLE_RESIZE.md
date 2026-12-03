# Exact beta.4 saved title on native resize

**PASS — the saved-title resize gap is closed for the unchanged exact beta.4
candidate with FancyMenu and both Drippy components retained.** One focused
production client passed on attempt 1. No product fix, rebuild or retry was needed.

The previous native resize captures were beta.2/beta.3 unsaved editor drafts;
the beta.4 loading captures reached the native title without saving a custom
title. Those results were reused with their original scope. Active work, branch
state and equivalent evidence were checked before the new focused job started.

## Exact candidate and hosted result

- Product: `the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar`, **210635 bytes**.
- SHA-256: `aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840`.
- Product source: `7e880e9871ec654ef289e010e518e55e58012e33`, original build run
  46968115043; the production module's actual loaded archive was also hashed.
- Verification harness: `a1ea8472c101773d5d0f4132f45480028195f874`.
- Hosted run: [47051023308](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47051023308), attempt 1.
- Original job/log: [144062688210](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47051023308/job/144062688210).
- Named evidence artifact: [15692103645](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47051023308/artifacts/15692103645),
  `menu-works-saved-title-evidence-47051023308-a1ea8472c101773d5d0f4132f45480028195f874`.
- Original ZIP: **35275915 bytes**, SHA-256
  `0157a31ce2c6e506246153d3400eaca56cc0c46d21e1045cb18ab1e5b48cb4a4`.
- `SAVED-TITLE-INDEX.json` SHA-256:
  `f56c6d458abeaef06baf6d06cae26efe89ae883c697c385b2c09c0e4014f5bc5`.

The downloaded original ZIP passed CRC verification and all **651 indexed
payload sizes and hashes** matched. All five new untouched in-game captures
were visually inspected. The artifact contains the exact JAR, current native
input/capture/persistence reports and original log extract. The complete previous
627-payload batch from 46994092636 is preserved under
`reused-batch-46994092636/`, retaining each historical run, candidate and status.
No previous passing exercise or unrelated job was rerun; all eleven other jobs
in this run were skipped.

Runtime was Minecraft **1.21.1**, NeoForge **21.1.249**, Temurin
**21.0.13.1+2-LTS**, production `forgeclient`, standard free GitHub-hosted
Ubuntu 24.04 with the existing disposable Xvfb/software-GL fixture. Only the
read-only input observer was compiled. The product was reused byte for byte.

## Observed user path

Actual XTest input clicked the native title's **Menu Works** shortcut, selected
the original demonstration's corner animation and nudged it left with
Shift+Left. The editor therefore saved a distinct document, with offsets
`x=-26`, `y=-16`, through **Save** and the existing **Use this title screen?**
confirmation. The harness and observer did not write the title layout or invoke
game input handlers.

The same real title screen was resized by the X11 window-size request from
1280×720 to 1024×768 at GUI scale 3. Actual pointer clicks then opened native
Options, returned via Done, reopened Edit, returned with Escape and activated
Quit Game. The client exited normally with code 0. Read-only mixins recorded the
actual keyboard/mouse callbacks; the 31 external input/window commands and
capture sidecars are included.

| Observation | Before resize | After resize |
| --- | --- | --- |
| Physical framebuffer | 1280×720 | 1024×768 |
| GUI viewport | 427×240 | 342×256 |
| Requested / actual GUI scale | 3 / 3 | 3 / 3 |
| Title object identity | 1015278026 | 1015278026 |
| Right / bottom margin in reference units | 26 / 16 | 26 / 16 |
| Animation width / height ratio | 1 | 1 |
| Resolved animation size in GUI units | 48×48 | 38.475×38.475 |
| Observed animation frame | 2 | 5 |
| FancyMenu toolbar | Visible, expanded, approximately 35 physical pixels high | Same |

The animation remained inside the safe viewport without intersecting title
action bounds. Own title controls were inside the viewport and below the
retained toolbar. The saved document's semantic hash stayed
`72e177eeaf8c44a8632a592b8de0672555278ad5562f35c1d58b06f935821aab`;
its on-disk bytes stayed
`ce2ed492f93fe458f8d03a14c7895ce5ca2581bab15c7cea4c8e7633020c0b1b`
through resize, navigation, clean editor reentry and shutdown. Reopened editor
state had `dirty=false` and the exact saved draft. The small animation keeps
its reference-space margin while scaling with the viewport; this is not a
claim of identical physical pixel margins across different viewport scales.

All five approved legacy JARs were verified before launch and after Quit:
FancyMenu 3.9.12, Drippy Early Window 3.1.5, Drippy Loading Screen 3.1.5,
Konkrete 1.9.9 and Melody 1.0.10. Exact names, sizes and hashes are recorded in
`retained-dependencies.lock.json` and
`saved-title-native-resize/persistence-and-retention.json`. The existing fixture's
`drippy_early_window` configuration and FancyMenu options were unchanged. Saving
the title created neither a bootstrap layout nor a resource-loading layout.

## Original capture map

All files below are under `saved-title-native-resize/` in the named artifact.
Each has a `.capture.json` with the exact run, harness/product commit, JAR hash,
process, frame, viewport, actual input counts and original PNG hash. Captures
come from the complete game's final framebuffer without cropping, annotations,
replacement rendering or a separate visual demo. All five belong to process 3301.

| Original PNG | Frame | Observed scope |
| --- | ---: | --- |
| `saved-title-1280x720.png` | 242 | Newly saved custom title, original animation and retained expanded FancyMenu toolbar |
| `saved-title-1024x768.png` | 269 | Same title after actual native 4:3 resize, square animation and accessible controls |
| `native-options-after-saved-resize.png` | 301 | Native Options opened by the resized title's actual pointer action |
| `saved-editor-reopened-1024x768.png` | 363 | Exact saved draft reopened through Edit, clean state and heading below FancyMenu |
| `saved-title-return-1024x768.png` | 393 | Saved title restored after editor Escape, immediately before final native Quit |

Whole-client observation took 42054 ms, including startup and input/capture
waits, with sampled peak RSS 1362760 KiB. These are fixture measurements rather
than mod-only memory or latency benchmarks.

## Remaining scope limits

This is one saved-title 16:9-to-4:3 native resize at GUI scale 3, using the
original packaged demonstration. It does not newly prove a second-process
restart, fullscreen round trip, other GUI scales, Windows/DPI/physical-driver
behavior, gameplay, every menu action, audio or either loading phase. Prior
results retain their actual attribution. No new headless suite was run and
headless evidence has no screenshot.

Private Unyielding layouts, Miku art and music configuration were not imported.
No FancyMenu/Drippy removal or full replacement parity is claimed. Existing
loading/editor behavior and both Drippy components remain unchanged; no user
PC, TEST/live profile, merge, release or install outside the approved disposable
hosted fixture was involved. Player/world files, private assets, credentials
and dependency/observer JARs are excluded from the evidence artifact.
