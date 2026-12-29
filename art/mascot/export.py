#!/usr/bin/env python3
"""Regenerates every mascot file the app, README and store art use.

    python3 art/mascot/export.py                 # export everything
    python3 art/mascot/export.py --sheet X.png   # also draw the contact sheet

Sources: mascot.svg and lettering.svg next to this file. Needs rsvg-convert; Pillow for --sheet.
"""
import argparse
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
MAIN_RES = ROOT / "app/src/main/res"
DEBUG_RES = ROOT / "app/src/debug/res"
KOTLIN = ROOT / "app/src/main/java/neonmanga/feature/mascot/MascotArt.kt"
NS = "{http://www.w3.org/2000/svg}"

# Named colours. A variant only changes accent and spark, never the art.
PALETTE = {"ink": "#000000", "paper": "#FBFCF7", "outline": "#FBFCF7", "accent": "#B6FF00", "spark": "#FBFCF7",
           "cover": "#A4552E", "spine": "#7D3D1E", "tan": "#F1C27A"}
VARIANTS = {
    "lime": {},
    "midnight": {"accent": "#FF6AF0", "spark": "#B6FF00"},  # Midnight Monster, the secret theme
    "gold": {"accent": "#FFC93C"},
}
ON_LIGHT = {"spark": "#000000"}  # rays and stars must show on a light background

DISC = "#1D1E23"
NIGHT = "#0F1014"
OUTLINE_WIDTH = 22
OUTLINED = ["body", "horn-left", "horn-right", "head", "book", "closed", "hand-left", "hand-right", "hat"]
EDGED = ["ink", "cover"]  # the colours of those parts that get the white edge

# --- poses: which parts, which square of the art (cx, cy, side), and an optional turn ---
FACE = ["cheeks", "eye-left", "eye-right", "pupil-left", "pupil-right", "mouth", "teeth"]
HEAD = ["horn-left", "horn-right", "head"]
HOLD = ["book", "hand-left", "hand-right"]
BEHIND = ["splashes", "rays", "sparkles"]
POSES = {
    "reading": (BEHIND + ["body"] + HEAD + FACE + HOLD, (509, 476, 776), None),
    "sleeping": (
        ["splashes", "body"] + HEAD + ["cheeks", "eyelids", "mouth", "teeth"] + HOLD + ["zzz"],
        (509, 466, 790),
        (-6, 512, 470, HEAD + ["cheeks", "eyelids", "mouth", "teeth"]),
    ),
    "peeking": (HEAD + FACE, (512, 343, 430), (180, 512, 343, HEAD + FACE)),
    "happy": (
        BEHIND + ["body"] + HEAD + ["cheeks", "eyes-happy", "mouth", "teeth"] + HOLD + ["hat"],
        (509, 450, 800),
        None,
    ),
    "head": (HEAD + FACE, (512, 343, 430), None),
    "mono": (HEAD + FACE, (512, 343, 430), None),
}
MONO_FULL = ["body"] + HEAD + FACE + HOLD  # themed launcher icon
CLOSED_EYES = ["eyelids"]


# --- read the sources -------------------------------------------------------------------------

def read_parts(svg):
    """{part id: {"pivot": (x, y), "shapes": [(d, colour, stroke width, is direct child)]}}"""
    parts = {}

    def walk(node, owner, direct):
        for child in node:
            if child.tag == NS + "g":
                pivot = child.get("data-pivot")
                if pivot:
                    part = child.get("id")
                    parts[part] = {"pivot": tuple(float(v) for v in pivot.split(",")), "shapes": []}
                    walk(child, part, True)
                else:
                    walk(child, owner, False)
            elif child.tag == NS + "path":
                colour = child.get("class")
                stroke = 0.0
                if colour.startswith("line-"):
                    colour = colour[len("line-"):]
                    stroke = float(child.get("stroke-width"))
                d = " ".join(child.get("d").split())
                parts[owner]["shapes"].append((d, colour, stroke, direct))

    walk(ET.parse(svg).getroot(), None, True)
    # groups that only hold other groups
    return {k: v for k, v in parts.items() if v["shapes"]}


PARTS = read_parts(HERE / "mascot.svg")
ORDER = list(PARTS)
LETTERS = ET.parse(HERE / "lettering.svg").getroot()


def viewport(square):
    cx, cy, side = square
    return (cx - side / 2, cy - side / 2, side, side)


# --- SVG ----------------------------------------------------------------------------------------

def path_svg(d, colour, width, pal):
    if width:
        return (f'<path d="{d}" fill="none" stroke="{pal[colour]}" stroke-width="{width:g}" '
                'stroke-linejoin="round" stroke-linecap="round"/>')
    return f'<path d="{d}" fill="{pal[colour]}"/>'


def art_svg(names, pal, turn=None, outline=True):
    """The mascot as SVG elements in art coordinates: splashes, then white edge, then the parts."""
    names = [n for n in ORDER if n in names]

    def turned(name, body):
        if turn and name in turn[3]:
            return f'<g transform="rotate({turn[0]} {turn[1]} {turn[2]})">{body}</g>'
        return body

    def fill(name):
        return turned(name, "".join(path_svg(d, c, w, pal) for d, c, w, _ in PARTS[name]["shapes"]))

    out = [fill(n) for n in names if n in BEHIND]
    if outline:
        for n in names:
            if n in OUTLINED:
                edge = "".join(
                    f'<path d="{d}" fill="none" stroke="{pal["outline"]}" stroke-width="{OUTLINE_WIDTH}" '
                    'stroke-linejoin="round"/>'
                    for d, c, w, direct in PARTS[n]["shapes"] if direct and c == "ink" and not w
                )
                out.append(turned(n, edge))
    out += [fill(n) for n in names if n not in BEHIND]
    return "".join(out)


def mono_svg(names, colour="#FFFFFF", uid="m"):
    """One colour: paper becomes a hole, everything else is solid. Drawn through a mask."""
    layers = []
    for n in [n for n in ORDER if n in names]:
        for d, c, w, _ in PARTS[n]["shapes"]:
            tone = "#000" if c == "paper" else "#fff"
            if w:
                layers.append(f'<path d="{d}" fill="none" stroke="{tone}" stroke-width="{w:g}"/>')
            else:
                layers.append(f'<path d="{d}" fill="{tone}"/>')
    big = 'x="-500" y="-500" width="2200" height="2200"'
    return (f'<defs><mask id="{uid}" maskUnits="userSpaceOnUse" {big}>{"".join(layers)}</mask></defs>'
            f'<rect {big} fill="{colour}" mask="url(#{uid})"/>')


def svg(box, body, size=None):
    x, y, w, h = box
    size = size or (round(w), round(h))
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x:g} {y:g} {w:g} {h:g}" '
            f'width="{size[0]}" height="{size[1]}">{body}</svg>\n')


def pose_svg(pose, variant="lime", light=False):
    names, square, turn = POSES[pose]
    pal = {**PALETTE, **VARIANTS[variant], **(ON_LIGHT if light else {})}
    body = mono_svg(names, "#000000" if light else "#FFFFFF") if pose == "mono" else art_svg(names, pal, turn)
    return svg(viewport(square), body)


def lettering_svg(pal):
    """NEON HUB with its ink depth and white edge, as on the badge."""
    groups = {g.get("id"): [p.get("d") for p in g.findall(NS + "path")] for g in LETTERS.findall(NS + "g")}
    hub_box = "M386,916 L652,894 L646,1002 L376,1022 Z"
    # outer contour only, so the depth also fills the counter of the O
    solid = [d.split("Z")[0] + "Z" for d in groups["neon"]]

    def depth(width, colour):
        return "".join(
            f'<g transform="translate({dx} {dy})">'
            + "".join(f'<path d="{d}" fill="{colour}" stroke="{colour}" stroke-width="{width}"/>' for d in solid)
            + "</g>"
            for dx, dy in ((-step, 2 * step) for step in range(13))
        )

    def plate(width, colour):
        return f'<path d="{hub_box}" fill="{colour}" stroke="{colour}" stroke-width="{width}"/>'

    return (
        depth(56, pal["outline"])
        + plate(40, pal["outline"])
        + depth(32, pal["ink"])
        + plate(16, pal["ink"])
        + "".join(f'<path d="{d}" fill="{pal["accent"]}" fill-rule="evenodd"/>' for d in groups["neon"])
        + "".join(f'<path d="{d}" fill="#F4FFD6"/>' for d in groups["shine"])
        + "".join(f'<path d="{d}" fill="{pal["paper"]}" fill-rule="evenodd"/>' for d in groups["hub"])
    )


def badge_svg(dark, variant="lime"):
    """The round badge, 1024 square, laid out like the original."""
    pal = {**PALETTE, **VARIANTS[variant], **({} if dark else ON_LIGHT)}
    ink, paper = pal["ink"], pal["paper"]

    def ring(r, width, colour):
        return f'<circle cx="512" cy="500" r="{r}" fill="none" stroke="{colour}" stroke-width="{width}"/>'

    if dark:
        base = (
            f'<defs><radialGradient id="glow" cx="512" cy="500" r="530" gradientUnits="userSpaceOnUse">'
            f'<stop offset="0.9" stop-color="{pal["accent"]}" stop-opacity="0.35"/>'
            f'<stop offset="1" stop-color="{pal["accent"]}" stop-opacity="0"/></radialGradient></defs>'
            '<circle cx="512" cy="500" r="530" fill="url(#glow)"/>'
            f'<circle cx="512" cy="500" r="489" fill="{ink}"/>'
            + ring(482.5, 13, paper) + ring(433.5, 17, paper)
            + f'<circle cx="512" cy="500" r="418" fill="{DISC}"/>'
        )
    else:
        base = (
            ring(459.5, 35, ink) + ring(421.5, 7, ink)
        )
    names, _, _ = POSES["reading"]
    # the art hangs below the ring, so shrink and lift all of it to leave the same space top and bottom
    background = f'<rect width="1024" height="1024" fill="{NIGHT if dark else paper}"/>'
    content = base + art_svg(names, pal) + lettering_svg(pal)
    return svg((0, 0, 1024, 1024), f'{background}<g transform="translate(512 512) scale(0.885) '
               f'translate(-512 -530)">{content}</g>')


def horizontal_svg(dark, variant="lime", tagline=False, size=(1280, 640)):
    pal = {**PALETTE, **VARIANTS[variant], **({} if dark else ON_LIGHT)}
    names, square, _ = POSES["reading"]
    x, y, side, _ = viewport(square)
    mascot = (f'<g transform="translate(30 40) scale({560 / side:.5f}) translate({-x:g} {-y:g})">'
              f'{art_svg(names, pal)}</g>')
    top = 110 if tagline else 170
    words = f'<g transform="translate(600 {top}) scale(0.86) translate(-120 -670)">{lettering_svg(pal)}</g>'
    text = ""
    if tagline:
        colour = pal["paper"] if dark else pal["ink"]
        text = "".join(
            f'<text x="905" y="{ty}" text-anchor="middle" font-family="DejaVu Sans" font-weight="bold" '
            f'font-size="34" fill="{colour}">{line}</text>'
            for ty, line in ((500, "manga, anime and series"), (548, "in one Android hub."))
        )
    bg = f'<rect width="1280" height="640" fill="{NIGHT if dark else pal["paper"]}"/>'
    return svg((0, 0, 1280, 640), bg + mascot + words + text, size)


# --- launcher layers ------------------------------------------------------------------------------

# The 108dp adaptive canvas in art units. Head, book and hands sit inside the 66dp safe circle
# and the splashes inside the 72dp that any launcher shows.
LAUNCHER = (512, 484, 1150)
# "NEON HUB" with its depth and edge, and the width it is drawn at in the app
LETTERING_BOX = (112, 660, 780, 420)
LETTERING_WIDTH_DP = 156


def dev_badge(colour_ink, colour_paper):
    letters = (
        "M388,668 L428,668 C462,668 478,688 478,714 C478,740 462,760 428,760 L388,760 Z "
        "M410,688 L410,740 L427,740 C445,740 455,730 455,714 C455,698 445,688 427,688 Z "
        "M494,668 L553,668 L553,688 L517,688 L517,703 L550,703 L550,723 L517,723 L517,740 L554,740 "
        "L554,760 L494,760 Z "
        "M561,668 L587,668 L603,728 L619,668 L645,668 L617,760 L589,760 Z"
    )
    plate = ("M360,636 L664,636 C686,636 700,650 700,672 L700,754 C700,776 686,790 664,790 L360,790 "
             "C338,790 324,776 324,754 L324,672 C324,650 338,636 360,636 Z")
    return plate, letters, colour_ink, colour_paper


# --- Android vector drawables -----------------------------------------------------------------------

def vector_xml(variant="lime", light=False, dev=False):
    names, _, _ = POSES["reading"]
    pal = {**PALETTE, **VARIANTS[variant], **(ON_LIGHT if light else {})}
    x, y, side, _ = viewport(LAUNCHER)

    def path(d, fill=None, stroke=None, width=0, even_odd=False):
        attrs = [f'android:pathData="{d}"']
        if fill:
            attrs.append(f'android:fillColor="{fill}"')
        if even_odd:
            attrs.append('android:fillType="evenOdd"')
        if stroke:
            attrs += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{width:g}"',
                      'android:strokeLineJoin="round"', 'android:strokeLineCap="round"']
        return "        <path " + " ".join(attrs) + " />"

    def shapes(name):
        return [path(d, stroke=pal[c], width=w) if w else path(d, fill=pal[c]) for d, c, w, _ in PARTS[name]["shapes"]]

    ordered = [n for n in ORDER if n in names]
    lines = [line for n in ordered if n in BEHIND for line in shapes(n)]
    lines += [
        path(d, stroke=pal["outline"], width=OUTLINE_WIDTH)
        for n in ordered if n in OUTLINED
        for d, c, w, direct in PARTS[n]["shapes"] if direct and c == "ink" and not w
    ]
    lines += [line for n in ordered if n not in BEHIND for line in shapes(n)]
    if dev:
        plate, letters, ink, paper = dev_badge(pal["ink"], pal["paper"])
        lines += [path(plate, fill=ink, stroke=paper, width=12), path(letters, fill=paper, even_odd=True)]
    return "\n".join([
        '<?xml version="1.0" encoding="utf-8"?>',
        "<!-- Generated by art/mascot/export.py. Do not edit. -->",
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    android:width="108dp" android:height="108dp"',
        f'    android:viewportWidth="{side:g}" android:viewportHeight="{side:g}">',
        f'    <group android:translateX="{-x:g}" android:translateY="{-y:g}">',
        *lines,
        "    </group>",
        "</vector>",
        "",
    ])


def lettering_vector_xml():
    """NEON HUB alone, for the app. Its own colours work on light and dark backgrounds."""
    groups = {g.get("id"): [p.get("d") for p in g.findall(NS + "path")] for g in LETTERS.findall(NS + "g")}
    x, y, w, h = LETTERING_BOX
    lines = []
    # reuse the SVG builder so the badge and the app cannot drift apart
    root = ET.fromstring(f"<g>{lettering_svg(PALETTE)}</g>")

    def walk(node, indent):
        for child in node:
            if child.tag == "g":
                dx, dy = child.get("transform")[len("translate("):-1].split()
                lines.append(f'{indent}<group android:translateX="{dx}" android:translateY="{dy}">')
                walk(child, indent + "    ")
                lines.append(f"{indent}</group>")
                continue
            attrs = [f'android:pathData="{child.get("d")}"']
            if child.get("fill") != "none":
                attrs.append(f'android:fillColor="{child.get("fill")}"')
            if child.get("fill-rule") == "evenodd":
                attrs.append('android:fillType="evenOdd"')
            if child.get("stroke"):
                attrs += [f'android:strokeColor="{child.get("stroke")}"',
                          f'android:strokeWidth="{child.get("stroke-width")}"']
            lines.append(f"{indent}<path " + " ".join(attrs) + " />")

    walk(root, "        ")
    assert groups["neon"], "lettering.svg has no letters"
    return "\n".join([
        '<?xml version="1.0" encoding="utf-8"?>',
        "<!-- Generated by art/mascot/export.py from art/mascot/lettering.svg. Do not edit. -->",
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        f'    android:width="{LETTERING_WIDTH_DP}dp" android:height="{LETTERING_WIDTH_DP * h / w:g}dp"',
        f'    android:viewportWidth="{w}" android:viewportHeight="{h}">',
        f'    <group android:translateX="{-x}" android:translateY="{-y}">',
        *lines,
        "    </group>",
        "</vector>",
        "",
    ])


def wake_avd():
    """The splash on Android 12 and up: asleep, then the right eye opens and the head lifts. Android 12
    draws it on the system splash, which stays up for longer than this takes."""
    names = POSES["sleeping"][0]
    pal = PALETTE
    x, y, side, _ = viewport(LAUNCHER)

    def path(d, colour, width=0, name=None):
        attrs = [f'android:name="{name}"'] if name else []
        attrs.append(f'android:pathData="{d}"')
        if width:
            attrs += [f'android:strokeColor="{pal[colour]}"', f'android:strokeWidth="{width:g}"',
                      'android:strokeLineJoin="round"', 'android:strokeLineCap="round"']
        else:
            attrs.append(f'android:fillColor="{pal[colour]}"')
        return "<path " + " ".join(attrs) + " />"

    def shapes(part, prefix=None):
        return [path(d, c, w, f"{prefix}{i}" if prefix else None) for i, (d, c, w, _) in enumerate(PARTS[part]["shapes"])]

    def group(name, body, **attrs):
        head = " ".join([f'android:name="{name}"'] + [f'android:{k}="{v:g}"' for k, v in attrs.items()])
        return [f"<group {head}>", *body, "</group>"]

    def edge(part):
        return [path(d, "outline", OUTLINE_WIDTH) for d, c, w, direct in PARTS[part]["shapes"]
                if direct and c in EDGED and not w and part in OUTLINED]

    # A lid is the eye's own outline in ink, rolled up towards its top to open.
    def lid(eye, top):
        d = PARTS[eye]["shapes"][0][0]
        return group(f"lid_{eye[4:]}", [path(d, "ink"), path(d, "ink", 8)], pivotY=top)

    face = (
        shapes("cheeks") + shapes("eye-left") + shapes("eye-right")
        + group("pupils", shapes("pupil-left") + shapes("pupil-right"))
        + lid("eye-left", 282.5) + lid("eye-right", 274.5)
        + [path(PARTS["eyelids"]["shapes"][0][0], "paper", 11, "lash_left"),
           path(PARTS["eyelids"]["shapes"][1][0], "paper", 11, "lash_right")]
        + shapes("mouth") + shapes("teeth")
    )
    head_parts = shapes("horn-left") + shapes("horn-right") + shapes("head") + face
    body = [*shapes("splashes"), *edge("body"), *[e for p in HEAD for e in edge(p)], *shapes("body"),
            *group("head", head_parts, pivotX=512, pivotY=470, rotation=-6),
            *[line for p in HOLD for line in edge(p)], *[line for p in HOLD for line in shapes(p)],
            *shapes("zzz", "zzz")]
    assert "zzz" in names

    def target(name, *animators):
        return "\n".join([
            f'    <target android:name="{name}">',
            '        <aapt:attr name="android:animation">',
            "            <set>",
            *["                <objectAnimator " + " ".join(f'android:{k}="{v}"' for k, v in a.items()) + " />"
              for a in animators],
            "            </set>",
            "        </aapt:attr>",
            "    </target>",
        ])

    def move(prop, start, end, offset, duration, kind="floatType"):
        return {"propertyName": prop, "valueFrom": start, "valueTo": end, "startOffset": offset,
                "duration": duration, "valueType": kind,
                "interpolator": "@android:interpolator/fast_out_slow_in"}

    targets = [
        target("head", move("rotation", -6, 0, 160, 300)),
        target("lid_right", move("scaleY", 1, 0, 160, 220)),
        target("lash_right", move("strokeAlpha", 1, 0, 160, 60)),
        target("pupils", move("translateX", 0, 5.2, 260, 180)),
        *[target(f"zzz{i}", move("strokeAlpha", 1, 0, 160, 240)) for i in range(len(PARTS["zzz"]["shapes"]))],
    ]
    return "\n".join([
        '<?xml version="1.0" encoding="utf-8"?>',
        "<!-- Generated by art/mascot/export.py. Do not edit. -->",
        '<animated-vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    xmlns:aapt="http://schemas.android.com/aapt">',
        '    <aapt:attr name="android:drawable">',
        "        <vector",
        '            android:width="108dp" android:height="108dp"',
        f'            android:viewportWidth="{side:g}" android:viewportHeight="{side:g}">',
        f'            <group android:translateX="{-x:g}" android:translateY="{-y:g}">',
        *["                " + line for line in body],
        "            </group>",
        "        </vector>",
        "    </aapt:attr>",
        *targets,
        "</animated-vector>",
        "",
    ])


# --- Kotlin -------------------------------------------------------------------------------------------

def camel(name):
    return "".join(w.capitalize() for w in name.split("-"))


def kotlin():
    argb = lambda c: f"Color(0xFF{c[1:]})"
    out = [
        "// Generated by art/mascot/export.py from art/mascot/mascot.svg. Do not edit.",
        "@file:Suppress(\"ktlint\")",
        "",
        "package neonmanga.feature.mascot",
        "",
        "import androidx.compose.ui.graphics.Color",
        "",
        "/** The mascot's accent colours. Variants change the colour, never the art. */",
        "object MascotAccent {",
        f"    val Lime = {argb(PALETTE['accent'])}",
        f"    val MidnightMonster = {argb(VARIANTS['midnight']['accent'])}",
        f"    val Gold = {argb(VARIANTS['gold']['accent'])}",
        "}",
        "",
        "internal val MascotInkColor = " + argb(PALETTE["ink"]),
        "internal val MascotPaperColor = " + argb(PALETTE["paper"]),
        "internal val MascotCoverColor = " + argb(PALETTE["cover"]),
        "internal val MascotSpineColor = " + argb(PALETTE["spine"]),
        "internal val MascotTanColor = " + argb(PALETTE["tan"]),
        f"internal const val MASCOT_OUTLINE_WIDTH = {OUTLINE_WIDTH}f",
        "",
        "internal enum class MascotColor { Ink, Paper, Accent, Spark, Cover, Spine, Tan }",
        "",
        "internal class MascotShape(val path: String, val color: MascotColor, val stroke: Float = 0f, val edge: Boolean = false)",
        "",
        "/** One movable part, in drawing order. The pivot is in art coordinates. */",
        "internal enum class MascotPart(val pivotX: Float, val pivotY: Float, val shapes: List<MascotShape>) {",
    ]
    for name in ORDER:
        px, py = PARTS[name]["pivot"]
        out.append(f"    {camel(name)}(")
        out.append(f"        {px:g}f,")
        out.append(f"        {py:g}f,")
        out.append("        listOf(")
        for d, c, w, direct in PARTS[name]["shapes"]:
            args = [f'"{d}"', f"MascotColor.{c.capitalize()}"]
            if w:
                args.append(f"stroke = {w:g}f")
            if name in OUTLINED and direct and c in EDGED and not w:
                args.append("edge = true")
            out.append(f"            MascotShape({', '.join(args)}),")
        out.append("        ),")
        out.append("    ),")
    out += [
        "}",
        "",
        "/** A pose is a choice of parts, the square of the art it fills and an optional turn of some parts. */",
        "enum class MascotPose(",
        "    internal val left: Float,",
        "    internal val top: Float,",
        "    internal val side: Float,",
        "    internal val parts: List<MascotPart>,",
        "    internal val turn: Float = 0f,",
        "    internal val turnX: Float = 0f,",
        "    internal val turnY: Float = 0f,",
        "    internal val turned: List<MascotPart> = emptyList(),",
        ") {",
    ]
    for pose, (names, square, turn) in POSES.items():
        x, y, side, _ = viewport(square)
        listed = lambda ns: ", ".join(f"MascotPart.{camel(n)}" for n in ORDER if n in ns)
        out.append(f"    {camel(pose)}(")
        out.append(f"        {x:g}f,")
        out.append(f"        {y:g}f,")
        out.append(f"        {side:g}f,")
        out.append(f"        listOf({listed(names)}),")
        if turn:
            out.append(f"        turn = {turn[0]}f,")
            out.append(f"        turnX = {turn[1]}f,")
            out.append(f"        turnY = {turn[2]}f,")
            out.append(f"        turned = listOf({listed(turn[3])}),")
        out.append("    ),")
    out += ["}", ""]
    return "\n".join(out)


# --- write ------------------------------------------------------------------------------------------------

def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def render(source, path, width, height=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["rsvg-convert", "-w", str(width), "-h", str(height or width), "-o", str(path)],
        input=source.encode(), check=True,
    )


def launcher_mono(dev):
    body = mono_svg(MONO_FULL)
    if dev:
        plate, letters, _, _ = dev_badge("", "")
        # a solid plate with the letters cut out
        body += (f'<path d="{plate}" fill="#000" stroke="#000" stroke-width="28"/>'
                 f'<path d="{plate} {letters}" fill="#fff" fill-rule="evenodd"/>')
    return svg(viewport(LAUNCHER), body)


def store_icon():
    names, _, _ = POSES["reading"]
    x, y, side, _ = viewport((512, 478, 860))
    return svg((x, y, side, side), f'<rect x="{x}" y="{y}" width="{side}" height="{side}" fill="{DISC}"/>'
               + art_svg(names, PALETTE))


def export():
    for pose in POSES:
        write(HERE / "out" / f"mascot-{pose}.svg", pose_svg(pose))
    for tone, dark in (("dark", True), ("light", False)):
        write(HERE / "out" / f"badge-{tone}.svg", badge_svg(dark))
        write(HERE / "out" / f"horizontal-{tone}.svg", horizontal_svg(dark))

    write(KOTLIN, kotlin())
    write(MAIN_RES / "drawable/ic_neonhub_lettering.xml", lettering_vector_xml())
    write(MAIN_RES / "drawable-v31/avd_monster_wake.xml", wake_avd())

    # launcher foregrounds: same resource names as before, so aliases and shortcuts keep working
    write(MAIN_RES / "drawable/ic_launcher_neonhub_foreground.xml", vector_xml())
    write(MAIN_RES / "drawable/ic_mascot_foreground_light.xml", vector_xml(light=True))
    write(MAIN_RES / "drawable/ic_mascot_foreground_midnight.xml", vector_xml("midnight"))
    write(MAIN_RES / "drawable/ic_mascot_foreground_gold.xml", vector_xml("gold"))
    write(DEBUG_RES / "drawable/ic_launcher_neonhub_foreground.xml", vector_xml(dev=True))
    render(launcher_mono(False), MAIN_RES / "drawable-nodpi/ic_launcher_neonhub_monochrome.png", 432)
    render(launcher_mono(True), DEBUG_RES / "drawable-nodpi/ic_launcher_neonhub_monochrome.png", 432)

    # status bar icon: 24dp with 1dp of air
    head = mono_svg(POSES["mono"][0])
    stat = svg(viewport((512, 343, 440)), head)
    for density, px in (("mdpi", 24), ("hdpi", 36), ("xhdpi", 48), ("xxhdpi", 72), ("xxxhdpi", 96)):
        render(stat, MAIN_RES / f"drawable-{density}/ic_stat_neon.png", px)

    # TV banner, store art, README and repository images
    render(horizontal_svg(True, size=(320, 180)), MAIN_RES / "mipmap-xhdpi/ic_banner.png", 320, 180)
    render(store_icon(), ROOT / "app/src/main/ic_launcher-playstore.png", 512)
    render(store_icon(), MAIN_RES / "mipmap/ic_official_store.png", 200)
    render(store_icon(), ROOT / "fastlane/metadata/android/en-US/images/icon.png", 512)
    assets = ROOT / ".github/assets"
    render(badge_svg(True), assets / "neon-hub-logo-dark.png", 512)
    render(badge_svg(False), assets / "neon-hub-logo-light.png", 512)
    render(badge_svg(True), assets / "neon-hub-avatar-512.png", 512)
    render(badge_svg(True), assets / "icon-dark.png", 512)
    render(badge_svg(False), assets / "icon.png", 512)
    render(horizontal_svg(True, tagline=True), assets / "neon-hub-banner-dark.png", 1280, 640)
    render(horizontal_svg(False, tagline=True), assets / "neon-hub-banner-light.png", 1280, 640)


# --- contact sheet ------------------------------------------------------------------------------------------

def sheet(target, old_dir):
    from PIL import Image, ImageDraw

    tmp = Path(tempfile.mkdtemp())

    def image(source, width, height=None):
        out = tmp / "x.png"
        render(source, out, width, height)
        return Image.open(out).convert("RGBA")

    backgrounds = [("black", (0, 0, 0)), ("white", (255, 255, 255)), ("mid grey", (128, 128, 128))]
    rows = []

    def row(title, items, bg):
        height = max(i.height for _, i in items) + 26
        width = sum(max(i.width, 90) + 16 for _, i in items) + 16
        strip = Image.new("RGBA", (width, height), bg + (255,))
        draw = ImageDraw.Draw(strip)
        label = (0, 0, 0) if sum(bg) > 300 else (255, 255, 255)
        x = 16
        for name, img in items:
            draw.text((x, 4), name, fill=label)
            strip.alpha_composite(img, (x, 20))
            x += max(img.width, 90) + 16
        rows.append((title, strip))

    olds = [(p.stem, Image.open(p).convert("RGBA")) for p in sorted(Path(old_dir).glob("*"))] if old_dir else []
    if olds:
        fit = lambda i: i.resize((round(i.width * 320 / i.height), 320))
        row("OLD", [(n, fit(i)) for n, i in olds], (128, 128, 128))
        row("NEW", [(n, image(badge_svg(n.startswith("dark")), 320)) for n, _ in olds], (128, 128, 128))
    for bg_name, bg in backgrounds:
        light = sum(bg) > 700
        row(f"poses on {bg_name}", [(p, image(pose_svg(p, light=light), 240)) for p in POSES], bg)
        row(f"logos on {bg_name}", [
            ("badge dark", image(badge_svg(True), 320)),
            ("badge light", image(badge_svg(False), 320)),
            ("horizontal dark", image(horizontal_svg(True), 640, 320)),
            ("horizontal light", image(horizontal_svg(False), 640, 320)),
        ], bg)
        small = [(f"{p} {px}", image(pose_svg(p, light=light), px)) for p in ("reading", "head", "mono") for px in (24, 48, 96)]
        row(f"small on {bg_name}", small, bg)
    row("variants and icons", [(v, image(pose_svg("reading", v), 240)) for v in VARIANTS] + [
        (n, Image.open(p).convert("RGBA").resize((240, 240))) for n, p in (
            ("store", ROOT / "app/src/main/ic_launcher-playstore.png"),
            ("themed", MAIN_RES / "drawable-nodpi/ic_launcher_neonhub_monochrome.png"),
            ("themed dev", DEBUG_RES / "drawable-nodpi/ic_launcher_neonhub_monochrome.png"),
        )
    ], (60, 60, 70))
    disc = lambda s: f'<circle cx="512" cy="484" r="383" fill="{DISC}"/>' + s

    def launcher(dev=False, variant="lime"):
        names, _, _ = POSES["reading"]
        body = art_svg(names, {**PALETTE, **VARIANTS[variant]})
        if dev:
            plate, letters, ink, paper = dev_badge(PALETTE["ink"], PALETTE["paper"])
            body += (f'<path d="{plate}" fill="{ink}" stroke="{paper}" stroke-width="12"/>'
                     f'<path d="{letters}" fill="{paper}" fill-rule="evenodd"/>')
        return svg(viewport((512, 484, 767)), disc(body))

    row("launcher as masked by a circle", [(f"{n} {px}", image(s, px)) for n, s in (("release", launcher()), ("dev", launcher(True))) for px in (48, 96, 192)], (128, 128, 128))

    width = max(s.width for _, s in rows)
    page = Image.new("RGB", (width, sum(s.height + 18 for _, s in rows)), (40, 40, 40))
    draw = ImageDraw.Draw(page)
    y = 0
    for title, strip in rows:
        draw.text((8, y + 3), title.upper(), fill=(182, 255, 0))
        page.paste(strip.convert("RGB"), (0, y + 18))
        y += strip.height + 18
    Path(target).parent.mkdir(parents=True, exist_ok=True)
    page.save(target)


if __name__ == "__main__":
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("--sheet", help="also write a contact sheet PNG here")
    args.add_argument("--old", help="folder of old art to show next to the new (badges named dark*/light*)")
    opts = args.parse_args()
    export()
    if opts.sheet:
        sheet(opts.sheet, opts.old)
