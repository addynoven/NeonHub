# Neon Hub mascot

A round black horned monster with a white edge, two big eyes looking inward, cheek marks, a wide
toothy grin, reading an open manga with both hands, lime splashes and white stars behind.

**One master, everything else is exported.** Edit the two sources, run one command, never edit an
exported file.

```sh
python3 art/mascot/export.py
# with a contact sheet, optionally next to the old art:
python3 art/mascot/export.py --sheet /tmp/sheet.png --old <folder of old badges>
```

Needs `rsvg-convert`; the sheet also needs Pillow.

## Files

| File | What it is |
|---|---|
| `mascot.svg` | The master. Named groups, one per movable part. |
| `lettering.svg` | "NEON HUB" as paths; also exported to `ic_neonhub_lettering.xml` for the About screen. |
| `export.py` | Poses, colours, lockups and every output. |
| `out/` | Exported SVGs: one per pose, the round badge and the horizontal logo, dark and light. |

It also writes `MascotArt.kt` (the art for the in-app `Mascot` component), the launcher, themed,
notification, TV banner, official-store and store-art icons under `app/src`, `fastlane/.../icon.png` and the images in
`.github/assets`.

## Colours

| Name | Value | Use |
|---|---|---|
| `ink` | `#000000` | body, horns, hands, book lines |
| `paper` | `#FBFCF7` | eyes, teeth, pages |
| `outline` | `#FBFCF7` | the white edge |
| `accent` | `#B6FF00` | splashes, NEON |
| `spark` | `#FBFCF7` on dark, `#000000` on light | rays and stars |

Variants change only `accent` and `spark`: **lime** (default), **midnight** (Midnight Monster, pink
`#FF6AF0` with lime stars), **gold** (`#FFC93C`). Never draw new art for a colour.

## Which version, how small

| Version | Use it for | Smallest |
|---|---|---|
| Round badge | README, avatars, store pages | 96 px |
| Horizontal | wide banners | 200 px wide |
| Reading (default) | app screens, launcher icon | 48 px |
| Sleeping, happy | moments in the app | 64 px |
| Peeking | hanging from an edge | 48 px |
| Head | small spaces, and anything at 24 px | 24 px |
| Single colour | notification and themed icons | 16 px |

**At 24 px and below use the head or the single-colour mascot, never the reading pose**: the book
turns into noise.

**Clear space:** keep a margin of one eye width (about a tenth of the mascot's width) on every side.
Launcher icons already sit inside Android's safe circle; do not scale them up.

## Parts and pivots

Coordinates are those of the original 1024 px badge, so the master can be overlaid on it.

| Part | Pivot | Part | Pivot |
|---|---|---|---|
| splashes | 512,520 | eye-left / eye-right | 473,324 / 544,321 |
| rays | 300,360 | pupil-left / pupil-right | 483,326 / 532,324 |
| sparkles | 512,400 | eyelids (closed eyes) | 508,325 |
| body | 512,640 | eyes-happy | 508,325 |
| horn-left / horn-right | 414,245 / 610,245 | mouth / teeth | 505,415 / 505,420 |
| head | 512,470 | book | 512,620 |
| cheeks | 512,340 | hand-left / hand-right | 240,590 / 785,590 |
| hat | 535,218 | zzz | 720,200 |

The `data-pivot` attributes in `mascot.svg` are the truth.

The white edge is not drawn in `mascot.svg`: the exporter strokes the outer paths of body, horns,
head, book, hands and hat and puts that under all of them, so moving parts keep one outline.

## Adding a pose

1. If it needs a new part, add a `<g id="..." data-pivot="x,y">` with `<path>` elements to
   `mascot.svg`, using the colour classes. Only `<g>` and `<path>`, no transforms or bitmaps.
2. Add one line to `POSES` in `export.py`: the parts, the square of the art it fills, an optional turn.
3. Run the exporter. The pose appears as `MascotPose.YourName`.

## In the app

```kotlin
val mascot = rememberMascotState()           // blinks by itself
Mascot(pose = MascotPose.Reading, state = mascot, modifier = Modifier.size(96.dp))
// from a coroutine: mascot.look(-1f), mascot.blink(), mascot.swing(), mascot.bounce()
```

Animations only redraw, never recompose, and hold still when system animations are off.
