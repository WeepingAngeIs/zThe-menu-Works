# Shipped asset provenance

## Original animated demonstration fixture

| Property | Value |
| --- | --- |
| File | `src/main/resources/assets/themenuworks/demo/orbit.gif` |
| Runtime reference | `builtin:orbit.gif` |
| Dimensions | 128 × 128 pixels, transparent background |
| Animation | 12 frames, 160 milliseconds per frame, looping |
| Byte size | 18,910 |
| SHA-256 | `e8c469b4e30336b3240b3e46431486f80d509c8ac532a823b893a17c218c6eed` |
| Authoring source | `tools/generate_fixture.py` |
| Original creation | 2026, specifically for The Menu Works project |
| Rights holder | `anya6666` |
| Rights | Copyright (c) 2026 anya6666. All rights reserved. |

The fixture is an original code-authored geometric illustration: a lavender
crescent, a cyan orbiting star, and blush and cream details. It was created from
circles, lines and polygons. No third-party image, font, character, logo,
photograph, animation or reference artwork was used as input. It does not depict
Miku or reproduce the user's Miku animation.

Its asymmetry and moving star make incorrect rotation, aspect ratio, transparency
or frame updates visible during title-screen checks. The default demonstration
layout pins it to the bottom-right viewport anchor with an inset of 16 reference
canvas units on each axis. This fixture supplies an independently rights-cleared
animation for that regression; it does not establish that the unavailable Miku
file itself has been tested.

The deterministic generator uses a fixed indexed palette, complete frames,
transparent palette index zero, GIF disposal method 2 and no timestamp or random
input. It was run with **Python 3 and Pillow 13.0.0**. The same generator and Pillow
version reproduce the recorded bytes. Generating this original test input does
not compile or test the mod.

No open-source artwork licence is inferred. In particular, the project does not
apply the MIT designation from the user's separate Jail project to this fixture.

## Prepared bootstrap copy of the original orbit

The hosted build derives `assets/themenuworks/demo/orbit.frames` from the exact
GIF SHA-256 above. This bounded binary stores the same 128-by-128 ARGB pixels,
12 frame delays and loop count; its source and payload hashes are checked.
`src/assetPreparation/java/dev/anya/themenuworks/assets/PrepareBuiltinFrames.java`
compares every generated pixel and delay before packaging. This is an alternate
encoding of the same original artwork, with the same ownership and rights, not a
new image or a copied third-party asset. The bootstrap uses it to avoid ImageIO
initialization during launch. The original GIF and later-phase appearance remain
unchanged. The preparation helper is not shipped.

## Original loading text glyphs

`LoadingVisuals.java` contains original code-authored 5-by-7 geometric letter,
digit and punctuation patterns created for this project in 2026. They use only
filled rectangles, do not load or reproduce a third-party font file, and are
copyright (c) 2026 anya6666, all rights reserved. They provide bounded ASCII
loading text before Minecraft's resource font is ready; they are not a Unicode
font system. The loading demonstration reuses the original orbit GIF above.

## User assets and the opt-in Unyielding importer

The test JAR does not bundle the inspected FancyMenu artwork, custom button
textures, logo, user-provided GIFs or audio. Their presence in the user's pack is
not treated as permission to redistribute them. The optional importer references
and copies only assets from the user's own installed files into the local mod
configuration after the user selects that import. Source provenance and the
inspected FancyMenu uses are described in `UNYIELDING_SOURCE.md`.

Users should supply assets they own or are authorized to use. Existing copyrights
and licence requirements on those local assets remain with their respective
owners. The mod has no remote artwork download or music playback engine.
