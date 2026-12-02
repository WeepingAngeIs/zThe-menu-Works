# Exact approved Music Presets beta.3 coexistence

**Passed** on the existing `feature/title-editor` branch in
[run 46848977553](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46848977553),
test-harness commit `9e3ce5b698c185d6dfe97986ffeb1b306565d8d0`.
Only hosted CI instrumentation changed. Neither production JAR was rebuilt or
modified. The verified title/editor, bootstrap provider and later overlay remain
unchanged. No completed product, editor, provider or beta.2 conflict check ran again.

## Exact tested pair

| Input | Identity |
| --- | --- |
| Menu Works candidate | `the-menu-works-neoforge-1.21.1-0.3.0-beta.2.jar`, **193690 bytes** |
| Menu Works product source | `f6f48a930d44d2d2b7336e6f466fe3e7b03f3236` |
| Menu Works SHA-256 | `d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404` |
| Approved music dependency | `cobblemon-reactive-music-presets-0.1.0-beta.3.jar`, **950191 bytes** |
| Music product source | `60128be9aeade136d8dbe5ab55cb435e77d27312` |
| Music SHA-256 | `a35dbe21cc479a8783d5bffcbc52b24e850c4623d5948df02dbac782d8905e80` |
| Prior music verification | [zC-R-M run 46834333650](https://github.com/WeepingAngeIs/zC-R-M/actions/runs/46834333650), artifact `15581677880` |
| Client and disposable loopback server | Minecraft **1.21.1**, NeoForge **21.1.249**, Java **21** |
| Retained original client dependencies | FancyMenu **3.9.12**, Drippy Loading Screen **3.1.5**, Drippy Early Window **3.1.5**, Konkrete **1.9.9**, Melody **1.0.10**; existing size/SHA-256/SHA-512 lock verified |

The correctly configured disposable client leaves FancyMenu's
`global_menu_music_tracks` empty. All five original loading dependencies remain
installed. CRMP owns menu and ambient playback; Menu Works has no music engine.
No setting in an existing user profile was read or changed. The previously
observed competing-player conflict remains documented in
[the beta.2 controls](AUDIO_COEXISTENCE.md); this pass does not claim that two
independently configured menu players will cooperate automatically.

## Actual user path and sound results

The official production launcher loaded the exact packaged client JARs. The
separate observer verified their hashes and versions inside the running client.
The server also used the official NeoForge production launch arguments and the
same beta.3 music JAR. Fresh profiles, a flat world and a loopback-only address
were created on the standard free `ubuntu-24.04` runner.

The test clicked the custom title's **Multiplayer** button, then native **Direct
Connection**, typed the disposable address, and clicked **Join Server**. It later
used native pause **Disconnect** and the server list's **Back** action to reach
`WorksTitleScreen` again. It did not substitute direct mutation of world or title
state for those user actions.

| Checkpoint | Actual output fixture | Observed owner/result |
| --- | --- | --- |
| Custom title before connection | 440 Hz | `crmp:menu` |
| Daytime world | 550 Hz | `crmp:explore` |
| External music handoff | 880 Hz | One normal `SimpleSoundInstance`; CRMP yielded |
| First ambient after external sound ended | 770 Hz | `crmp:night`; current context selected, no stale daytime restart |
| Return to custom title | 440 Hz | `crmp:menu`; no world/external sound remained |
| Actual resource reload completed | 440 Hz | Beta.3 menu playback recovered; unchanged custom loading overlay rendered |
| Vanilla negative control | 440 Hz only | 997 Hz vanilla attempt cancelled before playback |

The external fixture was a new twelve-second sine tone sent through Minecraft's
normal MUSIC path. While it played, the disposable server changed day to night.
The sound ended naturally. This is a **synthetic external-music handoff**, not
another Cobblemon battle or a private songpack test. The existing real beta.3
Cobblemon battle remains evidence from its own run above; it was not repeated
or relabelled as a Menu Works integration result.

Across **1031 actual OpenAL channel observations**, there were **zero overlapping
music samples**, zero FancyMenu music sources, and zero vanilla music sources
after CRMP took ownership. Each of seven original 2.5-second output recordings
contained only its expected tone, with no clipped samples; each analysis interval
had 44 or 45 matching source observations. Recordings came from an isolated
PulseAudio output monitor, never a microphone. Screenshots establish visual
context; PCM and channel records establish the stated sound result.

The trace includes sequential menu-source starts during connection/disconnection
and a new source after sound-engine reload. This result establishes observed
single-owner behavior and correct context selection, not uninterrupted or
gapless playback. All source events remain in the evidence.

The actual selected early-provider class was
`dev.anya.themenuworks.bootstrap.BootstrapWindow`. This integration did not take
a new early-window screenshot; prior real-provider captures retain their own
run. The new final-frame reload capture shows actual progress at **60%**, sourced
from `ReloadInstance.getActualProgress()`, after the native overlay render returned.

## One named evidence artifact

[Download the original artifact](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46848977553/artifacts/15589225852):

`menu-works-beta3-handoff-evidence-46848977553-9e3ce5b698c185d6dfe97986ffeb1b306565d8d0`

- Original ZIP: **24773198 bytes**; SHA-256
  `17af5b47461597f4668c05997146bde42c6f161a67d3268b0e126007c52bbd53`.
- Exact unchanged Menu Works JAR under `libs/`.
- **11 new original in-game screenshots**, seven original PCM recordings,
  source events/samples, measurements, paired results, dependency/input locks,
  and filtered client/server logs.
- **197 earlier original captures** and their evidence preserved byte-for-byte
  under `reused-green-46834582789/`, with their actual runs/commits: **208 original
  captures total**. Two additional PNGs are source fixtures, not screenshots.
- `HANDOFF-INDEX.json` records **402 payload hashes**. The ZIP CRC, original ZIP
  digest, and every indexed payload size/hash were checked after download.
- No third-party/music/observer JAR, private recording/artwork, world save,
  player data, full profile or credential is exported.

All new captures are in `beta3-menu-world-handoff/`; their original timestamps,
screen classes and stages are in `observer-result.json`.

| Original PNG | Scenario |
| --- | --- |
| `menu-start.png` | Custom title with independent menu music |
| `multiplayer-entry.png` | Native server list reached from the custom title |
| `direct-connection.png` | Actual native address entry and Join Server path |
| `world-day.png` | Daytime ambient before handoff |
| `external-handoff.png` | World context during synthetic external MUSIC |
| `world-night.png` | Current nighttime ambient after natural external completion |
| `pause-disconnect.png` | Native pause menu's Disconnect action |
| `menu-return.png` | Custom title after real disconnect and Back |
| `actual-resource-reload.png` | Unchanged later overlay during actual reload |
| `after-reload.png` | Custom title and music recovered after reload |
| `vanilla-suppressed.png` | Title context for the separately recorded negative control |

No new product headless tests ran. Earlier unit/build results keep their original
source/run labels and have **no screenshots**. These images are original game
captures, not a separate rendering demo or substitutes for headless evidence.

## Remaining private configuration and coverage gaps

This fixture used automatic **standalone fallback**, original CC0 tones and the
project's original orbit art. It did not import the private Unyielding soundtrack
or copy FancyMenu/Miku art. The previously inspected 1.0.14/1.0.15 exports remain
an inventory, not proof of the current active profile.

Current `config/fancymenu/options.txt` and active layouts, CRMP's
`config/crmp/preset-selection.json` / `client.json`, current resource-pack order,
the user's local songpack and reported newer Miku layout are outside this run.
Full private-pack coexistence and exact migration therefore remain unverified.
No owner participation was required for this synthetic integration.

The known FancyMenu toolbar overlap over the extra title shortcut remains;
the previously verified F8 editor path is unchanged. The prior isolated still
without a decoration has not been diagnosed by an animation frame-series test.
The new return/reload originals do show the original orbit; that does not erase
the prior observation or certify the unavailable Miku asset.

Client runtime was **76200 ms**, including recording/observer holds. Sampled
whole-process RSS peaked at **1905596 KiB** for the client and **786412 KiB** for
the disposable server. These are not per-mod allocations or latency benchmarks.
Physical speakers, Windows devices and human listening were not tested.

Nothing was installed or edited in TEST/live/on a user's PC. There was no merge,
release, publication, paid runner, second product mod or loading-mod removal.
