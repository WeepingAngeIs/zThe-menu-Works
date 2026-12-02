# Own controls below FancyMenu's toolbar

The beta.3 candidate implements the reported overlap fix for Menu Works' heading
and title shortcut beside the retained FancyMenu toolbar. **Partial: build and
packaging passed; actual pointer/resize verification has not run.**

The corrected observer/scope-check commit
`32c694045c5b13e719424f3b3f150c60347bf900` was accepted on `feature/title-editor`,
but GitHub listed no Actions run for it. With no active or queued Actions job,
one unchanged-tree trigger retry was pushed as
`e8e5c7aadd89397ae920b11dbecc80e7cd217d67`; GitHub also listed no Actions run for
that commit at the final check. The reason a run was not created is not known.
There is no new in-game capture or actual-click result for beta.3. Neither the
prior beta.2 screenshots nor the successful build are proof of this visual fix.

The original build artifact is
[menu-works-toolbar-evidence-46941167643-03401e489396894a8f93d75aaed1fffffb80705e](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46941167643/artifacts/15640510133).
Its ZIP is 27048263 bytes, SHA-256
`d00ed3625560caad7ce265464155e4bfcd4c4415bfe451a502c4af814f38325c`;
all 450 indexed payload sizes/hashes were checked after download. Its 218
original captures are reused beta.2 evidence, including one explicitly failed
diagnostic, with their original run attribution. It contains **zero** new
beta.3 screenshots. Archive/headless checks have logs/results, not screenshots.

## Scope

Only our heading, editor toolbar, preview banner and title chrome receive a top
inset. The editor's existing canvas transform uses the resulting available area;
its layout coordinates, anchors and stored draft are unchanged. No title or
loading backdrop, renderer, early provider, loading overlay, asset or music
engine is edited. FancyMenu, both Drippy components, Konkrete and Melody retain
the exact pins in `DRIPPY_CONTROL_SOURCE.md`.

The inset reads FancyMenu's public `MenuBar.PIXEL_SIZE` and `getRenderScale()`
without a compile-time dependency, registration, mutation or copied code. The
approved source is [FancyMenu 3.9.12 at ad3fa9c](https://github.com/Keksuccino/FancyMenu/blob/ad3fa9c769f92f595ab62eff02ab8db2221b6341/common/src/main/java/de/keksuccino/fancymenu/util/rendering/ui/menubar/v2/MenuBar.java).
Its logical toolbar height is 28; its render scale compensates for Minecraft's
GUI scale. This means the default 35-physical-pixel toolbar needs different GUI
insets at scale 1 and scale 3. Reserving the same space when its toolbar collapses
or hides avoids moving our controls during those operations. With FancyMenu
absent, the inset is zero. If its optional API becomes unavailable, a safe
conservative reservation covers the pinned release's largest UI scale without
preventing title entry. That fallback is not separately runtime-tested here.

## Focused hosted verification

The one installable candidate was built on standard `ubuntu-24.04` in
[run 46941167643](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46941167643),
source `03401e489396894a8f93d75aaed1fffffb80705e`. Its successful package check
records 195141 bytes and SHA-256
`89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e`.
That run stopped at the strict nested-class comparison before starting Minecraft;
it has no new in-game screenshots. The continuation reuses this exact JAR and
compiles only the disposable read-only observer. The target remains Java 21,
Minecraft 1.21.1 and NeoForge 21.1.249, using the existing production `forgeclient`
launcher fixture, with the retained Drippy provider configured. No new provider
selection or cold-window claim is made.

External XTest input must actually click the title shortcut, Rotate, Move,
Preview and Undo after resizing 1280x720 to 1024x768. The shifted canvas must
still accept an actual drag and restore its full draft with Undo. Native
Options/Video Settings clicks change GUI scale from 3 to 1; the title shortcut
and Rotate button must remain clear of the expanded FancyMenu toolbar. Full
framebuffer captures and independent live toolbar/input telemetry are retained.

The packaged comparison allows the three changed control classes, the new
safe-area helper and version metadata to differ from beta.2. For nested classes
of the changed controls only, it parses the classfile and normalizes **only source
line numbers** in `LineNumberTable`; all other bytes must match, including the
executable bytecode and other metadata. This resolves the original over-strict
comparison without overlooking behavioral changes in those nested classes.
Every other unpacked entry must be byte-identical, including bootstrap/loading
classes, shared geometry, renderer and original orbit art. Prior evidence from run
46934142009 is copied unchanged with its beta.2 and original-run attribution;
it is not presented as new beta.3 runtime evidence. No repeated full matrix,
audio or headless suite is scheduled. Headless archive checks have logs/results
and no screenshot.

No private Unyielding configuration/art/music is imported, no user profile is
modified and no existing mod is removed. Hosted artifacts contain the product,
original captures, allowlisted logs and provenance, not dependency/observer
JARs, complete fixture profiles, player data or credentials.
