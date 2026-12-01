"""Images pixel art des comptes « stars » et des pubs de MineGram (sans PIL).
Relancer : python tools/gen_gram.py (depuis minephone/). Sortie : assets/minephone/textures/gram/."""
import math, os, random, struct, zlib

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "minephone", "textures", "gram")
W, H = 80, 100


def png(name, w, h, px):
    os.makedirs(OUT, exist_ok=True)
    raw = b"".join(b"\x00" + bytes(c for p in px[y * w:(y + 1) * w] for c in p) for y in range(h))

    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    with open(os.path.join(OUT, name + ".png"), "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


class Img:
    def __init__(self, w=W, h=H, bg=(0, 0, 0)):
        self.w, self.h = w, h
        self.px = [bg + (255,)] * (w * h)

    def set(self, x, y, c):
        x, y = int(x), int(y)
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = tuple(max(0, min(255, int(v))) for v in c[:3]) + (255,)

    def get(self, x, y):
        return self.px[int(y) * self.w + int(x)][:3]

    def rect(self, x0, y0, x1, y1, c):
        for y in range(int(y0), int(y1)):
            for x in range(int(x0), int(x1)):
                self.set(x, y, c)

    def grad(self, y0, y1, c0, c1, x0=0, x1=None):
        x1 = self.w if x1 is None else x1
        for y in range(int(y0), int(y1)):
            t = (y - y0) / max(1, (y1 - y0 - 1))
            c = tuple(a + (b - a) * t for a, b in zip(c0, c1))
            for x in range(int(x0), int(x1)):
                self.set(x, y, c)

    def circle(self, cx, cy, r, c):
        for y in range(int(cy - r), int(cy + r) + 1):
            for x in range(int(cx - r), int(cx + r) + 1):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
                    self.set(x, y, c)

    def noise(self, x0, y0, x1, y1, c, amt, seed):
        rnd = random.Random(seed)
        for y in range(int(y0), int(y1)):
            for x in range(int(x0), int(x1)):
                f = 1 + rnd.uniform(-amt, amt)
                self.set(x, y, tuple(v * f for v in c))

    def blocks(self, x0, y0, x1, y1, c, seed, size=4, amt=0.12):
        rnd = random.Random(seed)
        for by in range(int(y0), int(y1), size):
            for bx in range(int(x0), int(x1), size):
                f = 1 + rnd.uniform(-amt, amt)
                self.rect(bx, by, min(bx + size, x1), min(by + size, y1), tuple(v * f for v in c))

    def save(self, name):
        png(name, self.w, self.h, self.px)


def sky(im, top, bottom, horizon):
    im.grad(0, horizon, top, bottom)


def ground(im, y, seed, grass=(95, 160, 60), dirt=(120, 85, 55)):
    im.blocks(0, y, im.w, y + 4, grass, seed)
    im.blocks(0, y + 4, im.w, im.h, dirt, seed + 1)


def tree(im, x, y, seed):
    im.rect(x, y - 14, x + 4, y, (105, 75, 45))
    im.blocks(x - 8, y - 26, x + 12, y - 12, (60, 130, 45), seed, 4, 0.2)


def house(im, x, y):
    im.blocks(x, y - 18, x + 28, y, (170, 130, 80), 3, 4, 0.08)
    for i in range(10):
        im.rect(x - 2 + i * 1.6, y - 18 - i, x + 30 - i * 1.6, y - 17 - i, (130, 70, 45))
    im.rect(x + 11, y - 10, x + 17, y, (90, 60, 35))
    im.rect(x + 3, y - 14, x + 8, y - 9, (170, 210, 240))
    im.rect(x + 20, y - 14, x + 25, y - 9, (170, 210, 240))


def clouds(im, seed, y0=8, y1=35):
    rnd = random.Random(seed)
    for _ in range(4):
        cx, cy = rnd.randrange(0, im.w), rnd.randrange(y0, y1)
        im.rect(cx, cy, cx + rnd.randrange(12, 24), cy + 4, (245, 245, 250))
        im.rect(cx + 3, cy - 3, cx + 12, cy, (245, 245, 250))


def face(im, x, y, s, skin, hair, eyes, shirt=None, extra=None):
    """Visage pixel 8x8 agrandi (s = taille d'un pixel)."""
    grid = [[skin] * 8 for _ in range(8)]
    for i in range(8):
        grid[0][i] = hair
        grid[1][i] = hair
    grid[2][0] = grid[2][7] = hair
    grid[4][1] = grid[4][2] = (255, 255, 255)
    grid[4][5] = grid[4][6] = (255, 255, 255)
    grid[4][2] = eyes
    grid[4][5] = eyes
    grid[6][3] = grid[6][4] = tuple(v * 0.7 for v in skin)
    if extra:
        extra(grid)
    for gy in range(8):
        for gx in range(8):
            im.rect(x + gx * s, y + gy * s, x + (gx + 1) * s, y + (gy + 1) * s, grid[gy][gx])
    if shirt:
        im.rect(x - s, y + 8 * s, x + 9 * s, y + 12 * s, shirt)


# ---------------- Avatars 32x32 ----------------
def avatar(name, skin, hair, eyes, extra=None, bg=(200, 200, 210)):
    im = Img(32, 32, bg)
    face(im, 0, 0, 4, skin, hair, eyes, None, extra)
    im.save("av_" + name)


def creeper_face(g):
    green = (90, 175, 70)
    for y in range(8):
        for x in range(8):
            g[y][x] = tuple(v * (0.85 + 0.3 * ((x * 7 + y * 3) % 5) / 5) for v in green)
    for (x, y) in ((1, 2), (2, 2), (5, 2), (6, 2), (1, 3), (2, 3), (5, 3), (6, 3), (3, 4), (4, 4), (2, 5), (3, 5), (4, 5),
                   (5, 5), (2, 6), (5, 6)):
        g[y][x] = (20, 25, 20)


def ender_face(g):
    for y in range(8):
        for x in range(8):
            g[y][x] = (22, 18, 28)
    for x in (0, 1, 2, 5, 6, 7):
        g[4][x] = (200, 90, 240) if x in (1, 2, 5, 6) else (225, 150, 255)


def villager_face(g):
    g[3][1] = g[3][2] = g[3][5] = g[3][6] = (70, 50, 30)
    g[4][3] = g[4][4] = g[5][3] = g[5][4] = g[6][3] = g[6][4] = (170, 110, 80)
    g[4][1] = (255, 255, 255)
    g[4][2] = (40, 140, 60)
    g[4][5] = (40, 140, 60)
    g[4][6] = (255, 255, 255)


def hero_face(g):
    g[4][1] = g[4][2] = g[4][5] = g[4][6] = (255, 255, 255)


def golem_face(g):
    for y in range(8):
        for x in range(8):
            g[y][x] = (205, 200, 190)
    g[3][1] = g[3][2] = g[3][5] = g[3][6] = (120, 110, 100)
    g[4][2] = g[4][5] = (180, 40, 40)
    g[4][3] = g[4][4] = g[5][3] = g[5][4] = g[6][3] = g[6][4] = (175, 165, 150)
    g[5][0] = g[6][7] = (110, 150, 70)


def piglin_face(g):
    for y in range(8):
        for x in range(8):
            g[y][x] = (230, 160, 150)
    g[5][2] = g[5][3] = g[5][4] = g[5][5] = g[6][2] = g[6][5] = (200, 120, 115)
    g[6][3] = g[6][4] = (120, 60, 60)
    g[4][2] = g[4][5] = (40, 40, 40)
    g[7][1] = g[7][6] = (250, 240, 220)
    g[0][3] = g[0][4] = (240, 200, 60)


def warden_face(g):
    for y in range(8):
        for x in range(8):
            g[y][x] = (20, 60, 70)
    g[4][2] = g[4][5] = (90, 230, 230)
    g[1][0] = g[1][7] = (90, 230, 230)
    g[6][2] = g[6][3] = g[6][4] = g[6][5] = (10, 30, 35)


def allay_face(g):
    for y in range(8):
        for x in range(8):
            g[y][x] = (120, 200, 255)
    g[4][2] = g[4][5] = (30, 60, 120)
    g[4][1] = g[4][6] = (200, 240, 255)


# ---------------- Scènes ----------------
def sunset_sea():
    im = Img()
    sky(im, (60, 40, 110), (255, 150, 90), 62)
    im.circle(40, 60, 12, (255, 220, 120))
    im.grad(62, 100, (40, 70, 140), (15, 30, 70))
    for y in range(64, 100, 3):
        w = (y - 60) // 2
        im.rect(40 - w, y, 40 + w, y + 1, (255, 190, 110))
    im.save("sunset")


def plains_house():
    im = Img()
    sky(im, (110, 170, 255), (190, 220, 255), 70)
    clouds(im, 4)
    ground(im, 70, 5)
    house(im, 26, 70)
    tree(im, 8, 70, 6)
    tree(im, 66, 70, 7)
    im.save("house")


def creeper_close():
    im = Img(bg=(120, 180, 255))
    sky(im, (120, 180, 255), (200, 230, 255), 75)
    ground(im, 75, 9)
    face(im, 12, 8, 7, (90, 175, 70), (90, 175, 70), (0, 0, 0), None, creeper_face)
    im.rect(19, 64, 61, 75, (80, 160, 60))
    im.save("creeper")


def diamonds():
    im = Img()
    im.blocks(0, 0, W, H, (110, 110, 115), 11, 5, 0.18)
    rnd = random.Random(12)
    for _ in range(26):
        x, y = rnd.randrange(4, 74), rnd.randrange(4, 94)
        im.rect(x, y, x + 3, y + 3, (90, 235, 225))
        im.set(x, y, (220, 255, 255))
    im.circle(40, 52, 16, (255, 220, 150))
    im.circle(40, 52, 13, (110, 110, 115))
    for i in range(8):
        im.rect(30 + i, 44 + i, 33 + i, 47 + i, (120, 240, 230))
        im.rect(47 - i, 44 + i, 50 - i, 47 + i, (80, 210, 200))
    im.save("diamonds")


def night():
    im = Img()
    sky(im, (5, 8, 30), (30, 40, 90), 78)
    rnd = random.Random(3)
    for _ in range(70):
        im.set(rnd.randrange(W), rnd.randrange(75), (255, 255, 230))
    im.rect(52, 12, 66, 26, (235, 235, 210))
    im.rect(55, 15, 58, 18, (200, 200, 180))
    ground(im, 78, 8, (40, 80, 40), (60, 45, 30))
    tree(im, 14, 78, 9)
    im.rect(40, 70, 42, 78, (100, 70, 40))
    im.rect(39, 66, 43, 70, (255, 200, 80))
    im.save("night")


def nether():
    im = Img()
    im.grad(0, 60, (60, 10, 10), (140, 40, 20))
    im.blocks(0, 60, W, H, (110, 30, 30), 14, 4, 0.25)
    im.rect(0, 80, W, 100, (230, 110, 20))
    rnd = random.Random(5)
    for _ in range(30):
        x = rnd.randrange(W)
        im.rect(x, 80, x + 2, 82, (255, 220, 80))
    im.blocks(10, 30, 30, 62, (60, 20, 50), 2, 4, 0.2)
    im.rect(14, 36, 26, 58, (150, 60, 230))
    im.save("nether")


def end_island():
    im = Img()
    im.noise(0, 0, W, H, (15, 10, 25), 0.3, 6)
    rnd = random.Random(8)
    for _ in range(40):
        im.set(rnd.randrange(W), rnd.randrange(H), (200, 180, 255))
    im.blocks(0, 72, W, H, (220, 220, 160), 15, 4, 0.1)
    for x in (12, 36, 62):
        im.rect(x, 30 + (x % 13), x + 6, 72, (40, 30, 50))
        im.circle(x + 3, 28 + (x % 13), 2, (255, 120, 255))
    # silhouette du dragon
    im.rect(28, 16, 54, 20, (10, 5, 15))
    im.rect(20, 12, 34, 15, (10, 5, 15))
    im.rect(48, 12, 62, 15, (10, 5, 15))
    im.rect(53, 15, 58, 19, (10, 5, 15))
    im.set(56, 16, (220, 100, 255))
    im.save("end")


def village():
    im = Img()
    sky(im, (255, 200, 140), (150, 200, 255), 66)
    clouds(im, 12, 6, 25)
    ground(im, 66, 13, (110, 165, 60), (180, 160, 110))
    house(im, 4, 66)
    house(im, 46, 66)
    im.rect(0, 66, W, 70, (170, 140, 90))
    face(im, 33, 70, 2, (190, 140, 110), (120, 80, 50), (40, 140, 60), (110, 80, 60), villager_face)
    im.save("village")


def cake():
    im = Img(bg=(250, 225, 230))
    im.rect(10, 60, 70, 80, (240, 240, 245))
    im.rect(14, 44, 66, 62, (250, 250, 250))
    im.rect(14, 56, 66, 62, (190, 120, 70))
    rnd = random.Random(2)
    for _ in range(14):
        x = rnd.randrange(16, 64)
        im.rect(x, 46, x + 3, 49, (220, 40, 40))
    for x in (24, 40, 56):
        im.rect(x, 32, x + 2, 44, (250, 250, 220))
        im.rect(x, 28, x + 2, 32, (255, 180, 40))
    im.save("cake")


def selfie(name, skin, hair, eyes, shirt, bg_top, bg_bottom, extra=None):
    im = Img()
    sky(im, bg_top, bg_bottom, H)
    face(im, 12, 20, 7, skin, hair, eyes, shirt, extra)
    im.rect(5, 76, 75, 100, shirt)
    im.save(name)


def snow():
    im = Img()
    sky(im, (150, 200, 255), (230, 240, 255), 60)
    for i in range(40):
        im.rect(20 - i // 2, 30 + i, 20 + i // 2 + 1, 31 + i, (240, 245, 255) if i < 14 else (130, 130, 140))
        im.rect(58 - i // 2, 22 + i, 58 + i // 2 + 1, 23 + i, (250, 250, 255) if i < 18 else (120, 120, 135))
    im.blocks(0, 70, W, H, (245, 248, 255), 21, 4, 0.04)
    tree(im, 66, 74, 22)
    im.save("snow")


def flowers():
    im = Img()
    sky(im, (120, 190, 255), (200, 230, 255), 50)
    clouds(im, 31, 5, 25)
    im.blocks(0, 50, W, H, (90, 170, 60), 32, 4, 0.15)
    rnd = random.Random(33)
    cols = [(240, 60, 60), (250, 220, 50), (200, 100, 240), (255, 255, 255), (255, 140, 40)]
    for _ in range(60):
        x, y = rnd.randrange(W), rnd.randrange(54, H)
        im.rect(x, y, x + 2, y + 2, rnd.choice(cols))
    im.save("flowers")


def gym():
    im = Img(bg=(60, 60, 70))
    im.rect(0, 70, W, H, (90, 80, 70))
    im.rect(10, 40, 70, 43, (180, 180, 190))
    im.rect(4, 32, 12, 52, (40, 40, 45))
    im.rect(68, 32, 76, 52, (40, 40, 45))
    face(im, 24, 46, 4, (205, 200, 190), (205, 200, 190), (180, 40, 40), (200, 195, 185), golem_face)
    im.save("gym")


def gold():
    im = Img(bg=(60, 20, 15))
    im.blocks(0, 0, W, H, (90, 30, 25), 41, 5, 0.2)
    rnd = random.Random(42)
    for _ in range(40):
        x, y = rnd.randrange(0, 74), rnd.randrange(30, 96)
        im.rect(x, y, x + 6, y + 4, (250, 200, 50))
        im.rect(x, y, x + 6, y + 1, (255, 240, 150))
    face(im, 24, 6, 4, (230, 160, 150), (240, 200, 60), (40, 40, 40), None, piglin_face)
    im.save("gold")


def deep_dark():
    im = Img()
    im.noise(0, 0, W, H, (10, 25, 35), 0.4, 51)
    rnd = random.Random(52)
    for _ in range(25):
        x, y = rnd.randrange(W), rnd.randrange(H)
        im.rect(x, y, x + 2, y + 2, (60, 200, 210))
    face(im, 16, 24, 6, (20, 60, 70), (20, 60, 70), (90, 230, 230), None, warden_face)
    im.save("deepdark")


def music():
    im = Img()
    sky(im, (140, 100, 220), (255, 160, 200), H)
    rnd = random.Random(61)
    for _ in range(12):
        x, y = rnd.randrange(4, 72), rnd.randrange(4, 90)
        im.rect(x, y, x + 2, y + 8, (255, 255, 255))
        im.rect(x - 3, y + 7, x + 2, y + 10, (255, 255, 255))
    im.rect(24, 60, 56, 92, (120, 80, 50))
    im.rect(28, 64, 52, 88, (60, 40, 25))
    im.circle(40, 76, 8, (20, 20, 20))
    face(im, 28, 24, 3, (120, 200, 255), (120, 200, 255), (30, 60, 120), None, allay_face)
    im.save("music")


def fashion():
    im = Img()
    sky(im, (30, 20, 45), (90, 50, 120), H)
    im.rect(34, 20, 46, 98, (22, 18, 28))
    im.rect(26, 40, 34, 90, (22, 18, 28))
    im.rect(46, 40, 54, 90, (22, 18, 28))
    face(im, 28, 4, 3, (22, 18, 28), (22, 18, 28), (200, 90, 240), None, ender_face)
    im.rect(33, 30, 47, 34, (240, 200, 60))
    for i in range(4):
        im.rect(8 + i * 18, 92, 14 + i * 18, 94, (255, 255, 255))
    im.save("fashion")


def boat():
    im = Img()
    sky(im, (100, 180, 255), (210, 235, 255), 56)
    clouds(im, 71, 6, 30)
    im.grad(56, 100, (50, 120, 200), (20, 60, 140))
    im.rect(20, 60, 60, 66, (140, 95, 55))
    im.rect(24, 66, 56, 69, (110, 75, 45))
    face(im, 34, 46, 2, (220, 170, 130), (110, 70, 40), (80, 70, 200), (70, 170, 180))
    im.save("boat")


def mystery():
    im = Img()
    im.noise(0, 0, W, H, (25, 25, 30), 0.3, 81)
    im.grad(70, 100, (40, 40, 45), (20, 20, 22))
    face(im, 18, 18, 5, (200, 150, 110), (60, 40, 25), (255, 255, 255), (60, 170, 180), hero_face)
    im.rect(0, 0, W, 6, (0, 0, 0))
    im.save("mystery")


# ---------------- Pubs ----------------
def ad_pickaxe():
    im = Img()
    sky(im, (20, 30, 60), (60, 90, 160), H)
    for i in range(30):
        im.rect(22 + i, 70 - i, 26 + i, 74 - i, (120, 85, 50))
    for i in range(14):
        im.rect(36 + i, 28 + i // 3, 40 + i, 32 + i // 3, (100, 230, 220))
        im.rect(56 - i // 3, 30 + i, 60 - i // 3, 34 + i, (100, 230, 220))
    im.rect(0, 84, W, 100, (255, 200, 40))
    im.save("ad_pickaxe")


def ad_potion():
    im = Img()
    sky(im, (250, 220, 255), (200, 150, 255), H)
    im.circle(40, 60, 18, (230, 230, 240))
    im.circle(40, 60, 16, (220, 60, 140))
    im.rect(36, 30, 44, 44, (230, 230, 240))
    im.rect(35, 26, 45, 30, (150, 100, 60))
    for (x, y) in ((30, 56), (46, 64), (40, 52)):
        im.circle(x, y, 2, (255, 160, 210))
    im.save("ad_potion")


def ad_elytra():
    im = Img()
    sky(im, (90, 160, 255), (255, 210, 170), H)
    clouds(im, 91, 50, 95)
    for i in range(20):
        im.rect(40 - i * 1.4 - 4, 30 + i, 40 - i * 0.4, 31 + i, (150, 150, 190))
        im.rect(40 + i * 0.4, 30 + i, 40 + i * 1.4 + 4, 31 + i, (150, 150, 190))
    im.rect(38, 26, 42, 50, (90, 80, 120))
    im.save("ad_elytra")


def ad_bread():
    im = Img(bg=(250, 240, 220))
    im.rect(14, 50, 66, 68, (200, 140, 60))
    im.rect(18, 46, 62, 50, (220, 160, 80))
    for x in (24, 36, 48):
        im.rect(x, 48, x + 6, 50, (240, 200, 120))
    im.rect(0, 82, W, 100, (180, 60, 40))
    im.save("ad_bread")


def main():
    avatar("steve", (200, 150, 110), (60, 40, 25), (80, 70, 200), bg=(70, 170, 180))
    avatar("alex", (240, 200, 160), (220, 110, 40), (60, 150, 80), bg=(120, 190, 100))
    avatar("creeper", (90, 175, 70), (90, 175, 70), (0, 0, 0), creeper_face, bg=(200, 230, 190))
    avatar("enderman", (22, 18, 28), (22, 18, 28), (200, 90, 240), ender_face, bg=(90, 50, 120))
    avatar("villageois", (190, 140, 110), (120, 80, 50), (40, 140, 60), villager_face, bg=(150, 110, 80))
    avatar("herobrine", (200, 150, 110), (60, 40, 25), (255, 255, 255), hero_face, bg=(30, 30, 35))
    avatar("golem", (205, 200, 190), (205, 200, 190), (180, 40, 40), golem_face, bg=(110, 150, 70))
    avatar("piglin", (230, 160, 150), (240, 200, 60), (40, 40, 40), piglin_face, bg=(250, 200, 50))
    avatar("warden", (20, 60, 70), (20, 60, 70), (90, 230, 230), warden_face, bg=(10, 25, 35))
    avatar("allay", (120, 200, 255), (120, 200, 255), (30, 60, 120), allay_face, bg=(200, 150, 255))
    for fn in (sunset_sea, plains_house, creeper_close, diamonds, night, nether, end_island, village, cake, snow,
               flowers, gym, gold, deep_dark, music, fashion, boat, mystery, ad_pickaxe, ad_potion, ad_elytra, ad_bread):
        fn()
    selfie("steve_selfie", (200, 150, 110), (60, 40, 25), (80, 70, 200), (70, 170, 180), (110, 180, 255), (200, 230, 255))
    selfie("alex_selfie", (240, 200, 160), (220, 110, 40), (60, 150, 80), (100, 160, 70), (255, 190, 150), (255, 230, 200))


main()
