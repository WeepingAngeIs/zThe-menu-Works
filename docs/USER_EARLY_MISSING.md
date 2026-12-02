# Exact beta.4 configured animation file missing at cold launch

## Distinct remaining evidence gap

The exact beta.4 valid user GIF passed in run 46986241865; its missing-file
transaction was headless, with no screenshot. Rendered malformed-GIF recovery
passed in run 46991138110. Historical rendered missing-file captures belong to
beta.1/beta.2 and do not establish this exact candidate's behavior. Those results
are reused without rerunning their cases. Branch/run state and open issue/PR
inventory were idle with no equivalent assigned check at preparation.

This check adds one real cold launch with the approved synthetic user layout
unchanged and its configured `ci/user-early.gif` absent. A fresh disposable profile
is created; no animation is copied into that path and no existing file is deleted.
Both absence-before-launch and absence-after-exit are recorded. The normal loader
must report `NoSuchFileException` at `input-read` within its unchanged 1500 ms
queue-inclusive deadline, before reader discovery or pixel decoding. A malformed
file, timeout, alternate provider or unexpectedly successful load does not pass.

## Exact package and preserved scope

- Product: `the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar`, 210635 bytes.
- SHA-256: `aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840`.
- Product source/build commit: `7e880e9871ec654ef289e010e518e55e58012e33`, run 46968115043.
- Reused evidence: run 46991138110, artifact 15663139299, index SHA-256
  `12cd35f7db33b705e435ccd55c87a6b74425382a09c7c0c07d818be64c64dd2e`.
- Runtime: Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21, genuine production
  `forgeclient` on standard free GitHub-hosted Ubuntu 24.04.
- Exact retained dependencies: FancyMenu 3.9.12, both Drippy 3.1.5 components,
  Konkrete 1.9.9 and Melody 1.0.10, using existing approved sizes and hashes.

The product is neither changed nor rebuilt. Only the disposable observer is
compiled. Its new missing-file option requires the existing explicit local-file,
expected-failure cold fixture. Default valid/malformed observer behavior remains
unchanged. No product deadline, loading backdrop, title/editor control, legacy
dependency or launcher behavior is modified.

## Required original evidence

Actual selected-provider identity and origin must match `menuworks_early` from
the exact candidate, with its hook installed once. Live samples must show native
early frames continuing after the expected missing-file failure, zero custom
early/handoff frames, no custom renderer, and zero retained/GPU/staging/queued
decoration resources. The existing read-only pixel checks require native status
pixels and absence of the fixture's custom colors in an untouched external X11
capture bracketed by same-process/provider samples.

The same process must complete handoff, retain actual native resource progress,
reach the original title with active native Singleplayer/Options/Quit controls,
invoke the native Quit button callback and exit with code 0. Later overlay pixels
retain their actual raw progress and `reloadDone` state; custom visibility during
completion is explicitly labeled. No new pointer, editor, reload, audio, valid-GIF,
malformed-GIF, built-in or original Drippy-provider case is run.

After exit, all five dependency JARs, the exact product and supplied layout bytes
must still match, and the configured animation path must remain absent. One
named artifact consolidates original current captures/logs, the exact JAR and
unchanged prior evidence with its original run/candidate/status. Private assets,
player data, credentials and dependency/observer binaries are excluded.

## Result

Pending the single hosted missing-file cold observation. No passing result,
private Unyielding layout migration or FancyMenu/Drippy replacement/removal parity
is claimed by this preparation.
