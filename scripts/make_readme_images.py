"""Draw the home page pictures from icon.png. Output: docs/images/*.svg.

The panel picture is an illustration with example numbers, not a screenshot.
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
    im = Image.open(ROOT / "icon.png").convert("RGBA")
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


def slider():
    n, total = len(STATES), 14
    css = [f".s{{opacity:0;animation-duration:{total}s;animation-iteration-count:infinite;animation-timing-function:step-end}}"]
    move = []
    for i, state in enumerate(STATES):
        a, b = 100 * i / n, 100 * (i + 1) / n
        css.append(f".s{i}{{animation-name:k{i}}}@keyframes k{i}{{0%{{opacity:{int(i == 0)}}}{a:g}%{{opacity:1}}{b:g}%{{opacity:{int(b == 100)}}}}}")
        move.append(f"{a:g}%,{b - 5:g}%{{transform:translateX({state[3]}px)}}")
    css.append(f".h{{animation:m {total}s ease-in-out infinite}}@keyframes m{{{''.join(move)}100%{{transform:translateX({STATES[0][3]}px)}}}}")
    css.append("@media (prefers-reduced-motion:reduce){.s,.h{animation:none}.s2{opacity:1}.h{transform:translateX(128px)}}")
    x, y, w = 70, 40, 368
    out = [f'<rect x="{x}" y="{y}" width="{w}" height="600" rx="8" fill="#2b2b2b" stroke="{LINE}"/>',
           text(x + 24, y + 38, "Crab Training Lab", 19, GOLD, 600), text(x + 24, y + 62, "Gemstone Crab · Melee", 15, "#b9b9b9")]
    for i, tab in enumerate(("Worn", "Owned", "Budget")):
        out.append(f'<rect x="{x + 24 + i * 108}" y="{y + 80}" width="104" height="32" fill="{"#4b4b4b" if i == 2 else "#1f1f1f"}"/>' + text(x + 76 + i * 108, y + 102, tab, 15, "#e8e8e8", 400, 'text-anchor="middle"'))
    out.append(text(x + 24, y + 142, "Budget (GP)", 15, "#d0d0d0"))
    out.append(f'<rect x="{x + 32}" y="{y + 164}" width="304" height="4" fill="#555"/><g class="h"><path d="M{x + 24} {y + 155}h16v14l-8 9l-8-9z" fill="{ORANGE}"/></g>')
    for i, (budget, xp, hours, _, bought) in enumerate(STATES):
        g = [text(x + 344, y + 142, budget, 15, "#f0f0f0", 600, 'text-anchor="end"'),
             text(x + 24, y + 226, xp, 32, GOLD, 700), text(x + 344, y + 226, hours + " hrs", 22, "#e0e0e0", 600, 'text-anchor="end"')]
        for name, (cx, cy) in SLOTS.items():
            sx, sy = x + 76 + cx * 76, y + 252 + cy * 58
            two_handed = name == "shield" and i >= 2
            colour = "#4a4a4a" if two_handed else GOLD if name in bought.split() else GREEN
            g.append(f'<rect x="{sx}" y="{sy}" width="68" height="50" fill="#1d1d1d" stroke="{colour}" stroke-width="2"/>' + text(sx + 34, sy + 31, name.capitalize(), 14, "#777" if two_handed else "#e4e4e4", 400, 'text-anchor="middle"'))
        out.append(f'<g class="s s{i}">{"".join(g)}</g>')
    out.append(text(x + 24, y + 194, "Estimated XP/hr", 13, "#a5a5a5") + text(x + 344, y + 194, "to level 99", 13, "#a5a5a5", 400, 'text-anchor="end"'))
    out.append(f'<rect x="{x + 84}" y="{y + 556}" width="14" height="14" fill="none" stroke="{GREEN}" stroke-width="2"/>' + text(x + 106, y + 568, "Owned", 14, "#cfcfcf"))
    out.append(f'<rect x="{x + 196}" y="{y + 556}" width="14" height="14" fill="none" stroke="{GOLD}" stroke-width="2"/>' + text(x + 218, y + 568, "To buy", 14, "#cfcfcf"))
    notes = (("Pick a skill and target level", "Attack, Strength, Defence, Ranged or Magic."),
             ("Open your bank once", "The plugin remembers which training gear you own."),
             ("Slide your budget", "The best kit it can find changes as you drag."),
             ("See what each upgrade is worth", "XP per hour, time saved and total cost."))
    for i, (head, body) in enumerate(notes):
        ty = 128 + i * 122
        out.append(f'<rect x="520" y="{ty - 34}" width="48" height="48" fill="{ORANGE if i == 2 else PANEL}" stroke="{ORANGE}" stroke-width="2"/>' + text(544, ty - 1, str(i + 1), 24, CREAM, 700, 'text-anchor="middle"'))
        out.append(text(594, ty - 10, head, 27, CREAM, 600) + text(594, ty + 20, body, 20, SOFT))
    out.append(text(594, 616, "Illustration with example numbers.", 16, "#9c8a7a"))
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 680" role="img" aria-label="Illustration: as the budget slider moves up, the suggested gear and the estimated XP per hour change">
<style>{"".join(css)}</style><rect width="1200" height="680" rx="18" fill="{INK}"/>
{chr(10).join(out)}
</svg>
'''


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "banner.svg").write_text(banner(), encoding="utf-8")
    (OUT / "budget-slider.svg").write_text(slider(), encoding="utf-8")
