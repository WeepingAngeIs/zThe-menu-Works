# Unyielding loading-screen source inventory

This is a read-only inventory of the two user-provided Unyielding pack exports, checked on 2026-11-30. It distinguishes the NeoForge bootstrap window from Minecraft's later resource-loading overlay. It is evidence for an independent loading-screen implementation in **The Menu Works**, not a claim that this mod replaces all Drippy or FancyMenu behavior. No pack, installed instance, source asset, FML setting, or existing mod was changed during this audit. No Java process, local build, or local test was run.

## 1. Exact source exports

| User-provided archive | Bytes | SHA-256 |
| --- | ---: | --- |
| `Cobblemon Unyielding-1.0.14.zip` | 315,700,449 | `e8ca8063be848a7e7658eb7bc8cd0dc08da06cf5b8e33f7fe7e3ddac23f5e0a0` |
| `Cobblemon Unyielding-1.0.15.zip` | 315,728,085 | `a8675046c89baef05428269218160e121f1452e7bf6c7ce07f1cb1b171dcc27e` |

Both `manifest.json` files identify Minecraft **1.21.1**, **NeoForge 21.1.249**, and recommended memory 8192 MiB. The manifest project/file pairs and their corresponding `modlist.html` names were checked together. The relevant mod versions are identical between these exports. These archives contain download references for the five components below, not their JAR bytes; an active installation and binary hashes have not been verified.

| Component and responsibility | Exact referenced JAR, confirmed on author file page | CurseForge project / file |
| --- | --- | --- |
| Drippy Early Loading Module: bootstrap window before Minecraft's client UI | `drippyloadingscreen-earlywindow_neoforge_3.1.5_MC_1.21.1.jar` | [1390924 / 8552908][early-file] |
| Drippy Loading Screen: resource-loading overlay inside Minecraft | `drippyloadingscreen_neoforge_3.1.5_MC_1.21.1.jar` | [511770 / 8552907][drippy-file] |
| FancyMenu: layouts, elements, other menus and configured menu audio | `fancymenu_neoforge_3.9.12_MC_1.21.1.jar` | [367706 / 8752297][fancy-file] |
| Konkrete: shared dependency | `konkrete_neoforge_1.9.9_MC_1.21.jar` | [410295 / 5453385][konkrete-file] |
| Melody: FancyMenu audio dependency | `melody_neoforge_1.0.10_MC_1.21.jar` | [938643 / 5453382][melody-file] |

The `manifest.json` hashes are `26061d555414651937b41dbcdef238193e504044d3ee266ab8e24c565d7b1fbb` for 1.0.14 and `86df698dfa4367147b4149df00c97c3e892495209bee967023863b14a1341271` for 1.0.15. Their `modlist.html` hashes are respectively `087091a49f809c0c4102fa44bc1c1dec7931652d314ca09925180eaaf8fd77d0` and `dec1fb8faa8ffab6ae899f3180989fe6b917478f0902b8324925fe1425763c54`.

## 2. Source pins and dependency boundaries

Primary implementation inspected: [Keksuccino/Drippy-Loading-Screen, commit `40e343c75a767ab1b887c52e09fa675edfb96e04`][drippy-pin], on `v3-1.21.1`, dated 2026-08-01. Its [version properties][drippy-properties] and main class declare **3.1.5**, matching the version and day on both official Drippy file pages. This is a matching declared source version, **not a reproducible-build or binary-equivalence attestation**.

The normal JAR's [NeoForge metadata][drippy-metadata] declares mod ID `drippyloadingscreen` and required dependencies `fancymenu >= 3.9.9`, `konkrete >= 1.9.0`, `neoforge >= 21.1.47`, and `minecraft >= 1.21.1`. Its Java FML loader range starts at 2. These are source metadata ranges, separate from the exact versions in the pack.

The early module is a separate bootstrap service JAR. Its source tree has service registrations for `net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper` and `net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider`; no ordinary `neoforge.mods.toml` is present in that module. The provider name is **`drippy_early_window`**, and the bootstrap service name is `drippy_early_window_bootstrap`. The [build description][early-build] uses compile-only FML loader 4.0.24 and LWJGL 3.3.3 libraries and shades `com.github.Keksuccino:japng:0.5.3` for APNG decoding. These are source build dependencies, not extra pack mod IDs.

At handoff, the early provider resolves `de.keksuccino.drippyloadingscreen.neoforge.CustomLoadingOverlay` in the Minecraft module layer. That class belongs to the **normal Drippy JAR** and extends Minecraft `LoadingOverlay`. The early provider throws if it cannot resolve that counterpart. Treat the two Drippy files as a connected pair, not independently removable components. See the [provider][early-provider] and [runtime overlay class][runtime-overlay].

For FancyMenu, [commit `ad3fa9c769f92f595ab62eff02ab8db2221b6341`][fancy-pin] declares 3.9.12. Its [metadata][fancy-metadata] requires `konkrete >= 1.9.4` and client-side `melody >= 1.0.6`, and lists Drippy as optional. It also lists optional `findme`, `rinku`, `fancy_entity_renderer`, and `watermedia` integrations. Their removal is outside this audit. FancyMenu's current branch has moved to a newer version, so the pinned 3.9.12 source was used for dependency claims.

### Flat ordinary JAR: bootstrap discovery limitation and later one-file candidate

NeoForge 21.1.249's FML **4.0.44** source was also inspected, pinned to [official FancyModLoader commit `96010059ad23bfcef8be966c1a675a3abe4c8867`][fml-pin]. `ImmediateWindowHandler.load` chooses bootstrap services from the **SERVICE** module layer before ordinary mod loading. `TransformerDiscovererConstants` classifies JARs exposing either early-window SPI as SERVICE candidates. `ModDirTransformerDiscoverer` scans top-level mod JARs at that stage. `LaunchContext` records those already loaded paths; later `ModDiscoverer.addPath` skips a path already located. [FML source][fml-pin]

The resulting constraint is specific: adding early-window service entries directly to the existing ordinary client-mod JAR makes that JAR a service-layer candidate and prevents its later discovery as the ordinary title/editor mod. Putting the provider only in ordinary JarJar dependencies is too late for the initial provider selection. This is a source-supported packaging blocker, not a failed user installation or a runtime test result. No supported same-ordinary-JAR bootstrap route has been established here.

That was the verified 0.2.0 scope: preserve the selected Drippy early provider and add independent support for the **later resource overlay**. The 0.3.0 candidate uses a different one-file structure: an outer early service/library and the fixed embedded ordinary Menu Works game module, registered through the public candidate-locator API. That structure passed actual packaged production cold boots in [run 46610192794](VERIFIED_BOOTSTRAP_BETA.md). This does not erase the flat-JAR limitation or make ordinary JarJar discovery early enough. See [the independent implementation and exact production gates](BOOTSTRAP_CANDIDATE.md); a stock screenshot is not custom-bootstrap proof.

No result here permits removal of either Drippy JAR. The normal Drippy JAR remains necessary for the existing selected early provider's reflected handoff, even if a new renderer decorates its later overlay. For that path, `CustomLoadingOverlay` passes the supplied `ReloadInstance` and completion consumer directly to `LoadingOverlay` and does not override `render`.

Official source archives used for this loader-boundary check:

NeoForge's released loading sources were also matched byte for byte to commit
[`6d9e718cd4c3c9ed0cfb2cd80480d777ea5feed6`](https://github.com/neoforged/NeoForge/tree/6d9e718cd4c3c9ed0cfb2cd80480d777ea5feed6).
Its [`NeoForgeLoadingOverlay`](https://github.com/neoforged/NeoForge/blob/6d9e718cd4c3c9ed0cfb2cd80480d777ea5feed6/src/main/java/net/neoforged/neoforge/client/loading/NeoForgeLoadingOverlay.java)
overrides the base overlay renderer; both later-overlay paths need observation. The exact
[`Minecraft` patch](https://github.com/neoforged/NeoForge/blob/6d9e718cd4c3c9ed0cfb2cd80480d777ea5feed6/patches/net/minecraft/client/Minecraft.java.patch)
places frame-event calls around `GameRenderer.render`, but [NeoForge's game event bus](https://github.com/neoforged/NeoForge/blob/6d9e718cd4c3c9ed0cfb2cd80480d777ea5feed6/src/main/java/net/neoforged/neoforge/common/NeoForge.java)
starts shut down and is enabled during [`ClientModLoader.completeModLoading`](https://github.com/neoforged/NeoForge/blob/6d9e718cd4c3c9ed0cfb2cd80480d777ea5feed6/src/main/java/net/neoforged/neoforge/client/loading/ClientModLoader.java). Those event listeners
therefore cannot establish pre-completion cold resource-frame evidence: the first dispatched
Post can follow a suppressed Pre in the same frame. A passive observer outside the actual
`GameRenderer.render` invocation can cover that cold boundary without the bus. The distinct
bootstrap window still requires its separate pre-game provider observation.

| Source archive | SHA-256 |
| --- | --- |
| [NeoForge 21.1.249 sources][neo-sources] | `59d680299ee7c02f296875dfc772e56d1b3fef952068d0fc76cf1d2916d35d3d` |
| [FML loader 4.0.44 sources][fml-sources] | `a39fbd9043eade48193a74e1f4e672a98b83df4ff62075fef39e66e0515dbd7f` |
| [FML earlydisplay 4.0.44 sources][earlydisplay-sources] | `de892b6905d2563656d53031802b76c41aa5ded225dfa9c6640cf11e8c54656c` |

## 3. Bootstrap window: actual configuration

Paths below are relative to the exported pack's `overrides/` directory. The bootstrap settings are byte-identical in both exports:

| File | Bytes | SHA-256 |
| --- | ---: | --- |
| `config/fml.toml` | 1,557 | `193037e1e6e973f79227f021ce47e09994752eadd28ad3867ccf08ef571086c2` |
| `config/drippyloadingscreen/options.txt` | 2,236 | `6b4af1b8eebba65f072ad7d76e5d8c281ac2f1c45623bab5b71854039f1ef7b4` |

`fml.toml` explicitly enables early-window control and selects `earlyWindowProvider = "drippy_early_window"`. Its configured initial size is **1024 × 768**, framebuffer scale 1, maximized false. Drippy's own width/height overrides are both `-1`, which its [provider][early-provider] interprets as retaining the FML dimensions. Its window title is **Cobblemon Unyielding**.

| Early element | Actual asset / configuration | Placement and size values |
| --- | --- | --- |
| Background | `/config/fancymenu/assets/obs.png`; preserve aspect true | Covers window while preserving image ratio |
| Logo | `/config/fancymenu/assets/load.png`; visible | 480 × 218; X offset 0, Y offset −76 |
| Progress bar | Visible; custom background and progress texture paths both empty | 400 × 40; X offset 0, Y offset +50 |
| Top-left watermark | `/config/fancymenu/assets/evey.png` | 348 × 332; X offset +50, Y offset +326 |
| Other three corner watermarks | All asset paths empty | Stored defaults 100 × 100, offsets 0; no custom image to draw |
| Loader messages | `early_loading_hide_logger = false` | Visible loader logger |

### Coordinate interpretation

The pinned provider scales elements uniformly from its initial window using the smaller width/height ratio. Background aspect preservation uses **cover/crop**, not letterboxing. The logo is horizontally centered; its top uses 35% of window height plus the scaled Y offset. The bar is centered below the logo with spacing and its own offset, then clamped inside the window. Corner watermark offsets use their named viewport corners. These are bootstrap coordinates, independent of the later Minecraft GUI scale. [Implementation][early-provider]

Consequently, at the exported 1024 × 768 starting size, direct arithmetic from the source settings gives logo rectangle approximately **(272, 192.8), 480 × 218**, progress rectangle **(312, 492.8), 400 × 40**, and watermark **(50, 326), 348 × 332**. These are calculated expected rectangles, not measurements from a running client. The logo source ratio is 1672:941, but the configured box is 480:218; the watermark is square source art in a 348:332 box. An importer must distinguish faithful source stretching from a new preserve-shape choice.

The reference-size file records width 1024 and height 768 in both packs; only timestamp/comment text differs:

| Export | `config/drippyloadingscreen/early_window_reference.properties` SHA-256 | Stored timestamp |
| --- | --- | --- |
| 1.0.14 | `c0c714c822c653364ae178e211e47bf4f5ab26178cd1652636273f0f176a161e` | `1794635144799` |
| 1.0.15 | `2e15c1773e68d492369da61b4e33e4ac3b33e4488e87e4a594b4baa052a29537` | `1795739283220` |

The early [bootstrapper][early-bootstrapper] replaces the default FML provider only when early-window control is enabled; it preserves an explicitly different provider. The pack already explicitly chooses Drippy. Loading-screen support must not silently rewrite this setting. Bootstrap needs its own loader-level entry point before Minecraft UI classes exist; a title-screen or ordinary client-overlay callback alone cannot render this phase.

## 4. Later Minecraft resource-loading overlay

`config/fancymenu/customization/loading.txt` is **25,600 bytes**, SHA-256 **`0afee494a2a3b8855424354af5b169baaf158f718d681bffcb3bf8c319518775`**, identical in both exports. It enables the `drippy_loading_overlay` identifier, index 0, without random selection or nonempty load requirements.

The file sets GUI scale 3.0 and autoscale base **2560 × 1361**. Element metadata separately records **2560 × 1363**, GUI **853 × 454**, scale **3.0022042615723734**. Preserve this two-pixel discrepancy in the audit rather than quietly treating the two source bases as identical.

The active background is `/config/fancymenu/assets/spac.gif`, with `keepaspectratio = true`, repeat/slide/parallax false, and animation restart on menu load false. Panorama, solid color, slideshow, video, browser, shader, and decoration-overlay alternatives are disabled. The disabled video block refers to **`space.mp4`**, which is absent from both archives; its stored volume/master-channel fields are not evidence of active video playback.

| Active custom element | Source identity and appearance | Source placement |
| --- | --- | --- |
| `drippy_vanilla_bar` | Instance `d5d3977a-eb74-44bb-bd89-06f5be09cf0d-1785334755320`; color `#F5C975FF` | Bottom-centered; X +76, Y −21; 320 × 7; auto-sizing false |
| First `text_v2` block | Pink `#FF86C8FF`; scale 3; line spacing 2; content includes **Loading...**, **Please wait**, and **It might take a while** | Mid-centered; X −363, Y −135; 346 × 205; auto-sizing true |
| Animated image | `/config/fancymenu/assets/kasane-teto-teto.gif`; white tint; no repeat, nine-slice, or restart | **Anchored to the custom progress-bar element**, X +104, Y −67; 115 × 60; auto-sizing true |
| Second `text_v2` block | Pink `#FF86C8FF`; scale 2; line spacing 2; “If the game freezes do not close it just wait” | Mid-centered; X −424, Y +176; 464 × 46; auto-sizing true |

These custom elements have `stay_on_screen = true`, zero rotation and animated offsets, no parallax, and no individual fade/delay. The native `progress_bar` and `mojang_logo` entries are both hidden. The custom progress indicator remains, so hiding those native entries is not evidence of a loading screen without progress. The text uses FancyMenu's `text_v2` formatting markers; exact wrapping and element-anchor semantics require either its renderer or deliberate translation, not raw reuse of coordinates in a different model.

The GIF is named **kasane-teto-teto.gif**, not Miku. The inspected exports do not establish the user's current Miku overlay or its present placement. The 360:340 image in a 115:60 source box also needs an explicit preserve-shape policy during translation.

### Lifecycle and universal-layout interaction

All four general Drippy options are true: `early_fade_out_elements`, `allow_universal_layouts`, `fade_out_loading_screen`, and `wait_for_textures_in_loading`. The pinned runtime [LoadingOverlay mixin][loading-mixin] renders its FancyMenu screen around Minecraft's resource-overlay lifecycle and reinitializes on GUI-size changes. A [separate NeoForge mixin][neoforge-loading-mixin] wraps the normal NeoForge overlay. Its applicability is gated by the [ordinary mixin plugin's Konkrete/FancyMenu class checks](https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/common/src/main/java/de/keksuccino/drippyloadingscreen/mixin/DrippyMixinPlugin.java), not by absence of the early module; the early JAR can remain installed while a different provider is selected. These are different paths from the bootstrap SPI.

`config/fancymenu/customization/universal_layout.txt` is enabled, applies its own `spac.gif` background, and blacklists only `pause_screen`; its `keepaspectratio` is false. Drippy's [layout-selection mixin][layer-mixin] passes the configured universal-layout flag into FancyMenu's lookup for this overlay. The universal layout therefore remains relevant. Exact visual precedence between the universal and loading-specific backgrounds was not observed in a client; importing one file is not proof of an exact composite reproduction.

## 5. Actual assets and bounds

All five active loading assets below exist under `overrides/config/fancymenu/assets/` and are byte-identical between the two exports. Metadata was read as file data; these are not runtime performance measurements.

| Asset | Encoded bytes | Dimensions / frames | SHA-256 |
| --- | ---: | --- | --- |
| `obs.png` | 64,043 | 1920 × 1080; one RGB image | `d5040b09b084888815f81a3023c3a62340f538a2877be26735f096a45a136d2c` |
| `load.png` | 485,969 | 1672 × 941; one RGBA image | `2214c32872b961d5fbaf0ecc0391ab8bc6a6892b24c97f13a95f3114a396f53e` |
| `evey.png` | 192,018 | 1080 × 1080; one RGBA image | `029ec1977016d258d7db173dbcabd9d256fffabd71785863dc8e107bcf2c63ce` |
| `spac.gif` | 20,620,000 | 960 × 540; 201 frames | `d080e46ed50a447299356fc3111c1e99bc15b5495d96898382cf1764c469d629` |
| `kasane-teto-teto.gif` | 284,688 | 360 × 340; 7 frames | `0f13ba78042ce96e7727f944c46f9c1e3660f3d1f1c71ad16ed6505d2a76a0c3` |

`spac.gif` records 50 ms per frame, a 10.05-second cycle, infinite looping, and disposal method 1. Teto records 100 ms per frame, a 0.7-second cycle, infinite looping, and disposal method 1.

At four bytes per full-canvas pixel, retaining every `spac.gif` frame would require **416,793,600 bytes, approximately 397.5 MiB**, before decoder working memory, native images, GPU textures, or other assets. Teto's equivalent figure is 3,427,200 bytes. The three early PNGs together expand to 19,253,408 bytes of RGBA pixels. These calculations explain why encoded file size alone is not a sufficient bound.

The title implementation's existing limits of 8 MiB encoded per asset, 120 frames, 32 MiB retained per asset and 64 MiB aggregate make the unmodified `spac.gif` inadmissible on multiple counts. Loading support should keep explicit phase budgets and functional stock loading when an asset is rejected. It must not silently remove limits, ship a substituted animation as though it were the original, or claim an exact migration of this background. A smaller user-authorized derivative or a separately designed bounded streaming decoder would be a distinct decision.

The pinned Drippy early [texture loader][early-textures] supports APNG sequences and static STB decoding. The inspected local-loading path does not show analogous encoded-size/frame-count/time ceilings. Its provider also has a remote-image path with a 20-second request timeout; the pack's early references are all local. Source inspection does not establish its measured peak memory, actual frame rate, or decode latency. The Menu Works should use its own bounded loader, not inherit assumptions from that implementation.

## 6. Audio ownership and rights

No active audio element or executable audio action was found in `loading.txt`; its layout action block is empty. Early options contain image paths, progress/logger controls, and window settings, with no configured audio source. Disabled video blocks retain generic volume/channel fields and should not be activated during migration.

FancyMenu's **global** options are different: `play_vanilla_menu_music = false`, and `global_menu_music_tracks` points to `/config/fancymenu/assets/menu.ogg`. The file also preloads `bg.mp4` and `ls.mp4`, neither present in these exports. These are existing configuration facts, not evidence that a track successfully played during either loading phase. The Menu Works must not copy `menu.ogg`, start a second music engine, or rewrite these settings as a side effect of loading support. The separate Cobblemon Music Presets mod retains playback ownership; coexistence with FancyMenu's configured track needs an explicit user migration decision and paired runtime verification.

The pack uploads establish access to the images, **not redistribution rights** for their art, characters, or animation. No licence or permission establishing redistribution of these five loading assets was found. Any supported import should consume the user's local files after explicit selection, preserve source/hash checks, and keep them out of source control and the distributed JAR. Shipped demonstrations must use original or independently authorized fixtures.

Drippy's pinned [licence][drippy-license] restricts copying its code or compiled mod into another distributed product. This audit uses implementation and API evidence only. No Drippy source, JAR, bundled image, or decoder is being adopted into The Menu Works. A matching behavior implemented independently is distinct from a Drippy-derived build. The version-properties licence label says DSMSLv3.1 while the pinned `LICENSE.md` heading says v3; both source facts are retained rather than selecting a more permissive interpretation.

## 7. What remains and what Anya should send

The inspected files are November 2026 exports, not a read of the currently active instance. For an exact current loading/title migration, send one relative-path-preserving archive containing:

1. `config/fml.toml`, the complete `config/drippyloadingscreen/` directory, and the complete `config/fancymenu/` directory, including `customization`, `assets`, universal layouts, menu registry, options, and any externally referenced files.
2. The **actual current Miku GIF or animation directory**, its enabled layout block/reference, and any image outside those directories. A screenshot alone cannot recover anchor, scaling, animation or action settings.
3. Current mod filenames or an exported manifest, especially both Drippy JARs, FancyMenu, Konkrete, Melody, and Cobblemon Music Presets; exact user-provided JARs or hashes if binary-level compatibility verification is needed.
4. A cold-start capture showing the early window, its handoff, resource overlay and title screen, plus the desired result at windowed and fullscreen sizes. Include window dimensions, display scale and Minecraft GUI scale. This documents observed composition and resolves the universal-layout precedence uncertainty.
5. The permission/licence for any asset intended to be distributed. Personal local reference support does not require bundling the art in the mod.

Loading support alone does **not** make FancyMenu removable. The exports still use it for the title layout, multiplayer screen, universal backgrounds, configured global music, and window branding/icons. The normal Drippy JAR requires FancyMenu; the early Drippy provider requires its normal runtime counterpart. See [the title/FancyMenu source inventory](UNYIELDING_SOURCE.md) for the other layouts. Nothing was removed or recommended for removal by this audit.

Not tested here: actual boot or resource reload, either source JAR's bytecode, pack-wide mod interaction, renderer precedence, artwork fidelity, cold-start time, memory peaks, fullscreen/GUI-scale behavior, audio coexistence, or the current Miku regression. Hosted validation of independently implemented support must report bootstrap and later overlay results separately; a passing title-screen test does not cover either phase.

[early-file]: https://www.curseforge.com/minecraft/mc-mods/drippy-early-loading-module/files/8552908
[drippy-file]: https://www.curseforge.com/minecraft/mc-mods/drippy-loading-screen/files/8552907
[fancy-file]: https://www.curseforge.com/minecraft/mc-mods/fancymenu/files/8752297
[konkrete-file]: https://www.curseforge.com/minecraft/mc-mods/konkrete/files/5453385
[melody-file]: https://www.curseforge.com/minecraft/mc-mods/melody/files/5453382
[drippy-pin]: https://github.com/Keksuccino/Drippy-Loading-Screen/tree/40e343c75a767ab1b887c52e09fa675edfb96e04
[drippy-properties]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/gradle.properties
[drippy-metadata]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/neoforge/src/main/resources/META-INF/neoforge.mods.toml
[early-build]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/earlywindow/build.gradle
[early-bootstrapper]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/earlywindow/src/main/java/de/keksuccino/drippyloadingscreen/earlywindow/bootstrap/DrippyEarlyWindowBootstrapper.java
[early-provider]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/earlywindow/src/main/java/de/keksuccino/drippyloadingscreen/earlywindow/window/DrippyEarlyWindowProvider.java
[early-textures]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/earlywindow/src/main/java/de/keksuccino/drippyloadingscreen/earlywindow/window/texture/EarlyWindowTextureLoader.java
[runtime-overlay]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/neoforge/src/main/java/de/keksuccino/drippyloadingscreen/neoforge/CustomLoadingOverlay.java
[loading-mixin]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/common/src/main/java/de/keksuccino/drippyloadingscreen/mixin/mixins/common/client/MixinLoadingOverlay.java
[neoforge-loading-mixin]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/neoforge/src/main/java/de/keksuccino/drippyloadingscreen/mixin/mixins/neoforge/client/MixinNeoForgeLoadingOverlay.java
[layer-mixin]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/common/src/main/java/de/keksuccino/drippyloadingscreen/mixin/mixins/common/client/MixinScreenCustomizationLayer.java
[drippy-license]: https://github.com/Keksuccino/Drippy-Loading-Screen/blob/40e343c75a767ab1b887c52e09fa675edfb96e04/LICENSE.md
[fancy-pin]: https://github.com/Keksuccino/FancyMenu/tree/ad3fa9c769f92f595ab62eff02ab8db2221b6341
[fancy-metadata]: https://github.com/Keksuccino/FancyMenu/blob/ad3fa9c769f92f595ab62eff02ab8db2221b6341/neoforge/src/main/resources/META-INF/neoforge.mods.toml
[fml-pin]: https://github.com/neoforged/FancyModLoader/tree/96010059ad23bfcef8be966c1a675a3abe4c8867
[neo-sources]: https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.249/neoforge-21.1.249-sources.jar
[fml-sources]: https://maven.neoforged.net/releases/net/neoforged/fancymodloader/loader/4.0.44/loader-4.0.44-sources.jar
[earlydisplay-sources]: https://maven.neoforged.net/releases/net/neoforged/fancymodloader/earlydisplay/4.0.44/earlydisplay-4.0.44-sources.jar
