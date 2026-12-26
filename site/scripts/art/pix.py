"""Ferramentas de pixel art: tela, paleta, contorno e personagens."""
from PIL import Image, ImageDraw

INK = "#23202e"
SKY, SKY2, CLOUD = "#8fd3f0", "#bfe8f5", "#f7fbf8"
GRASS, GRASS2, LEAF, LEAF2, LEAF3 = "#7cc05a", "#5da24a", "#4b9a4f", "#35784a", "#7dc36a"
WOOD, WOOD2, WOOD3 = "#b9784a", "#8f5637", "#d9a06a"
BRICK, BRICK2, BRICK3 = "#c9543f", "#a23d35", "#de7a5c"
STONE, STONE2, STONE3 = "#b9b3ab", "#918b88", "#d8d3c8"
ROAD, ROAD2, WALK, WALK2 = "#5b5a68", "#4a4957", "#cfc8bb", "#aea798"
WHITE, PAPER, YELLOW, YELLOW2, RED, BLUE, BLUE2 = (
    "#ffffff", "#f4efe2", "#ffc93c", "#e09a26", "#d8343a", "#2f6fc4", "#234f94")
GLASS, GLASS2, LIGHT = "#7fb6cf", "#5a8fae", "#ffe9a0"
PINK, PURPLE, TEAL, NAVY = "#f08a9b", "#7a5aa6", "#3aa39a", "#2c3358"


class Canvas:
    def __init__(self, w, h, bg=None):
        self.img = Image.new("RGBA", (w, h), bg or (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.img)
        self.w, self.h = w, h

    def r(self, x, y, w, h, c):
        if w > 0 and h > 0:
            self.d.rectangle((x, y, x + w - 1, y + h - 1), fill=c)

    def box(self, x, y, w, h, c, line=INK):
        self.r(x, y, w, h, line)
        self.r(x + 1, y + 1, w - 2, h - 2, c)

    def p(self, c, *points):
        for x, y in points:
            if 0 <= x < self.w and 0 <= y < self.h:
                self.img.putpixel((x, y), Image.new("RGBA", (1, 1), c).getpixel((0, 0)))

    def poly(self, c, *points, line=None):
        self.d.polygon(points, fill=c, outline=line)

    def disc(self, cx, cy, rx, c, ry=None):
        ry = ry or rx
        for y in range(-ry, ry + 1):
            half = int(rx * (1 - (y / (ry + 0.5)) ** 2) ** 0.5 + 0.5)
            self.r(cx - half, cy + y, half * 2 + 1, 1, c)

    def line(self, x1, y1, x2, y2, c, w=1):
        self.d.line((x1, y1, x2, y2), fill=c, width=w)

    def dither(self, x, y, w, h, c, step=2):
        for j in range(y, y + h):
            for i in range(x + (j % step), x + w, step):
                self.p(c, (i, j))

    def grid(self, x, y, rows, colors, flip=False):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row[::-1] if flip else row):
                if ch in colors:
                    self.p(colors[ch], (x + i, y + j))

    def paste(self, other, x, y):
        img = other.img if isinstance(other, Canvas) else other
        self.img.alpha_composite(img, (x, y)) if x >= 0 and y >= 0 else self.img.paste(img, (x, y), img)
        self.d = ImageDraw.Draw(self.img)

    def outlined(self, c=INK):
        """Devolve o desenho com um contorno de 1 px por fora."""
        out = Canvas(self.w + 2, self.h + 2)
        mask = self.img.getchannel("A").point(lambda a: 255 if a > 40 else 0)
        ink = Image.new("RGBA", self.img.size, c)
        for dx, dy in ((0, 1), (2, 1), (1, 0), (1, 2)):
            out.img.paste(ink, (dx, dy), mask)
        out.img.alpha_composite(self.img, (1, 1))
        out.d = ImageDraw.Draw(out.img)
        return out


# ---------- letras 3x5 ----------
FONT = {k: v.split() for k, v in {
    "A": "### #.# ### #.# #.#", "B": "##. #.# ##. #.# ##.", "C": "### #.. #.. #.. ###",
    "D": "##. #.# #.# #.# ##.", "E": "### #.. ##. #.. ###", "F": "### #.. ##. #.. #..",
    "G": "### #.. #.# #.# ###", "H": "#.# #.# ### #.# #.#", "I": "# # # # #",
    "J": "..# ..# ..# #.# ###", "K": "#.# #.# ##. #.# #.#", "L": "#.. #.. #.. #.. ###",
    "M": "#...# ##.## #.#.# #...# #...#", "N": "#..# ##.# #.## #..# #..#", "O": "### #.# #.# #.# ###",
    "P": "### #.# ### #.. #..", "R": "##. #.# ##. #.# #.#", "S": "### #.. ### ..# ###",
    "T": "### .#. .#. .#. .#.", "U": "#.# #.# #.# #.# ###", "V": "#.# #.# #.# #.# .#.",
    "W": "#...# #...# #.#.# ##.## #...#", "X": "#.# #.# .#. #.# #.#", "Z": "### ..# .#. #.. ###",
    "Ä": "#.# ... ### ### #.#", "Ö": "#.# ... ### #.# ###", "Ü": "#.# ... #.# #.# ###",
    "0": "### #.# #.# #.# ###", "1": ".# ## .# .# .#", "2": "### ..# ### #.. ###",
    "3": "### ..# ### ..# ###", "4": "#.# #.# ### ..# ..#", "5": "### #.. ### ..# ###",
    "7": "### ..# ..# ..# ..#", "8": "### #.# ### #.# ###", ":": ". # . # .", "!": "# # # . #",
    " ": ".. .. .. .. ..", ",": ".. .. .. .# #.", "€": ".## #.. ##. #.. .##", "+": "... .#. ### .#. ...", "?": "### ..# .#. ... .#.", "%": "#.# ..# .#. #.. #.#",
}.items()}


def text_width(text):
    return sum(len(FONT[ch][0]) + 1 for ch in text) - 1


def text(cv, x, y, s, c=INK, center=None):
    if center:
        x += (center - text_width(s)) // 2
    for ch in s:
        for j, row in enumerate(FONT[ch]):
            for i, bit in enumerate(row):
                if bit == "#":
                    cv.p(c, (x + i, y + j))
        x += len(FONT[ch][0]) + 1


# ---------- personagens ----------
PEOPLE = {
    "nara": dict(skin="#b9774b", shade="#99593a", hair="#2f1f28", style="curly", top="#ffc93c", top2="#e09a26", legs="#38609c"),
    "vogt": dict(skin="#f2c5a0", shade="#d99f7d", hair="#e8e6e0", style="bald", top="#5b8a57", top2="#426b46", legs="#7b5a46", glasses=True, tash=True),
    "aydin": dict(skin="#dca37a", shade="#bd8058", hair="#3b2430", style="bun", top="#d8545a", top2="#b03d49", legs="#5a3d4f", apron=True),
    "brandt": dict(skin="#7a4a34", shade="#5d3628", hair="#241a22", style="short", top="#ffffff", top2="#cfd9e0", legs="#3f7f8c", inner="#54b3ae"),
    "stein": dict(skin="#f0c8a8", shade="#d3a184", hair="#a9a7b5", style="bob", top="#7a5aa6", top2="#5d4286", legs="#3a3450", glasses=True),
    "ade": dict(skin="#5f3b2c", shade="#472a22", hair="#1d161c", style="flat", top="#ee8a3c", top2="#c96a2a", legs="#3c4a66", beard=True),
    "klein": dict(skin="#f5cfae", shade="#dba987", hair="#d8ab55", style="side", top="#a9cbe8", top2="#83a9cc", legs="#4a4d5e", tie="#b03d49"),
    "jule": dict(skin="#f3c9ab", shade="#d9a388", hair="#e2517a", style="spiky", top="#34313f", top2="#23202e", legs="#6d4c8f"),
    "gast": dict(skin="#e9b98f", shade="#c9976f", hair="#23202e", style="bob", top="#5b8a57", top2="#426b46", legs="#4a4d5e"),
    "presse": dict(skin="#d9a47c", shade="#ba845d", hair="#6b3a26", style="side", top="#3aa39a", top2="#2b7d78", legs="#34313f"),
    "mae": dict(skin="#a86a43", shade="#874f33", hair="#5b4a52", style="curly", top="#3aa39a", top2="#2b7d78", legs="#6d4c8f"),
}


def _hair(c, x, y, w, h, who, back=False):
    """x, y, w, h são a caixa do rosto."""
    hair, style = who["hair"], who["style"]
    if back:
        if style == "curly":
            c.disc(x + w // 2, y + h // 2 - 1, w // 2 + 3, hair, h // 2 + 3)
        if style == "bob":
            c.r(x - 2, y - 1, w + 4, h + 1, hair)
        if style == "bun":
            c.disc(x + w // 2, y - 4, 3, hair)
        return
    if style == "bald":
        for cx in (x, x + w - 1):
            c.d.point((cx, y), fill=(0, 0, 0, 0))
        c.r(x - 1, y + h // 2 - 2, 2, 5, hair)
        c.r(x + w - 1, y + h // 2 - 2, 2, 5, hair)
        return
    top = {"flat": 2, "side": 3, "short": 3, "spiky": 3}.get(style, 3)
    c.r(x, y - 2, w, top + 1, hair)
    c.r(x - 1, y - 1, 1, top + (5 if style == "short" else 3), hair)
    c.r(x + w, y - 1, 1, top + (5 if style == "short" else 3), hair)
    if style == "curly":
        for i in range(0, w, 3):
            c.r(x + i, y + top - 1, 2, 1, hair)
    if style in ("side", "bob", "bun"):
        c.r(x, y + top - 1, w // 2, 1, hair)
        c.r(x, y + top, w // 4, 1, hair)
    if style == "spiky":
        for i in range(0, w, 3):
            c.r(x + i, y - 4, 2, 3, hair)
        c.r(x + w // 2, y + top - 1, w // 2, 1, hair)


def person(name, look=1, pose="stand", eyes="open", arm=None, carry=None):
    """Corpo inteiro, cerca de 24 x 48. look: 1 direita, -1 esquerda, 0 frente."""
    who = PEOPLE[name]
    c = Canvas(28, 52)
    hx, hy, hw, hh = 8, 8, 12, 11
    _hair(c, hx, hy, hw, hh, who, back=True)
    seated = pose == "sit"
    ty = 20
    if not seated:
        c.r(9, 34, 4, 13, who["legs"])
        c.r(15, 34, 4, 13, who["legs"])
        c.r(13, 34, 2, 3, who["legs"])
        c.r(8 if look < 0 else 9, 47, 5, 2, INK)
        c.r(15 if look >= 0 else 14, 47, 5, 2, INK)
    else:
        kx = 9 if look >= 0 else 5
        c.r(kx, 33, 14, 4, who["legs"])
        c.r(kx + (10 if look >= 0 else 0), 37, 4, 8, who["legs"])
        c.r(kx + (10 if look >= 0 else -1), 45, 5, 2, INK)
    c.r(8, ty, 12, 15, who["top"])
    c.r(8 if look > 0 else 17, ty, 3, 15, who["top2"])
    if who.get("inner"):
        c.r(12, ty, 4, 15, who["inner"])
    if who.get("apron"):
        c.r(10, ty + 4, 8, 12, WHITE)
        c.r(11, ty, 1, 4, WHITE)
        c.r(16, ty, 1, 4, WHITE)
    if who.get("tie"):
        c.r(13, ty, 2, 9, who["tie"])
    # braços
    if arm == "up":
        ax = 20 if look >= 0 else 5
        c.r(ax, 11, 3, 12, who["top"])
        c.r(ax, 8, 3, 3, who["skin"])
        c.r(5 if look >= 0 else 20, ty + 1, 3, 10, who["top2"])
        c.r(5 if look >= 0 else 20, ty + 11, 3, 2, who["skin"])
    elif arm == "out":
        ax = 18 if look >= 0 else 3
        c.r(ax, ty + 4, 7, 3, who["top"])
        c.r(ax + 6 if look >= 0 else ax - 1, ty + 4, 2, 3, who["skin"])
    else:
        for ax in (5, 20):
            c.r(ax, ty + 1, 3, 11, who["top2"])
            c.r(ax, ty + 12, 3, 2, who["skin"])
    # cabeça
    c.r(12, 18, 4, 3, who["shade"])
    c.r(hx, hy, hw, hh, who["skin"])
    c.r(hx if look > 0 else hx + hw - 2, hy + 1, 2, hh - 1, who["shade"])
    _hair(c, hx, hy, hw, hh, who)
    ex = hx + 3 + (2 if look > 0 else -1 if look < 0 else 0)
    for x in (ex, ex + 4 + (1 if look == 0 else 0)):
        if eyes == "open":
            c.r(x, hy + 5, 1, 2, INK)
        else:
            c.r(x - (0 if look > 0 else 1), hy + 6, 2, 1, INK)
    if who.get("tash"):
        c.r(ex, hy + 8, 5, 1, who["hair"])
    elif who.get("beard"):
        c.r(hx + 1, hy + 9, hw - 2, 2, who["hair"])
        c.r(ex + 1, hy + 9, 3, 1, "#e8b7a0")
    else:
        c.r(ex + 1, hy + 9, 3, 1, "#8c3b3d")
    out = c.outlined()
    if carry:
        out.paste(carry, 0, 0)
    return out


def bust(name, bg):
    """Retrato 32 x 32 para as falas."""
    c = Canvas(32, 32)
    who = PEOPLE[name]
    x, y, w, h = 8, 8, 16, 15
    _hair(c, x, y, w, h, who, back=True)
    c.r(6, 25, 20, 7, who["top"])
    c.r(5, 27, 22, 5, who["top"])
    c.r(5, 27, 4, 5, who["top2"])
    if who.get("inner"):
        c.r(13, 25, 6, 7, who["inner"])
    if who.get("apron"):
        c.r(10, 27, 12, 5, WHITE)
        c.r(10, 24, 2, 4, WHITE)
        c.r(20, 24, 2, 4, WHITE)
    if who.get("tie"):
        c.r(15, 25, 2, 7, who["tie"])
    c.r(13, 22, 6, 4, who["shade"])
    c.r(x, y, w, h, who["skin"])
    c.r(x + 1, y + h, w - 2, 1, who["skin"])
    c.r(x, y + 3, 2, h - 3, who["shade"])
    _hair(c, x, y, w, h, who)
    for ex in (13, 20):
        c.r(ex, y + 6, 2, 3, INK)
        c.p(WHITE, (ex, y + 6))
        c.r(ex - 1, y + 4, 3, 1, who["hair"] if who["style"] != "bald" else "#c9c4ba")
        if who.get("glasses"):
            for gx, gy, gw, gh in ((ex - 2, y + 5, 6, 1), (ex - 2, y + 9, 6, 1), (ex - 2, y + 5, 1, 5), (ex + 3, y + 5, 1, 5)):
                c.r(gx, gy, gw, gh, "#6b4a3f")
    c.r(17, y + 8, 2, 2, who["shade"])
    if who.get("tash"):
        c.r(13, y + 11, 9, 2, who["hair"])
    elif who.get("beard"):
        c.r(x, y + 9, 2, 6, who["hair"])
        c.r(x + 1, y + 12, w - 1, 4, who["hair"])
        c.r(14, y + 12, 7, 1, "#e8b7a0")
    else:
        c.r(14, y + 12, 6, 1, "#8c3b3d")
        c.p("#8c3b3d", (20, y + 11))
    out = Canvas(34, 34, bg)
    out.paste(c.outlined(), 0, 1)
    return out


PARROT = {
    "sit": ["....GGGG......", "...GgGGGG.....", "..GGGGWKGYY...", "..GGGGWWGYYY..", "..GGGGGGGYKY..",
            "..RGGGGGG.Y...", "..RRGGGGGG....", ".BRRRGGGGG....", ".BBRRGGGLL....", ".BBBRRGGLL....",
            ".BBBRGGGLL....", "..BBBGGGL.....", "..BB.GGG......", ".BB..O.O......", ".B............"],
    "fly": ["BB..........BB..", "BBB........BBB..", ".BBR..GGG..RBB..", ".BRRRGgGGG.RRB..", "..RRGGGWKGYYR...",
            "..RRGGGWWGYYY...", "...RGGGGGGYKY...", "...GGGGGGG.Y....", "..GGGGGGL.......", ".BGGGGLL........",
            "BBBGG...........", "BB.O.O.........."],
    "sleep": ["....GGGG......", "...GgGGGG.....", "..GGGGGGGYY...", "..GGGKKKGYYY..", "..GGGGGGGYKY..",
              "..RGGGGGG.Y...", "..RRGGGGGG....", ".BRRRGGGGG....", ".BBRRGGGLL....", ".BBBRRGGLL....",
              "..BBRGGGL.....", ".BB..O.O......"],
}
PARROT_COLORS = {"G": "#2fa04c", "g": "#7ad07c", "R": RED, "B": BLUE, "W": WHITE, "K": INK,
                 "Y": YELLOW, "L": "#8fd06a", "O": YELLOW2}


def parrot(pose="sit", flip=False):
    rows = PARROT[pose]
    c = Canvas(len(rows[0]), len(rows))
    c.grid(0, 0, rows, PARROT_COLORS, flip)
    return c.outlined()
