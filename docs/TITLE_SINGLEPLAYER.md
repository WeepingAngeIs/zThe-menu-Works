# Exact beta.4 saved title: Singleplayer and Back

**Navigation and the independent corrected post-exit guard are now verified on exact beta.4.**
See [the independent retention result](TITLE_RETENTION.md), run 47084274401, which
reuses this navigation proof without replaying it. The original run below retains
its failed historical status.
[Run 47081268807](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47081268807),
attempt 1, harness `51b275ce02660ca05bdfd822fab3afb68e75de0a`, passed the saved-title,
native Singleplayer world-list, native Back and native Quit checks. It then failed
a post-exit configuration-retention assertion. The original failure is preserved;
this is not labelled a wholly green job. No repeat of Singleplayer/Back was launched; the post-exit guard was subsequently
verified independently in run 47084274401.

## Exact candidate and retained inputs

| Item | Value |
| --- | --- |
| Candidate | `the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar` |
| Bytes | 210635 |
| SHA-256 | `aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840` |
| Product source | `7e880e9871ec654ef289e010e518e55e58012e33` |
| Original product build | `46968115043` |
| New job | `144165544498`, `saved_title_action` |
| Observed runtime | Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.0.13.1+2-LTS |
| Saved layout source | Original synthetic layout saved through native UI in run `47051023308` |
| Saved layout SHA-256 | `ce2ed492f93fe458f8d03a14c7895ce5ca2581bab15c7cea4c8e7633020c0b1b` |

The approved saved layout was copied byte for byte, with no new art or edits.
The product was not rebuilt; the observer verified the actual loaded archive,
and the driver verified its hash after exit. FancyMenu 3.9.12, Drippy Early Window
3.1.5, Drippy Loading Screen 3.1.5, Konkrete 1.9.9 and Melody 1.0.10 were retained
with their existing exact pins. The observer verified all five dependency files
at construction, and runtime versions/logs confirm the legacy components were
present. Their *post-exit* hash check was not reached because the configuration
guard failed first; do not represent that check as completed.

## Observed user-facing path

The unchanged saved demonstration loaded from disk at 1280×720, GUI scale 3.
An actual XTest click on its **Singleplayer** action reached native
`net.minecraft.client.gui.screens.worldselection.SelectWorldScreen`. The real
list recognized one normal `LevelSummary`, labelled “Menu Works disposable list
fixture.” Its original metadata-only row was created in the fresh fixture using
the current game's data version 3955. No world was entered, no integrated server
started, and no world/player data was exported.

An actual click on the native **Back** button returned to `WorksTitleScreen`.
The saved file still had its exact hash; the rendered layout and all placements
matched the initial title. Semantic layout SHA-256 was
`72e177eeaf8c44a8632a592b8de0672555278ad5562f35c1d58b06f935821aab` on both sides.
The return creates a new screen object, as recorded by identities 1061633455
before and 145371155 after; “same title” means the same saved content and placement.
The FancyMenu toolbar remained visible and expanded. Native title Quit exited 0.

All three original full-frame captures were visually inspected after download.
They are under `saved-title-singleplayer-back/` in the evidence artifact, with
matching capture sidecars, exact candidate/run attribution and native input logs.

| Capture | Frame / received mouse presses | SHA-256 |
| --- | --- | --- |
| `saved-title-before-singleplayer.png` | 149 / 0 | `361859c11e275210aa8982cbf4ca9cdec71527873af48327ec40dfdef106ffaf` |
| `native-singleplayer-world-list.png` | 181 / 1 | `f2976ee713f345b0335fad0872976191ad50e0cb416a95c8552370587ea146cb` |
| `saved-title-after-world-list-back.png` | 212 / 2 | `d149d5d935d7824aaccd7ca3d7002b8042e1335ebb1a7c69862bbc5f61e87b46` |

The retained FancyMenu toolbar overlaps part of the native world-list heading in
the list capture; Back remains accessible. No legacy/native screen was altered
to hide that condition, and this case does not claim full visual parity.

## Original guard limitation and independent closure

After Quit, the driver raised `Saved title or retained phase settings changed`.
The compared set was `config/fml.toml`, `config/fancymenu/options.txt` and the saved
title. The code took its baseline immediately after process spawn, **before**
waiting for the settled title. It therefore included loader/mod startup writes
in what was intended to be a navigation-retention check. The saved title itself
had already passed its exact post-Back file/content comparison.

The original artifact does not contain the individual before/after configuration
hashes, so it cannot identify which configuration changed or when. Startup
normalization is a plausible explanation, not a proven diagnosis. It would be
incorrect to claim all configuration or post-exit dependency-retention checks
passed, or to attribute a product defect from this assertion alone.

The correction first landed with CI skipped. It has now been verified through
the shared guard in independent retention mode in run 47084274401. That run
recorded startup changes in fml.toml and FancyMenu options, then unchanged settled
configuration and all five dependency hashes through native Quit. See
[TITLE_RETENTION.md](TITLE_RETENTION.md) for the exact candidate, observations and
original evidence. The prior navigation was reused; this original run's failure
status was not changed.

## Original artifact and scope

The [single evidence artifact](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/47081268807/artifacts/15705767890)
is `menu-works-title-action-evidence-47081268807-51b275ce02660ca05bdfd822fab3afb68e75de0a`.
Its original ZIP is 36792027 bytes, SHA-256
`4d8a4f8013ad5375ceae07f470d166b17521989e6ff0f63c10ad5f20afdcdf95`.
All **692 indexed payload sizes/hashes** and ZIP CRCs were verified. Index SHA-256:
`d993a31049dc0a56527abb74e86b46b4572515a904e637262c70ac8d1f691744`.
The entire prior batch from run 47056054212 retains its original attribution.

This adds one saved-title navigation observation only. Early-provider, asset
failure, editor, resize, audio, loading/reload and gameplay cases were not repeated.
No private-layout or removal/replacement parity is claimed. Work stayed on the
authorized isolated branch and standard free hosted disposable fixture; no product
bytes, live/TEST profile, user PC, dependency version, merge or release changed.
