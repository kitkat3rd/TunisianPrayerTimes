"""Install a proposal as the phone app's launcher icon, with other colours of the same drawing.

Usage: python -I export_app.py [--launcher-placement SCALE TRANSLATE_Y] [proposal-dir] [name=proposal-dir ...]
       (default: 15-final-teal; a directory is relative to round3/)
Current Android launcher export:
       python -I export_app.py --launcher-placement 1.13 -1.63368 ../round4/06-one-axis-cream blue=../round4/12-one-axis-blue-cream rose=../round4/13-one-axis-rose-cream lilac=../round4/14-one-axis-lilac-cream

The first proposal is the app's own icon, and the one the store pictures show. Each
name=proposal-dir is another colour of it that the app's user can choose (LauncherIcon.kt).
It gets drawable/ic_launcher_<name>_foreground.xml and mipmap-anydpi-v26/ic_launcher_<name>.xml,
and shares the first one's monochrome layer. It gets no legacy PNGs: the app's minSdk is 26,
where the adaptive icon is always used.
The optional placement applies to all Android adaptive icon foregrounds and their
shared monochrome layer. It scales about the viewport center and then translates vertically.

Writes, under android-app/:
  app/src/main/res/drawable/ic_launcher_foreground.xml   foreground.svg as a VectorDrawable
  app/src/main/res/drawable/ic_launcher_monochrome.xml   monochrome.svg (themed icon)
  app/src/main/res/values/ic_launcher_background.xml     the flat background colours
  app/src/main/res/mipmap-anydpi-v26/ic_launcher*.xml    adaptive icons with <monochrome>
  app/src/main/res/mipmap-*/ic_launcher*.png             legacy PNGs (rounded square, circle)
  app-icon.svg, app-icon-512.png                         Play Store icon: the central 72dp, full bleed
  feature-graphic.svg, feature-graphic.png               Play feature graphic: the place onboarding
                                                         illustration and the app's Arabic typography
Also writes icon.png, icon.ico, and icon.icns under multiplatform/desktopApp/.

The proposal's SVGs come from gen4.py or round4's gen.py: one <path fill fill-rule d> per
colour, with absolute M/L/Z data only, so the conversion is one-to-one.
"""

import argparse
import base64
import re
import subprocess
import tempfile
from pathlib import Path
from textwrap import indent
from xml.etree import ElementTree
from xml.sax.saxutils import escape

from PIL import Image

ROUND3 = Path(__file__).resolve().parent.parent
ANDROID = ROUND3.parent.parent
RES = ANDROID / "app" / "src" / "main" / "res"
DESKTOP = ANDROID.parent / "multiplatform" / "desktopApp"
BROWSERS = (
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
)

DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
PATH_RE = re.compile(r'<path fill="(#[0-9A-Fa-f]{6})" fill-rule="(evenodd|nonzero)" d="([^"]+)"/>')


def write(path: Path, text: str):
    path.write_text(text, encoding="utf-8", newline="\n")
    print(path.relative_to(ANDROID))


def vector(svg: str, comment: str, placement: tuple[float, float] | None = None) -> str:
    paths = PATH_RE.findall(svg)
    assert paths and svg.count("<path") == len(paths), "unexpected SVG content"
    body = "".join(
        "    <path\n"
        f'        android:fillColor="{fill}"\n'
        + ('        android:fillType="evenOdd"\n' if rule == "evenodd" else "")
        + f'        android:pathData="{d}" />\n'
        for fill, rule, d in paths
    )
    if placement is not None:
        scale, translate_y = placement
        body = (
            '    <group\n'
            '        android:pivotX="54"\n'
            '        android:pivotY="54"\n'
            f'        android:scaleX="{scale}"\n'
            f'        android:scaleY="{scale}"\n'
            f'        android:translateY="{translate_y}">\n'
            + indent(body, '    ')
            + '    </group>\n'
        )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f"<!-- {comment} -->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp"\n'
        '    android:height="108dp"\n'
        '    android:viewportWidth="108"\n'
        '    android:viewportHeight="108">\n'
        f"{body}"
        "</vector>\n"
    )


def adaptive(background: str, foreground: str) -> str:
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        f'    <background android:drawable="@color/{background}" />\n'
        f'    <foreground android:drawable="@drawable/{foreground}" />\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
        "</adaptive-icon>\n"
    )


def browser() -> str:
    for exe in BROWSERS:
        if Path(exe).exists():
            return exe
    raise SystemExit("export_app.py needs Chrome or Edge to draw the PNGs")


def render_pngs(icon_svg: Path, tmp: Path):
    """Rasterize the full-bleed Play icon and the masked platform icons."""
    uri = "data:image/svg+xml;base64," + base64.b64encode(icon_svg.read_bytes()).decode()
    jobs = [("play", 512, "0"), ("desktop", 1024, "22%")] + [
        (f"{dens}/{name}", size, radius)
        for dens, size in DENSITIES.items()
        for name, radius in (("ic_launcher", "22%"), ("ic_launcher_round", "50%"))
    ]
    cells, divs, x = [], [], 0
    for key, size, radius in jobs:
        cells.append((key, x, size))
        divs.append(
            f'<div style="position:absolute;left:{x}px;top:0;width:{size}px;height:{size}px;'
            f'overflow:hidden;border-radius:{radius}">'
            f'<img src="{uri}" style="width:100%;height:100%;display:block"></div>'
        )
        x += size + 8
    html = tmp / "icons.html"
    html.write_text('<html><body style="margin:0;background:transparent">' + "".join(divs) + "</body></html>",
                    encoding="utf-8")
    shot = tmp / "icons.png"
    chrome_shot(html, shot, x, max(size for _, size, _ in jobs), transparent=True)
    sheet = Image.open(shot).convert("RGBA")
    for key, left, size in cells:
        im = sheet.crop((left, 0, left + size, size))
        if key == "play":
            im.save(ANDROID / "app-icon-512.png")
        elif key == "desktop":
            im.save(DESKTOP / "icon.icns")
            im.resize((512, 512), Image.Resampling.LANCZOS).save(DESKTOP / "icon.png")
            im.save(DESKTOP / "icon.ico", sizes=[(n, n) for n in (16, 32, 48, 64, 128, 256)])
        else:
            dens, name = key.split("/")
            im.save(RES / f"mipmap-{dens}" / f"{name}.png")
    print("Exported Play, desktop, and legacy launcher icons")


def chrome_shot(html: Path, out: Path, width: int, height: int, transparent=False):
    # Headless Chrome sometimes hangs on this PC; a private profile and one retry get past it.
    args = [browser(), "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
            "--no-first-run", f"--user-data-dir={html.parent / 'chrome-profile'}",
            f"--screenshot={out}", f"--window-size={width},{height}", html.as_uri()]
    if transparent:
        args.insert(-1, "--default-background-color=00000000")
    for attempt in (1, 2):
        try:
            subprocess.run(args, check=True, timeout=90, capture_output=True)
            return
        except subprocess.TimeoutExpired:
            if attempt == 2:
                raise
            print("headless Chrome hung, retrying")


def feature_graphic(tmp: Path):
    """Set the Arabic name above the current place onboarding illustration."""
    name = ElementTree.parse(RES / "values" / "strings.xml").findtext("string[@name='app_name']")
    artwork = RES / "drawable-nodpi" / "first_run_place_art.webp"
    artwork_ref = artwork.relative_to(ANDROID).as_posix()
    font = RES / "font" / "ibm_plex_sans_arabic_bold.ttf"
    font_ref = font.relative_to(ANDROID).as_posix()
    svg = f"""<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="500" viewBox="0 0 1024 500" role="img">
  <!-- Generated by logo-proposals/round3/_gen/export_app.py. -->
  <title>{escape(name)}</title>
  <defs>
    <style>@font-face {{ font-family: 'IBM Plex Sans Arabic'; font-weight: 700; src: url('{font_ref}'); }}</style>
    <linearGradient id="paper" x2="0%" y2="100%">
      <stop stop-color="#FBF5EA"/>
      <stop offset="100%" stop-color="#F3D9A6"/>
    </linearGradient>
    <linearGradient id="fade" gradientUnits="userSpaceOnUse" x1="0" y1="157" x2="0" y2="207">
      <stop stop-color="white" stop-opacity="0"/>
      <stop offset="1" stop-color="white"/>
    </linearGradient>
    <mask id="sky-blend"><rect width="1024" height="500" fill="url(#fade)"/></mask>
  </defs>
  <rect width="1024" height="500" fill="url(#paper)"/>
  <image href="{artwork_ref}" y="160" width="1024" height="342" mask="url(#sky-blend)"/>
  <text x="512" y="130" text-anchor="middle" dominant-baseline="alphabetic" font-family="'IBM Plex Sans Arabic', sans-serif" font-weight="700" font-size="68" fill="#004D40" direction="rtl" lang="ar">{escape(name)}</text>
</svg>
"""
    write(ANDROID / "feature-graphic.svg", svg)
    # Embed the local artwork and fonts to render the same PNG wherever the checkout lives.
    for path, ref, mime in ((artwork, artwork_ref, "image/webp"), (font, font_ref, "font/ttf")):
        data = base64.b64encode(path.read_bytes()).decode()
        svg = svg.replace(ref, f"data:{mime};base64,{data}")
    html = tmp / "feature.html"
    html.write_text(f"<html lang=\"ar\"><head><meta charset=\"utf-8\"><style>body{{margin:0}}</style></head><body>{svg}</body></html>",
                    encoding="utf-8")
    shot = tmp / "feature.png"
    chrome_shot(html, shot, 1024, 500)
    Image.open(shot).convert("RGB").crop((0, 0, 1024, 500)).save(ANDROID / "feature-graphic.png")
    print("feature-graphic.png")


def flat_background(src: Path) -> str:
    bg = re.search(r'<rect width="108" height="108" fill="(#[0-9A-Fa-f]{6})"/>',
                   (src / "background.svg").read_text(encoding="utf-8"))
    assert bg, f"{src.name}: the app icon needs a flat background colour"
    return bg.group(1)


def note_for(src: Path) -> str:
    return (f"Generated by logo-proposals/round3/_gen/export_app.py from {src.parent.name}/{src.name}; "
            "regenerate instead of editing this file.")


def main():
    parser = argparse.ArgumentParser(description="Export the Android launcher artwork.")
    parser.add_argument("--launcher-placement", nargs=2, type=float, metavar=("SCALE", "TRANSLATE_Y"))
    parser.add_argument("proposals", nargs="*")
    args = parser.parse_args()
    placement = tuple(args.launcher_placement) if args.launcher_placement is not None else None
    others = dict(a.split("=", 1) for a in args.proposals if "=" in a)
    src = (ROUND3 / next((a for a in args.proposals if "=" not in a), "15-final-teal")).resolve()
    fg = (src / "foreground.svg").read_text(encoding="utf-8")
    mono = (src / "monochrome.svg").read_text(encoding="utf-8")
    write(RES / "drawable" / "ic_launcher_foreground.xml", vector(fg, note_for(src), placement))
    write(RES / "drawable" / "ic_launcher_monochrome.xml", vector(mono, note_for(src), placement))
    colours = {"ic_launcher_background": flat_background(src)}
    for name in ("ic_launcher", "ic_launcher_round"):
        write(RES / "mipmap-anydpi-v26" / f"{name}.xml", adaptive("ic_launcher_background", "ic_launcher_foreground"))
    for name, folder in others.items():
        other = (ROUND3 / folder).resolve()
        assert (other / "monochrome.svg").read_text(encoding="utf-8") == mono, \
            f"{other.name} is not the same drawing as {src.name}"
        write(RES / "drawable" / f"ic_launcher_{name}_foreground.xml",
              vector((other / "foreground.svg").read_text(encoding="utf-8"), note_for(other), placement))
        background = "ic_launcher_background"
        if flat_background(other) != colours[background]:
            background = f"ic_launcher_{name}_background"
            colours[background] = flat_background(other)
        write(RES / "mipmap-anydpi-v26" / f"ic_launcher_{name}.xml",
              adaptive(background, f"ic_launcher_{name}_foreground"))
    write(RES / "values" / "ic_launcher_background.xml",
          '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
          + "".join(f'    <color name="{name}">{value}</color>\n' for name, value in colours.items())
          + "</resources>\n")
    # Use the same foreground placement and central 72dp area as the adaptive launcher.
    body = "\n".join(f'<path fill="{fill}" fill-rule="{rule}" d="{d}"/>'
                     for fill, rule, d in PATH_RE.findall(fg))
    if placement is not None:
        scale, translate_y = placement
        body = f'<g transform="translate(54 {54 + translate_y}) scale({scale}) translate(-54 -54)">\n{body}\n</g>'
    icon_svg = ANDROID / "app-icon.svg"
    write(icon_svg,
          '<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="18 18 72 72">\n'
          f'<rect width="108" height="108" fill="{colours["ic_launcher_background"]}"/>\n{body}\n</svg>\n')
    with tempfile.TemporaryDirectory() as tmp:
        render_pngs(icon_svg, Path(tmp))
        feature_graphic(Path(tmp))


if __name__ == "__main__":
    main()
