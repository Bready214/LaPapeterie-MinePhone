"""Modèles, textures, blockstates, recettes et noms des éléments d'ordinateur (sans PIL).
Relancer : python tools/gen_pc.py (depuis minephone/)."""
import json, math, os, struct, zlib

R = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")
A = os.path.join(R, "assets", "minephone")
D = os.path.join(R, "data", "minephone")


def png(path, w, h, fn):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    px = [fn(x, y) for y in range(h) for x in range(w)]
    raw = b"".join(b"\x00" + bytes(max(0, min(255, int(c))) for p in px[y * w:(y + 1) * w] for c in p) for y in range(h))

    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def tex(name, w, h, fn):
    png(os.path.join(A, "textures", "block", name + ".png"), w, h, fn)


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


# ---------------- Textures ----------------
def win_screen(x, y, w=32, h=32):
    """Fond d'écran façon Windows 11 (fleur bleue) + barre des tâches."""
    if x == 0 or y == 0 or x == w - 1 or y == h - 1:
        return (12, 12, 14, 255)
    cx, cy = w / 2, h / 2 - 1
    d = math.hypot(x - cx, (y - cy) * 1.2)
    a = math.atan2(y - cy, x - cx)
    petal = 0.5 + 0.5 * math.cos(a * 4)
    base = (40, 90, 170)
    if d < 3 + petal * 9:
        k = 1 - d / 13
        c = (90 + 120 * k, 160 + 80 * k, 255)
    else:
        c = tuple(v * (0.55 + 0.3 * (y / h)) for v in base)
    if y >= h - 4:
        c = (30, 32, 40)
        if y == h - 3 and x in (13, 15, 17, 19):
            c = (120, 180, 255)
    return c + (255,)


def gray(c, noise=0.04, seed=1):
    def f(x, y):
        k = 1 + (((x * 73 + y * 151 + seed * 17) % 13) / 13 - 0.5) * noise * 2
        return tuple(v * k for v in c) + (255,)
    return f


def keys(x, y):
    # clavier vu de dessus : touches claires sur fond sombre
    if x % 2 == 1 and y % 3 != 2 and 1 <= x <= 14 and 1 <= y <= 13:
        return (200, 202, 208, 255)
    return (40, 42, 48, 255)


def tower_front(x, y):
    c = (28, 29, 33)
    if 6 <= x <= 9 and 2 <= y <= 3:
        c = (80, 200, 255)  # bouton d'allumage
    if 4 <= y <= 13 and x in (3, 12):
        c = (120, 60, 230) if y % 4 < 2 else (60, 160, 240)  # bandes RGB
    if 6 <= y <= 12 and 5 <= x <= 10 and (x + y) % 2 == 0:
        c = (45, 46, 52)  # grille
    return c + (255,)


def tower_side(x, y):
    # vitre teintée montrant la carte mère et un ventilateur
    if x in (0, 15) or y in (0, 15):
        return (28, 29, 33, 255)
    c = (30, 34, 45)
    if 2 <= x <= 7 and 2 <= y <= 9:
        c = (40, 70, 50)
    d = math.hypot(x - 11, y - 10)
    if d < 3.5:
        c = (150, 80, 230) if d > 2.5 else (50, 50, 60)
    if 3 <= x <= 6 and 11 <= y <= 13:
        c = (200, 60, 60)
    return c + (255,)


def lid(x, y):
    c = (170, 172, 178)
    if 6 <= x <= 9 and 6 <= y <= 9:
        c = (205, 207, 212)
    return c + (255,)


def mouse_top(x, y):
    c = (35, 36, 40)
    if x == 7 and y < 6:
        c = (20, 20, 22)
    if 7 <= x <= 8 and 2 <= y <= 3:
        c = (90, 160, 255)
    return c + (255,)


# ---------------- Modèles ----------------
def cube(fr, to, faces, rot=None):
    e = {"from": fr, "to": to, "faces": faces}
    if rot:
        e["rotation"] = rot
    return e


def all_faces(tex, uv=None):
    return {d: {"texture": tex, "uv": uv or [0, 0, 16, 16]} for d in ("north", "south", "east", "west", "up", "down")}


def faces(default, **over):
    f = all_faces(default)
    for k, v in over.items():
        f[k] = {"texture": v, "uv": [0, 0, 16, 16]}
    return f


MODELS = {
    "laptop": [
        cube([2, 0, 4], [14, 1, 13], faces("#body", up="#keys")),
        cube([2, 1, 12.2], [14, 10, 13], faces("#body", north="#screen", south="#lid")),
    ],
    "laptop_closed": [
        cube([2, 0, 4], [14, 1, 13], faces("#body", up="#keys")),
        cube([2, 1, 4], [14, 1.6, 13], faces("#body", up="#lid", down="#screen")),
    ],
}
TEX = {"body": "pc_aluminium", "keys": "pc_keys", "screen": "pc_screen", "lid": "pc_lid"}


def box_front(x, y):
    c = (238, 238, 242)
    if y in (7, 8) and x in (3, 5, 7, 9):
        c = [(60, 220, 90), (60, 220, 90), (80, 160, 255), (255, 170, 40)][(x - 3) // 2]
    if y == 12 and 2 <= x <= 13:
        c = (210, 210, 216)
    return c + (255,)


def write_box():
    tex("box_white", 16, 16, gray((236, 236, 240), 0.02, 5))
    tex("box_front", 16, 16, box_front)
    tx = {"body": "minephone:block/box_white", "front": "minephone:block/box_front", "particle": "minephone:block/box_white"}
    els = [cube([3, 0, 5], [13, 3.5, 11], faces("#body", north="#front")),
           cube([4, 3.5, 9.5], [5, 9, 10.5], faces("#body")),
           cube([11, 3.5, 9.5], [12, 9, 10.5], faces("#body"))]
    write(os.path.join(A, "models", "block", "box_internet.json"), {"parent": "minecraft:block/block", "textures": tx, "elements": els})
    write(os.path.join(A, "models", "item", "box_internet.json"), {"parent": "minephone:block/box_internet"})
    write(os.path.join(A, "blockstates", "box_internet.json"), {"variants": {
        "facing=north": {"model": "minephone:block/box_internet"},
        "facing=east": {"model": "minephone:block/box_internet", "y": 90},
        "facing=south": {"model": "minephone:block/box_internet", "y": 180},
        "facing=west": {"model": "minephone:block/box_internet", "y": 270}}})
    write(os.path.join(D, "recipes", "box_internet.json"), {
        "type": "minecraft:crafting_shaped", "pattern": [" R ", "QEQ", "III"],
        "key": {"R": {"item": "minecraft:lightning_rod"}, "Q": {"item": "minecraft:quartz"},
                "E": {"item": "minecraft:ender_pearl"}, "I": {"item": "minecraft:iron_ingot"}},
        "result": {"item": "minephone:box_internet"}})
    write(os.path.join(D, "loot_tables", "blocks", "box_internet.json"), {
        "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minephone:box_internet"}],
                                              "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def printer_top(x, y):
    c = (226, 226, 230)
    if 3 <= x <= 12 and 2 <= y <= 5:
        c = (40, 40, 46)
    if y == 12 and x in (11, 13):
        c = (60, 220, 90) if x == 11 else (80, 160, 255)
    return c + (255,)


def write_printer():
    tex("printer_body", 16, 16, gray((214, 214, 220), 0.03, 7))
    tex("printer_top", 16, 16, printer_top)
    tex("printer_paper", 16, 16, gray((250, 250, 248), 0.01, 8))
    tx = {"body": "minephone:block/printer_body", "top": "minephone:block/printer_top",
          "paper": "minephone:block/printer_paper", "particle": "minephone:block/printer_body"}
    els = [cube([2, 0, 3], [14, 6, 13], faces("#body", up="#top")),
           cube([4, 6, 11], [12, 9.5, 12], faces("#paper")),
           cube([3.5, 1.5, 1.5], [12.5, 2.5, 3], faces("#paper"))]
    write(os.path.join(A, "models", "block", "imprimante.json"), {"parent": "minecraft:block/block", "textures": tx, "elements": els})
    write(os.path.join(A, "models", "item", "imprimante.json"), {"parent": "minephone:block/imprimante"})
    write(os.path.join(A, "blockstates", "imprimante.json"), {"variants": {
        "facing=north": {"model": "minephone:block/imprimante"},
        "facing=east": {"model": "minephone:block/imprimante", "y": 90},
        "facing=south": {"model": "minephone:block/imprimante", "y": 180},
        "facing=west": {"model": "minephone:block/imprimante", "y": 270}}})
    write(os.path.join(D, "recipes", "imprimante.json"), {
        "type": "minecraft:crafting_shaped", "pattern": ["III", "PRP", "III"],
        "key": {"I": {"item": "minecraft:iron_ingot"}, "P": {"item": "minecraft:paper"}, "R": {"item": "minecraft:redstone"}},
        "result": {"item": "minephone:imprimante"}})
    write(os.path.join(D, "loot_tables", "blocks", "imprimante.json"), {
        "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minephone:imprimante"}],
                                              "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def main():
    write_box()
    write_printer()
    tex("pc_screen", 32, 32, win_screen)
    tex("pc_aluminium", 16, 16, gray((175, 177, 183), 0.03, 2))
    tex("pc_keys", 16, 16, keys)
    tex("pc_lid", 16, 16, lid)
    lang_path = os.path.join(A, "lang", "fr_fr.json")
    lang = json.load(open(lang_path, encoding="utf-8")) if os.path.exists(lang_path) else {}
    en_path = os.path.join(A, "lang", "en_us.json")
    en = json.load(open(en_path, encoding="utf-8")) if os.path.exists(en_path) else {}
    for k, els in MODELS.items():
        tx = {n: "minephone:block/" + v for n, v in TEX.items()}
        tx["particle"] = tx["body"]
        write(os.path.join(A, "models", "block", "pc_" + k + ".json"),
              {"parent": "minecraft:block/block", "textures": tx, "elements": els})
    write(os.path.join(A, "models", "item", "pc_laptop.json"), {"parent": "minephone:block/pc_laptop"})
    variants = {}
    for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for o in ("true", "false"):
            v = {"model": "minephone:block/pc_laptop" + ("" if o == "true" else "_closed")}
            if y:
                v["y"] = y
            variants["facing=%s,open=%s" % (f, o)] = v
    write(os.path.join(A, "blockstates", "pc_laptop.json"), {"variants": variants})
    write(os.path.join(D, "recipes", "pc_laptop.json"), {
        "type": "minecraft:crafting_shaped", "pattern": ["GGG", "IRI", "III"],
        "key": {"G": {"item": "minecraft:glass_pane"}, "I": {"item": "minecraft:iron_ingot"}, "R": {"item": "minecraft:redstone_block"}},
        "result": {"item": "minephone:pc_laptop"}})
    write(os.path.join(D, "loot_tables", "blocks", "pc_laptop.json"), {
        "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minephone:pc_laptop"}],
                                              "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    for k in ("monitor", "tower", "keyboard", "mouse"):
        lang.pop("block.minephone.pc_" + k, None)
        en.pop("block.minephone.pc_" + k, None)
    lang["block.minephone.pc_laptop"] = "Ordinateur portable"
    lang["block.minephone.box_internet"] = "Box internet"
    lang["block.minephone.imprimante"] = "Imprimante Wi-Fi"
    en["block.minephone.imprimante"] = "Wi-Fi printer"
    lang["item.minephone.feuille_imprimee"] = "Document imprimé"
    en["item.minephone.feuille_imprimee"] = "Printed page"
    lang["item.minephone.photo_imprimee"] = "Photo imprimée"
    en["item.minephone.photo_imprimee"] = "Printed photo"
    en["block.minephone.box_internet"] = "Internet box"
    en["block.minephone.pc_laptop"] = "Laptop"
    write(lang_path, lang)
    write(en_path, en)


main()
