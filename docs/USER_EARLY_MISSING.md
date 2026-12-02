# Exact beta.4 configured animation file missing at cold launch

## Distinct remaining evidence gap

The exact beta.4 valid user GIF passed in run 46986241865; its missing-file
transaction was headless, with no screenshot. Rendered malformed-GIF recovery
passed in run 46991138110. Historical rendered missing-file captures belong to
beta.1/beta.2 and do not establish this exact candidate's behavior. Those results
are reused without rerunning their cases. Branch/run state and open issue/PR
inventory were idle with no equivalent assigned check at preparation.

This check adds one real cold launch with the approved synthetic user layout
unchanged and its configured `ci/user-early.gif` absent. A fresh disposable profile
is created; no animation is copied into that path and no existing file is deleted.
Both absence-before-launch and absence-after-exit are recorded. The normal loader
must report `NoSuchFileException` at `input-read` within its unchanged 1500 ms
queue-inclusive deadline, before reader discovery or pixel decoding. A malformed
file, timeout, alternate provider or unexpectedly successful load does not pass.

## Exact package and preserved scope

- Product: `the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar`, 210635 bytes.
- SHA-256: `aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840`.
- Product source/build commit: `7e880e9871ec654ef289e010e518e55e58012e33`, run 46968115043.
- Reused evidence: run 46991138110, artifact 15663139299, index SHA-256
  `12cd35f7db33b705e435ccd55c87a6b74425382a09c7c0c07d818be64c64dd2e`.
- Runtime: Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21, genuine production
  `forgeclient` on standard free GitHub-hosted Ubuntu 24.04.
- Exact retained dependencies: FancyMenu 3.9.12, both Drippy 3.1.5 components,
  Konkrete 1.9.9 and Melody 1.0.10, using existing approved sizes and hashes.

The product is neither changed nor rebuilt. Only the disposable observer is
compiled. Its new missing-file option requires the existing explicit local-file,
expected-failure cold fixture. Default valid/malformed observer behavior remains
unchanged. No product deadline, loading backdrop, title/editor control, legacy
dependency or launcher behavior is modified.

## Required original evidence

Actual selected-provider identity and origin must match `menuworks_early` from
the exact candidate, with its hook installed once. Live samples must show native
early frames continuing after the expected missing-file failure, zero custom
early/handoff frames, no custom renderer, and zero retained/GPU/staging/queued
decoration resources. The existing read-only pixel checks require native status
pixels and absence of the fixture's custom colors in an untouched external X11
capture bracketed by same-process/provider samples.

The same process must complete handoff, retain actual native resource progress,
reach the original title with active native Singleplayer/Options/Quit controls,
invoke the native Quit button callback and exit with code 0. Later overlay pixels
retain their actual raw progress and `reloadDone` state; custom visibility during
completion is explicitly labeled. No new pointer, editor, reload, audio, valid-GIF,
malformed-GIF, built-in or original Drippy-provider case is run.

After exit, all five dependency JARs, the exact product and supplied layout bytes
must still match, and the configured animation path must remain absent. One
named artifact consolidates original current captures/logs, the exact JAR and
unchanged prior evidence with its original run/candidate/status. Private assets,
player data, credentials and dependency/observer binaries are excluded.

## Result

**PASS — the distinct rendered configured-file-missing case is closed for the
exact unchanged beta.4 JAR.** Only one cold launch was attempted; it passed on
attempt 1. No product fix, rebuild or retry was needed.

- Hosted run: [46994092636](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46994092636).
- Harness commit: `d14773420580c63781beec8f1bd066e10dfc437c`.
- Original job/log: [143868649774](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46994092636/job/143868649774).
- Evidence artifact: [15665767972](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46994092636/artifacts/15665767972),
  `menu-works-user-early-missing-evidence-46994092636-d14773420580c63781beec8f1bd066e10dfc437c`.
- Original ZIP: 34605283 bytes, SHA-256
  `97d3d8ede2b5a090f135e34b2ba24a905d0dbf788f7cbb0f61b95ae94a15bb20`.
- Original index SHA-256:
  `28ba1c79e405b9201981a9d8bc5c83ad9400a4a8f307a384666ddd4506e67265`.

All 627 indexed payload sizes and hashes, plus ZIP CRCs, were verified after
download. The one named artifact contains six new untouched captures, the exact
candidate, original selected diagnostics/logs and unchanged prior evidence under
`reused-malformed-46991138110/`. Historical candidates, original failed statuses
and previous positive/headless evidence keep their original scope. All ten
unrelated jobs, including valid and malformed user GIF cases, were skipped.

| Observation | Actual result in 46994092636 |
| --- | --- |
| Configured file absent | `config/themenuworks/assets/ci/user-early.gif` absent before JVM start, at the in-game check and after exit; no file supplied, created or deleted |
| Layout unchanged | Early SHA-256 `b586a5f44dd18e2fad44e456a6b75be80e6407766105b6114bfbf0fcef59052e`; later SHA-256 `e336e782f6152bbdb1b29f3d1f70f046fda23c1f9fd15537eb1f76343dcced60` |
| Actual provider | `menuworks_early` / `dev.anya.themenuworks.bootstrap.BootstrapWindow`, exact beta.4 origin; one hook/initialization and unchanged selected object through handoff |
| Bounded missing-file path | `NoSuchFileException` at `input-read`; request 3.488 ms including 3.004 ms queue time, below unchanged 1500 ms bound; complete layout/asset transaction 38.643 ms |
| No image decoding | Input read did not complete; reader discovery and pixel decoding were not entered. This is absent-file handling, not malformed-image rejection |
| Native continuity | 158 native early frames and nine native handoff frames; genuine external early-window capture succeeded on its first capture attempt |
| No stale custom output | Zero custom early/handoff frames or first-custom timestamp; no custom renderer; zero retained/GPU/staging bytes or queued requests |
| Actual fallback pixels | 400440 native-red pixels and 7784 bright native-status pixels; checked custom backdrop/cyan/far-right amber counts all zero |
| Later loading | 113 actual frames, nine before completion, finite raw progress 0.85294116 to 1.0, no reload failure; 104 custom completion/fade frames, none before completion |
| Title and Quit | Settled original title with FancyMenu toolbar; native Singleplayer/Options/Quit active and visible; actual native Quit button callback invoked, client exit code 0 |
| Exact environment | Minecraft 1.21.1, NeoForge 21.1.249, Java 21.0.13.1; approved production launcher and free hosted Ubuntu 24.04 fixture |
| Retained components | Both Drippy 3.1.5 JARs, FancyMenu 3.9.12, Konkrete 1.9.9, Melody 1.0.10, exact product and supplied layouts matched their approved bytes after exit |

### Original current-run captures

All six originals are under `cold-missing-user/` in the artifact. These three
capture the requested path; provider selection and normal process exit are also
established by their accompanying original reports, not by screenshots alone.

| File | Actual phase | SHA-256 |
| --- | --- | --- |
| `missing-user-early-native-fallback.png` | Genuine selected-provider window after absent-file failure | `007a7db47cab0eb51cde2145d391059d8d0b36dbd25f48531ce574d8352b9e51` |
| `cold-resource-menuworks-settled.png` | Later custom layer, frame 12, actual progress 1.0 and `reloadDone=true` | `1a165dc30856dd86cc569f5d54431f299ab84774b7b80cc06a2847c879a76e10` |
| `native-title-after-cold.png` | Settled original title/FancyMenu toolbar before native Quit | `464f0088336657754ec2572df04a633ea9ac502cbcedce0c73438861248e0fe2` |

The earlier `cold-resource-first.png` and `cold-resource-settled.png` record native
loading before resource completion; `cold-resource-done.png` records the real
completion boundary. The custom screenshot is explicitly completion-interval
evidence, not proof of pre-completion custom rendering. The original later
animation image can have identical pixels to another run at the same animation
frame; its new capture report retains this run's actual frame/timing provenance.

The whole disposable client was observed for 19.887 seconds through exit; peak
sampled RSS was 1550020 KiB for the whole JVM, not a per-mod measurement or hardware
performance guarantee. No headless, valid/malformed GIF, toolbar, audio or separate
reload matrix was repeated. Native Quit used the existing button callback; this
was not a new pointer test. Private Unyielding layouts/assets/music and full
FancyMenu/Drippy replacement/removal parity remain unverified. No loading-mod
removal, TEST/live/PC test, deployment, merge or release was performed.
