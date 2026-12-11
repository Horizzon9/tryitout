"""Draws the training dummy texture (64x64, Minecraft box UV layout). Run again to regenerate."""
import os
import random
from PIL import Image

OUT = r"common\src\main\resources\assets\pocketsandbox\textures\entity\training_dummy.png"
img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = img.load()
rnd = random.Random(7)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(c, k):
    return (clamp(c[0] * k), clamp(c[1] * k), clamp(c[2] * k), 255)


def faces(u, v, w, h, d):
    """Regions of a box: name -> (x, y, width, height)."""
    return {
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + d + w + d, v + d, w, h),
    }


def paint(region, fn):
    x0, y0, w, h = region
    for y in range(h):
        for x in range(w):
            px[x0 + x, y0 + y] = fn(x, y, w, h)


def noisy(base, amount=0.08):
    return lambda x, y, w, h: shade(base, 1 + rnd.uniform(-amount, amount))


def wood(base, vertical=True):
    def fn(x, y, w, h):
        t = x if vertical else y
        k = 0.9 if t % 3 == 0 else 1.0
        k *= 1 + rnd.uniform(-0.05, 0.05)
        return shade(base, k)
    return fn


def burlap(base):
    def fn(x, y, w, h):
        k = 1.0 + (0.06 if (x + y) % 2 == 0 else -0.04) + rnd.uniform(-0.04, 0.04)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            k *= 0.82  # seam
        return shade(base, k)
    return fn


def box(u, v, w, h, d, side_fn, top_fn=None, front_fn=None):
    for name, region in faces(u, v, w, h, d).items():
        if name in ("up", "down") and top_fn:
            paint(region, top_fn)
        elif name == "north" and front_fn:
            paint(region, front_fn)
        else:
            paint(region, side_fn)


STONE = (118, 118, 124)
WOOD = (122, 86, 52)
LIGHT_WOOD = (168, 126, 78)
SACK = (198, 170, 118)

# base: 14 x 2 x 14 at (0, 0)
def stone_top(x, y, w, h):
    cx, cy = (w - 1) / 2, (h - 1) / 2
    r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
    k = 1.08 if r < 2.5 else (0.86 if abs(r - 5.5) < 0.6 else 1.0)
    return shade(STONE, k * (1 + rnd.uniform(-0.06, 0.06)))
box(0, 0, 14, 2, 14, noisy(shade(STONE, 0.85)[:3]), top_fn=stone_top)

# post: 2 x 20 x 2 at (56, 0) -> footprint 8 x 22
box(56, 0, 2, 20, 2, wood(WOOD), top_fn=noisy(shade(WOOD, 1.15)[:3]))

# body (padded sack): 10 x 10 x 6 at (0, 16) -> footprint 32 x 16
def strap(x, y, w, h):
    base = burlap(SACK)(x, y, w, h)
    if y in (2, h - 3):
        return shade(WOOD, 0.9)  # rope bands
    return base
box(0, 16, 10, 10, 6, strap, top_fn=burlap(SACK))

# beam (arms): 24 x 3 x 3 at (0, 32) -> footprint 54 x 6
def beam(x, y, w, h):
    k = 0.85 if x in (0, w - 1) else 1.0
    return shade(wood(LIGHT_WOOD, vertical=False)(x, y, w, h)[:3], k)
box(0, 32, 24, 3, 3, beam, top_fn=noisy(LIGHT_WOOD))

# head (sack with a painted target): 7 x 7 x 7 at (0, 38) -> footprint 28 x 14
def target(x, y, w, h):
    cx, cy = (w - 1) / 2, (h - 1) / 2
    r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
    if r < 1.0:
        return (200, 40, 36, 255)
    if r < 2.0:
        return (236, 230, 214, 255)
    if r < 3.1:
        return (190, 44, 40, 255)
    return burlap(SACK)(x, y, w, h)
box(0, 38, 7, 7, 7, burlap(SACK), top_fn=burlap(shade(SACK, 0.95)[:3]), front_fn=target)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print("saved", OUT)
