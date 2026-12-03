# Exact beta.4 post-exit retention: independent verification

**PASS. The partial result is closed by combining the original passing navigation proof with this independent corrected-guard check.**
[Run 47084274401](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47084274401), attempt 1, harness `f87653a6824d60fa428c3ba3a11457c875f60e3f`,
passed all five focused checks in job `144176009920`. The other 14 jobs were
skipped. One client reached the saved synthetic title and exited through a native
Quit click. Singleplayer/Back was not replayed.

## Exact unchanged candidate

| Item | Value |
| --- | --- |
| Candidate | `the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar` |
| Bytes | 210635 |
| SHA-256 | `aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840` |
| Product source | `7e880e9871ec654ef289e010e518e55e58012e33` |
| Original build run | 46968115043 |
| Runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS |
| Fixture | Existing approved disposable native-input fixture on standard GitHub-hosted Ubuntu 24.04 |

The product was reused without rebuilding. The observer verified its actual
loaded archive and the driver verified its hash after the process exited 0.
The exact saved synthetic layout from run 47051023308 was reused byte for byte.

## What the corrected guard established

The shared `saved_title_action_control.exercise(..., retention_only=True)` path
records its prepared snapshot before process spawn, waits for the settled saved
title, then records the input baseline. After native Quit it records all binary
hashes before evaluating the configuration guards. The independent mode skips
the existing Singleplayer/Back block; native input logs contain only the move
to Quit and one mouse click.

Both `config/fml.toml` and `config/fancymenu/options.txt` changed during startup.
Neither changed between the settled-title baseline and process exit. The saved
title stayed byte-identical across all three observations:

| File | Before startup SHA-256 | Settled title and after Quit SHA-256 |
| --- | --- | --- |
| `config/fml.toml` | `7cf555eda582c82b20819e64fde744354d8373686ce53c9c96b5a7165e272c24` | `65b359b71341a02f31e47a9258377cf0213f7c308cc9f5fbb2d52e6b1ce17063` |
| `config/fancymenu/options.txt` | `1134a2a49562b1f2ab6881b4f86dd4925b64be914f0f4b583f43dc8b04bf99e8` | `2997bca6a6e362ab0f37525ea36f76705f28d1c8702aa69bc09cab436380690f` |
| `config/themenuworks/layout.json` | `ce2ed492f93fe458f8d03a14c7895ce5ca2581bab15c7cea4c8e7633020c0b1b` | `ce2ed492f93fe458f8d03a14c7895ce5ca2581bab15c7cea4c8e7633020c0b1b` |

`changedAfterSettledBaseline` is empty; `navigationExercised` is false. Thus on
this launch the old prepared-versus-exit predicate would fail even without
navigation, while the corrected settled-versus-exit predicate passes. This
isolates startup writes from the post-title retention check. It does not recover
the original failed run's missing per-file snapshots or alter its historical
failure status.

The five original dependency binaries matched their approved sizes and hashes
at construction and after Quit:

| Retained file | Bytes | SHA-256 |
| --- | ---: | --- |
| `drippyloadingscreen-earlywindow_neoforge_3.1.5_MC_1.21.1.jar` | 133978 | `7ea6fd30ccb87a6532c66af5472e7d8dccd1d66da944081fda8050701e232870` |
| `drippyloadingscreen_neoforge_3.1.5_MC_1.21.1.jar` | 168632 | `f1fcb6cf3cbc7a6055fed0912bf284a7c455a0830de42460943fc5e130072759` |
| `fancymenu_neoforge_3.9.12_MC_1.21.1.jar` | 25912346 | `fd0f446c22bb42a0a3ac5cbdcb614abcba5a70f99e2a0cda6556a8efad2859a5` |
| `konkrete_neoforge_1.9.9_MC_1.21.jar` | 618842 | `791c5538751dd3015ef3a2ce92d98719e1a28a48ebbd817b78506771256654cd` |
| `melody_neoforge_1.0.10_MC_1.21.jar` | 36096 | `6b973a4564703c531fc0eae09db08b07a38091e0a743c687b8d2049457e84871` |

The shared guard also confirmed unchanged synthetic list metadata, no entered
world or generated gameplay data, and no new bootstrap/loading layout. FancyMenu
and both Drippy components remained installed and unmodified.

## Original evidence and reused navigation

The [single named evidence artifact](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47084274401/artifacts/15706729013) is
`menu-works-title-retention-evidence-47084274401-f87653a6824d60fa428c3ba3a11457c875f60e3f`.
It contains the exact candidate, current original capture and diagnostics, plus
the complete previous batch with unchanged provenance.

GitHub reports 37107492 bytes and archive SHA-256
`b4ba709ddfe377cdcfeced8c5d9c3d5814e19fcb0c8bf9fc2e63f4cfce3e4ece`.
The hosted index lists **713 payloads**; its SHA-256 is
`61c1c4fc4ced0755a117a978c3503ce7f1108775f081b2852bb23f4dc2e5ef20`.
The workflow reverified all 692 payload hashes/sizes in the source batch before
reusing it. The original hosted log includes the exact result, runtime versions,
configuration observations, retained binary hashes and new capture hash.

| Capture | Actual run and scope | SHA-256 |
| --- | --- | --- |
| `saved-title-post-exit-retention/saved-title-retention-before-quit.png` | 47084274401: new original saved-title frame before native Quit; independent retention only | `a0d0989548057ec464207138b72bb050db6e70353326873e6da34291e6b8e5d8` |
| `reused-batch-47081268807/saved-title-singleplayer-back/saved-title-before-singleplayer.png` | 47081268807: original native-navigation start, reused | `361859c11e275210aa8982cbf4ca9cdec71527873af48327ec40dfdef106ffaf` |
| `reused-batch-47081268807/saved-title-singleplayer-back/native-singleplayer-world-list.png` | 47081268807: actual native world list after Singleplayer, reused | `f2976ee713f345b0335fad0872976191ad50e0cb416a95c8552370587ea146cb` |
| `reused-batch-47081268807/saved-title-singleplayer-back/saved-title-after-world-list-back.png` | 47081268807: same saved title after native Back, reused | `d149d5d935d7824aaccd7ca3d7002b8042e1335ebb1a7c69862bbc5f61e87b46` |

The three navigation captures were already visually reviewed in the previous
turn. The new frame's provenance/hash and guard diagnostics were reviewed through
the original hosted log and artifact metadata; its pixels and a downloaded ZIP
CRC were not independently inspected this turn because the workspace was
unavailable. The GitHub connector completed the approved work without using a
user PC or another test environment.

## Scope

The new check verifies the corrected post-exit guard independently and reuses
the already-proven native navigation. It is not a claim that both observations
occurred in one new process, or that old run 47081268807 became green. The previous
native world-list heading overlap remains attributed to its original capture.

No early-provider, asset, editor, resize, audio, reload or gameplay matrix was
repeated. No private layout/assets, mod-removal or full replacement parity is
claimed. No product bytes, dependency versions, live/TEST profiles, user PCs,
merge or release changed.
