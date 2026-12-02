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

## Result

Pending the single hosted observation. Loading-screen replacement remains on hold
until its real result is recorded. There is no recommendation to remove either
legacy loading component or FancyMenu and no claim of private Unyielding parity.
