# Bounded shipped-bootstrap asset fix

## Existing failure and what it establishes

Run [46957834312](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46957834312)
selected the actual same-JAR `menuworks_early` provider from beta.3 SHA-256
`89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e`.
Its pinned hook installed, but `builtin:orbit.gif` reached `TimeoutException`
under the 1500 ms request deadline before any custom early frame. Native fallback,
handoff, later custom loading and the settled native/Fancy title worked. See
[the unchanged original observation](LOADING_BETA3.md).

That evidence has no worker-start or decoder-stage timestamps. The timer starts
at request submission, before worker scheduling, resource reading, ImageIO reader
discovery and GIF compositing. It is not a measurement of pixel decoding alone.
The same exact GIF rendered later in that process, and its earlier beta.2 early
case was green. These facts exclude neither transient ImageIO initialization cost
nor scheduling contention. They do not prove a corrupt file or a specific CPU
stall. No retrospective cause or precise old stage duration is claimed.

## Narrow fix and retained bounds

Candidate `0.3.0-beta.4` moves conversion of the fixed shipped original orbit into
the hosted build. The build helper reads the unchanged GIF SHA-256
`e8c469b4e30336b3240b3e46431486f80d509c8ac532a823b893a17c218c6eed`,
then emits a checked prepared copy inside the same outer service JAR. Every ARGB
pixel, delay and loop count is compared with the original decode before packaging.
This removes runtime ImageIO discovery and AWT compositing from the shipped
bootstrap fixture path; it does not change the scene, its artwork or its placement.

Only `AssetLoader.forBootstrap` uses that prepared copy, and only for the exact
`builtin:orbit.gif` reference. User-supplied files and later phases keep the normal
decoder. A missing, corrupt or mismatched prepared copy fails closed; there is no
hidden ImageIO retry. The 1500 ms request deadline still includes queueing, with
the same daemon worker, bounded queue, byte/frame/memory limits, 2-second layout
deadline and 8-second bootstrap transaction deadline. Native rendering, cleanup
and handoff retain their existing behavior. A finite 10-second **build-only**
conversion budget does not alter the product's 1500 ms deadline.

One bounded diagnostic record separates the latest asset's queue time, input read,
reader discovery or prepared integrity work, pixel work, request completion and
worker completion. A failure reports the stage that was active. Bootstrap layout
queue/work and total transaction durations are recorded separately. These records
do not collect user paths, histories, assets or thread stacks.

## Focused hosted verification

The existing isolated `feature/title-editor` push workflow has one scoped
`[bootstrap-asset]` job on standard public-repository `ubuntu-24.04`. It reuses the
original failed beta.3 artifact and its nested green batch evidence unchanged.
No active or passing case, unchanged failed cold case, original Drippy control,
toolbar clicks, editor flow, reload or audio exercise is repeated.

The job builds the one new candidate plus the disposable existing observer. Five
new prepared-asset tests cover exact pixels/delays/loops, missing/truncated/corrupt
data, byte/frame/memory bounds, unchanged local-file decoding and a queued request
expiring behind a deliberately blocked but finitely released worker. The existing
nine decoder tests are the relevant regression gate for the changed shared loader.
These are headless checks with logs/results and **no screenshot**.

Archive comparison must show every ordinary client class is byte-identical to
the green toolbar beta.3, including the editor, own-control safe area, title and
later loading overlay. Changes are restricted to the asset loader, bootstrap
resource preparation/diagnostics, new prepared asset, version and provenance
metadata. The original GIF and other executable classes are compared unchanged.

Only after these gates pass does the fixture make one production `forgeclient`
cold launch on Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21. It retains the exact
approved original FancyMenu 3.9.12, Drippy runtime 3.1.5, Drippy early-window 3.1.5,
Konkrete 1.9.9 and Melody 1.0.10 JARs. The previously approved disposable provider
selection and original resource scene are reused. No private layouts or music,
copied character artwork or new dependency pins are introduced.

The unchanged external X11 observer must capture real custom early pixels with
advancing same-process provider samples before handoff. The game observer must
see the later custom overlay before actual resource completion, then the settled
native/Fancy title and native Quit. New timing must identify the prepared decoder
and unchanged deadline; at least two distinct early animation frames must be
observed. After-run JAR hashes are checked even if the cold observation fails.

The original artifact consolidates the exact new JAR, preparation diagnostics,
JUnit results, archive comparison, launch logs, actual original captures and
untouched prior evidence with its own attribution. No old or stock screenshot
can serve as proof of the new early phase. No retry is built into this job.

## Result: the focused candidate passed

The single hosted attempt completed successfully:

| Identity | Exact value |
| --- | --- |
| Build and tested commit | `7e880e9871ec654ef289e010e518e55e58012e33` |
| Run | [46968115043, attempt 1](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46968115043) |
| Job and original logs | [143774747626, bootstrap_asset](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46968115043/job/143774747626) |
| Candidate | `the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar` |
| JAR bytes | 210635 |
| JAR SHA-256 | `aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840` |
| Runtime observed | Minecraft 1.21.1, NeoForge 21.1.249, FML 4.0.44, Java 21.0.13.1 |

The standard GitHub-hosted `ubuntu-24.04` job compiled and packaged the new JAR,
passed all **14** focused asset checks, then launched that exact package **once**.
All other jobs were skipped. There was no retry of this candidate or beta.3.

### Decode work versus scheduling: measured scope

The build-only, fresh-JVM ImageIO probe decoded the exact original GIF successfully
in **744.24 ms** total: **7.48 ms** waiting for its worker, **2.67 ms** input read,
**308.88 ms** reader discovery/initialization and **424.91 ms** pixel decode and
compositing. Worker CPU time was **152.01 ms**. These wall-clock phases include
scheduling, class initialization and other runtime work; CPU time does not turn
them into exclusive decoder costs. This headless probe used its stated finite
10000 ms build budget and is **not** a reproduction of the old Minecraft startup
or evidence of which old stage exceeded 1500 ms. There is no screenshot for it.

The exact prepared copy has SHA-256
`f08d9d00427c734124a41367d7d039cf7076e21f60e52be77da70850361f34e2`,
786564 encoded bytes, and the same **786432 decoded bytes** as the original
12-frame animation. All pixels, 160 ms frame delays and infinite loop count matched.
Its headless round trip took 4.32 ms; that same-process, post-ImageIO measurement is
not presented as a cold-launch benchmark.

The **actual Minecraft cold boot** recorded this separate prepared-asset timing:

| Stage | Measured duration |
| --- | ---: |
| Asset worker queue/start | 5.17 ms |
| Prepared resource read | 5.73 ms |
| Integrity/header validation | 38.40 ms |
| Pixel-array preparation | 2.43 ms |
| Asset request, including queue | **51.89 ms** |
| Whole bootstrap layout/assets transaction | **62.03 ms** |

The product still reports **1500 ms** per asset, including queue delay, and the
existing 2000/8000 ms layout/transaction limits. The new path succeeded without a
deadline increase, render-thread wait or fallback decoder attempt. The old failure's
precise scheduling-versus-ImageIO cause remains unavailable in its original logs;
the new timing separates these phases for future failures.

### Actual early window, handoff and later overlay

The independent premain sampler and game observer both identified the actual
selected `menuworks_early` / `dev.anya.themenuworks.bootstrap.BootstrapWindow`
object, identity `76caecc9`, process 3496, originating from the exact candidate SHA
above. Its render hook installed once. It reported **222 custom early frames** out
of 224 native early frames, all **12 distinct animation frames**, **10 custom
handoff frames**, `failed=false` and `handedOff=true`.

`cold-bootstrap-asset/menuworks-early-with-drippy.png` is the original **854 x 480**
X11 capture of that custom early window. It shows the original Menu Works early
scene and orbit, not stock `fmlearlywindow`. The capture succeeded on its first
attempt, with no client pause or phase-race rejection. Same-process samples bracket
it with custom frame counts **5 to 17**, unchanged provider identity/origin and
`handoffStarted=false` on both sides. The sampler subsequently recorded `HANDED_OFF`.

The first custom early frame appeared about **7.53 seconds after provider
initialization**. This includes the native window/render lifecycle and must not
be confused with the 51.89 ms asset request. The largest observed early
upload/draw step was **154.77 ms**, with a 154.86 ms full render callback; no claim
of universally low frame latency is made from one software-rendered launch.

The later native `NeoForgeLoadingOverlay` session recorded **114 observed frames**,
**113 custom frames**, **7 custom frames before actual resource completion**, and
fresh product callbacks in all 114 observed overlay frames. The completed-frame
capture `cold-resource-menuworks-settled.png` shows actual progress **0.95** as
**95%**, `reloadDone=false`, before the first client tick, with **528 original
orbit pixels** independently checked. The native resource future then completed
and its overlay dismissed without a reported load failure.

`native-title-after-cold.png` shows the retained native/Fancy title after **88
rendered frames and 40 settled ticks**, with its familiar buttons and the separate
Menu Works shortcut visible below the FancyMenu toolbar. The existing native Quit
callback ran and the client exited **0**. All five cold observation checks passed.
This is not a new title click/resize test or a new resource reload.

The observer sampled **1334100 KiB** peak whole-JVM RSS and **30364 ms** from client
spawn to exit, including native startup, observation/settling and shutdown. These
are not mod-only memory or startup benchmarks. The original internal CI-evidence
path guard remains unchanged; the approved external/premain observer supplied the
actual early capture and diagnostics.

### Preserved behavior and original evidence

The archive comparison found all **28 ordinary client classes byte-identical** to
beta.3, covering title/editor controls, safe area and later overlay. The original
GIF, layouts and rendering helpers also remain unchanged. Only the declared
bootstrap resource/diagnostic and asset-loader changes, prepared asset, version
and provenance entries differ. The green beta.3 toolbar evidence was reused with
its original candidate and run attribution.

`retained-inputs.json` verifies the installed product and all five approved legacy
dependency JAR hashes after the launch. FancyMenu 3.9.12, both Drippy 3.1.5
components, Konkrete 1.9.9 and Melody 1.0.10 remained present and byte-identical.
No upstream JAR, private layout or music was changed.

The named artifact is
[menu-works-bootstrap-asset-evidence-46968115043-7e880e9871ec654ef289e010e518e55e58012e33](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46968115043/artifacts/15652498105),
ID **15652498105**, containing the exact JAR, six new original PNGs, current logs,
headless reports and unchanged prior batch evidence. Its original ZIP is
**31552441 bytes**, SHA-256
`a23ed7509bfeff655b3ccb667abe8a0219ece1a9894c174a2361d77e999cbefc`.
All **528 indexed payload sizes/hashes** and ZIP CRC were checked after download.
`BOOTSTRAP-ASSET-INDEX.json` SHA-256 is
`686714fe85f85b0a2ddf5e055add591d5445dc82000411932bf615d93fb79aba`.
No capture was cropped, edited or generated. The prior beta.3 failed run stays
labelled failed under `previous-beta3-46957834312/`; its nested green cases retain
their original scope. There are no new failure screenshots or synthetic demos.

This closes the shipped-fixture early-loading failure for this tested candidate
in the approved hosted environment. The original native-fallback branch is
preserved, and corrupt/missing prepared assets fail in headless checks; another
deliberately broken cold boot was not run. Private Unyielding layouts, exact user
art, Windows/DPI and full loading-screen replacement remain unverified. No legacy
removal or full FancyMenu/Drippy parity is recommended or claimed.
