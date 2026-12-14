"""Generate launcher icons (adaptive foreground + legacy PNGs) into res/."""
import math, os, sys
from PIL import Image, ImageDraw

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "res")
BG_TOP, BG_BOT = (120, 144, 156), (55, 71, 79)   # blue-grey gradient
MINE, GLINT = (20, 20, 20), (255, 255, 255)
SS = 4  # supersampling

def mine(draw, cx, cy, r):
    """Mine: dark ball with eight spikes and a white glint."""
    for i in range(8):
        a = i * math.pi / 4
        x2, y2 = cx + math.cos(a) * r * 1.6, cy + math.sin(a) * r * 1.6
        draw.line([(cx, cy), (x2, y2)], fill=MINE, width=int(r * 0.32))
        w = r * 0.2
        draw.ellipse([x2 - w, y2 - w, x2 + w, y2 + w], fill=MINE)
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=MINE)
    g = r * 0.28
    gx, gy = cx - r * 0.38, cy - r * 0.38
    draw.ellipse([gx - g, gy - g, gx + g, gy + g], fill=GLINT)

def gradient(size):
    g = Image.new("RGBA", (size, size))
    d = ImageDraw.Draw(g)
    for y in range(size):
        t = y / (size - 1)
        d.line([(0, y), (size, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(BG_TOP, BG_BOT)))
    return g

def foreground(px):
    """108dp adaptive foreground; artwork kept inside the 66dp safe zone."""
    S = px * SS
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    mine(ImageDraw.Draw(layer), S / 2, S / 2, S * 0.14)
    im = Image.alpha_composite(im, layer)
    return im.resize((px, px), Image.LANCZOS)

def legacy(px, round_=False):
    """Pre-Android-8 icon: rounded square (or circle) with the mine."""
    S = px * SS
    mask = Image.new("L", (S, S), 0)
    m = ImageDraw.Draw(mask)
    inset = S * 0.04
    if round_:
        m.ellipse([inset, inset, S - inset, S - inset], fill=255)
    else:
        m.rounded_rectangle([inset, inset, S - inset, S - inset], radius=S * 0.22, fill=255)
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    im.paste(gradient(S), (0, 0), mask)
    layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    mine(ImageDraw.Draw(layer), S / 2, S / 2, S * 0.2)
    im = Image.alpha_composite(im, layer)
    return im.resize((px, px), Image.LANCZOS)

DENS = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
for name, f in DENS.items():
    d = os.path.join(RES, f"mipmap-{name}")
    os.makedirs(d, exist_ok=True)
    legacy(int(48 * f)).save(os.path.join(d, "ic_launcher.png"))
    foreground(int(108 * f)).save(os.path.join(d, "ic_launcher_foreground.png"))

any26 = os.path.join(RES, "mipmap-anydpi-v26")
os.makedirs(any26, exist_ok=True)
xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background"/>
    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>
</adaptive-icon>
"""
for n in ("ic_launcher.xml",):
    open(os.path.join(any26, n), "w").write(xml)

dr = os.path.join(RES, "drawable")
os.makedirs(dr, exist_ok=True)
open(os.path.join(dr, "ic_launcher_background.xml"), "w").write("""<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android">
    <gradient android:angle="270" android:startColor="#78909C" android:endColor="#37474F"/>
</shape>
""")

# preview for humans
prev = Image.new("RGBA", (192 * 3 + 40, 232), (245, 245, 245, 255))
prev.paste(legacy(192), (10, 20), legacy(192))
prev.paste(legacy(192, True), (202 + 10, 20), legacy(192, True))
ad = gradient(192); ad.alpha_composite(foreground(192)); msk = Image.new("L", (192, 192), 0)
ImageDraw.Draw(msk).ellipse([0, 0, 191, 191], fill=255)
prev.paste(ad, (394 + 20, 20), msk)
if len(sys.argv) > 1: prev.save(sys.argv[1])
print("icons written")
