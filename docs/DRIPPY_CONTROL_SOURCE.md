# Original Drippy control: source, binary and rights audit

**Subsequent result:** [the verified beta.2 report](VERIFIED_DRIPPY_BETA.md) records the
completed original-provider control, same-JAR coexistence correction, exact final JAR,
successful focused run, and consolidated original captures. This audit retains its
preparation-time wording and exact upstream input pins; it is not the runtime result.

Audit date: **2026-12-02 (UTC)**. This document records preparation for a narrow hosted comparison using the original Drippy provider. It does **not** report that the new Drippy control has run or passed. The existing Menu Works 0.3.0-beta.1 custom-provider evidence remains [run 46610192794](VERIFIED_BOOTSTRAP_BETA.md); repeating those passing scenarios is outside this comparison.

Only public author sources and releases were used. The five published JARs and two published source archives were downloaded into memory, checked as ZIP data and hashed. No Java process, local build, local game test, installation, third-party modification, or redistribution was performed during this audit. No Unyielding artwork, character animation, audio, active instance or private configuration was accessed.

## 1. Exact original releases

All five releases are published by Keksuccino (Modrinth author ID `k0LcYHWE`). Drippy and FancyMenu target Minecraft 1.21.1/NeoForge. The two library releases are named for 1.21, and their official version metadata also lists 1.21.1. The CurseForge references match the existing export inventory; the independently verified byte hashes below identify the **official Modrinth downloads**. No claim of a byte-for-byte CurseForge comparison is made.

| Component | Official Modrinth project/version IDs | Export's CurseForge project/file IDs | Binary bytes |
| --- | --- | --- | ---: |
| Drippy early 3.1.5 | [`k3TlcLvL/12xuEYZB`](https://modrinth.com/mod/drippy-early-loading-module/version/12xuEYZB) | [1390924 / 8552908](https://www.curseforge.com/minecraft/mc-mods/drippy-early-loading-module/files/8552908) | 133,978 |
| Drippy normal 3.1.5 | [`v3CYg2V9/MVgsDsSB`](https://modrinth.com/mod/drippy-loading-screen/version/MVgsDsSB) | [511770 / 8552907](https://www.curseforge.com/minecraft/mc-mods/drippy-loading-screen/files/8552907) | 168,632 |
| FancyMenu 3.9.12 | [`Wq5SjeWM/Jjr0fpDH`](https://modrinth.com/mod/fancymenu/version/Jjr0fpDH) | [367706 / 8752297](https://www.curseforge.com/minecraft/mc-mods/fancymenu/files/8752297) | 25,912,346 |
| Konkrete 1.9.9 | [`J81TRJWm/stJDU839`](https://modrinth.com/mod/konkrete/version/stJDU839) | [410295 / 5453385](https://www.curseforge.com/minecraft/mc-mods/konkrete/files/5453385) | 618,842 |
| Melody 1.0.10 | [`CVT4pFB2/efcdRVZP`](https://modrinth.com/mod/melody/version/efcdRVZP) | [938643 / 5453382](https://www.curseforge.com/minecraft/mc-mods/melody/files/5453382) | 36,096 |

Version metadata is available without credentials at `https://api.modrinth.com/v2/version/<version-id>`. The URLs below are the API's actual primary-file URLs, not guessed mirrors. Each downloaded binary matched the API's published **SHA-512**; SHA-256 was also computed from those same bytes. No “latest” selection or alternate loader is used.

### drippyloadingscreen-earlywindow_neoforge_3.1.5_MC_1.21.1.jar

Official download: <https://cdn.modrinth.com/data/k3TlcLvL/versions/12xuEYZB/drippyloadingscreen-earlywindow_neoforge_3.1.5_MC_1.21.1.jar>

```text
SHA-256 7ea6fd30ccb87a6532c66af5472e7d8dccd1d66da944081fda8050701e232870
SHA-512 e166daab0383402e6ab9916e0082b4dd6c0a15d46ccaf357b3555f6f7ad5e81ff607a47c1910df06fb7c321c3567e3e6c16a0b8bf8c732f2e388e1f87905d5ed
```

### drippyloadingscreen_neoforge_3.1.5_MC_1.21.1.jar

Official download: <https://cdn.modrinth.com/data/v3CYg2V9/versions/MVgsDsSB/drippyloadingscreen_neoforge_3.1.5_MC_1.21.1.jar>

```text
SHA-256 f1fcb6cf3cbc7a6055fed0912bf284a7c455a0830de42460943fc5e130072759
SHA-512 3ef65f88cfa42cca781a91a2490efc890fb1865502370f71d0871d5b33a70f53fc80af9ab99650a3b4a82e1c6a13aa62c1de3dd3b2f674ac18f0e9b9dd49f4d5
```

### fancymenu_neoforge_3.9.12_MC_1.21.1.jar

Official download: <https://cdn.modrinth.com/data/Wq5SjeWM/versions/Jjr0fpDH/fancymenu_neoforge_3.9.12_MC_1.21.1.jar>

```text
SHA-256 fd0f446c22bb42a0a3ac5cbdcb614abcba5a70f99e2a0cda6556a8efad2859a5
SHA-512 b33695b9dd996860084f84739b94695932aa663a056b8fcf0b3aa70cf6d251e802b8ef5aa067a92eecdff7935c2e388ebf9c5ab4bf9438ad0965b556cde9e271
```

### konkrete_neoforge_1.9.9_MC_1.21.jar

Official download: <https://cdn.modrinth.com/data/J81TRJWm/versions/stJDU839/konkrete_neoforge_1.9.9_MC_1.21.jar>

```text
SHA-256 791c5538751dd3015ef3a2ce92d98719e1a28a48ebbd817b78506771256654cd
SHA-512 378bd12e3c32329abbae5cd514e1d1cc2a3cc3a45979fedb1d4e4c0a6732bdcf4b7d1bf7f7a112074bf288957edf86152c9c090a27d1d5de84a9a7825d3d6511
```

### melody_neoforge_1.0.10_MC_1.21.jar

Official download: <https://cdn.modrinth.com/data/CVT4pFB2/versions/efcdRVZP/melody_neoforge_1.0.10_MC_1.21.jar>

```text
SHA-256 6b973a4564703c531fc0eae09db08b07a38091e0a743c687b8d2049457e84871
SHA-512 3bd96b851a65fa95d92d051851e6a7a415927f718fcb05f0dfb5983eb3ca54edfb842ea85f1497e1b3510b5884181b8f9c6080d2b15642ceadac695011c00ec1
```

## 2. Actual binary metadata and dependency closure

The actual early JAR contains both SPI descriptors:

- `META-INF/services/net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper` names `de.keksuccino.drippyloadingscreen.earlywindow.bootstrap.DrippyEarlyWindowBootstrapper`.
- `META-INF/services/net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider` names `de.keksuccino.drippyloadingscreen.earlywindow.window.DrippyEarlyWindowProvider`.

It has no ordinary `META-INF/neoforge.mods.toml`. Its manifest declares implementation 3.1.5, built for Minecraft 1.21.1. The source provider name is **`drippy_early_window`**. At handoff it resolves `de.keksuccino.drippyloadingscreen.neoforge.CustomLoadingOverlay` from the ordinary Drippy mod. Therefore the original control needs **both Drippy JARs**.

Required ranges below were read from the **downloaded ordinary binaries**, rather than inferred only from current repository branches.

| Actual mod/version | Required ordinary mods | Required runtime |
| --- | --- | --- |
| `drippyloadingscreen` 3.1.5 | `konkrete >= 1.9.0`; `fancymenu >= 3.9.9` | Java FML >= 2; NeoForge >= 21.1.47; Minecraft >= 1.21.1 |
| `fancymenu` 3.9.12 | `konkrete >= 1.9.4`; client-side `melody >= 1.0.6` | Java FML >= 2; NeoForge >= 21.1.47; Minecraft >= 1.21.1 |
| `konkrete` 1.9.9 | No other required ordinary mod | Java FML >= 2; NeoForge >= 21.0.20-beta; Minecraft >= 1.21 |
| `melody` 1.0.10 | No other required ordinary mod | Java FML >= 2; NeoForge >= 21.0.20-beta; Minecraft >= 1.21 |

The official Modrinth metadata also lists Melody as required for ordinary Drippy; FancyMenu's embedded requirement closes that dependency in either case. FancyMenu's optional integrations do not add required control dependencies. This is a dependency check, not evidence that the chosen runtime actually boots.

Use the same pinned **Minecraft 1.21.1, NeoForge 21.1.249, FML 4.0.44 and Java 21** runtime as the already verified Menu Works production run. The original early provider and its ordinary runtime counterpart remain third-party test inputs; they are not additions to the Menu Works product JAR or replacement product components.

## 3. Primary source pins

The main implementation references are immutable author repository pins:

- [Drippy 3.1.5 source, commit `40e343c75a767ab1b887c52e09fa675edfb96e04`](https://github.com/Keksuccino/Drippy-Loading-Screen/tree/40e343c75a767ab1b887c52e09fa675edfb96e04).
- [FancyMenu source declaring 3.9.12, commit `ad3fa9c769f92f595ab62eff02ab8db2221b6341`](https://github.com/Keksuccino/FancyMenu/tree/ad3fa9c769f92f595ab62eff02ab8db2221b6341).
- [Drippy early provider](https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/earlywindow/src/main/java/de/keksuccino/drippyloadingscreen/earlywindow/window/DrippyEarlyWindowProvider.java).
- [Drippy bootstrapper](https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/earlywindow/src/main/java/de/keksuccino/drippyloadingscreen/earlywindow/bootstrap/DrippyEarlyWindowBootstrapper.java).
- [Drippy runtime handoff class](https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/neoforge/src/main/java/de/keksuccino/drippyloadingscreen/neoforge/CustomLoadingOverlay.java).
- [Exact early options parser](https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/earlywindow/src/main/java/de/keksuccino/drippyloadingscreen/earlywindow/window/config/EarlyLoadingOptionsLoader.java), Git blob `1c56659c50ab600eef0182969e102f2f0122f07e`.

These source versions explain APIs and configuration. They are **not** reproducible-build attestations establishing that every source file produced the downloaded release.

The official library versions also publish exact source archives. Those were independently downloaded as ZIP data and matched against their published SHA-512 values:

| Source archive | Bytes | Computed SHA-256 |
| --- | ---: | --- |
| [`sources_konkrete_neoforge_1.9.9_MC_1.21.jar`](https://cdn.modrinth.com/data/J81TRJWm/versions/stJDU839/sources_konkrete_neoforge_1.9.9_MC_1.21.jar) | 328,385 | `0e5644b531086dc5de20b75c6765485210e4f63aef1f80cb8f514a0e33815657` |
| [`sources_melody_neoforge_1.0.10_MC_1.21.jar`](https://cdn.modrinth.com/data/CVT4pFB2/versions/efcdRVZP/sources_melody_neoforge_1.0.10_MC_1.21.jar) | 25,492 | `7f4fe13167916346005ca0d0469d2afd2303bc3f4aaf7d7383add884bc555f77` |

No third-party source archive is needed in the shipped product or uploaded test evidence.

## 4. Licence boundary for temporary hosted controls

[Drippy's pinned licence](https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/LICENSE.md), sections 1.2 and 2, permits an external dependency from the author's official download sources and development of support/addons. It prohibits embedding or redistributing its code or compiled mod in the distributed project. Section 5 identifies the author's CurseForge and Modrinth pages as official sources.

[FancyMenu's pinned DSMSLv3.1 licence](https://github.com/Keksuccino/FancyMenu/blob/ad3fa9c769f92f595ab62eff02ab8db2221b6341/LICENSE.md) makes the same external-dependency distinction and expressly prohibits public compiled releases, mirrors and packaged copies without separate permission.

**Audit conclusion:** downloading the unchanged official releases into disposable hosted CI storage for this compatibility control is consistent with the permitted external-dependency/support use. The licences do not specifically name GitHub Actions; this conclusion applies their dependency terms and is not a claim of separate author endorsement. No rights or access blocker was found for that narrow, nonredistributing route.

Observe the boundary concretely:

- Download official unchanged inputs during the hosted job, with exact size/hash checks and bounded requests.
- Keep all five third-party JARs and source archives out of the product, repository, public caches, releases and uploaded evidence ZIPs.
- Retain provenance URLs, hashes, sizes, diagnostic metadata, sanitized logs and original control-fixture screenshots as evidence. Do not upload a whole `mods/`, game, cache or configuration directory.
- Do not compile, patch, shade, extract or adopt Drippy/FancyMenu code into Menu Works. Read-only reflection in a separate CI observer can identify the actual original provider without replacing its renderer.
- Use only original geometric test fixtures. Do not copy the pack's artwork, character animation, music or external references.

Two licence-label discrepancies are recorded rather than concealed. The Drippy source licence heading says DSMSLv3, while the downloaded normal JAR's metadata says DSMSLv3.1. Both prohibit embedding or rehosting their files and allow the official-source external-dependency route. Konkrete's current CurseForge project-wide label says GPLv3, while **this actual 1.9.9 JAR** and its Modrinth page declare **Apache-2.0**. This audit does not infer permission to redistribute under a more permissive label. Melody 1.0.10's binary metadata and official page declare MIT. Temporary unmodified execution requires no new redistribution of either library.

## 5. Exact early options schema

The pinned parser reads `config/drippyloadingscreen/options.txt` relative to the isolated game configuration directory. It skips comments and blank lines, requires a colon before an equals sign, strips a trailing semicolon and strips enclosing single quotes. The early parser ignores the type prefix; using conventional `S`, `B` and `I` prefixes keeps the fixture legible. Include `##[early_loading]` so the same file is also accepted by the ordinary Drippy/Konkrete configuration reader after handoff. [Drippy's pinned ordinary Options class](https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/common/src/main/java/de/keksuccino/drippyloadingscreen/Options.java) declares that category for the early keys.

This is an **example control fixture**, not a copy of Anya's active options:

```text
##[early_loading]
S:early_loading_window_title = 'Menu Works Drippy CI Control';
S:early_loading_background_texture_path = '/config/drippy-control/background.png';
B:early_loading_background_preserve_aspect_ratio = 'true';
S:early_loading_logo_texture_path = '/config/drippy-control/logo.png';
I:early_loading_logo_width = '320';
I:early_loading_logo_height = '96';
I:early_loading_logo_position_offset_x = '0';
I:early_loading_logo_position_offset_y = '0';
B:early_loading_hide_logo = 'false';
B:early_loading_hide_bar = 'false';
B:early_loading_hide_logger = 'false';
```

Relevant exact keys and semantics:

| Keys | Meaning |
| --- | --- |
| `early_loading_window_title` | Title used to identify the actual early native window |
| `early_loading_window_width`, `early_loading_window_height` | Override dimensions; `-1` retains the FML setting |
| `early_loading_background_texture_path`, `early_loading_background_preserve_aspect_ratio` | Custom background and cover/aspect behavior |
| `early_loading_logo_texture_path`, `early_loading_logo_width`, `early_loading_logo_height` | Logo image and configured display box |
| `early_loading_logo_position_offset_x`, `early_loading_logo_position_offset_y` | Logo offsets |
| `early_loading_bar_background_texture_path`, `early_loading_bar_progress_texture_path` | Optional bar images; leave empty for native drawing |
| `early_loading_bar_width`, `early_loading_bar_height`, `early_loading_bar_position_offset_x`, `early_loading_bar_position_offset_y` | Progress-bar display box and offsets |
| `early_loading_hide_logo`, `early_loading_hide_bar`, `early_loading_hide_logger` | Visibility switches; keep real progress/status visible |
| `early_loading_<corner>_watermark_texture_path` | Optional watermark for `top_left`, `top_right`, `bottom_left`, or `bottom_right`; leave empty for this control |

Empty texture values resolve to no custom image. The parser also deliberately removes the placeholder names `/config/fancymenu/assets/some_image.png`, `some_bar_background_image.png` and `some_bar_progress_image.png`; do not use those names for real fixtures.

The leading `/config/...` image notation is Drippy's local game-relative reference convention. It is not Menu Works' relative asset-root schema. The fixture generator must use paths confined to its disposable game directory and must not transplant those paths into a Menu Works layout.

### Ordinary FancyMenu config: a category header is required

The early parser's permissive behavior must not be applied to FancyMenu's ordinary options. The exact published Konkrete 1.9.9 source archive above contains `de/keksuccino/konkrete/config/Config.java`, SHA-256 `223064f283082da8aba24e499aaddbe93549e623f22ee5e840e9580ad5f853a0`. Its reader begins with a null category and inserts a parsed entry only after a `##[...]` header has established one. A category-less boolean entry is ignored.

Preseed the disposable `config/fancymenu/options.txt` with:

```text
##[tutorial]
B:show_welcome_screen = 'false';
```

This suppresses the synthetic profile's welcome flow instead of clicking a close action that can open external documentation; see the pinned [WelcomeWindowBody](https://github.com/Keksuccino/FancyMenu/blob/ad3fa9c769f92f595ab62eff02ab8db2221b6341/common/src/main/java/de/keksuccino/fancymenu/WelcomeWindowBody.java). Use the real category and a line starting directly with `B:`; the ordinary parser does not trim leading indentation. This is a fixture setting only, not a change to a user's welcome/tutorial preference.

Explicitly select `earlyWindowProvider = "drippy_early_window"` and enable early-window control only in the isolated control's `config/fml.toml`. The Drippy-selected coexistence scenario must preserve that selection throughout. This preparation does not authorize changing a live or TEST instance's FML configuration.

## 6. Fixture and comparison limits

Use three fresh, targeted scenarios:

| Case | Installed test inputs | Explicit provider | Purpose |
| --- | --- | --- | --- |
| Original Drippy baseline | The five original JARs listed above | `drippy_early_window` | Observe the original provider and its handoff |
| Drippy-selected coexistence | The same five JARs plus the exact existing Menu Works 0.3.0-beta.1 JAR | `drippy_early_window` | Verify that Menu Works preserves the selected original provider and its later menu/resource path |
| `menuworks-with-drippy` | The same five upstream JARs remain installed alongside the same unchanged Menu Works JAR | `menuworks_early` | Verify Menu Works provider selection and rendering with the competing upstream provider/dependencies actually present |

The third case changes only its disposable control instance's provider selection. It reuses the saved loading layout from the preceding coexistence case and must record that layout's identity/persistence. This is a new provider-competition environment; the old standalone Menu Works green result cannot establish that integration. Conversely, the existing standalone custom-provider suite should not be repeated or relabeled as newly obtained evidence. Its original run remains the standalone reference.

A small static PNG background and logo are sufficient to prove original Drippy customization. Use independently authored geometry, at most 1024 × 768 for the background and 320 × 96 for the logo, with an explicit encoded-size cap. Together those maximum canvases occupy 3,268,608 bytes as RGBA before decoder/GL overhead. Actual fixture dimensions, hashes and encoded sizes belong in the run evidence. No third-party art or audio, animation decoder comparison, full-pack composition, or exact Unyielding artwork fidelity is implied.

Before claiming the control succeeded, the hosted result needs to establish actual provider name/class and originating hash-pinned JAR, an externally captured original early window before handoff, completion of the real native handoff, and a working title/reload/menu path for the applicable scenario. Provider presence alone is not a custom-frame capture. Any source-derived observation of private state must fail closed if the pinned class shape does not match; it must not substitute a fake progress value or change Drippy behavior.

This document contains **no new cold-start, latency, memory, compatibility, visual or audio pass result**. Existing Menu Works test results are unchanged. Original Unyielding assets, current Miku behavior, Cobblemon Music Presets coexistence, full modpack interactions and replacing/removing FancyMenu or either Drippy component remain outside this narrow original-provider control. See [the existing source inventory](LOADING_SOURCE.md) for those boundaries.

