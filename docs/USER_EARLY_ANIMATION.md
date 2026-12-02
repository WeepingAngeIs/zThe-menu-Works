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

**PASS — the valid local-file early-animation gap is closed for the exact beta.4
candidate and this original fixture. No product change or rebuild was needed.**

- Hosted run: [46986241865](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46986241865), attempt 1.
- Tested harness commit: [`504265967e14aba0c63ee9d7df86a9613568bc26`](https://github.com/WeepingAngeIs/zThe-menu-Works/commit/504265967e14aba0c63ee9d7df86a9613568bc26).
- Original job/log: [143840630913](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46986241865/job/143840630913).
- Consolidated artifact: [15661634769](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46986241865/artifacts/15661634769),
  `menu-works-user-early-evidence-46986241865-504265967e14aba0c63ee9d7df86a9613568bc26`.
- Original artifact ZIP: 32302286 bytes, SHA-256
  `a222e3618c6b424e9bab4f422fb733c6a315a84c785d11f4b56813a1bf8c41ca`.

The job used standard GitHub-hosted `ubuntu-24.04`, Minecraft 1.21.1,
NeoForge 21.1.249 and Temurin Java 21.0.13.1. Only the disposable observer was
compiled. There was exactly **one** cold client launch, no repeated attempt,
and all other workflow jobs were skipped. All 554 indexed payloads in the
downloaded artifact matched their recorded sizes and SHA-256 hashes; this
includes the unchanged historical batch with its original attribution.

### Actual early window and handoff

The selected FML object was `dev.anya.themenuworks.bootstrap.BootstrapWindow`,
named `menuworks_early`, from the exact `aacc6777...6840` archive. Its hook was
installed once. The 3217-byte original local GIF used **`imageio`**, with no
built-in texture in the early layout. Its complete request took **82.395 ms**:
2.261 ms queued, 0.372 ms reading, 22.005 ms reader discovery and 57.618 ms
decoding/compositing. The 1500 ms queue-inclusive deadline was unchanged.
The full bootstrap resource transaction took 110.870 ms.

The observer recorded **166 custom early frames** and all four local uploaded
indices, with decoded frame hashes matching the original fixture. The external
854-by-480 capture succeeded on its first attempt, bracketed by the same selected
provider's live samples. Read-only pixel analysis found 1011 amber and 224 cyan
pixels within the expected bottom-right bounds. The PNG visibly shows the
original local animation; it is neither a stock early-window capture nor a demo
render made outside the game.

The same process completed handoff. By the settled title, the selected provider
reported ten custom handoff frames with no failure. Later resource loading
reported 118 native frames, 117 Menu Works custom frames and eight custom frames
before reload completion. The original 97% capture records actual progress
`0.9722222`, `reloadDone=false` and a custom frame. The native/FancyMenu title
settled, the native Quit callback ran, and the client exited with code 0.
All five approved dependency JARs, the product, local GIF and early layout were
hash-checked after exit and remained unchanged.

### Original current-run screenshots

All six originals are under `cold-user-animation/` in the one artifact. Three
useful captures are:

| File | Actual scope | SHA-256 |
| --- | --- | --- |
| `user-early-animation.png` | Selected Menu Works early provider displaying `ci/user-early.gif` | `a518b54f308b56528389407adf16c52067c20bd5689760a693d0a3e5cc7b6843` |
| `cold-resource-settled.png` | Later custom overlay at actual 97% before completion | `e0deed14330375f27076c6d9cf62c88ec9d34ebb3ea3856879ddf9459c153558` |
| `native-title-after-cold.png` | Settled native title with FancyMenu toolbar and preserved Menu Works shortcut | `62250a39f4c12a04a0b96a58a6700c65c1a308ee7ffb97a19fbb01c3d0dfad3c` |

### Failure boundary and remaining limits

`headless-user-assets.json` records three passing exact-JAR transactions. The
valid file decoded all four original frames. Missing and corrupt local files
failed with `NoSuchFileException` and `IOException`, respectively, closed
automatically, retained zero pixels and rejected renderer access. Their complete
checks took 3.276 ms and 2.084 ms. These checks are **headless, with no screenshot**.
The successful cold case did not enter native fallback, so this run supplies no
new missing/corrupt-file native-window recovery capture. Existing recovery
evidence retains its original candidate/run scope; it is not relabelled as this
beta.4 cold test.

Subsequent exact-candidate rendered malformed-file recovery is recorded separately
in [USER_EARLY_NEGATIVE.md](USER_EARLY_NEGATIVE.md), run 46991138110. That result
does not change this run's original positive/headless evidence or add a rendered
missing-file case.

The client process was observed for 23.553 seconds through exit; peak sampled RSS
was 1268068 KiB for the whole JVM. The local decoded frames occupied 16384 bytes.
These are disposable software-rendered fixture observations, not a per-mod memory
or hardware latency guarantee.

No built-in early case, toolbar click/resize, separate resource reload, audio or
original Drippy control was repeated. There is no private Unyielding migration,
large/custom-format matrix, Windows/DPI result or full FancyMenu/Drippy parity
claim. Loading-mod removal and replacement remain outside this result.
