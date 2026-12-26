"""Draw the home page banner from the small crab icon. Output: docs/images/banner.svg.

Needs Pillow, which nothing else in the project uses.
"""
import pathlib
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "docs/images"
SANS = "font-family=\"'Segoe UI',system-ui,-apple-system,Helvetica,Arial,sans-serif\""
INK, PANEL, LINE = "#17120f", "#241c18", "#4a3a31"
CREAM, SOFT, ORANGE, TEAL, GOLD, GREEN = "#f6e9d8", "#c9b6a3", "#f2701d", "#6cc4b1", "#f0b64e", "#7fce7a"


def crab(x, y, size):
    im = Image.open(ROOT / "src/main/resources/com/keida/ctl/icon.png").convert("RGBA")
    out = []
    for row in range(im.height):
        col = 0
        while col < im.width:
            r, g, b, a = im.getpixel((col, row))
            end = col + 1
            while end < im.width and im.getpixel((end, row)) == (r, g, b, a):
                end += 1
            if a > 40:
                out.append(f'<rect x="{x + col * size:g}" y="{y + row * size:g}" width="{(end - col) * size + .3:g}" height="{size + .3:g}" fill="#{r:02x}{g:02x}{b:02x}"/>')
            col = end
    return f'<g shape-rendering="crispEdges">{"".join(out)}</g>'


def text(x, y, words, size, fill=CREAM, weight=400, extra=""):
    return f'<text x="{x}" y="{y}" font-size="{size}" fill="{fill}" font-weight="{weight}" {SANS} {extra}>{words}</text>'


def banner():
    bubbles = "".join(
        f'<rect class="b" x="{x}" y="112" width="{s}" height="{s}" fill="{TEAL}" style="animation-delay:{d}s"/>'
        for x, s, d in ((206, 9, 0), (224, 6, 1.1), (214, 7, 2.3), (232, 9, 3.2)))
    steps = "".join(f'<rect x="{820 + i * 52}" y="{250 - h}" width="38" height="{h}" fill="{c}"/>'
                    for i, (h, c) in enumerate(((38, "#5b4437"), (62, "#7b5236"), (92, "#a95f2c"), (128, "#d56a22"), (170, ORANGE))))
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 330" role="img" aria-label="Crab Training Lab: gear for faster training at the Gemstone Crab">
<style>.b{{opacity:0;animation:rise 4.4s linear infinite}}@keyframes rise{{0%{{opacity:0;transform:translateY(0)}}15%{{opacity:.95}}100%{{opacity:0;transform:translateY(-96px)}}}}@media (prefers-reduced-motion:reduce){{.b{{animation:none}}}}</style>
<rect width="1200" height="330" rx="18" fill="{INK}"/>
<rect x="0" y="292" width="1200" height="38" fill="{PANEL}"/><rect x="0" y="312" width="1200" height="18" rx="18" fill="{PANEL}"/>
{bubbles}{crab(108, 82, 9)}
{text(372, 150, "Crab Training Lab", 58, weight=700)}
{text(374, 198, "Find the gear that trains you fastest,", 25, SOFT)}
{text(374, 230, "with the GP you have.", 25, SOFT)}
{steps}<rect x="812" y="250" width="262" height="4" fill="{LINE}"/>
{text(1074, 72, "XP / hour", 18, GOLD, 600, 'text-anchor="end"')}
</svg>
'''


STATES = (("Free", "62,400", "137.0", 0, ""), ("50,000,000", "71,900", "118.9", 38, "neck ring"),
          ("200,000,000", "84,300", "101.4", 128, "neck ring weapon hands"), ("No limit", "91,000", "94.0", 288, "neck ring weapon hands head body legs"))
SLOTS = {"head": (1, 0), "cape": (0, 1), "neck": (1, 1), "weapon": (0, 2), "body": (1, 2), "shield": (2, 2), "legs": (1, 3), "hands": (0, 4), "feet": (1, 4), "ring": (2, 4)}


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "banner.svg").write_text(banner(), encoding="utf-8")
