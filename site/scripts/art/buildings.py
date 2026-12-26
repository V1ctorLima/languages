"""Uma casa de 96 x 112 por episódio, com as persianas fechadas ou abertas.

O fundo é transparente e o chão emenda de uma casa para outra, formando ruas.
"""
from pix import *
from scenes import tree

W, H = 96, 112
BASE = 92  # linha da calçada


def ground(c, depth=10):
    c.r(0, BASE, W, 9, WALK)
    for x in range(0, W, 16):
        c.r(x, BASE, 1, 8, WALK2)
    c.r(0, BASE + 8, W, 2, WALK2)
    c.r(0, BASE + 10, W, depth, ROAD)
    c.r(8, BASE + 15, 16, 1, "#d9d5cd")
    c.r(56, BASE + 15, 16, 1, "#d9d5cd")


def win(c, x, y, w, h, on, frame=WHITE, box=False):
    """Persiana de rolo: fechada antes da leitura, aberta e acesa depois."""
    c.box(x, y, w, h, frame)
    if on:
        c.r(x + 2, y + 2, w - 4, h - 4, LIGHT)
        c.r(x + 2, y + 2, w - 4, 2, STONE)
        c.r(x + w // 2, y + 4, 1, h - 6, frame)
        c.r(x + 2, y + h // 2, w - 4, 1, frame)
        if box:
            for i in range(x, x + w - 1, 4):
                c.disc(i + 2, y + h, 1, RED if i % 8 else PINK)
            c.r(x, y + h + 1, w, 1, LEAF)
    else:
        for j in range(y + 2, y + h - 2):
            c.r(x + 2, j, w - 4, 1, STONE if j % 2 else STONE2)


def wins(c, xs, ys, w, h, on, frame=WHITE, box=False):
    for y in ys:
        for x in xs:
            win(c, x, y, w, h, on, frame, box)


def door(c, x, w, h, color, frame=STONE3):
    c.box(x, BASE - h, w, h, frame)
    c.box(x + 2, BASE - h + 3, w - 4, h - 3, color)
    c.r(x + 5, BASE - h + 6, w - 10, h // 3, GLASS)
    c.r(x + w - 6, BASE - h // 2 + 2, 1, 2, YELLOW)


def body(c, x, y, w, color, dark, brick=False):
    c.box(x, y, w, BASE - y, color)
    c.r(x + w - 5, y + 1, 4, BASE - y - 1, dark)
    c.r(x + 1, BASE - 5, w - 2, 5, dark)
    if brick:
        for j, yy in enumerate(range(y + 4, BASE - 6, 5)):
            for xx in range(x + 3 + (j % 2) * 6, x + w - 8, 12):
                c.r(xx, yy, 5, 1, dark)


def gable(c, x, y, w, h, color, dark):
    mid = x + w // 2
    c.poly(color, (x - 3, y), (mid, y - h), (x + w + 2, y), line=INK)
    for j in range(3, h - 2, 4):
        half = (w // 2 + 1) * j // h
        c.r(mid - half, y - h + j, half * 2, 1, dark)
    c.r(x - 3, y, w + 6, 1, INK)


def mansard(c, x, y, w, h, color, dark):
    c.poly(color, (x - 2, y), (x + 5, y - h), (x + w - 6, y - h), (x + w + 1, y), line=INK)
    for j in range(3, h, 4):
        c.r(x + 4, y - h + j, w - 8, 1, dark)


def awning(c, x, y, w, a, b=WHITE):
    c.r(x, y, w, 9, INK)
    for i, sx in enumerate(range(x + 1, x + w - 1, 6)):
        ww = min(6, x + w - 1 - sx)
        c.r(sx, y + 1, ww, 7, a if i % 2 else b)
        c.r(sx, y + 8, max(1, ww - 1), 2, a if i % 2 else b)


def sign(c, x, y, w, s, bg, fg=WHITE):
    c.box(x, y, w, 9, bg)
    text(c, x, y + 2, s, fg, center=w)


def shop(c, x, w, on, frame):
    c.box(x, BASE - 27, w, 22, frame)
    if on:
        c.r(x + 2, BASE - 25, w - 4, 18, LIGHT)
    else:
        for j in range(BASE - 25, BASE - 7):
            c.r(x + 2, j, w - 4, 1, STONE if j % 2 else STONE2)


def hallo(c, on):
    body(c, 10, 34, 76, "#f0c987", "#d9a95f")
    gable(c, 10, 34, 76, 26, BRICK, BRICK2)
    win(c, 41, 16, 14, 13, on)
    wins(c, (18, 64), (42, 66), 15, 17, on, box=True)
    win(c, 41, 42, 15, 17, on)
    door(c, 38, 20, 29, "#3f7d68")


def wohnung(c, on):
    body(c, 6, 20, 84, "#e79a94", "#cb7774")
    mansard(c, 6, 20, 84, 14, "#6b6480", "#554f69")
    wins(c, (15, 41, 67), (26, 48), 14, 16, on)
    for x in (12, 64):
        c.r(x, 63, 20, 2, INK)
        for i in range(x, x + 20, 3):
            c.r(i, 58, 1, 5, INK)
        c.r(x, 57, 20, 1, INK)
    wins(c, (15, 67), (70,), 14, 14, on)
    door(c, 38, 20, 24, "#7a5aa6")


def fuenf(c, on):
    c.poly(STONE3, (4, 38), (48, 14), (92, 38), line=INK)
    c.r(2, 38, 92, 6, INK)
    c.r(3, 39, 90, 4, STONE3)
    c.box(8, 43, 80, 45, "#e8dcc2")
    for x in (12, 28, 62, 78):
        c.box(x, 43, 8, 42, WHITE)
        c.r(x + 5, 44, 2, 40, STONE3)
    door(c, 39, 20, 34, WOOD2)
    win(c, 41, 45, 16, 12, on)
    c.disc(48, 29, 7, INK)
    c.disc(48, 29, 6, LIGHT if on else WHITE)
    c.line(48, 29, 48, 33, INK)
    c.line(48, 29, 45, 32, INK)
    for i in range(3):
        c.box(6 - i * 2, 84 + i * 3, 84 + i * 4, 4, STONE3)
    for x, col in ((21, RED), (70, BLUE)):
        c.r(x, 48, 6, 26, col)
        c.r(x, 72, 3, 3, col)


def broetchen(c, on):
    body(c, 8, 32, 80, "#f6e3b4", "#dcbf80")
    mansard(c, 8, 32, 80, 18, BRICK, BRICK2)
    wins(c, (18, 41, 64), (38,), 14, 15, on, box=True)
    shop(c, 13, 46, on, WOOD)
    if on:
        for x in (17, 27, 37, 47):
            c.disc(x + 3, 82, 3, "#d98d3f", 2)
    door(c, 63, 18, 28, WOOD2)
    awning(c, 9, 58, 78, RED)
    c.disc(48, 21, 8, INK)
    c.disc(48, 21, 7, YELLOW)
    c.grid(42, 16, ["..###...###..", ".#...#.#...#.", "#.....#.....#", "#....#.#....#", ".#..#...#..#.",
                    "..##.....##..", "..#.......#..", "...#######..."], {"#": WOOD2})


def tee(c, on):
    body(c, 8, 28, 80, "#eef4f1", "#c9d9d6")
    c.box(5, 23, 86, 6, "#54b3ae")
    wins(c, (14, 34, 54), (35, 54), 16, 14, on, "#54b3ae")
    c.box(74, 34, 11, 34, "#54b3ae")
    for i, ch in enumerate("ARZT"):
        text(c, 74, 37 + i * 7, ch, WHITE, center=11)
    wins(c, (14, 34), (74,), 16, 12, on, "#54b3ae")
    door(c, 58, 20, 22, "#54b3ae")


def markt(c, on):
    c.box(60, 34, 26, 58, STONE3)
    c.r(81, 35, 4, 56, STONE)
    c.poly(BRICK, (57, 34), (73, 1), (88, 34), line=INK)
    c.r(72, 0, 2, 4, YELLOW)
    c.disc(73, 46, 6, INK)
    c.disc(73, 46, 5, LIGHT if on else WHITE)
    c.line(73, 46, 73, 43, INK)
    win(c, 67, 58, 12, 16, on)
    c.r(8, 60, 3, 32, WOOD2)
    c.r(49, 60, 3, 32, WOOD2)
    c.box(4, 74, 52, 18, WOOD)
    awning(c, 1, 52, 58, TEAL)
    if on:
        for i, x in enumerate(range(8, 52, 6)):
            c.disc(x + 2, 72, 3, INK)
            c.disc(x + 2, 72, 2, RED if i < 4 else "#f0a030")
    else:
        c.box(8, 62, 44, 12, STONE)


def wochenende(c, on):
    tree(c, 20, BASE, 17, trunk=26)
    tree(c, 80, BASE, 13, trunk=20)
    c.box(32, 58, 36, 34, "#4d8f7b")
    c.poly("#32665a", (27, 58), (50, 40), (72, 58), line=INK)
    c.box(36, 64, 28, 13, WHITE)
    if on:
        c.r(38, 66, 24, 9, LIGHT)
        c.paste(parrot(), 43, 60)
    else:
        for j in range(66, 75):
            c.r(38, j, 24, 1, STONE if j % 2 else STONE2)
    c.box(34, 77, 32, 3, WOOD3)
    text(c, 32, 83, "PARK", WHITE, center=36)
    for x in list(range(0, 32, 5)) + list(range(69, 96, 5)):
        c.r(x, 82, 1, 10, INK)
    c.r(0, 84, 32, 1, INK)
    c.r(68, 84, 28, 1, INK)


def zug(c, on):
    body(c, 2, 42, 92, BRICK, BRICK2, True)
    c.disc(48, 42, 30, INK, 28)
    c.disc(48, 42, 28, BRICK3, 26)
    c.r(3, 43, 90, 28, BRICK)
    c.r(1, 40, 18, 3, INK)
    c.r(77, 40, 18, 3, INK)
    c.disc(48, 44, 20, INK, 19)
    c.disc(48, 44, 18, LIGHT if on else GLASS2, 17)
    c.r(28, 46, 41, 18, BRICK)
    for x in (38, 48, 58):
        c.r(x, 27, 1, 19, INK)
    c.r(29, 45, 39, 1, INK)
    sign(c, 24, 49, 48, "BAHNHOF", NAVY, YELLOW)
    wins(c, (8, 76), (54,), 12, 16, on)
    for x in (28, 50):
        door(c, x, 18, 26, "#4a4957")
    wins(c, (8, 76), (75,), 12, 11, on)


def sofa(c, on):
    body(c, 4, 30, 88, "#f2f2ee", "#cfd3d6")
    c.box(4, 24, 88, 16, BLUE)
    text(c, 4, 30, "MÖBEL", YELLOW, center=88)
    wins(c, (10, 38, 66), (45,), 20, 16, on, BLUE)
    shop(c, 9, 52, on, BLUE)
    if on:
        c.box(18, 76, 26, 8, RED)
        c.r(20, 71, 22, 6, "#de7a5c")
    door(c, 66, 20, 27, BLUE2)


def arbeit(c, on):
    body(c, 16, 6, 64, "#a9b7cf", "#8798b5")
    wins(c, (22, 41, 60), (12, 28, 44, 60), 14, 12, on, NAVY)
    door(c, 37, 22, 18, NAVY)
    tree(c, 6, BASE, 8, trunk=12)
    tree(c, 89, BASE, 8, trunk=12)


def kurs(c, on):
    body(c, 6, 36, 84, "#f3cf6b", "#d8a93f")
    mansard(c, 6, 36, 84, 14, "#8f5637", "#74432a")
    c.box(38, 12, 20, 24, "#f3cf6b")
    gable(c, 38, 14, 20, 11, BRICK, BRICK2)
    c.disc(48, 24, 5, INK)
    c.disc(48, 24, 4, LIGHT if on else WHITE)
    c.line(48, 24, 48, 21, INK)
    wins(c, (12, 30, 54, 72), (42,), 13, 15, on)
    wins(c, (12, 72), (68,), 13, 15, on)
    sign(c, 28, 59, 40, "SCHULE", "#2f5a4c")
    door(c, 37, 22, 23, "#2f5a4c")


def paket(c, on):
    body(c, 8, 34, 80, "#ffd84f", "#e0a92e")
    c.box(5, 28, 86, 7, "#5a4552")
    wins(c, (14, 41, 68), (40,), 14, 14, on, "#5a4552")
    sign(c, 26, 57, 44, "POST", WHITE, RED)
    shop(c, 12, 30, on, "#5a4552")
    door(c, 48, 18, 24, "#5a4552")
    c.box(72, 72, 12, 14, YELLOW)
    c.r(74, 76, 8, 1, INK)
    c.r(77, 86, 2, 6, INK)


def fest(c, on):
    body(c, 2, 30, 40, "#9ccbb0", "#76ab8d")
    gable(c, 2, 30, 40, 18, BRICK, BRICK2)
    body(c, 54, 38, 40, "#d99ac0", "#b9769f")
    mansard(c, 54, 38, 40, 13, "#6b6480", "#554f69")
    wins(c, (8, 24), (37, 57), 12, 14, on)
    wins(c, (60, 76), (45, 64), 12, 13, on)
    door(c, 14, 16, 17, WOOD2)
    door(c, 66, 16, 13, WOOD2)
    for i in range(12):
        x = i * 8
        y = 50 + (6 - abs(i - 6)) // 1
        c.line(x, y, x + 8, y + (1 if i < 6 else -1), INK)
        c.poly((RED, YELLOW, TEAL, PINK)[i % 4], (x + 1, y + 1), (x + 6, y + 1), (x + 3, y + 6))
    if on:
        c.paste(parrot("fly"), 39, 66)


def gespraech(c, on):
    body(c, 6, 40, 84, "#f7f3ea", "#d5cdbd")
    c.poly("#7a5aa6", (6, 40), (30, 16), (46, 40), line=INK)
    c.poly("#5d4286", (46, 40), (70, 16), (89, 40), line=INK)
    wins(c, (13, 34), (48,), 16, 30, on, "#7a5aa6")
    c.box(56, 48, 28, 14, "#7a5aa6")
    text(c, 56, 52, "KUNST", WHITE, center=28)
    door(c, 60, 20, 27, "#7a5aa6")


def amt(c, on):
    body(c, 8, 18, 80, "#c9c3b4", "#a79f8e")
    c.box(5, 13, 86, 6, STONE2)
    wins(c, (13, 30, 47, 64), (24, 40, 56), 14, 12, on, STONE3)
    c.box(18, 70, 60, 10, RED)
    text(c, 18, 73, "AMT", WHITE, center=60)
    door(c, 38, 20, 14, STONE2)
    c.r(84, 0, 1, 14, INK)
    c.r(74, 1, 10, 7, "#cfd8e6")
    c.r(74, 4, 10, 2, RED)


def nachbar(c, on):
    body(c, 8, 14, 80, "#c9705a", "#a85244", True)
    c.box(5, 9, 86, 6, BRICK2)
    wins(c, (14, 41, 68), (21, 42), 14, 15, on)
    win(c, 14, 64, 14, 15, on)
    c.box(46, 62, 36, 30, "#5a3340")
    c.r(48, 64, 32, 28, "#7f98a8")
    for x in (56, 70):
        c.disc(x, 86, 5, INK)
        c.disc(x, 86, 3, "#7f98a8")
    c.line(56, 86, 62, 79, RED)
    c.line(62, 79, 70, 86, RED)
    c.line(60, 78, 66, 78, INK)


def plaene(c, on):
    body(c, 10, 38, 76, "#8fc7b5", "#6aa793")
    gable(c, 10, 38, 76, 24, "#4d6a7a", "#3d5664")
    win(c, 41, 21, 14, 14, on)
    wins(c, (18, 41, 64), (43,), 14, 13, on, box=True)
    awning(c, 11, 60, 74, YELLOW2)
    shop(c, 14, 44, on, WHITE)
    door(c, 62, 18, 23, "#32665a")
    c.d.ellipse((2, 78, 18, 82), fill=WHITE, outline=INK)
    c.r(9, 82, 2, 10, INK)


def waere(c, on):
    tree(c, 46, BASE, 30, trunk=36)
    c.r(43, 58, 8, 34, WOOD2)
    c.r(43, 58, 3, 34, WOOD)
    if on:
        c.paste(parrot("sit", True), 60, 34)
        for x, y in ((24, 36), (36, 22), (54, 18), (30, 52), (66, 26)):
            c.disc(x, y, 2, YELLOW)
    c.box(2, 76, 26, 12, WOOD)
    text(c, 2, 80, "BAUM", WHITE, center=26)
    c.r(14, 88, 2, 4, WOOD2)
    for x in range(62, 96, 5):
        c.disc(x + 1, 88, 3, LEAF2, 4)
        c.p(YELLOW if x % 2 else PINK, (x, 86), (x + 2, 89))


def video(c, on):
    body(c, 18, 14, 60, "#6f7fb4", "#55649a")
    wins(c, (24, 41, 58), (34, 50, 66), 13, 12, on, "#2c3358")
    c.box(26, 18, 44, 13, RED if on else "#8a5560")
    text(c, 26, 22, "NEWS", WHITE, center=44)
    door(c, 38, 20, 14, "#2c3358")
    c.r(48, 0, 1, 14, INK)
    c.r(44, 4, 9, 1, INK)
    c.r(45, 8, 7, 1, INK)
    c.disc(48, 1, 1, RED)
    c.poly(WHITE, (66, 12), (74, 3), (78, 10), line=INK)


def versammlung(c, on):
    body(c, 4, 44, 88, BRICK, BRICK2, True)
    c.box(36, 10, 24, 82, BRICK3)
    c.r(55, 11, 4, 80, BRICK)
    c.box(33, 6, 30, 6, STONE3)
    for x in (34, 43, 52):
        c.box(x, 1, 8, 6, STONE3)
    c.disc(48, 24, 7, INK)
    c.disc(48, 24, 6, LIGHT if on else WHITE)
    c.line(48, 24, 48, 20, INK)
    c.line(48, 24, 51, 24, INK)
    wins(c, (9, 22, 63, 76), (50, 70), 11, 15, on)
    win(c, 42, 40, 12, 18, on)
    door(c, 38, 20, 26, WOOD2)


def pruefung(c, on):
    body(c, 6, 30, 84, "#f0e6d2", "#d0c1a4")
    mansard(c, 6, 30, 84, 14, TEAL, "#2b7d78")
    wins(c, (12, 30, 54, 72), (36,), 13, 15, on, TEAL)
    c.box(28, 56, 40, 11, TEAL)
    text(c, 28, 59, "B1", WHITE, center=40)
    wins(c, (12, 72), (62,), 13, 18, on, TEAL)
    door(c, 37, 22, 25, TEAL)
    if on:
        for i in range(18):
            c.r((i * 37 + 5) % 92, (i * 23) % 28, 2, 2, (RED, YELLOW, PINK, BLUE)[i % 4])


BUILDINGS = {"hallo": hallo, "wohnung": wohnung, "fuenf-uhr": fuenf, "broetchen": broetchen, "tee": tee,
             "wo-ist": markt, "wochenende": wochenende, "zug": zug, "sofa": sofa, "arbeit": arbeit,
             "kurs": kurs, "paket": paket, "fest": fest, "gespraech": gespraech, "amt": amt,
             "nachbar": nachbar, "plaene": plaene, "waere": waere, "video": video,
             "versammlung": versammlung, "pruefung": pruefung}


def square(kind):
    """Pracinha que completa a rua quando faltam casas."""
    c = Canvas(W, H)
    if kind:
        tree(c, 26, BASE, 15, trunk=24)
        tree(c, 72, BASE, 11, trunk=18)
        c.box(38, 80, 24, 3, WOOD)
        c.box(38, 74, 24, 3, WOOD)
        c.r(41, 83, 2, 9, INK)
        c.r(57, 83, 2, 9, INK)
    else:
        tree(c, 58, BASE, 17, trunk=28)
        c.r(20, 50, 2, 42, INK)
        c.box(15, 42, 12, 10, LIGHT)
        c.r(17, 39, 8, 3, INK)
        c.r(18, 89, 6, 3, INK)
        for x in range(76, 94, 5):
            c.disc(x + 1, 88, 3, LEAF2, 4)
    return c.img


def draw(name, on):
    c = Canvas(W, H)
    BUILDINGS[name](c, on)
    return c.img
