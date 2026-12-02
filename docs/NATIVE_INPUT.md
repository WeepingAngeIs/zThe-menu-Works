# Native input through editor resize with retained loading mods

This focused case is **pending hosted execution**. It does not rerun the original
Drippy provider cold-boot test or claim a new product build. The candidate stays
`the-menu-works-neoforge-1.21.1-0.3.0-beta.2.jar`, 193690 bytes, SHA-256
`d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404`, source
`f6f48a930d44d2d2b7336e6f466fe3e7b03f3236`.

## New case and reason

The earlier retained-stack reload cases called Minecraft's reload method, and
the display matrix drove GLFW directly in the standalone client. This case
instead sends actual XTest pointer/keyboard events to the production client's
X11 window, keeping FancyMenu 3.9.12, both Drippy 3.1.5 components, Konkrete 1.9.9
and Melody 1.0.10. Their existing exact byte/hash pins are unchanged.

The standard free hosted Ubuntu runner uses Minecraft 1.21.1, NeoForge 21.1.249,
Java 21 and the official installed `forgeclient` launch path. It reuses the exact
candidate and complete green batch from run 46848977553. Only a disposable,
non-distributed observer is compiled; it does not depend on product class output.

1. From the settled retained native title, send F8 and drag the original orbit
   in the real editor, leaving an unsaved move and selection.
2. Send F11 to enter real monitor-attached fullscreen at 1920x1080, then F11 to
   return to 1280x720. Verify actual native keyboard deliveries, monitor state,
   editor identity, selection and the exact unchanged unsaved draft.
3. Resize the X11 window to 1024x768 at requested GUI scale 3, checking reflow,
   bottom-right reference margins, square shape, safe fit and button clearance.
4. Send Ctrl+Z and verify the original draft returns, including the animation's
   reference margins. Capture two distinct actually uploaded animation frames.
5. Use Escape, actual Yes/Options/Done mouse hits and native Quit; verify discard
   did not create a saved Menu Works layout and that the client exits normally.

The observer never calls game input handlers, fullscreen setters, reload, editor
mutators or a replacement renderer. Its keyboard hook records actual callback
arguments without cancellation; its render hook calls the original exactly once
and captures the complete framebuffer after rendering returns.

## Evidence and boundaries

The new `menu-works-native-input-evidence-<run>-<commit>` artifact contains the
exact candidate, new original PNGs with capture metadata, native action/callback
records, draft hashes, runtime dimensions, version/hash locks, result and filtered
logs. All 208 earlier original captures retain their original bytes and run
attribution under `reused-green-46848977553/`. No world/player data, full profile,
private art/music, dependency/observer JARs or credentials are exported.

This is one native editor resize path on hosted Xvfb, not Windows/high-DPI or
current private-pack parity. The only animation is the repository's original
`builtin:orbit.gif`; no FancyMenu/Miku artwork is copied. Bootstrap and later
loading behavior remain unchanged, with their previous evidence preserved.
No legacy loading mod is removed or recommended for removal.
