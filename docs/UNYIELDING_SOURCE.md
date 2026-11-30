# Verified Unyielding title import

The Menu Works ships an original demonstration layout. **Existing Unyielding artwork is not bundled.** The optional importer reads the user's own local files after an explicit import action; it does not fetch files from the network or change FancyMenu.

## Source provenance

The inspected user uploads were:

| Export | Bytes | SHA-256 |
| --- | ---: | --- |
| `Cobblemon Unyielding-1.0.15.zip` | 315728085 | `a8675046c89baef05428269218160e121f1452e7bf6c7ce07f1cb1b171dcc27e` |
| `Cobblemon Unyielding-1.0.14.zip` | 315700449 | `e8ca8063be848a7e7658eb7bc8cd0dc08da06cf5b8e33f7fe7e3ddac23f5e0a0` |

Both target Minecraft **1.21.1 / NeoForge 21.1.249**. All 48 files under `overrides/config/fancymenu/` are byte-identical between those two exports. Their title layout, `config/fancymenu/customization/menu.txt`, is 62554 bytes with SHA-256:

`2bf78e79bcdd4b1003761abba5cb8556f5c455cdca6d1239f18b27f1106bcf79`

It has identifier `title_screen`, `is_enabled=true`, layout index zero, random mode off, and empty loading requirements. The importer requires that exact hash before using this known conversion. If the active file differs, it refuses the import and preserves it; a newer export must be reviewed separately.

This inspection proves the contents of the uploaded exports. It does not prove the current live instance still has those bytes.

## Converted title elements

Source assets remain local and are copied only after every required source file passes size, SHA-256, and real-path containment checks.

| Element | Source | Original box / action | Conversion |
| --- | --- | --- | --- |
| Background | `obsidian.png` | 1920×1080 source image, aspect preserved, no parallax | centered 640×360 reference box, background=true, aspect preserved |
| Logo | `uniyiel2.png` | x=-3, y=26, 205×76 | same top-left reference box, aspect lock off |
| Singleplayer | vanilla `mc_titlescreen_singleplayer_button` | x=7, y=141, 200×27 | native Singleplayer action |
| Multiplayer | vanilla `mc_titlescreen_multiplayer_button` | x=7, y=177, 200×27 | native Multiplayer action |
| Mods | NeoForge `forge_titlescreen_mods_button` | x=7, y=212, 200×27 | native Mods action |
| Options | vanilla `mc_titlescreen_options_button` | x=7, y=248, 200×27 | native Options action |
| Quit | vanilla `mc_titlescreen_quit_button` | x=7, y=284, 200×27 | native Quit action |
| Discord | `discord.png` | x=642, y=21, 29×29 in recorded 677-wide GUI; opens `https://discord.com/invite/dAK4MXtgyR` | top-right anchor, six-unit right inset, y=21, same action |

The five main buttons use `button.png`, hover texture `button1.png`, and source label color **#C65A85**. Their original executable blocks are empty, so normal game actions are preserved. Discord's source visual label is empty; the URL-action widget supplies its accessible description. Source hover underline and separate hover/click OGG sounds are not imported.

The title layout requests GUI scale 3 and autoscale base 1920×1080, while its elements record a 677×360 GUI viewport. The conversion retains element dimensions and vertical coordinates in a 360-high reference canvas. It derives Discord's right margin from `677 − 642 − 29 = 6`, instead of retaining an absolute x coordinate tied to that window. It does not claim exact FancyMenu autoscale equivalence. The common safe-fit rules may clamp the logo's negative x to the safe inset on narrow viewports.

The source logo's PNG is 997×323, but its displayed box is 205×76. The importer deliberately preserves that displayed box with aspect lock off rather than silently changing its shape. The background's 1920×1080 ratio matches the 640×360 reference box.

The source hides Realms, Minecraft logo/splash/branding, and Realms notifications. It contains additional numeric widget IDs whose exact mod ownership is not established; the new title does not claim a verified mapping for them. Language and accessibility controls are retained separately by the new title's chrome.

## Image pins and local import behavior

| File | Bytes | Native dimensions | SHA-256 |
| --- | ---: | --- | --- |
| `obsidian.png` | 1267995 | 1920×1080 | `52eb74c0e41098be6fa3ec40120c3753ce2e2a4d4aed0de3516e98747535ce5a` |
| `uniyiel2.png` | 42526 | 997×323 | `1987afc56d44a773b8ce1c53840fe355546b363fe36d26e6d8d23cf69821a707` |
| `button.png` | 504399 | 2172×235 | `691812637e7933dc37a196b48ac0f8009244033cb476fc5c972ab91e2f2f49df` |
| `button1.png` | 508427 | 2172×231 | `9f2d4c768163e871f46d43d52cb3e65df89791069597779e7f3efaa6c5b6ba56` |
| `discord.png` | 86318 | 1920×1920 | `294404df170cdfe7fe5836a2c7edb05adb26b8cec7330db53573906f8c7f23f6` |

`UnyieldingImport.importFrom(gameDir, assetsRoot)` returns a `Layout` or throws `IOException`. Call it on a worker thread. It first verifies the title layout and all five images, allowing no file larger than four MiB. It then stages a complete asset directory and atomically renames it to `assetsRoot/imported/unyielding/`. The destination must be inside the game directory and cannot traverse symbolic links. Existing import directories are reused only when all required files match; different or incomplete imports are reported and no files are overwritten. No user config or source asset is modified, and no OGG/video/GIF is copied by this conversion.

If the filesystem cannot atomically rename the staged directory, the import fails instead of exposing a partially copied preset. The original demonstration/vanilla fallback remains available.

These hashes establish provenance, **not redistribution permission**. The uploads contain no asset-specific grant establishing rights to bundle the artwork in a public mod. The mod's repository and JAR therefore contain none of these source images, animation, or music. Users retain the ability to reference their own authorized assets locally.

## FancyMenu must remain for other uses

The exports contain four enabled layouts:

| Layout | Scope | Observed effect |
| --- | --- | --- |
| `menu.txt` | `title_screen` | title setup described above |
| `loading.txt` | `drippy_loading_overlay` | `spac.gif`, custom loading text/progress bar, `kasane-teto-teto.gif`; vanilla loading widgets hidden |
| `multiplayer_screen_layout.txt` | `join_multiplayer_screen` | `spac.gif` background and nine vanilla button entries |
| `universal_layout.txt` | `%fancymenu:universal_layout%` | `spac.gif` background; pause screen blacklisted |

`customizablemenus.txt` also registers options/settings screens, credits, resource-pack selection, and Figura Wardrobe/Permissions/Config/Help. These registrations indicate potential universal-layout coverage; static inspection cannot establish the exact runtime behavior of every screen.

Global FancyMenu settings customize the window title (`Cobblemon: Unyielding`), application icons, default GUI scale, and music. Drippy Early Loading also references `obs.png`, `load.png`, and `evey.png` and has its own loading-window placement. Removing FancyMenu would affect more than the title and is not part of this work.

FancyMenu's `options.txt` specifies `global_menu_music_tracks=...menu.ogg` and `play_vanilla_menu_music=false`. The Menu Works does not copy or play that music or replace Cobblemon Music Presets' playback engine. Retaining FancyMenu means its global music setting still needs an explicit user migration decision to avoid a competing player. The title import does not change it automatically.

The exports also contain missing `bg.mp4`/`ls.mp4` preload references, a disabled loading-video `space.mp4` reference, and missing textures on a hidden Realms button. These are inventory findings, not proof of the reported black-screen cause.

## Miku regression source remains missing

Neither inspected title layout contains an animated Miku overlay. The title has only the static logo and Discord custom elements. `kasane-teto-teto.gif` appears in the loading layout, while `spac.gif` supplies other backgrounds; neither is a verified substitute for Anya's reported bottom-right Miku animation.

To migrate that exact newer setup, provide a ZIP of the affected instance's **complete `config/fancymenu/` folder**, including `customization/`, `assets/`, and `options.txt`, plus the actual Miku animation and any referenced resource-pack asset stored outside that folder. Windowed/fullscreen screenshots with GUI Scale and display resolution would establish the desired margin. The mod can exercise bottom-right anchoring independently with its shipped original animated fixture in the meantime.

The existing `spac.gif` has 201 frames at 960×540. Full RGBA expansion alone would be 416793600 bytes (~397.5 MiB), before working copies; it must not enter an unbounded frame cache. The title importer intentionally does not load it.

## Verification scope

Authored tests cover source hash mismatch with no destination writes, missing source, real-path/symlink escape rejection, size/hash verification, and the deterministic action/box/color/anchor conversion. Production always uses the fixed observed pins; tests do not add a production hash override. Runtime import of the actual artwork is not exercised in hosted CI because those source images are not redistributed there. Real-instance visual equivalence and the missing newer Miku layout remain unverified.
