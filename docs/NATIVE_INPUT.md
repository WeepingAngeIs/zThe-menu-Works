# Native input through editor resize with retained loading mods

**Passed** in [run 46934142009](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46934142009),
harness commit `940b16ffaf0f9fc66d40123d8b192a1bcc0dbf3b`, with seven passed
checks and client exit code zero. This did not rerun the original Drippy provider
cold-boot test or produce a new product build. The candidate stays
`the-menu-works-neoforge-1.21.1-0.3.0-beta.2.jar`, 193690 bytes, SHA-256
`d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404`, source
`f6f48a930d44d2d2b7336e6f466fe3e7b03f3236`.

## New case and reason

The earlier retained-stack reload cases called Minecraft's reload method, and
the display matrix drove GLFW directly in the standalone client. This case
instead sends actual XTest pointer/keyboard events to the production client's
X11 window, keeping FancyMenu 3.9.12, both Drippy 3.1.5 components, Konkrete 1.9.9
and Melody 1.0.10. Their existing exact byte/hash pins are unchanged.

The standard free hosted Ubuntu runner used Minecraft 1.21.1, NeoForge 21.1.249,
Java **21.0.13.1+2-LTS** and the official installed `forgeclient` launch path. It reused the exact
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

## Measured result

The actual mouse drag moved the original orbit from x=-16 to x=-40 reference
units, retaining y=-16. The selected element, editor object, unsaved state and
entire draft hash survived both F11 presses and the 4:3 resize. Minecraft's raw
keyboard callback recorded both F11 presses; GLFW confirmed monitor attachment
and subsequent detachment. The observer did not call a fullscreen setter.

| Checkpoint | Physical window | GUI viewport | Right / bottom margin in reference units |
| --- | --- | --- | --- |
| Unsaved move | 1280x720 | 427x240 | 40 / 16 |
| Native F11 fullscreen | 1920x1080 | 640x360 | 40 / 16 |
| Native F11 windowed return | 1280x720 | 427x240 | 40 / 16 |
| Native X11 aspect resize | 1024x768 | 342x256 | 40 / 16 |
| Ctrl+Z after resize | 1024x768 | 342x256 | 16 / 16 |

Requested GUI scale remained 3. Every measured animation shape ratio was 1.0;
the bounds stayed inside the safe viewport and clear of title buttons. Ctrl+Z
restored the original entire draft hash, and two original post-undo captures
record actually uploaded animation frames 0 and 1.

- Original/restored draft SHA-256: `4b5e06b9bf614774442d0faf73bf65c97cd8631eee295b0dd5cb2908eae5cc00`.
- Unsaved moved draft SHA-256: `72e5aa8a487ba34b10857b93703b619329c22a1353c502b5038902ea1ccc4664`.

Real Escape/Yes discarded the draft without creating a layout file. The product
returned to its existing `VanillaFallbackScreen` subclass, preserving familiar
native/Fancy controls. Actual Options and Done mouse hits worked at 1024x768,
then the actual Quit Game button exited normally. The scenario took 34546 ms,
including launch/input/observation waits; peak sampled whole-client RSS was
1516664 KiB. These values are not per-mod allocations or a latency benchmark.

## Original evidence

The [single named artifact](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46934142009/artifacts/15635591641)
is `menu-works-native-input-evidence-46934142009-940b16ffaf0f9fc66d40123d8b192a1bcc0dbf3b`.
Its ZIP is **26810240 bytes**, SHA-256
`b34f74b4b77e220074b2403cd9c4be14caadc6a096a6202aaae2f77e58a9413f`.
The original ZIP and all **445 indexed payload sizes/hashes** were checked after
download. Original full-frame images were visually inspected, not retouched.

There are **9 new passing-case captures**, **208 previous originals** preserved
under `reused-green-46848977553/`, and **one explicitly failed-attempt diagnostic
capture** under `attempt-46933671224/`: 218 captures with separate attribution.
Two additional PNGs inside the older evidence are source fixtures, not captures.

| New PNG in `native-editor-resize/` | Scenario |
| --- | --- |
| `editor-moved-windowed.png` | Actual native pointer drag, unsaved selection |
| `editor-fullscreen.png` | Native F11, real monitor attachment, draft preserved |
| `editor-windowed-return.png` | Native F11 return, same selection and draft |
| `editor-compact-reflow.png` | Native 4:3 resize with toolbar reflow |
| `editor-undo-animation-a.png` | Native Ctrl+Z, original layout restored, frame 0 |
| `editor-undo-animation-b.png` | Same restored layout, actual animation frame 1 |
| `native-title-after-resize.png` | Native title after real discard |
| `native-options-after-resize.png` | Actual resized Options button hit |
| `native-title-after-options.png` | Actual Done returns to the title |

Each PNG has capture JSON identifying its exact run, commit, candidate hash,
dimensions, input counts and observed layout. The artifact includes the exact
JAR, native action/callback records, runtime pins, reports and filtered logs.
No new product/headless suite ran; the earlier headless checks retain their
original runs and have no screenshots. No world/player data, full profile,
private art/music, dependency/observer JARs or credentials are exported.

### Initial input-harness failure retained

[Run 46933671224](https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/46933671224),
commit `6a05528bacc0d5b355452d9624add22053ac2355`, reached the editor through real
F8 but stopped before the resize because its drag did not select the orbit.
That failure screenshot and trace remain labelled as failed, not passing
fullscreen evidence. The continuation raised/focused the fixture window and
waited for matching GLFW/Minecraft pointer coordinates and actual native press
delivery before dragging. The first missed click was not isolated to one cause.
No production fix was needed for the completed case. The observer also uses the
correct existing fallback subclass when checking the post-discard title.

## Remaining boundaries

This is one native editor resize path on hosted Xvfb, not Windows/high-DPI or
current private-pack parity. The only animation is the repository's original
`builtin:orbit.gif`; no FancyMenu/Miku artwork is copied. Bootstrap and later
loading behavior remain unchanged, with their previous evidence preserved.
The FancyMenu global toolbar still covers the editor's top heading and can
cover the extra title shortcut; the tested F8, editor controls and native title
buttons work. That known visual overlap is not claimed fixed. No legacy loading
mod is removed or recommended for removal.
