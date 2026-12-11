"""Banner + section header images for the Modrinth / CurseForge page (TryItOut).
Run: python tools/make_page_images.py   (writes publish/images/*.png)
"""
import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "publish", "images")
os.makedirs(OUT, exist_ok=True)
FONTS = r"C:\Windows\Fonts"
BG1, BG2 = (9, 14, 22), (15, 24, 36)
ACCENT = (79, 163, 255)
ACCENT_L = (150, 205, 255)
AMBER = (255, 176, 66)
TEXT = (236, 241, 246)


def font(name, size, variation=None):
    f = ImageFont.truetype(os.path.join(FONTS, name), size)
    if variation:
        try:
            f.set_variation_by_name(variation)
        except Exception:
            pass
    return f


def spaced_width(text, f, spacing):
    return sum(f.getlength(c) + spacing for c in text) - spacing


def spaced(d, xy, text, f, fill, spacing):
    x, y = xy
    for c in text:
        d.text((x, y), c, font=f, fill=fill)
        x += f.getlength(c) + spacing
    return x


def glow(img, draw_fn, radius, strength=1.0):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(layer))
    blur = layer.filter(ImageFilter.GaussianBlur(radius))
    if strength != 1.0:
        a = blur.getchannel("A").point(lambda v: min(255, int(v * strength)))
        blur.putalpha(a)
    img.alpha_composite(blur)
    img.alpha_composite(layer)


def background(w, h):
    img = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        d.line([(0, y), (w, y)], fill=tuple(int(BG1[i] + (BG2[i] - BG1[i]) * t) for i in range(3)) + (255,))
    grid = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    g = ImageDraw.Draw(grid)
    for x in range(0, w, 40):
        g.line([(x, 0), (x, h)], fill=(79, 163, 255, 14))
    for y in range(0, h, 40):
        g.line([(0, y), (w, y)], fill=(79, 163, 255, 14))
    img.alpha_composite(grid)
    return img


def border(img):
    d = ImageDraw.Draw(img)
    w, h = img.size
    d.rounded_rectangle((0, 0, w - 1, h - 1), radius=14, outline=(46, 56, 70, 255), width=2)


def ticks(d, x0, x1, y, h=10):
    for i, x in enumerate(range(x0, x1, 8)):
        d.line([(x, y), (x, y - (h if i % 5 == 0 else h // 2))], fill=(79, 163, 255, 90), width=2)


def room_art():
    """The isometric room of the icon, without its background."""
    S = 128
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx, y0, dx, dy, n = 64, 56, 10, 5, 5

    def P(i, j, z=0):
        return (cx + (i - j) * dx, y0 + (i + j) * dy - z)

    for i in range(n):
        for j in range(n):
            col = (236, 241, 244, 255) if (i + j) % 2 == 0 else (178, 186, 194, 255)
            d.polygon([P(i, j), P(i + 1, j), P(i + 1, j + 1), P(i, j + 1)], fill=col)
    H = 34
    left = [P(0, 0), P(0, n), P(0, n, H), P(0, 0, H)]
    right = [P(0, 0), P(n, 0), P(n, 0, H), P(0, 0, H)]
    d.polygon(left, fill=(48, 74, 110, 255))
    d.polygon(right, fill=(62, 96, 140, 255))
    for poly in (left, right):
        d.line(poly + [poly[0]], fill=(79, 163, 255, 255), width=1)
    d.line([P(0, 0), P(0, 0, H)], fill=(150, 205, 255, 255), width=1)
    d.line([P(0, n), P(n, n), P(n, 0)], fill=(79, 163, 255, 255), width=1)
    i, j, h = 2, 2, 12
    d.polygon([P(i, j + 1), P(i + 1, j + 1), P(i + 1, j + 1, h), P(i, j + 1, h)], fill=(138, 94, 52, 255))
    d.polygon([P(i + 1, j), P(i + 1, j + 1), P(i + 1, j + 1, h), P(i + 1, j, h)], fill=(112, 74, 40, 255))
    d.polygon([P(i, j, h), P(i + 1, j, h), P(i + 1, j + 1, h), P(i, j + 1, h)], fill=(104, 178, 60, 255))
    d.polygon([P(2, 3, 12), P(3, 3, 12), P(3, 3, 9), P(2, 3, 9)], fill=(88, 150, 52, 255))
    d.polygon([P(3, 2, 12), P(3, 3, 12), P(3, 3, 9), P(3, 2, 9)], fill=(74, 128, 44, 255))
    return img.crop(img.getbbox())


def hero():
    W, H = 1600, 640
    img = background(W, H)
    art = room_art()
    scale = 5
    art = art.resize((art.width * scale, art.height * scale), Image.NEAREST)
    ax, ay = W - art.width - 70, (H - art.height) // 2 + 10
    glow(img, lambda g: g.ellipse((ax - 40, ay + 60, ax + art.width + 40, ay + art.height + 80),
                                  fill=(79, 163, 255, 70)), 60)
    img.alpha_composite(art, (ax, ay))
    d = ImageDraw.Draw(img)
    big = font("bahnschrift.ttf", 132, "Bold")
    x = 64
    glow(img, lambda g: spaced(g, (x, 160), "TRY IT", big, TEXT + (255,), 10), 10, 0.5)
    d = ImageDraw.Draw(img)
    x2 = spaced(d, (x, 160), "TRY IT", big, TEXT + (255,), 8) + 44
    glow(img, lambda g: spaced(g, (x2, 160), "OUT", big, ACCENT + (255,), 8), 14, 0.9)
    d = ImageDraw.Draw(img)
    sub = font("bahnschrift.ttf", 27)
    spaced(d, (68, 348), "TRY ANY BLOCK. NEVER LEAVE YOUR WORLD.", sub, (150, 170, 196, 255), 4)
    d.line([(68, 402), (860, 402)], fill=ACCENT + (255,), width=3)
    kw = font("bahnschrift.ttf", 22, "SemiBold")
    spaced(d, (68, 428), "POCKET SCENE  /  TEST WORLD  /  DUMMIES  /  LIGHT", kw, AMBER + (255,), 3)
    small = font("consola.ttf", 24)
    spaced(d, (68, 560), "HOLD [W] ... ON      TEST WORLD ... READY", small, (70, 88, 110, 255), 3)
    ticks(d, 64, 860, 610, 12)
    border(img)
    img.convert("RGB").save(os.path.join(OUT, "hero.png"), optimize=True)


def glyph_cube(d, x, y, s):
    c = s // 2
    col = ACCENT_L + (255,)
    d.polygon([(x + c, y + 12), (x + s - 16, y + 36), (x + c, y + 60), (x + 16, y + 36)], outline=col, width=3)
    d.line([(x + 16, y + 36), (x + 16, y + 82), (x + c, y + 106), (x + s - 16, y + 82), (x + s - 16, y + 36)], fill=col, width=3)
    d.line([(x + c, y + 60), (x + c, y + 106)], fill=col, width=3)


def glyph_world(d, x, y, s):
    col = ACCENT_L + (255,)
    d.ellipse((x + 16, y + 16, x + s - 16, y + s - 16), outline=col, width=3)
    d.ellipse((x + s // 2 - 22, y + 16, x + s // 2 + 22, y + s - 16), outline=col, width=3)
    d.line([(x + 16, y + s // 2), (x + s - 16, y + s // 2)], fill=col, width=3)


def glyph_link(d, x, y, s):
    d.rounded_rectangle((x + 12, y + s // 2 - 22, x + s // 2 + 16, y + s // 2 + 22), radius=20,
                        outline=ACCENT_L + (255,), width=3)
    d.rounded_rectangle((x + s // 2 - 16, y + s // 2 - 22, x + s - 12, y + s // 2 + 22), radius=20,
                        outline=AMBER + (255,), width=3)


def glyph_keys(d, x, y, s):
    f = font("bahnschrift.ttf", 54, "Bold")
    d.rounded_rectangle((x + 22, y + 22, x + s - 22, y + s - 22), radius=10, outline=ACCENT_L + (255,), width=3)
    d.text((x + s // 2, y + s // 2 + 2), "W", font=f, fill=ACCENT_L + (255,), anchor="mm")


def glyph_check(d, x, y, s):
    d.line([(x + 28, y + s // 2), (x + s // 2 - 6, y + s - 36), (x + s - 26, y + 32)],
           fill=ACCENT_L + (255,), width=7, joint="curve")


def glyph_question(d, x, y, s):
    f = font("bahnschrift.ttf", 84, "Bold")
    d.text((x + s // 2, y + s // 2), "?", font=f, fill=ACCENT_L + (255,), anchor="mm")


def header(name, title, subtitle, glyph):
    W, H = 1600, 176
    img = background(W, H)
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 12, H), fill=ACCENT + (255,))
    d.rounded_rectangle((44, 28, 164, 148), radius=10, outline=ACCENT + (255,), width=3, fill=(12, 22, 34, 255))
    glyph(d, 44, 28, 120)
    tf = font("bahnschrift.ttf", 76, "Bold")
    glow(img, lambda g: spaced(g, (212, 22), title, tf, TEXT + (255,), 8), 8, 0.45)
    d = ImageDraw.Draw(img)
    spaced(d, (214, 24), title, tf, TEXT + (255,), 8)
    sf = font("bahnschrift.ttf", 26, "SemiBold")
    spaced(d, (216, 118), subtitle, sf, ACCENT + (255,), 6)
    tag = font("consola.ttf", 22)
    t = "TRYITOUT // SYS"
    spaced(d, (W - 48 - spaced_width(t, tag, 3), 26), t, tag, AMBER + (255,), 3)
    ticks(d, W - 300, W - 40, H - 20, 12)
    border(img)
    img.convert("RGB").save(os.path.join(OUT, name), optimize=True)


if __name__ == "__main__":
    hero()
    header("h_pocket.png", "POCKET SCENE", "BUILD / LIGHT / POWER / WEAPONS", glyph_cube)
    header("h_world.png", "TEST WORLD", "REAL DIMENSION / SEPARATE PROFILE / DUMMIES", glyph_world)
    header("h_keys.png", "CONTROLS", "ONE KEY TO OPEN. EVERYTHING ELSE ON SCREEN", glyph_keys)
    header("h_compat.png", "COMPATIBILITY", "REQUIRED MODS / VERSIONS", glyph_check)
    header("h_faq.png", "FAQ", "COMMON QUESTIONS", glyph_question)
    print("ok")
