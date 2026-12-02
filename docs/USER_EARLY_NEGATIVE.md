# Exact beta.4 malformed user GIF: rendered native recovery

## Scope

The valid local GIF and both loading phases passed in
[46986241865](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46986241865).
That run's missing/corrupt transactions were headless. This check adds only the
missing rendered negative path: one malformed custom GIF in one real cold launch.
Existing branch/run state and open issues/PRs had no active or assigned equivalent
check at preparation. The original passing and historical evidence is reused.

The product is reused without rebuilding:
`the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar`, 210635 bytes, SHA-256
`aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840`.
Its build/source commit remains `7e880e9871ec654ef289e010e518e55e58012e33`,
from run 46968115043. Only disposable fixture/observer code is compiled.

The prior bootstrap and later loading layout bytes are copied unchanged. The
existing local reference `ci/user-early.gif` now contains 13 original synthetic
bytes: `47494638396120002000810000`. This is a GIF89a header and 32-by-32 logical
screen descriptor that declares a four-color global table but is deliberately
truncated before that table and all image blocks. No private or third-party
layout, art or music is used. The input is not added to the product.

The production `forgeclient` fixture remains Minecraft 1.21.1 / NeoForge 21.1.249 /
Java 21 on standard GitHub-hosted Ubuntu 24.04. FancyMenu 3.9.12, Drippy early-window
3.1.5, Drippy runtime 3.1.5, Konkrete 1.9.9 and Melody 1.0.10 remain at their
approved hashes. Each focused job permits one cold attempt. After the diagnosed
observer failure below, one bounded confirmation changes only the observer's
negative-case timing gate. There is no valid-file/headless/built-in case rerun,
new reload or toolbar exercise, or original Drippy control rerun.

## Required evidence

The selected provider must be the actual `menuworks_early` object from the exact
beta.4 JAR, with its hook installed once. Normal `imageio` must discover the GIF
reader and reject the malformed file through an I/O error, within the unchanged
1500 ms queue-inclusive deadline. An unrelated error, timeout, absent file,
alternate provider or unexpectedly successful custom render does not pass.

Read-only live samples must show native early frames continuing after rejection,
zero custom early/handoff frames, zero first-custom timestamp, no custom renderer,
and zero retained decoded, GPU, staging or queued-asset resources. Two live samples
from the same process/provider bracket an untouched external X11 screenshot.
The PNG must show the pinned native red background and bright native status pixels,
with none of the custom backdrop pixels, cyan fixture pixels or distinctive
far-right amber border pixels. The native NeoForge fox may occupy the opposite
edge; its original pixels are neither removed nor mistaken for our custom image.
These pixel checks accompany the zero-custom-frame/resource checks rather than
claiming every coincidentally similar native color is custom output.

The expected rejection mode is an observer-only option, restricted to this local
file/cold fixture. It does not replace the provider, inject a product failure,
change a decoder deadline, transform classes or pause the game. Default positive
assertions are preserved. The real malformed input causes any product failure.

The same process must hand off, show actual native progress before resource
completion and visibly render the later custom resource overlay, reach settled
native/Fancy title controls and execute native Quit with exit code 0. For this
recovery case, the custom pixel proof may occur in the real completion/fade
interval; its original `reloadDone`, raw progress and custom frame counts remain
recorded. This does not claim pre-completion custom rendering when it did not
happen. Positive/timing cases retain their stricter pre-completion assertions.
After exit, all retained dependency/product/input/layout
hashes must still match. The one named evidence artifact includes exact product,
13-byte input, original current captures/logs, and unchanged prior evidence with
its original candidate/run/status. No product or dependency binaries are modified.

## Original observer failure and bounded correction

[46989735182](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46989735182),
harness `862655c9ede37846165782d39518a3722afcba21`, failed. Its original artifact
`15663193250` and index remain `INCOMPLETE_OR_FAILED`; they are carried forward
without changing their original bytes or status.

The genuine selected `menuworks_early` provider rejected `ci/user-early.gif`
through `imageio`/`EOFException` in 305.262 ms, within its unchanged 1500 ms bound.
Its original external native-window capture and live samples show 144 native
early frames, zero custom early/handoff frames, no custom renderer, and zero
retained/GPU/staging/queued resources. Native red/status pixels are present;
the fixture's checked custom colors are absent. Provider identity and the exact
beta.4 JAR match through handoff.

The later overlay recorded nine pre-completion native frames and 108 custom
frames during completion, with no reload failure. Original `cold-resource-done.png`
shows the custom overlay with the truthful status "Resources ready - finishing";
`failure.png` shows the settled native/Fancy title. The observer's earlier
`verifySession` gate nevertheless demanded three custom frames **before**
completion and threw before invoking native Quit. Exit code 1 is therefore an
observer failure, not evidence of a game crash or a successful Quit action.

Inspection of unchanged `LoadingScenes` confirms that native loading remains
available while its asynchronous decoration prepares; its custom layer may then
draw during the native completion interval. The negative-case observer is
corrected to require native in-progress observations and actual later custom
pixels, preserving capture timing and the positive case's stricter timing gate.
No deadline, product bytes, fixture input/layout, dependency, launcher, or title
behavior changes. One bounded confirmation verified the previously unreached
title controls/Quit checks. No additional retries were made.

## Result

**PASS — the rendered malformed-local-GIF recovery gap is closed for the exact
unchanged beta.4 candidate.** The observer-corrected run was
[46991138110](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46991138110),
attempt 1, harness `f48879d4b05a7c76f97444b85afe9d104860609e`.
Its original [job/log 143858132675](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46991138110/job/143858132675)
and [artifact 15663139299](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46991138110/artifacts/15663139299)
contain the result. All nine unrelated jobs were skipped. The product was not
rebuilt; its filename, 210635-byte size and SHA-256 above are unchanged.

The one named consolidated artifact is
`menu-works-user-early-negative-evidence-46991138110-f48879d4b05a7c76f97444b85afe9d104860609e`.
Its original ZIP is 33836794 bytes, SHA-256
`29e8c0cdb5444dfb86afc065cf5ee12b992129c25162e80e231f84f3ebb4c249`.
All 603 indexed payload sizes/digests and ZIP CRCs were verified after download;
the original index SHA-256 is
`12cd35f7db33b705e435ccd55c87a6b74425382a09c7c0c07d818be64c64dd2e`.
It contains six new untouched captures, the exact candidate, original logs and
reports, and unchanged prior evidence under
`previous-malformed-46989735182/`, including that run's failed status and the
nested previously passing valid-user/historical batch.

| Observation | Actual result in 46991138110 |
| --- | --- |
| Candidate/runtime | Exact beta.4 hash; Minecraft 1.21.1, NeoForge 21.1.249, Java 21.0.13.1; original production `forgeclient` on free GitHub-hosted Ubuntu 24.04 |
| Malformed local input | Unchanged user layout references `ci/user-early.gif`; 13 synthetic bytes, SHA-256 `88bf2b6448e629ff65e51c2917f61c0e37799b5e4eb4fc990a906a341b7d3f43` |
| Actual early provider | `menuworks_early`, `BootstrapWindow`, exact candidate origin, one hook/initialization; same actual provider object through handoff |
| Normal decoder rejection | `imageio` / `IIOException`, root `EOFException`; request 533.038 ms including 4.543 ms queue time, within unchanged 1500 ms deadline; whole layout/asset transaction 561.634 ms |
| Native continuity | 138 native early frames and eight native handoff frames; genuine native-window capture bracketed by same-process/provider samples |
| No stale early decoration | Zero custom early/handoff frames, zero first-custom timestamp, absent custom renderer, zero retained/GPU/staging/queued resources; checked custom background/cyan/far-right amber pixels all zero |
| Original native pixels | 399644 native-red and 8664 bright native-status pixels; screenshot unchanged |
| Later loading | 117 actual frames, nine before resource completion, finite raw progress 0.85294116 to 1.0, no reload failure; 102 later custom frames during completion/fade, zero before completion |
| Later custom capture | Actual frame 18, `reloadDone=true`, real "Resources ready - finishing" status, 528 bright fixture pixels; this is explicitly completion-interval evidence |
| Title and exit | Settled original `TitleScreen` with FancyMenu toolbar; native Singleplayer/Options/Quit available; actual native Quit callback invoked and client exit code 0 |
| Retained inputs | Both Drippy 3.1.5 components, FancyMenu 3.9.12, Konkrete 1.9.9, Melody 1.0.10, exact product, local input and all supplied layout bytes still match approved hashes after exit |

### Original captures in the artifact

These are actual frames from run 46991138110 and the exact beta.4 candidate, not
mockups, stock provider proof, or screenshots of the earlier headless checks.

| File under `cold-malformed-user/` | Scope | SHA-256 |
| --- | --- | --- |
| `malformed-user-early-native-fallback.png` | Genuine selected-provider early window after expected decoder rejection | `f89f3f1112051b40d570bd9d24b767c45b089a784728f29b71e0444be63e346f` |
| `cold-resource-menuworks-settled.png` | Visible later custom overlay in the actual completion/fade interval | `1a165dc30856dd86cc569f5d54431f299ab84774b7b80cc06a2847c879a76e10` |
| `native-title-after-cold.png` | Original title and FancyMenu toolbar before native Quit | `4b29baaecaa5b1955d22c04d00a26f846b1bda07b7cf6ddff0478b849ef323c5` |

`cold-resource-first.png`, `cold-resource-settled.png` and
`cold-resource-done.png` preserve the native loading frames while later assets
were preparing, with their actual progress/completion metadata in
`drippy-result.json`. The complete artifact is the evidence source; no screenshot
alone proves provider identity or process exit.

This closes only the malformed custom-GIF rendered recovery case. The earlier
valid-file, shipped-asset, toolbar and headless checks were reused without reruns.
Missing-file rendered cold launch, private Unyielding layouts/assets/music,
Windows/DPI, and full FancyMenu/Drippy parity remain outside this check. Native
Quit was exercised through its actual button callback, not a new pointer test.
No loading mod is recommended for removal. No product fix was needed, and no
TEST/live/PC launch, merge, release or deployment occurred.

The separate exact-beta.4 configured-file-missing cold case subsequently passed
in [46994092636](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46994092636);
its own evidence and limits are recorded in [USER_EARLY_MISSING.md](USER_EARLY_MISSING.md).
That follow-up does not rerun or relabel the malformed-GIF evidence above.
