"""Génère les ressources de MinePhone : textures PNG (écrites à la main, sans PIL), modèles, recettes, langue.
Relancer : python tools/gen_assets.py (depuis le dossier minephone/)."""
import json, os, struct, zlib, math, random

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "minephone")
DATA = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "data", "minephone")

COLORS = {
    "bordeaux": ("Bordeaux", (110, 42, 51), "red_dye"),
    "noir": ("Titane noir", (43, 44, 48), "black_dye"),
    "argent": ("Titane naturel", (185, 180, 170), "light_gray_dye"),
    "bleu": ("Bleu océan", (47, 74, 102), "blue_dye"),
    "rose": ("Rose", (231, 184, 190), "pink_dye"),
}


def png(path, w, h, px):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = b"".join(b"\x00" + bytes(c for p in px[y * w:(y + 1) * w] for c in p) for y in range(h))

    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def clamp(v):
    return max(0, min(255, int(v)))


def shade(c, f):
    return tuple(clamp(x * f) for x in c)


def tex(name, w, h, fn):
    px = [fn(x, y) for y in range(h) for x in range(w)]
    png(os.path.join(ROOT, "textures", "item", name + ".png"), w, h, px)


# Pomme pixel (logo au dos), 7x8
APPLE = ["...#...",
         "..#....",
         ".##.##.",
         "#######",
         "######.",
         "######.",
         "#######",
         ".##.##."]


def back_tex(cid, col):
    rnd = random.Random(cid)
    noise = [rnd.uniform(0.97, 1.03) for _ in range(32 * 64)]

    def f(x, y):
        c = shade(col, 1.08 - y / 64 * 0.16)
        c = shade(c, noise[y * 32 + x])
        # Plateau photo en haut à gauche (vu de dos)
        if 2 <= x <= 17 and 2 <= y <= 17:
            edge = x in (2, 17) or y in (2, 17)
            c = shade(col, 1.18 if not edge else 0.8)
            # Objectifs (cercles sombres)
            for (cx, cy, r) in ((6.5, 6.5, 3.6), (6.5, 13.5, 3.6), (13.5, 10, 3.6)):
                d = math.hypot(x - cx, y - cy)
                if d <= r:
                    c = (20, 20, 24) if d < r - 1.2 else shade(col, 0.55)
                    if d < 1.2:
                        c = (60, 70, 95)
            if math.hypot(x - 14, y - 4) < 1.6:
                c = (245, 240, 220)  # flash
        # Logo pomme au centre
        lx, ly = x - 12, y - 28
        if 0 <= lx < 7 and 0 <= ly < 8 and APPLE[ly][lx] == "#":
            c = shade(col, 1.25 if sum(col) < 300 else 0.86)
        return c + (255,)

    tex("iphone_" + cid + "_back", 32, 64, f)


def side_tex(cid, col):
    def f(x, y):
        k = 1.25 - abs(x - 7.5) / 7.5 * 0.4
        return shade(col, k) + (255,)

    tex("iphone_" + cid + "_side", 16, 16, f)


def screen_tex():
    def f(x, y):
        cx, cy = min(x, 31 - x), min(y, 63 - y)
        if cx < 4 and cy < 4 and math.hypot(3.5 - cx, 3.5 - cy) > 3.2:
            return (8, 8, 8, 255)
        if x == 0 or x == 31 or y == 0 or y == 63:
            return (8, 8, 8, 255)
        c = (58 - y // 3, 14, 22)
        # courbes lumineuses
        for k, yy in enumerate((10, 24, 38, 52)):
            sx = 12 if k % 2 == 0 else 7
            if y == yy and x >= sx + 3:
                c = (240, 176, 188)
            elif y in (yy - 1, yy + 1) and x >= sx + 3:
                c = (150, 70, 85)
            if sx <= x <= sx + 1 and yy + 2 <= y <= yy + 9:
                c = (220, 140, 155)
            if (x, y) in ((sx + 2, yy + 1), (sx + 1, yy + 2)):
                c = (230, 160, 170)
        # Dynamic Island
        if 12 <= x <= 19 and 2 <= y <= 3:
            c = (0, 0, 0)
        # heure
        if 11 <= x <= 20 and 7 <= y <= 8:
            c = (235, 235, 240)
        # dock
        if 3 <= x <= 28 and 56 <= y <= 60:
            c = shade(c, 1.6)
            if (x - 5) % 6 in (0, 1, 2, 3) and 57 <= y <= 59 and x <= 27:
                c = [(52, 199, 89), (30, 144, 255), (52, 199, 89), (150, 150, 155)][min(3, (x - 5) // 6)]
        return c + (255,)

    tex("iphone_screen", 32, 64, f)


def lens_tex():
    def f(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 7.6:
            return (90, 90, 95, 255)
        if d > 6:
            return (150, 150, 158, 255)
        if d > 4:
            return (18, 18, 22, 255)
        if d > 2:
            return (35, 45, 75, 255)
        return (120, 140, 200, 255)

    tex("iphone_lens", 16, 16, f)


def sim_tex():
    def f(x, y):
        if not (2 <= x <= 13 and 3 <= y <= 12):
            return (0, 0, 0, 0)
        if x + y < 6:
            return (0, 0, 0, 0)  # coin coupé
        if x in (2, 13) or y in (3, 12) or x + y == 6:
            return (150, 150, 160, 255)
        if 4 <= x <= 9 and 5 <= y <= 10:
            if x in (6, 7) or y in (7, 8):
                return (170, 130, 40, 255)
            return (230, 190, 70, 255)
        return (245, 245, 250, 255)

    tex("sim_card", 16, 16, f)


def cube(fr, to, faces):
    return {"from": fr, "to": to, "faces": faces}


def phone_model(cid):
    side = {"texture": "#side", "uv": [0, 0, 16, 16]}
    # Corps arrondi : tranches horizontales dont la largeur suit un arrondi de coin.
    X0, X1, Y0, Y1, Z0, Z1, R = 4.8, 11.2, 1.5, 14.5, 7.6, 8.4, 1.3
    W, H = X1 - X0, Y1 - Y0
    steps = 4
    bands = []
    for i in range(steps):
        a0, a1 = R * i / steps, R * (i + 1) / steps
        mid = (a0 + a1) / 2
        inset = R - math.sqrt(max(0.0, R * R - (R - mid) ** 2))
        bands.append((Y1 - a1, Y1 - a0, inset))
        bands.append((Y0 + a0, Y0 + a1, inset))
    bands.append((Y0 + R, Y1 - R, 0.0))
    body = []
    for (ya, yb, ins) in bands:
        xa, xb = round(X0 + ins, 3), round(X1 - ins, 3)
        ya, yb = round(ya, 3), round(yb, 3)
        v0, v1 = (Y1 - yb) / H * 16, (Y1 - ya) / H * 16
        body.append(cube([xa, ya, Z0], [xb, yb, Z1], {
            "south": {"texture": "#screen", "uv": [round((xa - X0) / W * 16, 3), round(v0, 3), round((xb - X0) / W * 16, 3), round(v1, 3)]},
            "north": {"texture": "#back", "uv": [round((X1 - xb) / W * 16, 3), round(v0, 3), round((X1 - xa) / W * 16, 3), round(v1, 3)]},
            "east": side, "west": side, "up": side, "down": side}))
    # Plateau photo (dos, en haut à gauche vu de dos = côté x élevé)
    plate = cube([7.6, 10.6, 7.3], [10.9, 14.1, 7.6], {
        "north": {"texture": "#back", "uv": [0.5, 0.25, 8.5, 4.25]},
        "east": side, "west": side, "up": side, "down": side})
    lenses = []
    for (x0, y0) in ((9.3, 12.5), (9.3, 10.9), (7.9, 11.7)):
        lenses.append(cube([x0, y0, 7.0], [x0 + 1.4, y0 + 1.4, 7.3], {
            "north": {"texture": "#lens", "uv": [0, 0, 16, 16]},
            "east": {"texture": "#lens", "uv": [0, 0, 2, 16]}, "west": {"texture": "#lens", "uv": [0, 0, 2, 16]},
            "up": {"texture": "#lens", "uv": [0, 0, 16, 2]}, "down": {"texture": "#lens", "uv": [0, 0, 16, 2]}}))
    return {
        "gui_light": "front",
        "textures": {"particle": "minephone:item/iphone_%s_side" % cid, "back": "minephone:item/iphone_%s_back" % cid,
                     "side": "minephone:item/iphone_%s_side" % cid, "screen": "minephone:item/iphone_screen",
                     "lens": "minephone:item/iphone_lens"},
        "elements": body + [plate] + lenses,
        "display": {
            "gui": {"rotation": [0, 200, 0], "translation": [0, 0, 0], "scale": [1.05, 1.05, 1.05]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "thirdperson_righthand": {"rotation": [90, 0, 0], "translation": [0, 2, 1.5], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_lefthand": {"rotation": [90, 0, 0], "translation": [0, 2, 1.5], "scale": [0.5, 0.5, 0.5]},
            "firstperson_righthand": {"rotation": [-15, -15, 0], "translation": [0, 2.5, -1.5], "scale": [0.4, 0.4, 0.4]},
            "firstperson_lefthand": {"rotation": [-15, 15, 0], "translation": [0, 2.5, -1.5], "scale": [0.4, 0.4, 0.4]},
            "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
        },
    }


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


def main():
    screen_tex()
    lens_tex()
    sim_tex()
    lang = {"itemGroup.minephone.main": "MinePhone", "key.categories.minephone": "MinePhone",
            "key.minephone.open": "Ouvrir le téléphone", "item.minephone.sim_card": "Carte SIM"}
    for cid, (name, col, dye) in COLORS.items():
        back_tex(cid, col)
        side_tex(cid, col)
        write(os.path.join(ROOT, "models", "item", "iphone_" + cid + ".json"), phone_model(cid))
        lang["item.minephone.iphone_" + cid] = "iPhone 16 Pro " + name
        write(os.path.join(DATA, "recipes", "iphone_" + cid + ".json"), {
            "type": "minecraft:crafting_shaped",
            "pattern": ["IGI", "IDI", "IRI"],
            "key": {"I": {"item": "minecraft:iron_ingot"}, "G": {"item": "minecraft:glass_pane"},
                    "D": {"item": "minecraft:" + dye}, "R": {"item": "minecraft:redstone"}},
            "result": {"item": "minephone:iphone_" + cid}})
    write(os.path.join(ROOT, "models", "item", "sim_card.json"),
          {"parent": "minecraft:item/generated", "textures": {"layer0": "minephone:item/sim_card"}})
    write(os.path.join(DATA, "recipes", "sim_card.json"), {
        "type": "minecraft:crafting_shapeless",
        "ingredients": [{"item": "minecraft:paper"}, {"item": "minecraft:gold_nugget"}, {"item": "minecraft:redstone"}],
        "result": {"item": "minephone:sim_card"}})
    write(os.path.join(ROOT, "lang", "fr_fr.json"), lang)
    en = dict(lang)
    en["key.minephone.open"] = "Open phone"
    en["item.minephone.sim_card"] = "SIM card"
    write(os.path.join(ROOT, "lang", "en_us.json"), en)


main()
