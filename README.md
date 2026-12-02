# The Menu Works Plus

A compact visual editor for the **title, resource-loading screen and early bootstrap layout** in **Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21**. This is the same standalone mod and installable JAR, with mod ID `themenuworks`. Select an element, move it directly, resize it with handles, or rotate it. Images and animations stay relative to the screen edge or center you chose.

This is a **client-only beta candidate**. It edits its own local layouts/assets; it does not change servers, worlds, or gameplay. It has no music player and does not replace Cobblemon Music Presets' playback engine. The exact **0.3.0-beta.2** JAR passed packaged cold boots, later loading/reload, and actual early-provider selection with the original Drippy pair installed. See [the exact verified JAR, completed run, 176 original captures and remaining limits](docs/VERIFIED_DRIPPY_BETA.md). Current full Unyielding migration and Drippy/FancyMenu removal remain unverified.

The first layout is clearly marked **Demonstration layout** and includes an original geometric orbit animation. The existing Unyielding artwork is not included in the JAR.

The same unchanged candidate also passed integration with the approved **Cobblemon Reactive Music Presets 0.1.0-beta.3** through native world entry, synthetic external-music handoff, return to the custom title and resource reload. All five original loading dependencies stayed installed; the disposable fixture configured one music owner. See [the exact pair, run, 208 original captures, output recordings and private-config limits](docs/BETA3_HANDOFF.md).

It also passed a **native editor resize case** with FancyMenu and both Drippy components retained: actual mouse drag, F11 fullscreen and return, 4:3 window resize, Ctrl+Z, and native Options/Done/Quit hits. The unsaved draft and corner-animation margins survived. See [the exact unchanged JAR, run, nine new original captures and remaining limits](docs/NATIVE_INPUT.md).

## Open the editor

Use **Menu Works** on the title screen or press **F8**. On The Menu Works' title, **Edit** opens the same editor and **Vanilla / F6** returns to the ordinary title for the current session.

If FancyMenu is installed, The Menu Works leaves its title in control initially. Opening the editor is safe to preview; **Save** explicitly enables the edited title. A previously saved `layout.json` records that choice for later launches. This does not disable FancyMenu, delete its layouts, or change its global music settings.

With FancyMenu's global toolbar visible, it can partly cover the extra top-right Menu Works shortcut and the editor's top heading. **F8** is the verified editor entry path for that combination; the tested editor controls and native title buttons remain available.

Without FancyMenu, the demonstration appears once its assets are ready. The ordinary title remains usable while work is loading.

## Resource-loading and early-bootstrap editors

Open the title editor, then **More → Choose screen**. Choose **Title screen**, **Resource loading**, or **Early bootstrap**. The same selection, drag, corner-resize, rotation, anchor, snap, preview and undo controls edit each separate layout, with a discard prompt for unsaved changes.

The loading layout supports local images/GIFs, logos, rectangles, static labels, a **Progress** element and a **Status** element. Progress comes directly from Minecraft's active `ReloadInstance.getActualProgress()`; status distinguishes loading resources from completion. Progress/status cannot be replaced with manually entered values. Editor preview is explicitly labelled and uses an example value of 42%; it does not start a reload or claim actual progress.

Saved loading changes apply on the next resource reload or launch. With Drippy installed, the existing loading appearance remains in control until a loading layout is explicitly saved. **F6 during a resource overlay**, or **More → Use native loading this session**, selects the native loading display for that session. The original overlay always retains its reload lifecycle, completion callback, error handling and dismissal; Menu Works draws only after it. Missing/corrupt assets or invalid loading layouts disable the custom loading decoration while leaving that native display active. A loading failure does not invalidate the title layout.

The cold resource phase uses original code-drawn ASCII lettering instead of depending on Minecraft's not-yet-loaded font resources. Lowercase appears as uppercase; unsupported characters appear as `?`. PNG/JPEG/GIF logos and decorations remain available. Loading text rendering is bounded, and the shared existing asset limits still apply.

**The bootstrap window is a distinct, earlier phase.** The one-file 0.3.0 packaging has an outer early service/library and embeds the existing ordinary Menu Works game module. A public discovery locator registers that fixed embedded module. Users install one JAR, and there is one product mod ID. No separate downloadable component is introduced. The early provider is named `menuworks_early`; the mod and editor never change the existing provider selection in `fml.toml`.

The early phase uses only FML, Java, LWJGL and the shared bounded model/asset loader. It reads `bootstrap-layout.json` asynchronously. Its progress/status come from FML's actual startup meters, not a simulated overall percentage. Original code-drawn glyphs work before Minecraft's fonts are ready. An original complete scene is committed only after rendering successfully into an offscreen buffer; failures leave FML's native frame available. The checked integration is pinned to FML 4.0.44 / NeoForge 21.1.249. Early layout Save stays in the editor and explicitly says that it applies on the next launch.

See [Bootstrap packaging and acceptance](docs/BOOTSTRAP_CANDIDATE.md) for the loader boundary, compatibility limits and required production proof. A stock early screenshot is never proof that this provider ran.

The Unyielding exports use two Drippy JARs. The early provider reflects a class from the main Drippy JAR at handoff, so neither is independently removable under that configuration. The original loading artwork was audited but is not bundled or automatically converted. Its `spac.gif` exceeds the bounded image loader's limits. See [the full loading-source inventory and exact limitation](docs/LOADING_SOURCE.md). The original demonstration is the supported starting point for the new editor.

## Make a layout

1. **Click an element** to select it, then **drag** to move it.
2. Use the **corner handles** to resize. Aspect lock preserves the selected element's shape.
3. Use **Rotate / R** to rotate the selection. Return to Move when finished.
4. Choose a corner, edge, or center in the **nine-point anchor control**. Anchor changes preserve the current visible position.
5. Toggle **Snap** for regular spacing, or use the arrow keys for small corrections.
6. Use **Preview** to inspect the layout without editing handles, then **Save** to keep it.

The compact layer controls let you change order, lock a background, duplicate a decoration, or delete an element. **Details** edits the selected element's image reference, text, and supported button action. Use the local image chooser to add your own image or GIF.

| Control | Purpose |
| --- | --- |
| Click / drag | Select / move an element |
| Corner handle | Resize the selection |
| R / Rotate | Rotate tool |
| Arrow keys in Rotate | Rotate one degree; Shift uses fifteen degrees |
| Arrow keys | Nudge the selection |
| Shift + arrow | Nudge by ten reference units |
| Alt + arrow in Move | Resize the selection |
| Ctrl + Tab | Select the next layer |
| Ctrl + Z | Undo |
| Ctrl + Y | Redo |
| Nine-point anchor control | Pin relative to a corner, edge, or center |
| Snap | Align edits to the grid |
| Preview | Inspect the draft without editor handles |
| Save | Validate, persist, and apply the draft |
| F8 on a title screen | Open the editor |
| F6 on The Menu Works title | Use vanilla for this session |

Normal title buttons remain keyboard-focusable. Keep **Singleplayer, Multiplayer, Options, and Quit** in the layout; validation prevents saving a layout that removes those essential actions. The demo also includes Mods and Realms. The Unyielding import preserves its observed five-button set, including Mods. HTTPS link buttons use Minecraft's confirmation screen.

### Keep an animation in the bottom-right corner

Select the animation, choose **bottom-right**, and keep **aspect lock** enabled. Right and bottom insets use negative offsets: for example, `x=-16`, `y=-16` means sixteen reference units inward from those edges. Rotation uses the outer rotated bounds, so rotating the image does not leave its corner sticking outside the screen.

The layout uses a **640×360 reference canvas**. For each window size, the renderer fits that canvas proportionally inside the viewport and converts the result into current GUI units. It does not store positions recalculated from a previous window size. The result follows the window's physical proportions through GUI Scale changes and fullscreen round trips, subject to normal pixel rounding.

On a constrained viewport, decorations shrink uniformly to stay within the safe area and clear button space. If an overlay cannot fit safely, it is hidden instead of covering a control. If required buttons collide, the runtime keeps a usable vanilla title. These rules protect access to the menu; an extreme aspect ratio may therefore show less decoration.

## Use your own assets

Supported formats are **PNG, JPEG, and GIF**. Place your files under:

```text
config/themenuworks/assets/
```

An element references a path relative to that folder, for example `my-background.png` or `overlays/my-animation.gif`. Do not enter an absolute path, web URL, or a path containing `..`. The built-in demonstration animation uses the special reference `builtin:orbit.gif`.

Normal images are editable in Details. The JSON also supports a separate `hoverAsset` for buttons, and the Unyielding import supplies both. Use original artwork or assets you have permission to use. Referencing your local files does not package them into the mod or upload them anywhere.

Large animations can be expensive after decoding even when their compressed file looks small. The loader applies these bounds:

| Limit | Default |
| --- | ---: |
| Encoded image/GIF file | 8 MiB |
| Static image dimension | 4096 pixels per side |
| GIF canvas/frame dimension | 2048 pixels per side |
| Canvas area | 8,388,608 pixels |
| GIF frame count | 120 |
| Decoded pixels for one asset | 32 MiB |
| Retained decoded pixels across assets | 64 MiB |
| Decode request deadline | 1.5 seconds |
| Queued decode requests | 8, served by one worker |
| Whole asset-set deadline | 8 seconds |
| Texture preparation deadline | 8 seconds |

Animations reuse one native image and one GPU texture per asset, rather than creating one GPU texture for each frame. The retained-pixel cap also bounds the current native images and texture pixel dimensions; encoded input, decoder working storage, Java objects, and driver overhead are additional costs. The limit is not a cap on Minecraft's total process memory.

Pixel copying uses a small cooperative work budget. A graphics driver upload can still take longer, so a measured frame-time result is needed before making a performance claim for a particular GPU.

## Import the inspected Unyielding setup

**Import Unyielding** is an optional conversion for the exact FancyMenu title files found in the supplied **Unyielding 1.0.14 and 1.0.15** exports. It checks the title-layout hash and all five image hashes before importing:

- `obsidian.png` background.
- `uniyiel2.png` logo.
- `button.png` and `button1.png` button textures.
- `discord.png` icon and its observed Discord link.

It copies verified local images into `config/themenuworks/assets/imported/unyielding/`, preserves the main button actions, and converts Discord to a stable top-right inset. A newer or altered source is rejected instead of being misidentified as that known preset. The original FancyMenu files remain untouched. No audio or GIF from the original pack is copied by this conversion.

**The supplied exports do not contain the reported bottom-right Miku title animation.** To convert that exact newer setup, provide the affected instance's full `config/fancymenu/` folder plus the animation and any referenced assets stored elsewhere. The original orbit fixture exercises the same anchoring mechanism independently.

FancyMenu is still used for the pack's **loading screen, multiplayer screen, universal backgrounds, window branding, and menu music**. This standalone editor does not establish that FancyMenu is removable. Its global `menu.ogg` configuration remains a separate migration decision when Cobblemon Music Presets owns playback.

See [Unyielding source provenance and conversion](docs/UNYIELDING_SOURCE.md) for exact hashes, source coordinates, other FancyMenu uses, and known limits.

## Saved files and recovery

The mod stores its layout in:

```text
config/themenuworks/layout.json
config/themenuworks/layout.last-good.json
config/themenuworks/loading-layout.json
config/themenuworks/loading-layout.last-good.json
config/themenuworks/bootstrap-layout.json
config/themenuworks/bootstrap-layout.last-good.json
```

Saves validate the complete layout and use a temporary file plus atomic replacement. A previous valid saved layout becomes the last-good backup. Loading a corrupt current file tries that backup without rewriting the broken file. If both fail, the vanilla title remains available. A later successful save preserves an invalid original under a `layout.invalid-<id>.json` name.

Missing files, corrupt images, oversized animations, decode deadlines, and rendering failures keep or return to a working title rather than intentionally replacing it with a blank canvas. Use **F8** to correct the reference or layout. The editor's demo remains available as a recovery starting point; saving a replacement is an explicit choice.

The JSON is human-editable, but the editor is the main workflow. Unsupported fields/actions, duplicate IDs, non-finite coordinates, unsafe paths, and invalid essential-button sets are rejected.

Version 1 title layouts remain readable and are upgraded to version 2 in memory only. An explicit Save writes the new version and preserves the prior valid bytes in the backup. Version 2 identifies `TITLE`, `RESOURCE_LOAD` or `BOOTSTRAP` explicitly; each phase's file and recovery backup are isolated. Loading/bootstrap layouts require visible protected progress and status indicators and cannot contain gameplay/action buttons.

## Build and verification

Builds and tests for this branch run only on **free GitHub-hosted Ubuntu runners** in this public repository. The workflow produces the test JAR, checksums, and test evidence. This work does not merge the default branch, publish a release, or install into a live/TEST instance.

The authored test plan covers geometry, persistence, malformed assets, keyboard/editor interaction, and real client checks under Xvfb. **A plan or authored test is not a passing result.** Use the exact workflow run and evidence delivered with a particular JAR to determine which checks actually ran.

See [Test plan and reporting boundaries](docs/TEST_PLAN.md). The [approved Music Presets beta.3 integration](docs/BETA3_HANDOFF.md) passed native world entry, current-context handoff, return to the custom title and reload with no overlap in 1031 channel observations. The [earlier beta.2 sound controls](docs/AUDIO_COEXISTENCE.md) retain the editor/title/reload/fallback evidence and the existing conflict when FancyMenu's independent global track is also configured. Full private Unyielding-pack integration, the missing actual Miku animation, physical audio and Windows-specific behavior remain outside these hosted fixtures.

See [Verified same-JAR loading and Drippy coexistence](docs/VERIFIED_DRIPPY_BETA.md) for the exact 0.3.0-beta.2 JAR, successful focused run, 52 passing headless checks, nine passing development-client scenarios, six passing packaged standalone scenarios, two new coexistence cases, and the reused original Drippy baseline. Its one artifact contains 176 original captures with their source run/commit and exact JAR bindings. Completed checks were carried forward unchanged after an observer-only correction. The [0.3.0-beta.1 bootstrap report](docs/VERIFIED_BOOTSTRAP_BETA.md) and [0.2.0 loading report](docs/VERIFIED_LOADING_BETA.md) retain their own historical scope. [Screenshot evidence](docs/SCREENSHOT_EVIDENCE.md) records every batch. Headless checks have results but no screenshots.
