# Focused audio coexistence continuation

This page retains the original **Music Presets beta.2** controls and their exact
historical evidence. The later approved **beta.3** integration passed world
handoff, native return to menu and reload in
[run 46848977553](BETA3_HANDOFF.md), preserving this entire earlier batch unchanged.

This continuation changes CI instrumentation only. The delivered Menu Works
beta.2 JAR, its early provider and later loading overlay remain unchanged.

## Frozen inputs

| Input | Exact identity |
|---|---|
| Menu Works | `the-menu-works-neoforge-1.21.1-0.3.0-beta.2.jar`, 193690 bytes |
| Product source | `f6f48a930d44d2d2b7336e6f466fe3e7b03f3236` |
| Product SHA-256 | `d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404` |
| Reused green batch | [46816977913](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46816977913), artifact `15572493872` |
| Music Presets | `cobblemon-reactive-music-presets-0.1.0-beta.2.jar`, 950141 bytes |
| Music source | `fb86ebd759ea110932e7a0641b84aa5d00a14d11` |
| Music SHA-256 | `ff450e9f8a81cb6d1fb080cf37f179e2d3b4b193ce4ff6efe0888cde248b2c04` |
| Music verification | [46736208923](https://github.com/WeepingAngeIs/zC-R-M/actions/runs/46736208923), artifact `15535283061` |
| Runtime | Minecraft 1.21.1, NeoForge 21.1.249, Java 21 |
| Original loading stack | Drippy Loading Screen 3.1.5 and Drippy Early Window 3.1.5, FancyMenu 3.9.12, Konkrete 1.9.9, Melody 1.0.10; existing SHA-256/SHA-512 lock reused |

The music dependency's menu mode is independent of Cobblemon. This focused
check does not launch a world or claim new Cobblemon battle coverage.

## Hosted method

The existing workflow has a focused `[audio-control]` path on standard public
`ubuntu-24.04`. It downloads the already verified artifacts and compiles only
the disposable observer. No product rebuild, local client, prior-case rerun,
release, profile change or dependency publication is involved.

Original mathematical 440 Hz, 660 Hz and 997 Hz sine fixtures are generated in
the hosted workspace and dedicated under CC0-1.0. There are no imported samples,
melodies, FancyMenu artwork, Miku images or user songpacks. A resource pack routes
CRMP menu audio and the vanilla negative control to two fixtures. The original
FancyMenu global-track setting references the third fixture in that disposable
profile only.

Three actual production `forgeclient` processes compare:

1. The original loading/FancyMenu stack and exact CRMP with both menu tracks
   configured, with Menu Works absent from this fresh baseline fixture.
2. The same stack plus exact Menu Works, with CRMP the sole configured music
   owner in this fixture.
3. The same stack plus exact Menu Works, with both menu tracks configured.

The real registered F8 path, preview, Save/Yes, native Options, resource-phase
editor Save/Yes, actual resource reload and F6 fallback are exercised in the
Menu Works cases. Product runtime fields are read only; input is dispatched to
real screen handlers. The test does not replace either playback engine.

An isolated PulseAudio virtual output sink receives actual OpenAL output.
Only its monitor is recorded, never a microphone. Bounded 2.5-second PCM clips
and frequency measurements establish whether the independent tones overlap.
Read-only NeoForge source-start events and OpenAL state/gain telemetry provide
separate engine evidence. Original final-frame PNGs show UI context; they do
not establish audible output on their own.

## Evidence interpretation

`AUDIO-INDEX.json` identifies the run, harness commit, unchanged product,
scenario results and every payload hash. Prior 176 original captures and their
reports stay byte-for-byte under `reused-green-46816977913/`, with their original
run identities and limitations. No new early-window visual claim is made.

A successful dual-owner control documents a conflict if both tones play;
that is not a claim of correct single-track coexistence. Matching overlap
with and without Menu Works identifies an existing FancyMenu/CRMP ownership
issue. This scope does not change a live configuration, modify Music Presets,
or recommend removing any loading mod.

No headless unit test has a screenshot. Prior green unit logs are reused.
No physical-speaker or human listening test, private pack reproduction, current
live profile assertion or complete FancyMenu/Drippy replacement is implied.

## Completed result

[Run 46834582789](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46834582789)
completed successfully at observer/workflow commit
`3509bd4302ac7d759b2a7cc437034b80980e3b4f`. Both product JARs remained byte-for-byte
unchanged. No production source, bootstrap selection mechanism, loading overlay
or playback engine was modified.

| Disposable case | Actual output and source evidence | Result |
|---|---|---|
| Original stack + CRMP, FancyMenu track configured; Menu Works absent | 440 Hz + 660 Hz; exactly one CRMP voice and one FancyMenu source | Existing dual ownership reproduced |
| Exact Menu Works + CRMP + original stack; FancyMenu track empty in fixture | 440 Hz only; exactly one CRMP voice, zero FancyMenu music sources | Single-owner coexistence passed in all eight sampled UI states |
| Same exact stack with FancyMenu track configured | 440 Hz + 660 Hz; exactly one CRMP voice and one FancyMenu source | Same dual ownership reproduced in all eight sampled UI states |

The eight states were native title, F8 editor, P preview, saved custom title,
native Options, return after actual resource reload, vanilla-music suppression,
and F6 vanilla fallback. CRMP's voice start count stayed at one through the editor,
preview, title opt-in and Options round trip, then became two after the actual
sound-engine reload. The 997 Hz vanilla probe was cancelled before playback;
no sampled recording contained that tone and no recording clipped.

Each of the 17 original 2.5-second PCM recordings has frequency measurements
and 42–47 independently observed audio-channel samples during its analysis
interval. Screenshot appearance alone is not used as sound evidence. The new
runtime also recorded the actual selected provider classes: original Drippy
in the baseline and Menu Works BootstrapWindow in the two product cases.
No new early-window screenshot is claimed by this audio run.

The delivered candidate therefore has **passing single-owner audio behavior and
a known external music-ownership conflict** when both independent menu players
are configured. The combined index labels this
`PASS_WITH_KNOWN_EXTERNAL_MUSIC_CONFLICT`; a green verification job is not a
claim that two simultaneous menu tracks are desired or fixed. No live music
setting was changed and no loading-mod removal is proposed.

## Exact consolidated evidence

One [named artifact](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46834582789/artifacts/15582181897):

`menu-works-audio-evidence-46834582789-3509bd4302ac7d759b2a7cc437034b80980e3b4f`

- Original ZIP: **22,176,715 bytes**; SHA-256
  `e08333653affd813cf970b8e7d5a2cb7c2eb525e17d63790416fcbd6bced77d4`.
- **21 new original in-game PNGs**, **17 original PCM clips**, JSON source-count
  checks, measured tone spectra, labelled log extracts, input/dependency locks,
  and the exact beta.2 JAR under `libs/`.
- **176 prior original captures** and their reports retained byte-for-byte under
  `reused-green-46816977913/`: **197 in-game captures total**. Two other PNGs in
  that reused directory are source fixtures, not screenshots.
- `AUDIO-INDEX.json` binds all **360 indexed payloads** to hashes, source run and
  product. Those payload hashes and the original ZIP digest were checked after
  download; none differed.

New capture paths are `<scenario>/<capture>.png`. Both Menu Works scenarios have
`native-title`, `title-editor`, `editor-preview`, `custom-title`, `native-options`,
`resource-editor`, `actual-resource-reload`, `after-resource-reload`,
`vanilla-suppressed` and `vanilla-fallback`. `baseline-dual/native-title.png` is
the original-stack control. Each scenario's `observer-result.json` records exact
capture timestamps, UI class, stage, and limited scope.

### Remaining limits

The private current Unyielding music/configuration and missing actual Miku asset
were not available to this fixture; physical speakers, Windows audio behavior
and Cobblemon world/battle transitions were not tested here. Whole-process RSS
was sampled (approximately 1.39–2.03 GiB across the three clients); this is not a
mod-only memory measurement or a latency benchmark.

FancyMenu's visible toolbar still partly covers the extra top-right title
shortcut; the registered F8 entry path passed. One raw still,
`menuworks-single-owner/custom-title.png`, does not show the animated decoration,
while that case's preview, resource-loading and after-reload originals do.
This audio pass did not collect a frame series to diagnose that isolated visual
observation or re-certify animation continuity. The originals remain unedited;
the previously verified viewport/animation matrix retains its original scope.

## Observer correction history

Initial observer run [46833688477](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46833688477)
was incomplete: its first recordings preceded FancyMenu's actual delayed source
start, and its next-stage settlement guard rejected the final negative-control
recording. The preserved product completed title/editor entry and real resource
reload. The continuation waits for observed FancyMenu playback and ordinary
settled frames; it changes no product code. Original partial captures remain
identified by that failed run and are not presented as a passed batch.
