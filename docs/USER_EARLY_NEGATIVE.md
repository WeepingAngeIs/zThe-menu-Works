# Exact beta.4 malformed user GIF: rendered native recovery

## Scope

The valid local GIF and both loading phases passed in
[46986241865](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46986241865).
That run's missing/corrupt transactions were headless. This check adds only the
missing rendered negative path: one malformed custom GIF in one real cold launch.
Existing branch/run state and open issues/PRs had no active or assigned equivalent
check at preparation. The original passing and historical evidence is reused.

The product is reused without rebuilding:
`the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar`, 210635 bytes, SHA-256
`aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840`.
Its build/source commit remains `7e880e9871ec654ef289e010e518e55e58012e33`,
from run 46968115043. Only disposable fixture/observer code is compiled.

The prior bootstrap and later loading layout bytes are copied unchanged. The
existing local reference `ci/user-early.gif` now contains 13 original synthetic
bytes: `47494638396120002000810000`. This is a GIF89a header and 32-by-32 logical
screen descriptor that declares a four-color global table but is deliberately
truncated before that table and all image blocks. No private or third-party
layout, art or music is used. The input is not added to the product.

The production `forgeclient` fixture remains Minecraft 1.21.1 / NeoForge 21.1.249 /
Java 21 on standard GitHub-hosted Ubuntu 24.04. FancyMenu 3.9.12, Drippy early-window
3.1.5, Drippy runtime 3.1.5, Konkrete 1.9.9 and Melody 1.0.10 remain at their
approved hashes. Each focused job permits one cold attempt. After the diagnosed
observer failure below, one bounded confirmation changes only the observer's
negative-case timing gate. There is no valid-file/headless/built-in case rerun,
new reload or toolbar exercise, or original Drippy control rerun.

## Required evidence

The selected provider must be the actual `menuworks_early` object from the exact
beta.4 JAR, with its hook installed once. Normal `imageio` must discover the GIF
reader and reject the malformed file through an I/O error, within the unchanged
1500 ms queue-inclusive deadline. An unrelated error, timeout, absent file,
alternate provider or unexpectedly successful custom render does not pass.

Read-only live samples must show native early frames continuing after rejection,
zero custom early/handoff frames, zero first-custom timestamp, no custom renderer,
and zero retained decoded, GPU, staging or queued-asset resources. Two live samples
from the same process/provider bracket an untouched external X11 screenshot.
The PNG must show the pinned native red background and bright native status pixels,
with none of the custom backdrop pixels, cyan fixture pixels or distinctive
far-right amber border pixels. The native NeoForge fox may occupy the opposite
edge; its original pixels are neither removed nor mistaken for our custom image.
These pixel checks accompany the zero-custom-frame/resource checks rather than
claiming every coincidentally similar native color is custom output.

The expected rejection mode is an observer-only option, restricted to this local
file/cold fixture. It does not replace the provider, inject a product failure,
change a decoder deadline, transform classes or pause the game. Default positive
assertions are preserved. The real malformed input causes any product failure.

The same process must hand off, show actual native progress before resource
completion and visibly render the later custom resource overlay, reach settled
native/Fancy title controls and execute native Quit with exit code 0. For this
recovery case, the custom pixel proof may occur in the real completion/fade
interval; its original `reloadDone`, raw progress and custom frame counts remain
recorded. This does not claim pre-completion custom rendering when it did not
happen. Positive/timing cases retain their stricter pre-completion assertions.
After exit, all retained dependency/product/input/layout
hashes must still match. The one named evidence artifact includes exact product,
13-byte input, original current captures/logs, and unchanged prior evidence with
its original candidate/run/status. No product or dependency binaries are modified.

## Original observer failure and bounded correction

[46989735182](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46989735182),
harness `862655c9ede37846165782d39518a3722afcba21`, failed. Its original artifact
`15663193250` and index remain `INCOMPLETE_OR_FAILED`; they are carried forward
without changing their original bytes or status.

The genuine selected `menuworks_early` provider rejected `ci/user-early.gif`
through `imageio`/`EOFException` in 305.262 ms, within its unchanged 1500 ms bound.
Its original external native-window capture and live samples show 144 native
early frames, zero custom early/handoff frames, no custom renderer, and zero
retained/GPU/staging/queued resources. Native red/status pixels are present;
the fixture's checked custom colors are absent. Provider identity and the exact
beta.4 JAR match through handoff.

The later overlay recorded nine pre-completion native frames and 108 custom
frames during completion, with no reload failure. Original `cold-resource-done.png`
shows the custom overlay with the truthful status "Resources ready - finishing";
`failure.png` shows the settled native/Fancy title. The observer's earlier
`verifySession` gate nevertheless demanded three custom frames **before**
completion and threw before invoking native Quit. Exit code 1 is therefore an
observer failure, not evidence of a game crash or a successful Quit action.

Inspection of unchanged `LoadingScenes` confirms that native loading remains
available while its asynchronous decoration prepares; its custom layer may then
draw during the native completion interval. The negative-case observer is
corrected to require native in-progress observations and actual later custom
pixels, preserving capture timing and the positive case's stricter timing gate.
No deadline, product bytes, fixture input/layout, dependency, launcher, or title
behavior changes. One bounded confirmation will verify the previously unreached
title controls/Quit checks. No additional retries are requested.

## Result

Pending the bounded observer-corrected confirmation. This document does not claim
a passing result, private Unyielding migration, missing-file cold launch, full
FancyMenu/Drippy parity, or eligibility to remove existing loading mods.
