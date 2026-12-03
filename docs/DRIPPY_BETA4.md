# Exact beta.4 alongside the selected original Drippy early provider

## Result and exact candidate

**PASS, one cold launch, attempt 1.** [Run 47056054212](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47056054212)
at harness commit `fa53c346c9084f940968b301bc697feb5279d3f3` passed all six focused
checks in job `144079578606`. The other 12 jobs were skipped. The actual selected
Drippy early provider rendered its approved original control assets, handed off
to Drippy's resource-loading overlay, and reached the native/FancyMenu title.
Native Quit completed with client exit code 0.

| Item | Exact value |
| --- | --- |
| Product | `the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar` |
| Product bytes | 210635 |
| Product SHA-256 | `aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840` |
| Product source commit | `7e880e9871ec654ef289e010e518e55e58012e33` |
| Original product build run | `46968115043` |
| Runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1 |
| Launcher | Production `forgeclient` in the approved disposable GitHub-hosted Ubuntu 24.04 fixture |
| Evidence artifact | `menu-works-drippy-beta4-evidence-47056054212-fa53c346c9084f940968b301bc697feb5279d3f3` |

The [single original evidence artifact](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47056054212/artifacts/15694483610)
contains the exact JAR, five new original PNGs, logs, provider observations,
dependency locks and the complete previous batch with original attribution.
The downloaded ZIP is 36036848 bytes, SHA-256
`a99bdaa4ada67c2cec6b4371ef69350513c14f3fcfff0d1968d0b0e93d57bc90`.
All **672 indexed payload sizes/hashes** and ZIP CRCs were verified after download.
`DRIPPY-BETA4-INDEX.json` SHA-256 is
`54d6409fee3a1fab11ef434a8e796ee532bd38f306a8e173e57ab84539cff2af`.
The product was reused without a rebuild; its loaded archive and retained file
both matched the exact candidate hash.

## Actual provider, rendering and handoff

The observed provider was
`de.keksuccino.drippyloadingscreen.earlywindow.window.DrippyEarlyWindowProvider`,
name `drippy_early_window`, identity `14bb6047`, process 3141. Its code source was
the original pinned 3.1.5 early-window JAR listed below. Read-only observations
before and after the external X11 capture matched the process, provider object,
window and origin hash. Both observations had `running=true` and a live
`Drippy-EarlyWindow` render thread; the frame timestamp advanced from
106894294967 to 107318049795 nanoseconds. The 854×480 capture succeeded on its
first attempt, with no phase race or artificial client pause.

The untouched early PNG visibly contains the reused blue gradient, lavender
border and four cyan blocks. Read-only pixel checks found 381632 gradient,
2944 border and 4320 logo pixels. This is the original Drippy renderer, not a
stock `fmlearlywindow` image or a synthesized visual demonstration.

The same provider identity and origin persisted through handoff. Afterwards its
render thread had stopped and the early probe reported `HANDED_OFF`. The one
cold resource session used the genuine
`de.keksuccino.drippyloadingscreen.neoforge.CustomLoadingOverlay`: 120 observed
frames, including 10 before the first client tick, 9 before resource completion
and 111 after it. Sampled actual `ReloadInstance.getActualProgress()` ranged
from 0.88235295 to 1.0, with no non-finite or out-of-range samples. The native
renderer separately smooths the displayed bar, so a completion capture need
not show a visually full bar.

Menu Works custom resource frames remained **zero**, as expected with no saved
Menu Works loading layout or opt-in. The later captures therefore show Drippy's
default/native appearance, not Menu Works custom loading artwork. No custom
title or loading layout was created. The final image shows the native title,
FancyMenu toolbar, accessible standard controls and Menu Works shortcut. Quit
was exercised through the existing native button callback; this case does not
claim new physical pointer or keyboard evidence. No separate resource reload
was requested.

## Five original captures

All files below are under `drippy-menuworks/` in this artifact. All five were
visually inspected after download. The early image is an external X11 window
capture; the other four are original full Minecraft render-target captures
after the outer `GameRenderer.render` boundary.

| File | Scenario | SHA-256 |
| --- | --- | --- |
| `original-drippy-early.png` | Original selected Drippy early window with the approved procedural assets | `9feef2cf1c11f5c8bf91b0b4255871678d916650dd0d55342e82dc909a306627` |
| `cold-resource-first.png` | First captured genuine Drippy cold resource overlay | `e572c9c16ea3a87bf7c5f62efd9c7321841cbba669ff03d57a666c7990490a00` |
| `cold-resource-settled.png` | Later frame of that same cold loading session | `25daaf87821c6f58ac547b9e82b9bf81282b205b5d54477be628496615de1fdc` |
| `cold-resource-done.png` | Resource completion observed in that session | `ad8e2e6132ecaac0aefb53b983e9ca47ee894c00f289d71d17b6871e0051186f` |
| `native-title-after-cold.png` | Native/FancyMenu title after the cold handoff | `61e4f60c038c02c3e9e9d8b99fd7ce3ea4c8374e3d8bfee76ae0546fb04169f0` |

## Retained components and reused control

All five original dependency binaries were verified before launch and after
Quit. No component was removed, replaced, patched or newly introduced.

| Retained dependency | SHA-256 |
| --- | --- |
| Drippy Early Window 3.1.5, MC 1.21.1 NeoForge | `7ea6fd30ccb87a6532c66af5472e7d8dccd1d66da944081fda8050701e232870` |
| Drippy Loading Screen 3.1.5, MC 1.21.1 NeoForge | `f1fcb6cf3cbc7a6055fed0912bf284a7c455a0830de42460943fc5e130072759` |
| FancyMenu 3.9.12, MC 1.21.1 NeoForge | `fd0f446c22bb42a0a3ac5cbdcb614abcba5a70f99e2a0cda6556a8efad2859a5` |
| Konkrete 1.9.9, MC 1.21 NeoForge | `791c5538751dd3015ef3a2ce92d98719e1a28a48ebbd817b78506771256654cd` |
| Melody 1.0.10, MC 1.21 NeoForge | `6b973a4564703c531fc0eae09db08b07a38091e0a743c687b8d2049457e84871` |

The existing original control background and logo were reused byte for byte,
with SHA-256 `5b09e02753b5e9fdcc0b516bf10c32c7628d46c4d32aa8e44384fadb7a552985`
and `b0fe5193619882c6031cffabbc5992b91a4b946bd5010a71ff05e16255159e30`.
Only the previously approved disposable Drippy options template was used.
No private layouts, music or third-party pack artwork were copied.

`control-comparison.json` preserves the original `drippy-baseline` from run
46811958782 (8 checks passed with Menu Works absent; that historical run failed
in a different case) and the beta.2 alongside control from run 46816977913
(11 checks passed). Neither control was rerun. The prior exact beta.4 saved-title
run 47051023308 retained the provider setting but had no early capture/probe;
this new observation closes that specific missing beta.4 evidence.

## Limits

This establishes selected-original-provider coexistence for the approved
synthetic fixture and exact beta.4, not private Unyielding layout parity,
loading-mod removability or full replacement. It adds no new Menu Works-selected
provider, custom GIF, editor, resize, audio, gameplay or reload matrix results;
their earlier evidence retains its own run and candidate attribution. No
headless check is presented as a screenshot. No live/TEST profile or user PC was
used, and no product changes, merge, release or publication were made.
