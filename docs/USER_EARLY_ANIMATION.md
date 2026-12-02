# Exact beta.4 user-supplied early animation

## Distinct scope and candidate

The existing green [46968115043](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46968115043)
tested the prepared **shipped** orbit during actual early loading. It did not test
a successful local-file animation on cold startup. Its headless decoder checks
are not a substitute for that missing native-window evidence.

This check reuses, without rebuilding, `the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar`,
210635 bytes, SHA-256 `aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840`.
The product source/build commit remains `7e880e9871ec654ef289e010e518e55e58012e33`.
Only the disposable observation harness is changed or compiled.

The existing `run-drippy/menuworks-with-drippy` production-launch fixture keeps
FancyMenu 3.9.12, both Drippy 3.1.5 components, Konkrete 1.9.9 and Melody 1.0.10
at their approved hashes. Its one additional early input is an original 32-by-32,
four-frame, looping GIF: an amber border and a cyan/cream square that moves through
four positions, 200 ms per frame. Standard-library code creates the indexed GIF;
no downloaded image, private layout, character art, font or music is used.

The early layout references `ci/user-early.gif` under its normal local assets
directory, with no built-in asset reference. The scene geometry and background
are unchanged. The label identifies the original local fixture. The passing later
loading scene is retained solely to observe this new early path's handoff in the
same cold launch; its separate built-in cold case is not repeated.

## Evidence gates

The exact reused JAR is loaded in a separate bounded, headless Java process using
only its pure bootstrap-resource/asset classes and the launcher's existing Gson
2.10.1. A valid fixture must decode into the independently generated pixel hashes,
four exact delays and loop count through `imageio`, with the existing 1500 ms
queue-inclusive deadline. Missing and corrupt local-file bootstrap transactions
must fail, close automatically, retain no pixels and refuse renderer access.
These are **headless results with no screenshot**, not native-fallback images.
No test calls Minecraft, GL or the provider from that headless process.

Then the normal production `forgeclient` entry point launches the exact candidate
once on Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21. There is no retry, game pause,
alternate provider, changed deadline, product rebuild or altered legacy JAR.

Beta.4's existing public animation counter specifically names `builtin:orbit.gif`.
It therefore cannot prove local animation. The disposable premain observer reads
the actual local texture under the renderer's existing frame mutex, recording its
decoded pixel hashes and advancing uploaded indices after completed custom early
frames. It does not transform classes, call GL, write product fields or add an
artificial pause or timing override. The selected provider object and exact JAR origin come from
the real FML handler, and independent pre/post samples bracket the X11 capture.

The original early PNG must contain the distinctive local fixture colors at the
expected bottom-right bounds. Pixel analysis reads the PNG without altering it.
The same process must visibly reach the later overlay, settled native/Fancy title
and native Quit; exact candidate/dependency/local-input hashes are checked after
exit. At least two distinct local animation frames must have been observed before
handoff, with the normal `imageio` path successful and its bound unchanged.

If that valid cold case fails, the observer continues recording native rendering
and handoff where reachable. Any native fallback capture is separately labelled
and cannot pass the custom-animation gate. This preserves the diagnostic evidence
needed to distinguish a real decoder failure from a harness problem; it does not
turn recovery into successful custom rendering.

The original artifact includes the exact JAR, tiny original input, headless
transaction results, actual current captures/logs and the unchanged prior batch
with its original attribution. No toolbar, resource-reload, audio or original
Drippy-provider control is rerun. No private Unyielding migration, Windows/DPI
result or complete FancyMenu/Drippy replacement is claimed.

## Result

Pending the one focused hosted observation. No product change has been made.
