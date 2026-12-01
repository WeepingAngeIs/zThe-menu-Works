# Early bootstrap candidate: one installable JAR

The 0.3.0 candidate targets Minecraft 1.21.1, NeoForge 21.1.249, FML 4.0.44 and Java 21.
This document describes the implementation and acceptance gates. The exact packaged
candidate passed [run 46610192794](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46610192794);
use the [verified bootstrap report](VERIFIED_BOOTSTRAP_BETA.md) for its JAR/hash,
actual-provider cold-boot evidence, original captures and remaining limits.
The earlier [0.2.0 result](VERIFIED_LOADING_BETA.md) remains its own historical result.

## Why the packaging changed

The previous flat ordinary mod JAR was too late to supply an early window. FML
discovers early providers in its SERVICE layer and skips already-discovered files
when it later scans ordinary mods. Merely adding an early service declaration to
that flat file breaks the ordinary-mod role. Ordinary JarJar discovery is also too
late to make an early provider.

The new distribution is one physical installable archive with two internal loader
roles. The outer automatic module `dev.anya.themenuworks.bootstrap` is an FML
library/service and owns early rendering plus shared layout/asset classes. A public
`IModFileCandidateLocator` registers the fixed nested `META-INF/themenuworks/game.jar`
through `IDiscoveryPipeline.addJarContent`. That nested ordinary module owns the
existing `themenuworks` entry point, title/editor and later-loading mixins. Packages
do not overlap across layers. Nothing is extracted into a mods folder or fetched
at runtime. No second product mod ID or separately installed component exists.

Primary references for the independently authored integration:

- [Exact FML early-provider selection](https://github.com/neoforged/FancyModLoader/blob/96010059ad23bfcef8be966c1a675a3abe4c8867/loader/src/main/java/net/neoforged/fml/loading/ImmediateWindowHandler.java).
- [Exact native DisplayWindow lifecycle](https://github.com/neoforged/FancyModLoader/blob/96010059ad23bfcef8be966c1a675a3abe4c8867/earlydisplay/src/main/java/net/neoforged/fml/earlydisplay/DisplayWindow.java).
- [Exact production launcher reference](https://github.com/neoforged/NeoForge/blob/6d9e718cd4c3c9ed0cfb2cd80480d777ea5feed6/buildSrc/src/main/java/net/neoforged/neodev/e2e/RunProductionClient.java).
- [Public predecessor demonstrating one-file service plus embedded game-module discovery](https://github.com/RogueLogix/Cinnabar/commit/a8580264f58670f2c431b7b40af2396b77751225). It was studied as architectural evidence; its implementation, art and licensed code are not bundled or copied.

## Early window and resource loading stay distinct

`menuworks_early` extends FML's existing native DisplayWindow. Window creation,
context setup, event callbacks, resize and game handoff remain native. The true
early loop does not call DisplayWindow's public `render` method; it uses a private
frame path. Therefore overriding that public method alone would produce misleading
later screenshots without replacing bootstrap.

The candidate attaches an original render element using narrowly checked access
to FML's initialized element list and render semaphore. Its own native rendering
has a separate framebuffer; it commits a complete frame only when custom layout
and bounded assets are ready. If the checked native contract or custom inputs
fail, native early rendering continues. This integration is version-sensitive;
future loader compatibility is not inferred from a pass on 21.1.249.

No Minecraft game service, font, texture manager or audio playback is required
before the actual handoff. Real FML startup progress/status are reported without
pretending that a changing startup task is one overall percentage. After handoff,
the normal resource overlay retains its own lifecycle and live ReloadInstance
progress, with the existing Menu Works later decoration and native fallback.

## Hosted acceptance gates

The existing free GitHub-hosted workflow builds the artifact and a separately
excluded CI observer. It retains the existing nine development-client regression
cases, then uses the official NeoForge installer and production `forgeclient`
launch target in fresh disposable checkout directories. No source directories or
development launcher substitute for the packaged artifact in the production suite.

Production scenarios are normal cold boot, saved-bootstrap restart, missing asset,
corrupt asset, malformed bootstrap layout, and an explicitly labelled stock
negative control. Each also exercises actual later loading, a real resource reload,
working title, native Options and Quit. The normal case edits and saves bootstrap
through the actual shared editor; the restart reads that saved layout in a new JVM.

The report checks the actual selected provider object, its class and name, production
launch target, Minecraft/NeoForge/Java versions, outer archive hash and loaded class
bytes. Custom frame counts stop before the native game-window handoff. Original
X11 early captures require that counter and an unchanged early window title before
and after capture. Original later frames come from the real framebuffer. The stock
negative control must fail the custom-provider gate while still booting successfully.

All original PNGs, scenario results, labelled log extracts, headless test results,
package structure report, exact JAR and hashes are consolidated in one
`menu-works-evidence-<run>-<commit>` artifact. The CI observer is omitted. Headless
tests have no screenshots. Software-rendered hosted observations are not a claim
about every operating system/GPU or the complete Unyielding instance.

## Existing pack and asset boundary

Existing provider selection is never changed automatically. The supplied Unyielding
exports selected Drippy's early provider; this candidate does not silently select
itself, remove Drippy/FancyMenu, edit live/TEST profiles or alter music ownership.
Neither Drippy JAR is cleared for removal by standalone original-fixture testing.

The title/Drippy inventories remain in [UNYIELDING_SOURCE.md](UNYIELDING_SOURCE.md)
and [LOADING_SOURCE.md](LOADING_SOURCE.md). Current installed JARs/configuration,
the missing newer Miku title GIF/layout and redistribution rights for pack artwork
remain separate missing inputs. Original geometric artwork is sufficient for the
generic editor/provider test; it is clearly not a reproduction of unavailable art.
