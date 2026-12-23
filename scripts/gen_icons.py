"""Generate To-Do app icon iterations (A1-A3) in the Gym app's icon style.

Gym (ios branch AppIcon.png): navy #1F1D3A background, lavender #8B85FF glyph,
uniform ~42px outline strokes on a 1024 canvas, rounded corners.
Outputs per variant: SVG master (1024, full bleed for iOS) and an Android
adaptive-icon foreground vector (108dp, glyph scaled into the 66dp safe zone).
"""
import os, sys

BG, FG = "#1F1D3A", "#8B85FF"
OUT = sys.argv[1]
STROKE = 42

def rrect(x, y, w, h, r):
    return (f"M{x+r},{y}h{w-2*r}a{r},{r} 0 0 1 {r},{r}v{h-2*r}a{r},{r} 0 0 1 -{r},{r}"
            f"h-{w-2*r}a{r},{r} 0 0 1 -{r},-{r}v-{h-2*r}a{r},{r} 0 0 1 {r},-{r}z")

# Each layer: (kind, pathData, color, strokeWidth)
def solid_bullets():
    s, gap = 104, 36
    y0 = 512 - (4*s + 3*gap)//2
    return [("fill", " ".join(rrect(205, y0 + i*(s+gap), s, s, 22) for i in range(4)), FG, 0)]

def hollow_bullets():
    outer, gap = 116, 36
    inner = outer - STROKE
    y0 = 512 - (4*outer + 3*gap)//2 + STROKE//2
    x0 = 196 + STROKE//2
    return [("stroke", " ".join(rrect(x0, y0 + i*(outer+gap), inner, inner, 24) for i in range(4)), FG, STROKE)]

CHECK = "M420,525 L560,665 L830,355"
VARIANTS = {
    "a1-solid": solid_bullets() + [("stroke", CHECK, FG, 72)],
    "a2-outline": hollow_bullets() + [("stroke", CHECK, FG, 150), ("stroke", CHECK, BG, 150 - 2*STROKE)],
    "a3-mixed": hollow_bullets() + [("stroke", CHECK, FG, 72)],
}

def svg(layers):
    body = []
    for kind, d, c, w in layers:
        if kind == "fill":
            body.append(f'<path fill="{c}" d="{d}"/>')
        else:
            body.append(f'<path fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" d="{d}"/>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">\n'
            f'  <rect width="1024" height="1024" fill="{BG}"/>\n  <g transform="translate(-10,0)">\n    '
            + "\n    ".join(body) + "\n  </g>\n</svg>\n")

def vector(layers):
    body = []
    for kind, d, c, w in layers:
        col = "#FF" + c[1:]
        if kind == "fill":
            body.append(f'<path android:fillColor="{col}" android:pathData="{d}"/>')
        else:
            body.append(f'<path android:strokeColor="{col}" android:strokeWidth="{w}" android:strokeLineCap="round"\n'
                        f'            android:strokeLineJoin="round" android:pathData="{d}"/>')
    return ('<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp"\n'
            '    android:viewportWidth="1024" android:viewportHeight="1024">\n'
            '    <!-- Glyph scaled to 70% so it sits inside the adaptive-icon safe zone -->\n'
            '    <group android:pivotX="512" android:pivotY="512" android:scaleX="0.7" android:scaleY="0.7"\n'
            '        android:translateX="-10">\n        '
            + "\n        ".join(body) + "\n    </group>\n</vector>\n")

os.makedirs(OUT, exist_ok=True)
for name, layers in VARIANTS.items():
    open(os.path.join(OUT, f"icon-{name}.svg"), "w").write(svg(layers))
    open(os.path.join(OUT, f"ic_launcher_foreground_{name.replace('-', '_')}.xml"), "w").write(vector(layers))
open(os.path.join(OUT, "ic_launcher_background.xml"), "w").write(
    '<shape xmlns:android="http://schemas.android.com/apk/res/android">\n'
    f'    <solid android:color="#FF{BG[1:]}" />\n</shape>\n')
print("ok")
