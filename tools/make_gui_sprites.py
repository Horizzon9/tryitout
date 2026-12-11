"""TryItOut GUI sprites: nine-slice panels/buttons and 16x16 pixel icons.

Writes common/src/main/resources/assets/tryitout/textures/gui/sprites/** (+ .mcmeta for nine-slice)
and a preview sheet to publish/gui_preview.png.  Run: python tools/make_gui_sprites.py
"""
import json
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..")
SPRITES = os.path.join(ROOT, "common", "src", "main", "resources", "assets", "tryitout", "textures", "gui", "sprites")

# --- palette (one place; Java's UiTheme mirrors the text colours) ---
P = {
    ".": None,
    "k": (12, 13, 17), "w": (244, 244, 244), "g": (184, 188, 200), "d": (90, 94, 110), "D": (58, 61, 74),
    "y": (255, 224, 112), "a": (242, 179, 61), "o": (217, 130, 43), "b": (138, 90, 43), "B": (92, 58, 26),
    "r": (217, 88, 74), "R": (142, 43, 34), "u": (91, 155, 224), "U": (47, 94, 153), "l": (168, 208, 255),
    "e": (107, 191, 74), "E": (62, 122, 42), "s": (143, 147, 158), "S": (95, 99, 110),
    "p": (156, 92, 220), "P": (88, 44, 140), "m": (200, 200, 210),
}
OUT = (12, 13, 17)
BODY = (43, 45, 56)
BODY_HOVER = (56, 59, 74)
BODY_IN = (32, 33, 42)
HI = (74, 78, 96)
SH = (27, 28, 36)
AMBER = (242, 179, 61)
AMBER_D = (183, 121, 31)
FIELD = (22, 23, 29)


def save(img, name, nine_slice=None):
    path = os.path.join(SPRITES, name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    if nine_slice:
        w, h, border = nine_slice
        with open(path + ".mcmeta", "w", encoding="utf-8") as f:
            json.dump({"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}}, f, indent=2)


def bevel(size, body, top_left, bottom_right, outline=OUT, rounded=True, inner=None):
    """A pixel bevel box: outline, a light edge top/left, a dark edge bottom/right, body."""
    w, h = size
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, w - 1, h - 1), fill=outline)
    d.rectangle((1, 1, w - 2, h - 2), fill=body)
    d.line((1, 1, w - 2, 1), fill=top_left)
    d.line((1, 1, 1, h - 2), fill=top_left)
    d.line((1, h - 2, w - 2, h - 2), fill=bottom_right)
    d.line((w - 2, 1, w - 2, h - 2), fill=bottom_right)
    if inner:
        d.rectangle((2, 2, w - 3, h - 3), outline=inner)
    if rounded:
        for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
            img.putpixel((x, y), (0, 0, 0, 0))
    return img


def frames():
    save(bevel((16, 16), BODY, HI, SH), "panel", (16, 16, 4))
    save(bevel((16, 16), (35, 37, 47), (60, 63, 79), (24, 25, 32)), "card", (16, 16, 3))
    save(bevel((16, 16), FIELD, SH, (60, 63, 79), rounded=False), "field", (16, 16, 2))
    save(bevel((16, 16), BODY, HI, SH), "button", (16, 16, 3))
    save(bevel((16, 16), BODY_HOVER, (96, 101, 124), SH), "button_hover", (16, 16, 3))
    save(bevel((16, 16), BODY_IN, SH, HI, inner=AMBER), "button_active", (16, 16, 3))
    save(bevel((16, 16), (32, 33, 40), (44, 46, 56), (26, 27, 33)), "button_disabled", (16, 16, 3))
    save(bevel((16, 16), (128, 52, 44), (178, 84, 72), (78, 28, 24)), "button_danger", (16, 16, 3))
    save(bevel((16, 16), (150, 62, 52), (204, 104, 90), (88, 32, 28)), "button_danger_hover", (16, 16, 3))
    save(bevel((16, 16), (54, 98, 150), (96, 150, 214), (30, 58, 96)), "button_primary", (16, 16, 3))
    save(bevel((16, 16), (66, 116, 176), (124, 176, 236), (36, 70, 112)), "button_primary_hover", (16, 16, 3))
    save(bevel((16, 16), BODY, HI, SH, inner=AMBER), "slot_selected", (16, 16, 3))
    # switch: 18x10, off = grey knob left, on = amber track + knob right
    for name, on in (("switch_off", False), ("switch_on", True)):
        img = bevel((18, 10), (150, 108, 36) if on else FIELD, SH, (60, 63, 79))
        knob = bevel((8, 8), (208, 210, 218), (244, 244, 244), (120, 124, 138))
        img.alpha_composite(knob, (9, 1) if on else (1, 1))
        save(img, name)


ICONS = {
    "light": [  # torch
        "................",
        ".......y........",
        "......yay.......",
        ".....yaaay......",
        ".....yaooy......",
        "......aoa.......",
        "......kbk.......",
        "......kbk.......",
        "......kBk.......",
        "......kbk.......",
        "......kBk.......",
        "......kbk.......",
        "......kBk.......",
        "......kkk.......",
        "................",
        "................",
    ],
    "day": [
        "................",
        ".......y........",
        "...y...y...y....",
        "....y.....y.....",
        "......aaa.......",
        ".....ayyya......",
        "..yy.ayyya.yy...",
        ".....ayyya......",
        "......aaa.......",
        "....y.....y.....",
        "...y...y...y....",
        ".......y........",
        "................",
        "................",
        "................",
        "................",
    ],
    "dusk": [
        "................",
        "................",
        "................",
        "....o.....o.....",
        ".......o........",
        "......aaa.......",
        "..o..ayyya..o...",
        ".....ayyyya.....",
        "....ayyyyyya....",
        "..dddddddddddd..",
        "...DDDDDDDDDD...",
        ".....DDDDDD.....",
        "................",
        "................",
        "................",
        "................",
    ],
    "night": [
        "................",
        "...........w....",
        ".....ggg........",
        "....gwwg........",
        "...gwwg.....w...",
        "...gwg..........",
        "..gwwg..........",
        "..gwwg..........",
        "..gwwwg.........",
        "...gwwwgg..g....",
        "...ggwwwwgg.....",
        ".....ggggg......",
        "................",
        "..w.............",
        "................",
        "................",
    ],
    "room": [  # brick wall
        "................",
        ".kkkkkkkkkkkkkk.",
        ".krrRkrrrRkrrRk.",
        ".kRRRkRRRRkRRRk.",
        ".kkkkkkkkkkkkkk.",
        ".krRkrrrRkrrrRk.",
        ".kRRkRRRRkRRRRk.",
        ".kkkkkkkkkkkkkk.",
        ".krrRkrrrRkrrRk.",
        ".kRRRkRRRRkRRRk.",
        ".kkkkkkkkkkkkkk.",
        ".krRkrrrRkrrrRk.",
        ".kRRkRRRRkRRRRk.",
        ".kkkkkkkkkkkkkk.",
        "................",
        "................",
    ],
    "block": [  # grass cube
        "................",
        ".......kk.......",
        ".....kkeekk.....",
        "...kkeeeeeekk...",
        ".kkeeeeeeeeeekk.",
        ".kEEeeeeeeeeeEk.",
        ".kbEEEeeeeEEEbk.",
        ".kbbbEEEEEEbbBk.",
        ".kbbbbbbBBBBBBk.",
        ".kbbbbbbBBBBBBk.",
        ".kbbbbbbBBBBBBk.",
        ".kkbbbbbBBBBBkk.",
        "...kkbbbBBBkk...",
        ".....kkbBkk.....",
        ".......kk.......",
        "................",
    ],
    "weapon": [  # sword
        "................",
        "............kk..",
        "...........kwgk.",
        "..........kwgk..",
        ".........kwgk...",
        "........kwgk....",
        ".......kwgk.....",
        "..kk..kwgk......",
        "..kdkkwgk.......",
        "...kdkgk........",
        "....kdk.........",
        "...kbkdk........",
        "..kbk.kdk.......",
        ".kkk...kk.......",
        "................",
        "................",
    ],
    "size": [  # floor grid
        "................",
        ".kkkkkkkkkkkkkk.",
        ".kwwwwgggggwwwk.",
        ".kwwwwgggggwwwk.",
        ".kwwwwgggggwwwk.",
        ".kgggggwwwwgggk.",
        ".kgggggwwwwgggk.",
        ".kgggggwwwwgggk.",
        ".kwwwwgggggwwwk.",
        ".kwwwwgggggwwwk.",
        ".kwwwwgggggwwwk.",
        ".kgggggwwwwgggk.",
        ".kgggggwwwwgggk.",
        ".kkkkkkkkkkkkkk.",
        "................",
        "................",
    ],
    "camera": [  # recentre crosshair
        "................",
        ".......w........",
        ".......w........",
        ".....wwwww......",
        "....w..w..w.....",
        "...w...w...w....",
        "...w..aaa..w....",
        "wwwwwwayawwwwwww",
        "...w..aaa..w....",
        "...w...w...w....",
        "....w..w..w.....",
        ".....wwwww......",
        ".......w........",
        ".......w........",
        "................",
        "................",
    ],
    "reset": [  # circular arrow, clockwise
        "................",
        ".....wwwww..w...",
        "...ww.....www...",
        "..w......wwww...",
        "..w.............",
        ".w..............",
        ".w..............",
        ".w..............",
        ".w...........w..",
        "..w..........w..",
        "..w.........w...",
        "...ww.....ww....",
        ".....wwwww......",
        "................",
        "................",
        "................",
    ],
    "test_world": [  # portal frame
        "................",
        "..kkkkkkkkkkkk..",
        "..kDDDDDDDDDDk..",
        "..kDppPpppPpDk..",
        "..kDpPppPPppDk..",
        "..kDppPPppPpDk..",
        "..kDPppPpPppDk..",
        "..kDpPpppPpPDk..",
        "..kDppPpPpppDk..",
        "..kDpPppPPpPDk..",
        "..kDPpPpppPpDk..",
        "..kDppPpPppPDk..",
        "..kDDDDDDDDDDk..",
        "..kkkkkkkkkkkk..",
        "................",
        "................",
    ],
    "leave": [  # door with arrow
        "................",
        "..kkkkkkk.......",
        "..kbbbbbk.......",
        "..kbBBBbk.......",
        "..kbBBBbk...a...",
        "..kbbbbbk...aa..",
        "..kbBBBbkaaaaaa.",
        "..kbBBBbkaaaaaa.",
        "..kbbbbbk...aa..",
        "..kbbyBbk...a...",
        "..kbBBBbk.......",
        "..kbbbbbk.......",
        "..kkkkkkk.......",
        "................",
        "................",
        "................",
    ],
    "help": [
        "................",
        ".....wwwww......",
        "....ww...ww.....",
        "....ww...ww.....",
        ".........ww.....",
        "........ww......",
        ".......ww.......",
        "......ww........",
        "......ww........",
        "................",
        "......ww........",
        "......ww........",
        "................",
        "................",
        "................",
        "................",
    ],
    "power": [  # redstone dust
        "................",
        ".......r........",
        "......rRr.......",
        ".......r........",
        "...r...r...r....",
        "..rRr..r..rRr...",
        "...rrrrRrrrr....",
        "......rRr.......",
        "...rrrrRrrrr....",
        "..rRr..r..rRr...",
        "...r...r...r....",
        ".......r........",
        "......rRr.......",
        ".......r........",
        "................",
        "................",
    ],
    "warning": [
        "................",
        ".......kk.......",
        "......kaak......",
        "......kaak......",
        ".....kaakak.....",
        ".....kakkak.....",
        "....kaakkaak....",
        "....kaakkaak....",
        "...kaaakkaaak...",
        "...kaaaaaaaak...",
        "..kaaaakkaaaak..",
        "..kaaaaaaaaaak..",
        ".kkkkkkkkkkkkkk.",
        "................",
        "................",
        "................",
    ],
    "lock": [
        "................",
        ".....kkkkk......",
        "....kgggggk.....",
        "....kgk.kgk.....",
        "....kgk.kgk.....",
        "...kkkkkkkkk....",
        "...kaaaaaaak....",
        "...kaaakaaak....",
        "...kaaakaaak....",
        "...kaaaaaaak....",
        "...koooooook....",
        "...kkkkkkkkk....",
        "................",
        "................",
        "................",
        "................",
    ],
    "plus": [
        "................",
        "................",
        "................",
        "................",
        ".......aa.......",
        ".......aa.......",
        ".......aa.......",
        "....aaaaaaaa....",
        "....aaaaaaaa....",
        ".......aa.......",
        ".......aa.......",
        ".......aa.......",
        "................",
        "................",
        "................",
        "................",
    ],
    "close": [
        "................",
        "................",
        "................",
        "....ww....ww....",
        ".....ww..ww.....",
        "......wwww......",
        ".......ww.......",
        "......wwww......",
        ".....ww..ww.....",
        "....ww....ww....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "save": [  # chest
        "................",
        "................",
        "..kkkkkkkkkkkk..",
        "..kbbbbbbbbbbk..",
        "..kbBBBBBBBBbk..",
        "..kbbbbbbbbbbk..",
        "..kkkkkggkkkkk..",
        "..kbbbbggbbbbk..",
        "..kbBBBBBBBBbk..",
        "..kbbbbbbbbbbk..",
        "..kbBBBBBBBBbk..",
        "..kkkkkkkkkkkk..",
        "................",
        "................",
        "................",
        "................",
    ],
    "materials": [  # list
        "................",
        "..kkkkkkkkkkk...",
        "..kwwwwwwwwwk...",
        "..kwaawdddwwk...",
        "..kwwwwwwwwwk...",
        "..kwaawdddwwk...",
        "..kwwwwwwwwwk...",
        "..kwaawddddwk...",
        "..kwwwwwwwwwk...",
        "..kwaawdddwwk...",
        "..kwwwwwwwwwk...",
        "..kkkkkkkkkkk...",
        "................",
        "................",
        "................",
        "................",
    ],
    "invite": [  # person +
        "................",
        "....kkkk........",
        "...kggggk.......",
        "...kggggk.......",
        "...kggggk.......",
        "....kkkk........",
        "...kuuuuk...aa..",
        "..kuuuuuuk..aa..",
        "..kuuuuuuk.aaaaa",
        "..kuuuuuuk.aaaaa",
        "..kUUUUUUk..aa..",
        "..kkkkkkkk..aa..",
        "................",
        "................",
        "................",
        "................",
    ],
    "home": [
        "................",
        ".......kk.......",
        "......kaak......",
        ".....kaaaak.....",
        "....kaaaaaak....",
        "...kaaaaaaaak...",
        "..kkkkkkkkkkkk..",
        "...kggggggggk...",
        "...kgggkkgggk...",
        "...kgggkbkggk...",
        "...kgggkbkggk...",
        "...kkkkkkkkkk...",
        "................",
        "................",
        "................",
        "................",
    ],
    "settings": [  # gear
        "................",
        ".......gg.......",
        "...gg..gg..gg...",
        "...ggggggggggg..",
        "....gggddggg....",
        "...gggd..dggg...",
        ".ggggd....dgggg.",
        ".ggggd....dgggg.",
        "...gggd..dggg...",
        "....gggddggg....",
        "...ggggggggggg..",
        "...gg..gg..gg...",
        ".......gg.......",
        "................",
        "................",
        "................",
    ],
    "reach": [  # small sword for the reach indicator
        "................",
        "...........kk...",
        "..........kwk...",
        ".........kwk....",
        "........kwk.....",
        "...kk..kwk......",
        "...kdkkwk.......",
        "....kdkk........",
        "....kbkdk.......",
        "...kbk.kk.......",
        "...kk...........",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "bow": [
        "................",
        "..........kkk...",
        ".........kbbk...",
        "........kb..w...",
        ".......kb..w....",
        "......kb..w.....",
        ".....kb..w......",
        "....kb..w.......",
        "....kb.w........",
        "....kbw.........",
        "....kbk.........",
        "....kkk.........",
        "................",
        "................",
        "................",
        "................",
    ],
    "arrow_down": [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "....wwwwwww.....",
        ".....wwwww......",
        "......www.......",
        ".......w........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "arrow_left": [
        "................", "................", "................", "........w.......",
        ".......ww.......", "......www.......", ".....wwww.......", "......www.......",
        ".......ww.......", "........w.......", "................", "................",
        "................", "................", "................", "................",
    ],
    "arrow_right": [
        "................", "................", "................", ".......w........",
        ".......ww.......", ".......www......", ".......wwww.....", ".......www......",
        ".......ww.......", ".......w........", "................", "................",
        "................", "................", "................", "................",
    ],
    "edit": [  # pencil
        "................",
        "...........kk...",
        "..........kaak..",
        ".........kaaok..",
        "........kaaok...",
        ".......kaaok....",
        "......kaaok.....",
        ".....kaaok......",
        "....kgaok.......",
        "....kggk........",
        "...kkkk.........",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "check": [
        "................",
        "................",
        "................",
        "............ee..",
        "...........ee...",
        "..........ee....",
        "...ee....ee.....",
        "....ee..ee......",
        ".....eeee.......",
        "......ee........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "info": [
        "................",
        ".....kkkkk......",
        "....kuuuuuk.....",
        "...kuuuwwuuk....",
        "...kuuuuuuuk....",
        "...kuuuwwuuk....",
        "...kuuuwwuuk....",
        "...kuuuwwuuk....",
        "...kuuuwwuuk....",
        "....kuuuuuk.....",
        ".....kkkkk......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "arrow_up": [
        "................",
        "................",
        "................",
        "................",
        "................",
        ".......w........",
        "......www.......",
        ".....wwwww......",
        "....wwwwwww.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "packet": [  # blocked packet: envelope with a red slash
        "................",
        "................",
        "...kkkkkkkkkk...",
        "...kwwwwwwwwkr..",
        "...kgwwwwwwgrk..",
        "...kwgwwwwgrwk..",
        "...kwwgwwgrwwk..",
        "...kwwwggrwwwk..",
        "...kwwwwrwwwwk..",
        "...kkkkrkkkkkk..",
        "......r.........",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
}


def icon(rows):
    assert len(rows) == 16, len(rows)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == 16, (row, len(row))
        for x, ch in enumerate(row):
            col = P[ch]
            if col:
                img.putpixel((x, y), col + (255,))
    return img


def icons():
    out = {}
    for name, rows in ICONS.items():
        img = icon(rows)
        save(img, "icon/" + name)
        out[name] = img
    return out


def preview(icon_imgs):
    """A mock-up sheet (4x) so the style can be judged before the Java side is changed."""
    def load(name):
        return Image.open(os.path.join(SPRITES, name + ".png")).convert("RGBA")

    def nine(name, w, h, border):
        src = load(name)
        sw, sh = src.size
        out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        b = border
        parts = [(0, 0, b, b), (b, 0, sw - b, b), (sw - b, 0, sw, b),
                 (0, b, b, sh - b), (b, b, sw - b, sh - b), (sw - b, b, sw, sh - b),
                 (0, sh - b, b, sh), (b, sh - b, sw - b, sh), (sw - b, sh - b, sw, sh)]
        dst = [(0, 0, b, b), (b, 0, w - b, b), (w - b, 0, w, b),
               (0, b, b, h - b), (b, b, w - b, h - b), (w - b, b, w, h - b),
               (0, h - b, b, h), (b, h - b, w - b, h), (w - b, h - b, w, h)]
        for s, d in zip(parts, dst):
            piece = src.crop(s).resize((max(1, d[2] - d[0]), max(1, d[3] - d[1])), Image.NEAREST)
            out.alpha_composite(piece, (d[0], d[1]))
        return out

    W, H = 320, 180
    sheet = Image.new("RGBA", (W, H), (70, 110, 70, 255))
    d = ImageDraw.Draw(sheet)
    # fake world background
    for y in range(0, H, 8):
        for x in range(0, W, 8):
            if (x // 8 + y // 8) % 2 == 0:
                d.rectangle((x, y, x + 7, y + 7), fill=(64, 100, 64, 255))
    sheet.alpha_composite(nine("panel", W - 16, H - 16, 4), (8, 8))
    # header
    d.rectangle((14, 14, W - 15, 33), fill=(35, 37, 47, 255))
    sheet.alpha_composite(icon_imgs["block"], (16, 16))
    d.text((36, 20), "Jungle Log", fill=(244, 244, 244, 255))
    x = W - 16 - 20 * 8
    for i, name in enumerate(("test_world", "room", "weapon", "light", "day", "size", "camera", "help")):
        frame = "button_active" if name == "light" else ("button_primary" if name == "test_world" else "button")
        sheet.alpha_composite(nine(frame, 18, 18, 3), (x + i * 20, 15))
        sheet.alpha_composite(icon_imgs[name], (x + i * 20 + 1, 16))
    # scene area
    d.rectangle((14, 36, W - 15, H - 37), fill=(18, 20, 26, 255))
    for yy in range(70, 130, 10):
        for xx in range(110, 210, 10):
            if (xx // 10 + yy // 10) % 2 == 0:
                d.rectangle((xx, yy, xx + 9, yy + 9), fill=(230, 233, 236, 255))
            else:
                d.rectangle((xx, yy, xx + 9, yy + 9), fill=(178, 186, 194, 255))
    # palette
    for i in range(5):
        frame = "slot_selected" if i == 0 else "button"
        sheet.alpha_composite(nine(frame, 18, 18, 3), (16 + i * 20, H - 34))
        if i < 4:
            sheet.alpha_composite(icon_imgs[["block", "light", "power", "save"][i]], (17 + i * 20, H - 33))
    sheet.alpha_composite(icon_imgs["plus"], (17 + 4 * 20, H - 33))
    # a settings row with a switch
    sheet.alpha_composite(nine("card", 120, 20, 3), (W - 136, H - 36))
    d.text((W - 130, H - 30), "Ceiling", fill=(244, 244, 244, 255))
    sheet.alpha_composite(load("switch_on"), (W - 40, H - 31))
    big = sheet.resize((W * 4, H * 4), Image.NEAREST)
    # icon strip under it
    cols = 16
    rows = (len(icon_imgs) + cols - 1) // cols
    strip = Image.new("RGBA", (W * 4, rows * 76 + 12), (24, 25, 31, 255))
    for i, (name, img) in enumerate(icon_imgs.items()):
        strip.alpha_composite(img.resize((64, 64), Image.NEAREST), (16 + (i % cols) * 78, 8 + (i // cols) * 76))
    final = Image.new("RGBA", (W * 4, big.height + strip.height), (0, 0, 0, 255))
    final.alpha_composite(big, (0, 0))
    final.alpha_composite(strip, (0, big.height))
    out = os.path.join(ROOT, "publish", "gui_preview.png")
    final.convert("RGB").save(out)
    print("preview:", out)


if __name__ == "__main__":
    frames()
    imgs = icons()
    preview(imgs)
    print("sprites:", SPRITES)
