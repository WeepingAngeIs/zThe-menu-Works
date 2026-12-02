# Exact beta.3 cold loading observation

Follow-up: the separately authorized bounded shipped-asset fix passed one new
beta.4 cold launch in run 46968115043; see [its exact candidate and original evidence](BOOTSTRAP_ASSET_FIX.md).
This page and the beta.3 artifact continue to record the original failed attempt.

## Evidence gap and bounded continuation

The passing toolbar run [46946587728](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46946587728)
tested `the-menu-works-neoforge-1.21.1-0.3.0-beta.3.jar`, 195141 bytes, SHA-256
`89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e`.
Its source/build commit is `03401e489396894a8f93d75aaed1fffffb80705e`.
That run began observation after loading; its successful resize/click case is not
early-provider or cold-overlay evidence and must not be repeated for this check.

The existing [two-phase proof](VERIFIED_DRIPPY_BETA.md) belongs to beta.2 hash
`d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404`,
run 46816977913. The archive comparison in the beta.3 toolbar artifact confirms
that the early provider, later overlay, renderer, geometry and original artwork
are byte-identical. That supports reuse of the old regressions, but is not an
actual cold launch of the exact beta.3 package with the complete legacy stack.

The authorized continuation is one cold launch using the same production
`forgeclient` launcher, guarded disposable `run-drippy` fixture, frozen dependencies,
external early-window capture and completed-frame loading observer. The existing
provider-competition case selects `menuworks_early` only in its disposable
`fml.toml`; both original Drippy 3.1.5 JARs, FancyMenu 3.9.12, Konkrete 1.9.9 and
Melody 1.0.10 remain installed with their exact approved hashes. No upstream JAR
is patched, removed or bundled into the deliverable.

The fixture supplies the existing original resource-loading demonstration before
launch, without repeating editor Save. The early scene uses the existing original
bootstrap demonstration and built-in orbit. There are no private layouts, copied
Miku/FancyMenu artwork or music. This is not an exact Unyielding visual migration.

The observer must bind the actual selected provider to the exact beta.3 archive,
capture it before handoff with advancing same-process samples, then observe visible
custom resource loading before actual completion and a settled working native/Fancy
title. It also checks provider handoff and unchanged product/dependency bytes.
The early screenshot must be the actual `menuworks_early` renderer; a stock FML
or original Drippy picture cannot satisfy that gate.

Only the disposable observer is compiled. There is no product rebuild, original
Drippy baseline rerun, resource-reload invocation, editor exercise or resize/click
repeat. Run-attempt and existing-directory guards reject retries. A failure or
unreachable phase leaves the exact candidate partial; no second attempt is implied.

## Result: partial; loading-screen replacement on hold

The one approved observation ran as
[46957834312, attempt 1](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46957834312),
harness commit `a112306c71455931d0756318f74f2b5d7b225506`, job
[143737059005](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46957834312/job/143737059005).
The job and workflow are **failed**, not green. All other workflow jobs were skipped.
There was one cold-launch attempt, no product rebuild and no repeated test.

The actual runtime was Minecraft 1.21.1, NeoForge 21.1.249, FML 4.0.44 and Java
21.0.13.1 on the standard hosted Ubuntu runner. The exact unchanged beta.3 product
hash and origin were checked both by the production observer and the selected
provider sampler. The control outcome confirms the installed product bytes remained
unchanged after the process ended.

### Precise early-phase failure

`provider-selection.json` confirms the actual selected object was
`menuworks_early` / `dev.anya.themenuworks.bootstrap.BootstrapWindow`, from the
195141-byte beta.3 archive with SHA-256 `89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e`.
Its pinned FML render hook installed successfully. Provider discovery from the
same JAR is therefore observed; no additional installed product component was
needed to reach this point.

The provider then reported **`TimeoutException` while loading `builtin:orbit.gif`**.
Its recorded per-asset decode deadline is **1500 ms**. The bootstrap path recorded
`failed=true`, **zero custom early frames**, no uploaded early animation frame and
zero retained/GPU asset bytes after cleanup. The available evidence identifies the
asset timeout, but does not isolate queueing, decoder initialization or startup
contention as its underlying cause. No deadline or memory limit was relaxed.

Native fallback continued: the same provider reported **147 native early frames**,
`handoffStarted=true` and `handedOff=true`, then the game reached the later overlay
and settled title. The observer's combined error message says the provider did not
render and complete handoff; the detailed diagnostics distinguish the failed custom
drawing from the handoff that did complete. The client exit code **1** came from
the observer's failed assertion after the title capture, not an observed launch
crash before handoff.

The external early capture correctly refused to pass: `status=NOT_CAPTURED`,
`attempts=0`, `phaseRacesRejected=0`, because its gate requires successful custom
early frames. **There is no original early-window screenshot for this attempt.**
No stock FML, older beta.2 or Drippy capture is substituted as beta.3 early proof.

The diagnostics also record `evidenceEnabled=false` and an out-of-scope path for
the product's internal CI metadata writer, whose allowed directory is
`run-production`. This existing `run-drippy` fixture uses its independent premain
sampler instead; that sampler recorded the actual provider and timeout. The path
diagnostic is separate from the failed asset load, and its guard was not bypassed.

### Later phase observed successfully within the failed run

The observer recorded one genuine cold resource-loading session through
`net.neoforged.neoforge.client.loading.NeoForgeLoadingOverlay`, backed by
`ReloadInstance.getActualProgress()`: **120 observed frames**, **10 before the first
client tick**, **118 custom frames**, and **8 custom frames before completion**.
All 120 observed frames had fresh matching product callbacks. The native future
completed and the overlay dismissed without a reported resource-load failure.

`cold-resource-menuworks-settled.png` captures the original custom scene at actual
progress **0.94736844**, displayed as **95%**, while `reloadDone=false`. It was taken
after the complete game-render operation returned and contains **528 original
fixture pixels**. `native-title-after-cold.png` then records the native/Fancy title
after 88 rendered frames and 40 settled ticks, with Singleplayer, Options and Quit
controls present and active. These are valid later-phase observations from a failed
overall run, not a successful two-phase result.

Both original Drippy 3.1.5 JARs, FancyMenu 3.9.12, Konkrete 1.9.9 and Melody 1.0.10
were downloaded at the approved exact size/SHA-256/SHA-512 pins and copied unchanged
into this disposable fixture. Runtime versions were verified. No upstream JAR was
patched or removed. The separate after-success dependency rehash and native Quit
callback were not reached because the early custom-render assertion failed;
`retained-inputs.json` is consequently absent. No resource reload or editor action
was requested in this attempt.

### Original artifact and capture scope

The original named artifact is
[menu-works-loading-beta3-evidence-46957834312-a112306c71455931d0756318f74f2b5d7b225506](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46957834312/artifacts/15646823629),
ID **15646823629**. Its ZIP is **30800946 bytes**, SHA-256
`7b424e5d16821538531eb5e8e62f8b2b193411ba12f4961efe2deef9a0993cfe`.
All **500 indexed payload sizes and hashes** and the ZIP CRC were checked after
download. `LOADING-BETA3-INDEX.json` SHA-256 is
`4ea455200f3c1b42af7e73ba36068c6f5d7174df422032b6d2eeb841e492cfed`.
The original archive and PNGs remain unchanged.

It includes six new PNG files: four cold resource-overlay frames, one settled
title frame, and `failure.png`, an explicitly failed diagnostic captured at the
assertion. The failure diagnostic is byte-identical to the title capture and is
not an additional visual observation. **Index clarification:** the generic phase label on `failure.png`
says `cold-resource-load`; that file is an assertion-time failure diagnostic and
must not be counted as successful loading or early-window proof. The other capture
records are matched to the actual phase and frame details in `drippy-result.json`.

The previously green toolbar batch is included unchanged under
`reused-toolbar-46946587728/`; its older nested evidence retains its original
candidate/run attribution. The consolidated artifact contains no dependency JARs,
observer JAR, private layout/music, complete profile or player data. Archive checks
have logs/results only and no screenshot.

The remaining technical gap is reliable bounded early-asset loading of the shipped
original fixture on a real cold boot. It needs investigation and a separately
authorized future verification after any confirmed fix; this single-attempt task
does not authorize a blind retry or changed product bytes. Loading-screen
replacement stays on hold, with no recommendation to remove FancyMenu or Drippy
and no claim of private Unyielding migration or full parity.
