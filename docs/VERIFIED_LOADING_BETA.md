# Verified loading beta: 0.2.0-beta.1

The title and later resource-loading editors passed the hosted batch below. The bootstrap
window remains the selected native provider; this build does not replace Drippy's early module.

## Exact deliverable and run

| Identity | Value |
| --- | --- |
| Repository / isolated branch | `WeepingAngeIs/zThe-menu-Works` / `feature/title-editor` |
| Tested source commit | `d284b05f921eb4fa8ceab33c4354d469e8e44cca` |
| Successful hosted run | [46521765260](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46521765260) |
| Environment | Minecraft 1.21.1, NeoForge 21.1.249, Java 21, free GitHub-hosted Ubuntu 24.04, Xvfb/Mesa |
| Exact JAR | `the-menu-works-neoforge-1.21.1-0.2.0-beta.1.jar` |
| JAR bytes | 144,165 |
| JAR SHA-256 | `42c60eca4598bae1387826fed5a003491b1c51d7ac36a1b8b564a0a9ba14db50` |
| One evidence artifact | [menu-works-evidence-46521765260-d284b05f921eb4fa8ceab33c4354d469e8e44cca](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46521765260/artifacts/15428182492) |
| Artifact ZIP bytes | 4,197,938 |
| Artifact ZIP SHA-256 | `eddb69e546e0f0cef164e6d0a03423774293b3d8b1e49056c0d913de47e4609c` |

The real-client checks execute this commit's compiled classes through NeoForge `runClient`.
The ordinary JAR is packaged from the same output, with both CI observer class families
excluded. Archive contents and integrity were checked separately. This is **not a packaged-JAR
installation test**, an Unyielding full-pack test, or a test in Anya's live/TEST profile.

The JAR has 63 archive entries. Its only bundled image/animation is the original `orbit.gif`.
It contains no Drippy code/JAR, imported pack art, audio, nested JAR, early-window service
descriptor, or `ClientSmoke`/`LoadingSmoke` class. The mod ID remains `themenuworks`.

## Results and their scope

**46 headless JUnit tests passed across six suites, with zero failures, errors or skips.**
These cover assets, import mapping, geometry, layout IO/recovery, phase separation and undo.
Their XML and HTML results are in `unit-tests/` in the artifact. **There are no screenshots
for those headless tests.**

All nine real-client scenarios passed:

| Scenario | Observed result |
| --- | --- |
| `normal` | Fresh-process stock bootstrap, cold custom resource overlay, title actions and keyboard use, viewport/fullscreen matrix, both editors, separate saves, actual resource reload, working title afterward and Quit |
| `restart` | Another JVM loaded both saved layouts; canonical title and loading hashes matched independent disk reads and runtime state |
| `missing` | Missing title image retained a usable vanilla title; Options and Quit worked |
| `corrupt` | Corrupt title GIF retained a usable vanilla title; Options and Quit worked |
| `slow` | Controlled 1,800 ms CI decoder hit the ordinary 1,500 ms deadline; vanilla title, Options and Quit remained usable |
| `bad-layout` | Invalid title JSON retained a usable vanilla title; Options and Quit worked |
| `loading-missing` | Native loading stayed visible, zero custom loading frames were recorded, and a valid separate title with Options/Quit remained usable |
| `loading-corrupt` | Corrupt loading GIF was rejected; native loading stayed visible, zero custom loading frames were recorded, and title Options/Quit worked |
| `loading-bad-layout` | Invalid loading JSON retained native loading, zero custom loading frames were recorded, and title Options/Quit worked |

Native title actions reached Singleplayer's creation screen, Multiplayer's safety screen,
Mods, Options, Language, Accessibility and link confirmation. No world was created, server
joined, external URL accepted or Realms login performed. Tab/Enter and Tab/Space invoked
native actions. F6 title recovery and F8 editor entry used the registered key-event path.

The title display matrix contains 16 requested combinations: 1280×720, 1024×768, 1600×900
and 1280×1024, each requesting GUI scales 1–4, followed by actual 1920×1080 GLFW fullscreen
and return to 1280×1024. Minecraft clamped some requested scales; the JSON records actual
GUI dimensions. The original square animation retained 16 reference-unit right/bottom
margins, aspect ratio and safe fit without covering controls. All 12 uploaded frame indices
were observed. This tests the same anchor mechanism needed for the reported Miku drift,
but does not test the missing Miku asset itself.

Both editors exercised canvas selection, movement, R/pointer rotation, rotated-handle resize
and Save. The title sequence also exercised keyboard nudging/resizing, undo and Preview.
Loading Save left the title file byte-identical and its runtime layout unchanged. A separate
JVM verified both persisted layouts. The loading editor's 42% display is an explicitly labelled
example; actual running overlays use the real reload progress.

### Bootstrap and later loading are different evidence

The external observer captured the exact stock `Minecraft: NeoForge Loading...` window
before and after capture, rejected five blank candidates, and retained one original 854×480
PNG. It shows stock NeoForge mod scanning, not a customized Drippy replacement. Its source,
title observations and image hash are in `normal/bootstrap-capture.json`.

The later cold overlay was `NeoForgeLoadingOverlay`: 161 observed frames, 50 before the
first client tick, nine distinct real progress values from approximately 45.16% to 100%,
and 155 visibly custom frames. The custom-settled screenshot shows actual 61% progress.
The observer starts after ordinary mod construction; its first progress sample is not a
claim that the entire launch started at 45%.

The subsequent `Minecraft.reloadResourcePacks()` call produced a new vanilla `LoadingOverlay`
session: 122 observed frames, five distinct progress values from approximately 44.83% to 100%,
and 119 visibly custom frames. Its custom-settled screenshot shows actual 97% progress.
The real future completed, the native overlay dismissed itself, and title Options still worked.
Both loading sessions observed all 12 original animation frame indices.

The observer's `customRendered` counter uses opacity above 5% as its visible-custom threshold.
Healthy late-fade captures labelled `native` can therefore include the final faint decoration
over the native underlay. The three loading-failure scenarios never reached custom drawing;
their zero-custom-frame fallback evidence is separate from this fade classification.

### Memory and timing observations

| Normal scenario observation | Value and boundary |
| --- | --- |
| Shared retained decoded-frame peak | 1,572,864 bytes (1.5 MiB), across sampled title/loading ownership; excludes decoder scratch, native/GPU copies and object overhead |
| Loading native texture pixels | 65,536 bytes (64 KiB); excludes driver allocations |
| Title native texture pixels | 65,536 bytes (64 KiB); editor allocations are outside this metric |
| Maximum observed title texture preparation step | 201,683 ns, approximately 0.202 ms; this is one software-rendered hosted run, not a universal latency guarantee |
| Title ready after first client tick | 1,975 ms; not full cold-start duration |
| Observed Java heap peak | 640,145,664 bytes for the whole instrumented Minecraft process; not attributable solely to this mod |

Screenshot readbacks and CI observation add overhead. These are scoped observations, not
controlled performance benchmarks or a claim about the unmodified 397.5 MiB Unyielding animation.

## Original screenshots and evidence handling

The single artifact contains **68 original PNGs**, nine scenario reports, loading frame
observations, bootstrap metadata, persistence hashes, headless reports, the exact JAR and
checksums. `INDEX.md` lists every capture; `INDEX.json` gives its scenario, phase, dimensions,
SHA-256, commit, run and JAR binding. All 109 indexed file sizes/hashes matched the downloaded
originals. The artifact ZIP was preserved byte-for-byte.

Important paths below are relative to `client-smoke/` inside that artifact:

| Scenario | Original PNG | What it shows |
| --- | --- | --- |
| Normal bootstrap | `normal/00-stock-fml-bootstrap.png` | Unchanged stock FML bootstrap |
| Normal cold resource load | `normal/loading-cold-custom-settled.png` | Actual 61% progress and custom loading scene before the first client tick |
| Real resource reload | `normal/loading-reload-1-custom-settled.png` | Actual 97% progress after saving the loading layout |
| Loading editor | `normal/loading-editor-selected.png` | Compact shared controls, selection handles and labelled 42% example |
| Loading editor edit | `normal/loading-editor-edited.png` | Moved, rotated and resized fixture |
| Corrupt loading GIF | `loading-corrupt/loading-cold-native-settled.png` | Native loading after the failed decode |
| Title after loading failure | `loading-corrupt/loading-fallback-usable-title.png` | Usable title and familiar actions |
| Fullscreen | `normal/fullscreen.png` | Fullscreen title and anchored original fixture |
| Fullscreen return | `normal/windowed-after-fullscreen.png` | Windowed title after the round trip |
| Restart | `restart/restarted-saved-title.png` | Saved title loaded by the second JVM |
| Slow title decode | `slow/vanilla-slow.png` | Working vanilla title after the controlled decode timeout |

Screenshots were visually reviewed for readable indicators, handles, safe fit, clipping and
fallback visibility. The 5:4 demo has sharp horizontal color bands above/below its fitted
16:9 background rectangle; this is a cosmetic limitation, not clipped controls. A static
PNG alone cannot prove motion, keyboard actions or persistence; those claims use the recorded
runtime assertions. Not every asserted GUI scale or button transition has a dedicated PNG.

No separately generated visual demo is substituted for test evidence. Raw client/Gradle logs,
crash dumps, profile/config copies, player/world/server data and imported assets are omitted
from the artifact; allowlisted JSON and JUnit results supply the test records. The hosted job
log remains available with the run.

## Explicit remaining limits

- No early-window replacement was implemented or tested. The same ordinary mod JAR cannot
  simply register the SERVICE-layer provider and remain discoverable as the ordinary mod.
  See [the exact source and packaging audit](LOADING_SOURCE.md).
- Neither Drippy JAR is cleared for removal. The exported early provider depends on a class
  from the normal Drippy JAR at handoff. The supplied archives reference both JARs but do not
  contain their bytes; source-version inspection is not independent binary/runtime validation.
- The active installed Unyielding instance, both Drippy binaries together, FancyMenu precedence,
  the user's current Miku animation and Cobblemon Music Presets coexistence were not run here.
  Existing config/art was audited from the supplied 1.0.14/1.0.15 exports only.
- No original Unyielding loading art was bundled or automatically migrated. `spac.gif` exceeds
  the bounded loader's encoded-size, frame-count and retained-pixel limits.
- Real fullscreen/GUI-scale changes were exercised on the title. Loading was observed at cold
  854×480 and reload 1280×1024; its shared geometry also has headless viewport checks. There was
  no exhaustive in-overlay fullscreen/scale matrix or changed-DPI/multi-monitor test.
- The loading F6 shortcut and exceptional/cancelled *game reload* transition were source-reviewed
  but not separately exercised by this batch. Missing/corrupt asset fallback is a different case.
- Loading text is bounded original ASCII geometry; lowercase renders uppercase and unsupported
  characters become `?`. It is not a Unicode/narration implementation.
- No packaged-JAR installation test, Windows/macOS/GPU matrix, long-running memory soak or
  complete FancyMenu replacement is claimed.

The earlier title-only [17-capture batch](SCREENSHOT_EVIDENCE.md) remains valid for its own
0.1.0-beta.1 commit/run and was reused without rerunning it. This new run was required for
the substantive loading feature. No local build/test/client execution, paid runner, live/TEST
installation, mod removal, default-branch merge or release/publication was performed.
