"""Converts the wordmark SVGs exported from psyfinity-wordmarks.vectorcraft into Android vector drawables.

    python svg2flags.py <folder with m-<name>.svg> <res/drawable>

Every mark is 40 units high; 2 units of padding left and right keep frame strokes from being clipped.
Writes psy_flag_<name>.xml and prints the list of names.
"""
import pathlib
import sys
import xml.etree.ElementTree as ET

SVG = "{http://www.w3.org/2000/svg}"
PAD = 2.0


def circle_path(cx, cy, r):
    return f"M{cx - r} {cy} A{r} {r} 0 1 0 {cx + r} {cy} A{r} {r} 0 1 0 {cx - r} {cy} Z"


def element(el):
    tag = el.tag.replace(SVG, "")
    if el.get("id") == "Background":
        return None
    if tag == "path":
        d = el.get("d")
    elif tag == "circle":
        d = circle_path(float(el.get("cx")), float(el.get("cy")), float(el.get("r")))
    elif tag == "polygon":
        pts = el.get("points").split()
        d = "M" + " L".join(p.replace(",", " ") for p in pts) + " Z"
    else:
        return None
    attrs = [f'android:pathData="{d}"']
    fill = el.get("fill")
    if fill and fill != "none":
        attrs.append(f'android:fillColor="{fill}"')
    stroke = el.get("stroke")
    if stroke and stroke != "none":
        attrs += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{el.get("stroke-width", "1")}"']
        if el.get("stroke-linecap"):
            attrs.append(f'android:strokeLineCap="{el.get("stroke-linecap")}"')
        if el.get("stroke-linejoin"):
            attrs.append(f'android:strokeLineJoin="{el.get("stroke-linejoin")}"')
    return "        <path " + " ".join(attrs) + " />"


def convert(src: pathlib.Path, dst_dir: pathlib.Path) -> str:
    root = ET.parse(src).getroot()
    _, _, w, h = (float(v) for v in root.get("viewBox").split())
    name = src.stem.removeprefix("m-")
    paths = [p for p in (element(el) for el in root.iter()) if p]
    vw = round(w + 2 * PAD, 3)
    out = [
        '<?xml version="1.0" encoding="utf-8"?>',
        f"<!-- PsyFinity flag \"{name}\", drawn in tools/flags/psyfinity-wordmarks.vectorcraft, © Psychotoxical, CC BY 4.0 -->",
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        f'    android:width="{round(vw / h * 40, 2)}dp"',
        '    android:height="40dp"',
        f'    android:viewportWidth="{vw}"',
        f'    android:viewportHeight="{h}">',
        f'    <group android:translateX="{PAD}">',
        *paths,
        "    </group>",
        "</vector>",
    ]
    (dst_dir / f"psy_flag_{name}.xml").write_bytes(("\n".join(out) + "\n").encode("utf-8"))
    return name


if __name__ == "__main__":
    src_dir, dst_dir = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
    names = [convert(p, dst_dir) for p in sorted(src_dir.glob("m-*.svg"))]
    print(len(names), " ".join(names))
