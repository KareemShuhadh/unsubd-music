# -*- coding: utf-8 -*-
"""Design mockups for a simple Android music player — 1080x2400 screens."""
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import math, os

W, H = 1080, 2400
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "mockups")
os.makedirs(OUT, exist_ok=True)

# ---------- palette ----------  # theme: olive #4F5330 + bone #EEE7D7
BG        = (17, 18, 10)        # near-black olive (deep shade of #4F5330)
SURFACE   = (79, 83, 48)        # #4F5330 — cards / bars
SURFACE2  = (108, 112, 72)      # lighter olive for tracks / lines
TEXT      = (250, 249, 242)     # warm off-white
SUBTLE    = (203, 204, 184)     # sage gray
FAINT     = (146, 148, 122)
ACCENT    = (238, 231, 215)     # #EEE7D7 — bone
ACCENT2   = (214, 205, 180)     # deeper bone
GREEN     = ACCENT              # status-bar battery follows theme

# ---------- fonts ----------
FONT_DIR = r"C:\Windows\Fonts"
def f(name, size):
    return ImageFont.truetype(os.path.join(FONT_DIR, name), size)

def pick(*names):
    for n in names:
        p = os.path.join(FONT_DIR, n)
        if os.path.exists(p):
            return n
    return "arial.ttf"

REG  = pick("segoeui.ttf",  "arial.ttf")
BOLD = pick("segoeuib.ttf", "arialbd.ttf")
LGT  = pick("segoeuil.ttf", REG)

def font(size, w=REG):  return f(w, size)

# ---------- helpers ----------
def rr(d, box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)

def vgrad(size, top, bottom):
    w, h = size
    img = Image.new("RGB", (w, h))
    px = img.load()
    for y in range(h):
        t = y / max(h - 1, 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        for x in range(w):
            px[x, y] = c
    return img

def diag_grad(size, c1, c2):
    w, h = size
    base = Image.new("RGB", (w, h))
    px = base.load()
    for y in range(h):
        for x in range(0, w, 2):
            t = (x / w + y / h) / 2
            col = tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
            px[x, y] = col
            if x + 1 < w: px[x + 1, y] = col
    return base

def circle_shadow(base, box, r, alpha=90, blur=40, dy=18):
    x0, y0, x1, y1 = box
    sh = Image.new("RGBA", base.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(sh)
    sd.rounded_rectangle([x0, y0 + dy, x1, y1 + dy], radius=r, fill=(0, 0, 0, alpha))
    sh = sh.filter(ImageFilter.GaussianBlur(blur))
    base.alpha_composite(sh)

def paste_round(dst, img, box, r):
    x0, y0, x1, y1 = box
    img = img.resize((x1 - x0, y1 - y0), Image.LANCZOS).convert("RGBA")
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, img.width, img.height], radius=r, fill=255)
    dst.paste(img, (x0, y0), mask)

def center_text(d, cx, y, s, fnt, fill):
    d.text((cx, y), s, font=fnt, fill=fill, anchor="ma")

# ---------- procedural album covers ----------
def cover_a(sz=640):  # sunset waves
    img = diag_grad((sz, sz), (255, 107, 107), (110, 60, 180))
    d = ImageDraw.Draw(img, "RGBA")
    for i, col in enumerate([(255,255,255,46), (255,255,255,38), (255,255,255,30)]):
        y = sz*0.45 + i*sz*0.14
        pts = [(x, y + 40*math.sin((x/sz)*math.pi*2 + i)) for x in range(0, sz+8, 8)]
        pts += [(sz, sz), (0, sz)]
        d.polygon(pts, fill=col)
    d.ellipse([sz*0.58, sz*0.12, sz*0.86, sz*0.40], fill=(238, 231, 215, 235))
    return img

def cover_b(sz=640):  # midnight circles
    img = diag_grad((sz, sz), (24, 32, 68), (8, 10, 24))
    d = ImageDraw.Draw(img, "RGBA")
    d.ellipse([sz*0.15, sz*0.20, sz*0.85, sz*0.90], outline=(120, 180, 255, 220), width=10)
    d.ellipse([sz*0.30, sz*0.35, sz*0.70, sz*0.75], outline=(255, 107, 107, 200), width=8)
    d.ellipse([sz*0.44, sz*0.49, sz*0.56, sz*0.61], fill=(238, 231, 215, 255))
    for a in range(12):
        ang = a * math.pi/6
        x = sz*0.5 + math.cos(ang)*sz*0.42
        y = sz*0.55 + math.sin(ang)*sz*0.42
        d.ellipse([x-4, y-4, x+4, y+4], fill=(255,255,255,180))
    return img

def cover_c(sz=640):  # forest
    img = diag_grad((sz, sz), (18, 92, 80), (6, 34, 34))
    d = ImageDraw.Draw(img, "RGBA")
    for i in range(7):
        x = sz*(0.08 + i*0.14)
        hh = sz*(0.25 + (i % 3)*0.12)
        d.polygon([(x, sz*0.78), (x+sz*0.07, sz*0.78-hh), (x+sz*0.14, sz*0.78)],
                  fill=(10, 60 + i*8, 55 + i*8, 255))
    d.rectangle([0, sz*0.78, sz, sz], fill=(8, 26, 26))
    d.ellipse([sz*0.66, sz*0.10, sz*0.90, sz*0.34], fill=(238, 231, 215, 230))
    return img

def cover_d(sz=640):  # candy stripes — rose into dusty pink, no yellow
    img = diag_grad((sz, sz), (222, 122, 140), (120, 62, 86))
    d = ImageDraw.Draw(img, "RGBA")
    for i in range(-4, 10):
        x = i*sz*0.16
        d.polygon([(x, sz), (x+sz*0.09, sz), (x+sz*0.59, 0), (x+sz*0.5, 0)],
                  fill=(255, 255, 255, 34))
    d.ellipse([sz*0.30, sz*0.30, sz*0.70, sz*0.70], fill=(255,255,255,235))
    d.ellipse([sz*0.40, sz*0.40, sz*0.60, sz*0.60], fill=(255, 120, 110))
    return img

COVERS = {"a": cover_a, "b": cover_b, "c": cover_c, "d": cover_d}

# ---------- icons ----------
def icon_play(d, cx, cy, s, fill, pause=False):
    if pause:
        w, g = s*0.22, s*0.18
        d.rounded_rectangle([cx-s*0.5, cy-s*0.5, cx-s*0.5+w, cy+s*0.5], radius=s*0.08, fill=fill)
        d.rounded_rectangle([cx+s*0.5-w, cy-s*0.5, cx+s*0.5, cy+s*0.5], radius=s*0.08, fill=fill)
    else:
        d.polygon([(cx-s*0.32, cy-s*0.5), (cx-s*0.32, cy+s*0.5), (cx+s*0.5, cy)], fill=fill)

def icon_skip(d, cx, cy, s, fill, back=False):
    sgn = -1 if back else 1
    tri = [(cx-sgn*s*0.42, cy-s*0.48), (cx-sgn*s*0.42, cy+s*0.48), (cx+sgn*s*0.28, cy)]
    d.polygon(tri, fill=fill)
    bx = cx + sgn*s*0.38
    d.rounded_rectangle([bx - s*0.09, cy-s*0.48, bx + s*0.09, cy+s*0.48], radius=s*0.06, fill=fill)

def icon_heart(d, cx, cy, s, fill, filled=False):
    r = s*0.26
    if filled:
        d.ellipse([cx-s*0.5, cy-s*0.38, cx-s*0.5+2*r, cy-s*0.38+2*r], fill=fill)
        d.ellipse([cx+s*0.5-2*r, cy-s*0.38, cx+s*0.5, cy-s*0.38+2*r], fill=fill)
        d.polygon([(cx-s*0.5, cy-s*0.38+r), (cx+s*0.5, cy-s*0.38+r), (cx, cy+s*0.52)], fill=fill)
    else:
        d.ellipse([cx-s*0.5, cy-s*0.38, cx-s*0.5+2*r, cy-s*0.38+2*r], outline=fill, width=int(s*0.09))
        d.ellipse([cx+s*0.5-2*r, cy-s*0.38, cx+s*0.5, cy-s*0.38+2*r], outline=fill, width=int(s*0.09))
        d.polygon([(cx-s*0.47, cy-s*0.38+r*0.9), (cx+s*0.47, cy-s*0.38+r*0.9), (cx, cy+s*0.52)], outline=fill, width=int(s*0.09))
        d.line([(cx-s*0.47, cy-s*0.38+r*0.9), (cx, cy+s*0.52)], fill=fill, width=int(s*0.09))
        d.line([(cx+s*0.47, cy-s*0.38+r*0.9), (cx, cy+s*0.52)], fill=fill, width=int(s*0.09))

def icon_shuffle(d, cx, cy, s, fill, width=7):
    w = width
    d.arc([cx-s*0.5, cy-s*0.28, cx+s*0.1, cy+s*0.32], 270, 90, fill=fill, width=w)
    d.arc([cx-s*0.1, cy-s*0.32, cx+s*0.5, cy+s*0.28], 90, 270, fill=fill, width=w)
    d.polygon([(cx+s*0.42, cy-s*0.30), (cx+s*0.62, cy-s*0.16), (cx+s*0.42, cy-s*0.02)], fill=fill)
    d.polygon([(cx+s*0.42, cy+s*0.02), (cx+s*0.62, cy+s*0.16), (cx+s*0.42, cy+s*0.30)], fill=fill)

def icon_repeat(d, cx, cy, s, fill, width=7, one=False):
    d.arc([cx-s*0.5, cy-s*0.42, cx+s*0.5, cy+s*0.42], 90, 300, fill=fill, width=width)
    d.arc([cx-s*0.5, cy-s*0.42, cx+s*0.5, cy+s*0.42], 270, 120, fill=fill, width=width)
    d.polygon([(cx+s*0.44, cy-s*0.46), (cx+s*0.66, cy-s*0.28), (cx+s*0.36, cy-s*0.22)], fill=fill)
    d.polygon([(cx-s*0.44, cy+s*0.46), (cx-s*0.66, cy+s*0.28), (cx-s*0.36, cy+s*0.22)], fill=fill)

def icon_chevron(d, cx, cy, s, fill, direction="down"):
    pts = {"down": [(cx-s*0.5, cy-s*0.2), (cx, cy+s*0.3), (cx+s*0.5, cy-s*0.2)],
           "up":   [(cx-s*0.5, cy+s*0.2), (cx, cy-s*0.3), (cx+s*0.5, cy+s*0.2)],
           "left": [(cx+s*0.2, cy-s*0.5), (cx-s*0.3, cy), (cx+s*0.2, cy+s*0.5)]}[direction]
    d.line(pts, fill=fill, width=max(4, int(s*0.14)), joint="curve")

def icon_dots(d, cx, cy, s, fill, vertical=True):
    for i in (-1, 0, 1):
        x, y = (cx, cy + i*s*0.42) if vertical else (cx + i*s*0.42, cy)
        d.ellipse([x-s*0.12, y-s*0.12, x+s*0.12, y+s*0.12], fill=fill)

def icon_search(d, cx, cy, s, fill):
    r = s*0.34
    d.ellipse([cx-s*0.5, cy-s*0.5, cx-s*0.5+2*r, cy-s*0.5+2*r], outline=fill, width=int(s*0.1))
    x1 = cx-s*0.5+2*r*0.85; y1 = cy-s*0.5+2*r*0.85
    d.line([(x1, y1), (x1+s*0.3, y1+s*0.3)], fill=fill, width=int(s*0.1))

def icon_note(d, cx, cy, s, fill):
    d.ellipse([cx-s*0.42, cy+s*0.18, cx-s*0.12, cy+s*0.44], fill=fill)
    d.rectangle([cx-s*0.16, cy-s*0.42, cx-s*0.06, cy+s*0.32], fill=fill)
    d.pieslice([cx-s*0.16, cy-s*0.42, cx+s*0.5, cy-s*0.02], 270, 360, fill=fill)

def icon_lyrics(d, cx, cy, s, fill):
    for i, wfrac in enumerate([1.0, 0.72, 0.88]):
        y = cy - s*0.32 + i*s*0.32
        d.rounded_rectangle([cx-s*0.5, y, cx-s*0.5 + s*wfrac, y+s*0.14], radius=s*0.07, fill=fill)

def icon_queue(d, cx, cy, s, fill):
    for i in range(3):
        y = cy - s*0.28 + i*s*0.28
        d.rounded_rectangle([cx-s*0.5, y, cx+s*0.5, y+s*0.12], radius=s*0.06, fill=fill)
    d.polygon([(cx-s*0.34, cy-s*0.14), (cx-s*0.34, cy+s*0.14), (cx-s*0.1, cy)], fill=fill)

# ---------- status + nav bars ----------
def status_bar(d):
    d.text((70, 28), "20:01", font=font(40, BOLD), fill=TEXT)
    for i, wd in enumerate([8, 12, 16, 20]):  # signal
        x = 860 + i*16
        d.rectangle([x, 64-wd*1.4, x+9, 64], fill=TEXT)
    for r, wd in [(20, 5), (13, 5), (6, 5)]:  # wifi arcs
        d.arc([996-r, 64-r, 996+r, 64+r], 200, 340, fill=TEXT, width=wd)
    d.ellipse([992, 58, 1000, 66], fill=TEXT)
    d.rounded_rectangle([930, 30, 972, 62], radius=8, outline=TEXT, width=3)
    d.rectangle([934, 34, 960, 58], fill=GREEN)

def nav_bar(d):
    d.ellipse([W//2-170, H-58, W//2-90, H-10], outline=FAINT, width=5)       # circle
    d.rectangle([W//2-40, H-58, W//2+40, H-10], outline=FAINT, width=5)      # square
    pts = [(W//2+150, H-34), (W//2+90, H-10), (W//2+90, H-58)]
    d.polygon(pts, outline=FAINT, width=5)                                   # back

# =====================================================================
# SCREEN 1 — NOW PLAYING
# =====================================================================
def screen_now_playing():
    img = Image.new("RGBA", (W, H), BG + (255,))
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(d)

    # top bar
    icon_chevron(d, 90, 150, 46, TEXT, "down")
    center_text(d, W//2, 128, "NOW PLAYING", font(30, BOLD), SUBTLE)
    center_text(d, W//2, 172, "Evening Chill", font(34), TEXT)
    icon_dots(d, W-90, 150, 40, SUBTLE)

    # album cover with shadow
    cov = cover_a(860)
    box = [110, 260, 970, 1120]
    circle_shadow(img, box, 48, alpha=110, blur=55, dy=26)
    paste_round(img, cov, box, 48)

    # title row + heart
    d.text((110, 1230), "Golden Hour", font=font(64, BOLD), fill=TEXT)
    d.text((110, 1330), "Skyline Waves", font=font(44), fill=SUBTLE)
    icon_heart(d, 950, 1300, 74, ACCENT, filled=True)

    # progress bar
    bar_y = 1480
    rr(d, [110, bar_y-7, 970, bar_y+7], 7, fill=SURFACE2)
    rr(d, [110, bar_y-7, 520, bar_y+7], 7, fill=ACCENT)
    d.ellipse([506, bar_y-14, 534, bar_y+14], fill=TEXT)
    d.text((110, bar_y+36), "1:47", font=font(36), fill=FAINT)
    d.text((970, bar_y+36), "3:52", font=font(36), fill=FAINT, anchor="ra")

    # main controls
    cy = 1690
    icon_shuffle(d, 160, cy, 62, FAINT)
    icon_skip(d, 350, cy, 84, TEXT, back=True)
    d.ellipse([W//2-105, cy-105, W//2+105, cy+105], fill=TEXT)
    icon_play(d, W//2, cy, 92, BG, pause=True)
    icon_skip(d, 730, cy, 84, TEXT, back=False)
    icon_repeat(d, 920, cy, 62, FAINT)

    # secondary row: queue | lyrics pill | share-ish
    cy2 = 1920
    icon_queue(d, 160, cy2, 58, SUBTLE)
    rr(d, [W//2-190, cy2-58, W//2+190, cy2+58], 58, fill=SURFACE)
    icon_lyrics(d, W//2-118, cy2, 44, ACCENT)
    d.text((W//2-70, cy2-24), "Lyrics", font=font(44, BOLD), fill=TEXT)
    center_text(d, W//2, cy2+110, "swipe up for lyrics", font(30), FAINT)
    icon_chevron(d, 920, cy2, 44, SUBTLE, "up")

    nav_bar(d)
    return img

# =====================================================================
# SCREEN 2 — LYRICS
# =====================================================================
def screen_lyrics():
    img = Image.new("RGBA", (W, H), BG + (255,))
    d = ImageDraw.Draw(img, "RGBA")
    # tint top with cover colour
    tint = vgrad((W, 900), (64, 68, 36), BG)
    img.paste(tint, (0, 0))
    status_bar(d)

    # collapsed header: cover + meta + chevron
    cov = cover_a(150)
    paste_round(img, cov, [70, 110, 220, 260], 20)
    d.text((250, 130), "Golden Hour", font=font(46, BOLD), fill=TEXT)
    d.text((250, 196), "Skyline Waves", font=font(36), fill=SUBTLE)
    icon_heart(d, 940, 185, 56, ACCENT, filled=True)
    icon_chevron(d, W//2, 300, 40, FAINT, "down")

    # lyrics
    lines = [
        ("The city lights are fading slow", False),
        ("Streetlights paint the road in gold", False),
        ("We don't need a place to go", False),
        ("Just the radio, turned up low", True),          # current line
        ("Golden hour, hold it tight", False),
        ("Everything feels right tonight", False),
        ("Chasing daylight down the coast", False),
        ("It's the little things we miss the most", False),
        ("Golden hour, don't let go", False),
        ("Stay with me, take it slow", False),
    ]
    y = 490
    for text, cur in lines:
        fnt = font(56, BOLD) if cur else font(48)
        col = ACCENT if cur else FAINT
        # small time dot on current
        if cur:
            d.ellipse([64, y+22, 84, y+42], fill=ACCENT)
        d.text((110, y), text, font=fnt, fill=col)
        y += 132
    center_text(d, W//2, y+30, "tap a line to jump to that moment", font(30), FAINT)

    # mini progress
    bar_y = H - 360
    rr(d, [70, bar_y-6, 1010, bar_y+6], 6, fill=SURFACE2)
    rr(d, [70, bar_y-6, 500, bar_y+6], 6, fill=ACCENT)

    # compact controls
    cy = H - 240
    icon_shuffle(d, 190, cy, 54, FAINT)
    icon_skip(d, 390, cy, 72, TEXT, back=True)
    d.ellipse([W//2-88, cy-88, W//2+88, cy+88], fill=TEXT)
    icon_play(d, W//2, cy, 78, BG, pause=True)
    icon_skip(d, 690, cy, 72, TEXT, back=False)
    icon_repeat(d, 890, cy, 54, FAINT)

    nav_bar(d)
    return img

# =====================================================================
# SCREEN 3 — LIBRARY (songs list + mini player)
# =====================================================================
def screen_library():
    img = Image.new("RGBA", (W, H), BG + (255,))
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(d)

    d.text((70, 110), "Your Library", font=font(72, BOLD), fill=TEXT)
    icon_search(d, 940, 165, 64, TEXT)

    # tabs
    tabs = [("Songs", True), ("Albums", False), ("Artists", False)]
    x = 70
    for name, active in tabs:
        wlen = d.textlength(name, font=font(44, BOLD if active else REG))
        d.text((x, 260), name, font=font(44, BOLD if active else REG),
               fill=TEXT if active else FAINT)
        if active:
            rr(d, [x, 322, x+wlen, 330], 4, fill=ACCENT)
        x += wlen + 90

    songs = [
        ("a", "Golden Hour", "Skyline Waves", "3:52", True),
        ("b", "Midnight Drive", "Neon Coast", "4:11", False),
        ("c", "Pine & Smoke", "The Wanderers", "3:26", False),
        ("d", "Candy Skies", "Lulo", "2:58", False),
        ("a", "Slow Bloom", "Skyline Waves", "4:02", False),
        ("b", "City of Glass", "Neon Coast", "3:47", False),
        ("c", "River Song", "The Wanderers", "5:01", False),
    ]
    y = 400
    for key, title, artist, dur, playing in songs:
        cov = COVERS[key](120)
        paste_round(img, cov, [70, y, 190, y+120], 18)
        tcol = ACCENT if playing else TEXT
        d.text((230, y+16), title, font=font(46, BOLD), fill=tcol)
        d.text((230, y+74), artist, font=font(36), fill=SUBTLE)
        if playing:
            # tiny equaliser bars
            for i, hh in enumerate([26, 40, 18]):
                x = 850 + i*16
                d.rounded_rectangle([x, y+66-hh, x+9, y+66], radius=4, fill=ACCENT)
        d.text((900, y+40), dur, font=font(38), fill=FAINT, anchor="la")
        icon_dots(d, 1000, y+60, 30, FAINT)
        y += 160

    # mini player (sits above the bottom navigation)
    mp_y0 = H - 470
    rr(d, [40, mp_y0, W-40, mp_y0+170], 26, fill=SURFACE)
    cov = cover_a(120)
    paste_round(img, cov, [66, mp_y0+25, 186, mp_y0+145], 18)
    d.text((216, mp_y0+36), "Golden Hour", font=font(42, BOLD), fill=TEXT)
    d.text((216, mp_y0+96), "Skyline Waves", font=font(34), fill=SUBTLE)
    icon_skip(d, 790, mp_y0+85, 60, TEXT, back=True)
    d.ellipse([858, mp_y0+27, 972, mp_y0+143], fill=TEXT)
    icon_play(d, 915, mp_y0+85, 52, BG, pause=True)
    icon_skip(d, 1005, mp_y0+85, 60, TEXT, back=False)
    # progress line on mini player
    rr(d, [66, mp_y0+160, 1014, mp_y0+166], 3, fill=SURFACE2)
    rr(d, [66, mp_y0+160, 500, mp_y0+166], 3, fill=ACCENT)

    bottom_nav(d, 0)
    nav_bar(d)
    return img

# =====================================================================
# SCREEN 4 — QUEUE
# =====================================================================
def screen_queue():
    img = Image.new("RGBA", (W, H), BG + (255,))
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(d)

    icon_chevron(d, 90, 150, 46, TEXT, "down")
    center_text(d, W//2, 130, "Up Next", font(52, BOLD), TEXT)
    icon_dots(d, W-90, 150, 40, SUBTLE)

    # now playing card
    cov = cover_a(200)
    rr(d, [70, 240, 1010, 480], 32, fill=SURFACE)
    paste_round(img, cov, [100, 270, 300, 450], 24)
    d.text((340, 300), "NOW PLAYING", font=font(28, BOLD), fill=ACCENT)
    d.text((340, 348), "Golden Hour", font=font(52, BOLD), fill=TEXT)
    d.text((340, 420), "Skyline Waves", font=font(38), fill=SUBTLE)
    icon_play(d, 940, 380, 60, TEXT, pause=True)

    d.text((70, 560), "Next in queue", font=font(40, BOLD), fill=SUBTLE)
    d.text((1010, 566), "Clear", font=font(36, BOLD), fill=ACCENT, anchor="ra")

    queue = [
        ("b", "Midnight Drive", "Neon Coast", "4:11"),
        ("d", "Candy Skies", "Lulo", "2:58"),
        ("c", "Pine & Smoke", "The Wanderers", "3:26"),
        ("a", "Slow Bloom", "Skyline Waves", "4:02"),
        ("b", "City of Glass", "Neon Coast", "3:47"),
        ("c", "River Song", "The Wanderers", "5:01"),
        ("d", "Peach Fuzz", "Lulo", "3:19"),
    ]
    y = 650
    for key, title, artist, dur in queue:
        cov = COVERS[key](110)
        paste_round(img, cov, [70, y, 180, y+110], 16)
        d.text((220, y+14), title, font=font(44, BOLD), fill=TEXT)
        d.text((220, y+68), artist, font=font(34), fill=SUBTLE)
        d.text((880, y+36), dur, font=font(36), fill=FAINT, anchor="la")
        # drag handle
        for i in range(3):
            yy = y+38 + i*18
            d.rounded_rectangle([955, yy, 1005, yy+8], radius=4, fill=FAINT)
        y += 150

    center_text(d, W//2, y+40, "hold and drag to reorder", font(30), FAINT)
    nav_bar(d)
    return img

# =====================================================================
# SHARED — bottom navigation + extra icons + mosaic covers
# =====================================================================
def icon_plus(d, cx, cy, s, fill):
    w = max(6, int(s*0.12))
    d.rounded_rectangle([cx-s*0.5, cy-w//2, cx+s*0.5, cy+w//2], radius=w//2, fill=fill)
    d.rounded_rectangle([cx-w//2, cy-s*0.5, cx+w//2, cy+s*0.5], radius=w//2, fill=fill)

def icon_chevron_right(d, cx, cy, s, fill):
    d.line([(cx-s*0.25, cy-s*0.45), (cx+s*0.25, cy), (cx-s*0.25, cy+s*0.45)],
           fill=fill, width=max(4, int(s*0.12)), joint="curve")

def icon_download(d, cx, cy, s, fill):
    w = max(5, int(s*0.1))
    d.line([(cx, cy-s*0.45), (cx, cy+s*0.15)], fill=fill, width=w)
    d.line([(cx-s*0.28, cy-s*0.08), (cx, cy+s*0.2), (cx+s*0.28, cy-s*0.08)], fill=fill, width=w, joint="curve")
    d.line([(cx-s*0.4, cy+s*0.42), (cx+s*0.4, cy+s*0.42)], fill=fill, width=w)

def icon_sliders(d, cx, cy, s, fill):
    w = max(5, int(s*0.08))
    for i, pos in enumerate([0.3, 0.62, 0.18]):
        x = cx - s*0.36 + i*s*0.36
        d.line([(x, cy-s*0.45), (x, cy+s*0.45)], fill=fill, width=w)
        ky = cy - s*0.45 + pos*s*0.9
        d.ellipse([x-s*0.11, ky-s*0.11, x+s*0.11, ky+s*0.11], fill=fill)

def icon_moon(d, cx, cy, s, fill):
    d.ellipse([cx-s*0.45, cy-s*0.45, cx+s*0.45, cy+s*0.45], fill=fill)
    d.ellipse([cx-s*0.10, cy-s*0.52, cx+s*0.52, cy+s*0.10], fill=BG)

def icon_folder(d, cx, cy, s, fill):
    d.rounded_rectangle([cx-s*0.48, cy-s*0.32, cx+s*0.48, cy+s*0.40], radius=int(s*0.08), outline=fill, width=max(5, int(s*0.09)))
    d.polygon([(cx-s*0.48, cy-s*0.32), (cx-s*0.48, cy-s*0.46), (cx-s*0.08, cy-s*0.46), (cx+s*0.04, cy-s*0.32)], fill=fill)

def icon_info(d, cx, cy, s, fill):
    w = max(5, int(s*0.09))
    d.ellipse([cx-s*0.45, cy-s*0.45, cx+s*0.45, cy+s*0.45], outline=fill, width=w)
    d.ellipse([cx-s*0.06, cy-s*0.28, cx+s*0.06, cy-s*0.16], fill=fill)
    d.rounded_rectangle([cx-w//2, cy-s*0.02, cx+w//2, cy+s*0.28], radius=w//2, fill=fill)

def icon_gear(d, cx, cy, s, fill):
    w = max(5, int(s*0.1))
    for a in range(8):
        ang = a * math.pi/4
        x1 = cx + math.cos(ang)*s*0.28; y1 = cy + math.sin(ang)*s*0.28
        x2 = cx + math.cos(ang)*s*0.44; y2 = cy + math.sin(ang)*s*0.44
        d.line([(x1, y1), (x2, y2)], fill=fill, width=w)
    d.ellipse([cx-s*0.30, cy-s*0.30, cx+s*0.30, cy+s*0.30], outline=fill, width=w)
    d.ellipse([cx-s*0.08, cy-s*0.08, cx+s*0.08, cy+s*0.08], fill=fill)

def bottom_nav(d, active):
    """active: 0 Library, 1 Playlists, 2 More"""
    y0 = H - 260
    d.line([(0, y0), (W, y0)], fill=SURFACE2, width=2)
    items = [("Library", 0), ("Playlists", 1), ("More", 2)]
    cxs = [W//6, W//2, W*5//6]
    for (label, idx), cx in zip(items, cxs):
        col = ACCENT if idx == active else FAINT
        if idx == 0:
            icon_note(d, cx, y0+72, 62, col)
        elif idx == 1:
            icon_queue(d, cx, y0+72, 58, col)
        else:
            icon_dots(d, cx, y0+72, 46, col, vertical=False)
        center_text(d, cx, y0+128, label, font(32, BOLD if idx == active else REG), col)
        if idx == active:
            d.ellipse([cx-6, y0+176, cx+6, y0+188], fill=ACCENT)

def mosaic_cover(size=420, order=("a", "b", "c", "d")):
    """2x2 mosaic; order picks which art styles go in each quadrant."""
    half = size // 2
    img = Image.new("RGB", (size, size))
    for i, key in enumerate(order):
        img.paste(COVERS[key](half), ((i % 2) * half, (i // 2) * half))
    return img

# =====================================================================
# SCREEN 5 — PLAYLISTS
# =====================================================================
def screen_playlists():
    img = Image.new("RGBA", (W, H), BG + (255,))
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(d)

    d.text((70, 110), "Playlists", font=font(72, BOLD), fill=TEXT)
    icon_search(d, 940, 165, 64, TEXT)

    CW, CH, GAP = 450, 500, 40
    xs = [70, 560]
    y = 300

    # "New playlist" tile
    x = xs[0]
    rr(d, [x, y, x+CW, y+CH], 28, outline=FAINT, width=3)
    icon_plus(d, x+CW//2, y+200, 110, ACCENT)
    center_text(d, x+CW//2, y+300, "New playlist", font(44, BOLD), TEXT)
    center_text(d, x+CW//2, y+370, "pick songs, make it yours", font(30), FAINT)

    playlists = [
        ("Evening Chill", "24 songs", ("a", "b", "c", "d")),
        ("Workout", "18 songs", ("d", "c", "a", "b")),
        ("Road Trip", "32 songs", ("b", "a", "d", "c")),
        ("Focus", "15 songs", ("c", "b", "a", "d")),
        ("Favorites", "41 songs", ("a", "d", "b", "c")),
    ]
    cells = [(xs[1], y)] + [(xs[c % 2], y + (c // 2 + 1) * (CH + GAP)) for c in range(4)]
    for (name, count, order), (x, y) in zip(playlists, cells):
        rr(d, [x, y, x+CW, y+CH], 28, fill=SURFACE)
        paste_round(img, mosaic_cover(420, order), [x+15, y+15, x+435, y+375], 18)
        d.text((x+28, y+398), name, font=font(44, BOLD), fill=TEXT)
        d.text((x+28, y+452), count, font=font(32), fill=FAINT)

    bottom_nav(d, 1)
    nav_bar(d)
    return img

# =====================================================================
# SCREEN 6 — MORE
# =====================================================================
def screen_more():
    img = Image.new("RGBA", (W, H), BG + (255,))
    d = ImageDraw.Draw(img, "RGBA")
    status_bar(d)

    d.text((70, 110), "More", font=font(72, BOLD), fill=TEXT)

    # stats card
    rr(d, [70, 270, 1010, 470], 28, fill=SURFACE)
    cov = mosaic_cover(150)
    paste_round(img, cov, [100, 295, 250, 445], 20)
    d.text((290, 320), "214 songs on this phone", font=font(42, BOLD), fill=TEXT)
    d.text((290, 382), "18 playlists · 12.4 GB", font=font(36), fill=SUBTLE)

    rows = [
        (icon_download, "Downloads", "listen offline"),
        (icon_sliders,  "Equalizer", "sound your way"),
        (icon_moon,     "Sleep timer", "stop music later"),
        (icon_folder,   "Folders", "browse by files"),
        (icon_gear,     "Settings", "theme, gestures, quality"),
        (icon_info,     "About", "version 1.0"),
    ]
    y = 540
    for ic, title, sub in rows:
        rr(d, [70, y, 1010, y+150], 24, fill=SURFACE)
        ic(d, 160, y+75, 58, ACCENT)
        d.text((240, y+34), title, font=font(46, BOLD), fill=TEXT)
        d.text((240, y+94), sub, font=font(34), fill=FAINT)
        icon_chevron_right(d, 950, y+75, 44, FAINT)
        y += 175

    bottom_nav(d, 2)
    nav_bar(d)
    return img

# =====================================================================
if __name__ == "__main__":
    screens = {
        "1-now-playing": screen_now_playing,
        "2-lyrics": screen_lyrics,
        "3-library": screen_library,
        "4-queue": screen_queue,
        "5-playlists": screen_playlists,
        "6-more": screen_more,
    }
    for name, fn in screens.items():
        im = fn().convert("RGB")
        p = os.path.join(OUT, name + ".png")
        im.save(p, optimize=True)
        print(p, im.size, os.path.getsize(p)//1024, "KB")
    print("done")
