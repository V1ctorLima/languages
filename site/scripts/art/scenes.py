"""Uma ilustração de 192 x 120 por episódio."""
from pix import *

W, H = 192, 120


# ---------- cenário ----------
def cloud(c, x, y, s=1):
    c.disc(x, y, 7 * s, CLOUD, 3 * s)
    c.disc(x + 8 * s, y - 2 * s, 6 * s, CLOUD, 4 * s)
    c.disc(x + 15 * s, y, 6 * s, CLOUD, 3 * s)


def sky(c, top=SKY, low=SKY2, horizon=80):
    c.r(0, 0, W, horizon, top)
    c.r(0, horizon - 26, W, 26, low)
    c.dither(0, horizon - 30, W, 4, low)


def houses(c, base, color="#a9c9d6", dark="#97b9c8"):
    c.r(0, base - 6, W, 18, dark)
    x = 0
    for i, (w, h) in enumerate(((22, 30), (18, 40), (26, 26), (20, 36), (28, 32), (16, 44), (24, 28), (20, 38), (24, 30))):
        c.r(x, base - h, w, h, color if i % 2 else dark)
        if i % 3 == 0:
            c.poly(color if i % 2 else dark, (x, base - h), (x + w // 2, base - h - 9), (x + w - 1, base - h))
        x += w


def tree(c, x, base, r=13, leaf=LEAF, dark=LEAF2, light=LEAF3, trunk=16):
    c.r(x - 2, base - trunk, 5, trunk, WOOD2)
    c.r(x - 2, base - trunk, 2, trunk, WOOD)
    cy = base - trunk - r + 4
    for dx, dy, rr in ((0, 0, r), (-r + 3, 4, r - 5), (r - 3, 4, r - 5)):
        c.disc(x + dx, cy + dy, rr, dark)
    for dx, dy, rr in ((-1, -2, r - 1), (-r + 2, 2, r - 6), (r - 4, 2, r - 6)):
        c.disc(x + dx, cy + dy, rr, leaf)
    c.disc(x - r // 3, cy - r // 2, max(2, r // 3), light)
    c.dither(x + 2, cy + r // 3, r - 3, r // 2, dark, 3)


def room(c, wall, wall2, floor, floor2, base=88):
    c.r(0, 0, W, base, wall)
    for x in range(0, W, 16):
        c.r(x, 0, 1, base - 4, wall2)
    c.r(0, base - 5, W, 5, wall2)
    c.r(0, base, W, H - base, floor)
    for y in range(base, H, 8):
        c.r(0, y, W, 1, floor2)
    for i, y in enumerate(range(base, H, 8)):
        for x in range((i % 2) * 20, W, 40):
            c.r(x, y, 1, 8, floor2)


def window(c, x, y, w, h, frame=WHITE, sky_c=SKY, night=False):
    c.box(x, y, w, h, frame)
    c.r(x + 3, y + 3, w - 6, h - 6, sky_c)
    if night:
        c.p(WHITE, (x + 7, y + 8), (x + w - 9, y + 6), (x + w // 2 + 5, y + 14))
        c.disc(x + w - 11, y + 12, 4, "#f6efc5")
        c.disc(x + w - 9, y + 11, 3, sky_c)
    else:
        c.disc(x + 10, y + h - 9, 4, CLOUD, 2)
        c.disc(x + 16, y + h - 10, 4, CLOUD, 3)
    c.r(x + w // 2 - 1, y + 3, 2, h - 6, frame)
    c.r(x + 3, y + h // 2 - 1, w - 6, 2, frame)
    c.box(x - 2, y + h - 1, w + 4, 4, frame)


def plant(c, x, base):
    c.box(x, base - 9, 10, 9, "#c96a4a")
    for dx, dy in ((-2, -18), (4, -22), (9, -17), (2, -15), (7, -13)):
        c.disc(x + 1 + dx, base + dy, 3, LEAF, 4)
        c.p(LEAF3, (x + dx, base + dy - 1))


def table(c, x, base, w, h, top=WOOD3, leg=WOOD2):
    c.box(x, base - h, w, 4, top)
    c.r(x + 3, base - h + 4, 3, h - 4, leg)
    c.r(x + w - 6, base - h + 4, 3, h - 4, leg)


def picture(c, x, y, w, h, kind=0):
    c.box(x, y, w, h, YELLOW2)
    c.r(x + 2, y + 2, w - 4, h - 4, ("#cfe7ef", "#f3d9c0", "#e7dcf2")[kind % 3])
    if kind % 3 == 0:
        c.poly(GRASS2, (x + 2, y + h - 3), (x + w // 2, y + 5), (x + w - 3, y + h - 3))
    elif kind % 3 == 1:
        c.disc(x + w // 2, y + h // 2, min(w, h) // 4, RED)
    else:
        c.r(x + 4, y + 5, w // 3, h - 9, PURPLE)
        c.disc(x + w - 7, y + 7, 3, YELLOW)


def lamp(c, x, y, h=16):
    c.r(x, 0, 1, y, INK)
    c.poly(YELLOW2, (x - 7, y + 7), (x - 3, y), (x + 3, y), (x + 7, y + 7), line=INK)
    c.r(x - 2, y + 8, 5, 2, LIGHT)


def crowd(c, base, colors, x0=0, step=13, w=W):
    """Público de costas, em fileiras."""
    hair = ("#3b2430", "#8f5637", "#d8ab55", "#1d161c", "#a9a7b5", "#b5472f")
    for i, x in enumerate(range(x0, w, step)):
        y = base + (i * 7 % 5)
        c.disc(x + 6, y + 14, 8, INK, 9)
        c.disc(x + 6, y + 14, 7, colors[i % len(colors)], 8)
        c.disc(x + 6, y, 5, INK, 6)
        c.disc(x + 6, y, 4, hair[(i * 5 + 2) % 6], 5)


def street(c, base=92):
    c.r(0, base, W, H - base, WALK)
    for x in range(-6, W, 24):
        c.r(x, base, 1, 14, WALK2)
    c.r(0, base + 13, W, 2, WALK2)
    c.r(0, base + 15, W, H - base - 15, ROAD)
    for x in range(8, W, 36):
        c.r(x, base + 21, 16, 2, "#d9d5cd")


# ---------- cenas ----------
def hallo(c):
    c.r(0, 0, W, 92, "#f0c987")
    for y in range(0, 92, 10):
        c.r(0, y, W, 1, "#dfb06a")
    for x in (12, 150):
        window(c, x, 12, 30, 40, sky_c=GLASS)
        c.r(x - 7, 12, 6, 40, "#4d8f7b")
        c.r(x + 31, 12, 6, 40, "#4d8f7b")
        for i in range(x - 2, x + 32, 6):
            c.disc(i, 50, 2, RED)
            c.disc(i + 3, 52, 2, LEAF)
    c.box(72, 14, 48, 78, STONE3)
    c.box(77, 22, 38, 70, "#3d2f3a")
    c.r(78, 80, 36, 12, "#5a4552")
    c.box(77, 22, 12, 70, "#3f7d68")
    c.box(80, 30, 6, 20, "#32665a")
    c.box(80, 56, 6, 26, "#32665a")
    c.box(90, 3, 13, 10, BLUE)
    text(c, 90, 6, "8", WHITE, center=13)
    street(c)
    c.r(68, 92, 56, 4, STONE)
    c.paste(person("vogt", 1, arm="up"), 88, 42)
    c.paste(person("nara", -1, arm="up"), 128, 50)
    c.box(158, 82, 16, 21, "#b5472f")
    c.r(160, 86, 12, 1, "#8f3527")
    c.r(160, 97, 12, 1, "#8f3527")
    c.r(163, 77, 1, 5, INK)
    c.r(168, 77, 1, 5, INK)
    c.r(163, 76, 6, 1, INK)
    plant(c, 54, 100)


def wohnung(c):
    room(c, "#f2e3c4", "#e2cda3", "#c98f5c", "#a87145")
    window(c, 18, 14, 48, 52)
    c.poly("#dba671", (24, 90), (68, 90), (96, 119), (40, 119))
    c.r(100, 18, 2, 22, "#d6bf93")
    c.box(150, 20, 28, 68, "#fdf6e6")
    c.r(171, 54, 3, 3, YELLOW2)
    c.r(120, 0, 1, 16, INK)
    c.disc(120, 18, 3, LIGHT)
    c.poly("#d9a96c", (36, 78), (30, 70), (48, 72), (52, 78), line=INK)
    c.poly("#d9a96c", (84, 78), (92, 69), (74, 72), (70, 78), line=INK)
    c.r(50, 74, 22, 6, "#6b452e")
    c.paste(parrot(), 53, 62)
    c.box(36, 78, 49, 28, "#c8935a")
    c.r(58, 79, 5, 26, "#e3bd86")
    c.poly(INK, (72, 95), (74, 91), (76, 95))
    c.poly(INK, (78, 95), (80, 91), (82, 95))
    c.paste(person("nara", -1, arm="up"), 112, 56)


def fuenf(c):
    room(c, "#46518a", "#3b4577", "#5a4a68", "#4b3d59")
    window(c, 20, 10, 46, 46, frame="#8f9ac4", sky_c="#1f2550", night=True)
    picture(c, 92, 16, 26, 20, 0)
    c.box(26, 58, 6, 48, WOOD2)
    c.box(148, 66, 6, 40, WOOD2)
    c.box(30, 82, 120, 18, "#d9dcef")
    c.box(34, 72, 30, 12, WHITE)
    c.paste(_head("nara", "closed"), 38, 57)
    c.box(62, 76, 88, 22, "#c9543f")
    for x in range(66, 146, 14):
        c.r(x, 78, 6, 18, "#de7a5c")
    c.paste(parrot("fly"), 74, 50)
    for x, y in ((94, 48), (98, 44), (102, 50)):
        c.r(x, y, 2, 2, YELLOW)
    c.box(158, 84, 26, 22, WOOD)
    c.r(169, 94, 4, 2, YELLOW)
    c.box(161, 70, 20, 14, "#2a1f2b")
    text(c, 161, 74, "5:00", "#ff6b5e", center=20)


def _head(name, eyes="open"):
    p = person(name, 1, eyes=eyes)
    return p.img.crop((3, 4, 27, 21))


def broetchen(c):
    room(c, "#f6d9a8", "#e8c283", "#b5694a", "#93503a")
    for y in (14, 36):
        c.box(8, y + 14, 112, 4, WOOD)
        for x in range(12, 112, 12):
            k = (x // 12 + y) % 3
            if k == 0:
                c.disc(x + 4, y + 10, 5, INK, 4)
                c.disc(x + 4, y + 10, 4, "#d98d3f", 3)
                c.p("#f3c988", (x + 2, y + 9), (x + 4, y + 8), (x + 6, y + 9))
            elif k == 1:
                c.box(x, y + 4, 10, 10, "#b8692f")
                c.r(x + 2, y + 6, 6, 1, "#eeb873")
                c.r(x + 2, y + 9, 6, 1, "#eeb873")
            else:
                c.r(x + 2, y, 5, 14, INK)
                c.r(x + 3, y + 1, 3, 12, "#e0a050")
    c.box(132, 14, 50, 26, "#33413c")
    text(c, 132, 18, "BROT", "#f3efe0", center=50)
    text(c, 132, 28, "0,80 €", YELLOW, center=50)
    c.paste(person("aydin", 1, arm="out"), 58, 38)
    c.box(0, 78, 122, 32, "#e9e2d2")
    c.box(0, 74, 124, 6, WOOD3)
    c.r(6, 86, 108, 18, "#c4e3e8")
    for x in range(10, 108, 16):
        c.r(x, 96, 12, 7, "#8a4a35")
        c.r(x, 94, 12, 3, PINK if x % 32 else WHITE)
        c.disc(x + 6, 92, 1, RED)
    c.box(90, 62, 15, 13, "#e8c994")
    c.disc(94, 62, 3, "#d98d3f", 2)
    c.disc(100, 61, 3, "#d98d3f", 2)
    c.paste(person("nara", -1), 138, 62)
    c.paste(parrot("sit", True), 154, 66)


def tee(c):
    room(c, "#d9efe9", "#c1e0d8", "#a8c4c8", "#93b1b7")
    c.box(14, 12, 30, 44, WHITE)
    for i, row in enumerate(("E", "F P", "T O Z", "L P E D")):
        text(c, 14, 17 + i * 9, row, INK, center=30)
    window(c, 128, 12, 42, 42)
    c.box(60, 20, 34, 24, "#54b3ae")
    c.disc(72, 29, 4, WHITE)
    c.disc(80, 29, 4, WHITE)
    c.poly(WHITE, (68, 31), (84, 31), (76, 40))
    c.box(104, 82, 66, 12, "#f7fbf8")
    c.r(108, 94, 4, 14, STONE2)
    c.r(162, 94, 4, 14, STONE2)
    c.paste(person("nara", -1, "sit", eyes="closed"), 122, 50)
    c.r(135, 71, 14, 4, RED)
    c.r(136, 74, 4, 9, "#b0272f")
    c.paste(parrot("sleep", True), 152, 70)
    c.paste(person("brandt", 1, arm="out"), 66, 56)
    c.box(22, 84, 20, 22, WHITE)
    c.box(26, 74, 11, 10, "#f0b64a")
    c.r(27, 72, 9, 3, WOOD2)
    c.box(10, 78, 9, 8, WHITE)
    c.r(12, 74, 1, 3, STONE)
    c.r(15, 73, 1, 3, STONE)
    c.box(6, 86, 17, 20, WHITE)


def _stall(c, x, base, w, a, b):
    c.r(x + 3, base - 44, 3, 44, WOOD2)
    c.r(x + w - 6, base - 44, 3, 44, WOOD2)
    c.box(x, base - 22, w, 22, WOOD)
    for i in range(x + 4, x + w - 4, 9):
        c.r(i, base - 18, 1, 16, WOOD2)
    c.r(x - 3, base - 54, w + 6, 13, INK)
    for i, sx in enumerate(range(x - 2, x + w + 2, 8)):
        width = min(8, x + w + 2 - sx)
        c.r(sx, base - 53, width, 10, a if i % 2 else b)
        c.r(sx + 1, base - 43, width - 2, 2, a if i % 2 else b)


def _fruit(c, x, y, w, color, light):
    for j in range(3):
        for i in range(x + j * 3, x + w - j * 3 - 4, 6):
            c.disc(i + 3, y - j * 4, 3, INK)
            c.disc(i + 3, y - j * 4, 2, color)
            c.p(light, (i + 2, y - j * 4 - 1))


def markt(c):
    sky(c)
    cloud(c, 18, 16)
    cloud(c, 140, 22)
    houses(c, 84)
    c.box(82, 30, 30, 58, STONE3)
    c.poly(BRICK, (80, 30), (97, 2), (113, 30), line=INK)
    c.disc(97, 44, 7, INK)
    c.disc(97, 44, 6, WHITE)
    c.line(97, 44, 97, 40, INK)
    c.line(97, 44, 100, 44, INK)
    c.r(94, 66, 7, 22, "#5a4552")
    c.r(0, 86, W, 34, "#d8cbb2")
    c.dither(0, 90, W, 30, "#c4b598", 5)
    _stall(c, 10, 104, 62, RED, WHITE)
    _fruit(c, 12, 80, 58, "#d8343a", "#ffb0a0")
    c.paste(parrot(), 32, 52)
    c.box(52, 60, 20, 11, WHITE)
    text(c, 52, 63, "2 €", RED, center=20)
    _stall(c, 128, 98, 54, TEAL, WHITE)
    _fruit(c, 130, 74, 26, "#f0a030", "#ffe0a0")
    _fruit(c, 156, 74, 26, "#6db04e", "#c6ea9c")
    c.paste(person("nara", -1, arm="up"), 88, 60)


def wochenende(c):
    sky(c, "#f7a96b", "#ffd49a", 74)
    c.disc(150, 58, 15, "#fff0b8")
    houses(c, 76, "#c98a78", "#bb7c70")
    c.r(0, 74, W, 46, GRASS)
    c.dither(0, 76, W, 5, GRASS2)
    c.dither(0, 100, W, 20, GRASS2, 6)
    tree(c, 18, 82, 17, trunk=22)
    tree(c, 178, 80, 13)
    c.poly("#d8545a", (54, 96), (140, 96), (154, 114), (40, 114), line=INK)
    for x in range(60, 140, 14):
        c.line(x, 97, x - 6, 113, "#f1a1a0")
    c.r(48, 104, 98, 1, "#f1a1a0")
    c.paste(person("nara", 1, "sit"), 62, 54)
    c.paste(person("ade", -1, "sit"), 112, 54)
    c.paste(person("jule", 1, arm="up"), 34, 44)
    c.disc(166, 84, 9, INK, 5)
    c.disc(166, 83, 8, "#4a4957", 4)
    c.r(159, 81, 15, 2, "#ff8a3c")
    c.r(160, 88, 2, 16, INK)
    c.r(171, 88, 2, 16, INK)
    for x, y in ((163, 72), (167, 66), (164, 60)):
        c.disc(x, y, 2, "#e8d8d0")
    c.paste(parrot(), 92, 86)
    c.box(107, 98, 13, 7, "#6b3a26")
    c.r(111, 99, 1, 5, "#8d5438")


def zug(c):
    sky(c, "#a9d8ea", "#d7eff2", 60)
    c.poly("#7a8796", (0, 0), (W, 0), (W, 8), (0, 20))
    for x in range(10, W, 34):
        c.line(x, 18 - x // 16, x + 17, 2, "#606c7b", 2)
    houses(c, 62, "#b5cdd2", "#a5c0c7")
    c.r(0, 30, 150, 54, INK)
    c.r(0, 31, 148, 52, "#f4f4f2")
    c.poly(INK, (148, 30), (176, 58), (178, 83), (148, 83))
    c.poly("#f4f4f2", (147, 31), (174, 58), (176, 82), (147, 82))
    c.poly(GLASS2, (150, 38), (166, 55), (150, 55))
    c.r(0, 62, 175, 6, RED)
    for x in range(4, 140, 24):
        c.box(x, 38, 18, 18, GLASS)
        c.line(x + 4, 52, x + 11, 41, "#c9e8ee")
    c.box(100, 36, 16, 46, "#e2e2de")
    c.r(103, 40, 10, 16, GLASS)
    c.r(0, 84, W, 6, "#3d3b48")
    c.r(0, 90, W, 30, "#cfc8bb")
    c.r(0, 90, W, 2, WHITE)
    for x in range(0, W, 16):
        c.r(x, 98, 1, 22, "#b7ae9f")
    c.r(150, 8, 2, 12, INK)
    c.box(118, 12, 66, 13, NAVY)
    text(c, 118, 16, "HAMBURG +30", YELLOW, center=66)
    c.box(38, 92, 62, 5, WOOD)
    c.box(38, 78, 62, 5, WOOD)
    c.r(42, 97, 3, 12, INK)
    c.r(93, 97, 3, 12, INK)
    c.paste(person("nara", 1, "sit", eyes="closed"), 50, 57)
    c.paste(parrot("fly", True), 86, 60)
    text(c, 45, 58, "Z", INK)
    text(c, 39, 49, "Z", INK)
    c.box(24, 94, 13, 16, "#b5472f")


def sofa(c):
    room(c, "#cfe3d2", "#b8d2be", "#c98f5c", "#a87145")
    window(c, 112, 10, 54, 46)
    picture(c, 24, 14, 34, 24, 2)
    c.d.ellipse((51, 97, 179, 116), fill="#e8a35c")
    c.d.ellipse((62, 100, 168, 113), fill="#f3d4a0")
    c.box(96, 58, 82, 28, "#3f7fae")
    c.box(92, 70, 12, 32, "#336a94")
    c.box(170, 70, 12, 32, "#336a94")
    c.box(103, 80, 68, 16, "#5c9cc9")
    c.r(136, 81, 1, 14, "#336a94")
    c.r(98, 102, 3, 4, INK)
    c.r(174, 102, 3, 4, INK)
    c.box(146, 68, 20, 16, YELLOW)
    c.paste(parrot("sleep", True), 130, 69)
    c.paste(person("vogt", 1), 26, 54)
    c.paste(person("nara", 1, arm="out"), 58, 56)
    lamp(c, 78, 18)


def arbeit(c):
    room(c, "#e6dcef", "#d5c6e3", "#8d7a9c", "#79678a")
    for i, x in enumerate((8, 44)):
        picture(c, x, 12, 28, 24, i)
    window(c, 140, 10, 40, 44)
    c.box(84, 14, 40, 52, WOOD)
    for y in (17, 33, 49):
        c.r(86, y, 36, 14, "#6b452e")
        for i, x in enumerate(range(88, 118, 5)):
            c.r(x, y + 2 + i % 3, 4, 12 - i % 3, (RED, TEAL, YELLOW, BLUE2, PINK)[(i + y) % 5])
    c.paste(person("nara", -1, "sit"), 118, 50)
    c.box(66, 74, 60, 4, WOOD3)
    c.box(66, 78, 6, 32, WOOD2)
    c.box(120, 78, 6, 32, WOOD2)
    c.box(82, 58, 24, 15, "#33313f")
    c.r(84, 60, 20, 11, "#9bd3e6")
    c.r(92, 73, 4, 2, INK)
    c.paste(parrot(), 86, 94)
    for x, y in ((76, 107), (81, 109), (102, 108), (107, 106)):
        c.disc(x, y, 1, "#a8683a")
    c.paste(person("stein", 1, arm="up"), 26, 58)
    plant(c, 164, 106)


def kurs(c):
    room(c, "#f7e6b5", "#ead393", "#b98a63", "#9d7150")
    c.box(48, 8, 100, 46, WOOD)
    c.r(51, 11, 94, 40, "#2f5a4c")
    text(c, 51, 16, "GUT", "#e9f3ea", center=94)
    text(c, 51, 26, "BESSER", "#e9f3ea", center=94)
    text(c, 51, 36, "AM BESTEN", YELLOW, center=94)
    window(c, 158, 12, 28, 36)
    c.disc(24, 22, 10, INK)
    c.disc(24, 22, 9, WHITE)
    c.line(24, 22, 24, 16, INK)
    c.line(24, 22, 28, 24, INK)
    c.paste(person("ade", -1, arm="up"), 22, 42)
    c.paste(person("nara", -1, "sit"), 86, 56)
    c.paste(person("gast", -1, "sit"), 142, 56)
    for x in (68, 124):
        c.box(x, 82, 34, 4, WOOD3)
        c.r(x + 3, 86, 3, 24, WOOD2)
        c.r(x + 28, 86, 3, 24, WOOD2)
        c.box(x + 14, 79, 12, 3, WHITE)
    c.paste(parrot("sit", True), 68, 66)


def paket(c):
    room(c, "#ffd84f", "#f2bf2e", "#8f8c98", "#7a7784")
    c.box(10, 10, 78, 44, "#5a4552")
    for y in range(12, 50, 13):
        for x in range(12, 84, 15):
            c.box(x, y, 14, 12, ("#c8935a", "#f4efe2", "#dba96f")[(x + y) % 3])
    c.box(104, 12, 76, 18, WHITE)
    text(c, 104, 18, "POST", RED, center=76)
    c.disc(116, 21, 3, YELLOW2)
    c.disc(168, 21, 3, YELLOW2)
    c.paste(person("klein", 1, arm="out"), 48, 38)
    c.box(0, 80, 110, 30, "#b5472f")
    c.box(0, 75, 114, 6, WOOD3)
    c.box(80, 48, 34, 28, "#c8935a")
    c.r(94, 49, 6, 26, "#e8c994")
    c.poly(INK, (104, 70), (107, 64), (110, 70))
    c.paste(person("nara", -1, arm="out"), 124, 58)
    c.paste(parrot("sit", True), 142, 62)
    plant(c, 172, 108)


def fest(c):
    sky(c, "#4a3f7f", "#d8708a", 82)
    c.p(WHITE, (12, 8), (40, 14), (90, 6), (130, 12), (176, 7), (160, 22), (66, 20))
    houses(c, 84, "#6a4f86", "#5d4578")
    for x in range(6, W, 22):
        c.r(x, 60 + x % 3 * 4, 4, 5, LIGHT)
    c.r(0, 84, W, 36, "#5b4a68")
    c.box(38, 30, 116, 5, WOOD2)
    c.r(40, 35, 4, 52, WOOD2)
    c.r(148, 35, 4, 52, WOOD2)
    for x in range(44, 148, 13):
        c.r(x, 35, 13, 44, "#b03d49" if (x // 13) % 2 else "#c9543f")
    c.box(34, 78, 124, 14, WOOD)
    c.r(36, 80, 120, 2, WOOD3)
    for i, x in enumerate(range(0, W, 12)):
        y = 16 + abs(x - 96) * -8 // 96 + 8
        c.line(x, y, x + 12, y, INK)
        c.disc(x + 6, y + 3, 2, (YELLOW, RED, TEAL, PINK)[i % 4])
    c.poly("#fbe6a8", (84, 36), (104, 36), (118, 78), (70, 78))
    c.r(101, 57, 1, 21, INK)
    c.r(97, 78, 9, 1, INK)
    c.disc(101, 55, 2, INK)
    c.paste(parrot("fly"), 80, 52)
    c.paste(person("jule", 1, arm="out"), 48, 30)
    c.disc(134, 70, 8, INK, 7)
    c.disc(134, 70, 7, RED, 6)
    c.r(127, 66, 15, 3, WHITE)
    crowd(c, 98, ("#ffc93c", "#5b8a57", "#d8545a", "#3aa39a", "#a9cbe8"), 2)


def gespraech(c):
    room(c, "#dfe8ee", "#c9d6e0", "#7d5a48", "#6a4a3b")
    picture(c, 12, 12, 44, 34, 0)
    picture(c, 70, 10, 26, 38, 1)
    c.paste(person("stein", 1, "sit"), 34, 50)
    c.box(66, 78, 62, 4, WOOD3)
    c.box(70, 82, 54, 28, WOOD)
    c.r(74, 86, 46, 20, WOOD2)
    c.box(78, 75, 16, 3, WHITE)
    c.box(110, 68, 8, 10, "#9bd3e6")
    nara = dict(PEOPLE["nara"])
    PEOPLE["nara"] = dict(nara, top=BLUE, top2=BLUE2, legs="#34313f")
    c.paste(person("nara", -1, "sit"), 128, 50)
    PEOPLE["nara"] = nara
    c.box(154, 14, 34, 76, "#3d2f3a")
    c.poly("#f4efe2", (154, 14), (164, 20), (164, 96), (154, 89), line=INK)
    c.r(161, 56, 2, 3, YELLOW2)
    c.paste(parrot("fly", True), 168, 46)


def amt(c):
    room(c, "#cbd8c4", "#b5c6ad", "#9a96a3", "#85818f")
    c.box(8, 10, 46, 26, NAVY)
    text(c, 8, 15, "NR", "#9fb0e8", center=46)
    text(c, 8, 24, "47", YELLOW, center=46)
    for i in range(3):
        c.box(68 + i * 18, 10, 17, 40, "#a7a3ae")
        for y in (14, 27, 38):
            c.r(71 + i * 18, y, 11, 8, "#c9c5cf")
            c.r(75 + i * 18, y + 3, 3, 1, INK)
    c.paste(person("klein", 1, arm="out"), 40, 42)
    c.box(14, 80, 92, 30, "#8f7a66")
    c.box(10, 76, 100, 5, "#c2ab91")
    c.box(84, 70, 20, 5, "#7fb0ea")
    c.box(18, 50, 14, 26, WHITE)
    for y in range(52, 76, 3):
        c.r(19, y, 12, 1, STONE)
    c.paste(person("nara", -1), 116, 58)
    c.paste(parrot("fly"), 134, 46)
    c.box(162, 78, 24, 4, BLUE)
    c.box(182, 56, 4, 24, BLUE)
    c.r(164, 82, 2, 24, INK)
    c.r(183, 82, 2, 24, INK)
    c.box(146, 14, 34, 20, WHITE)
    text(c, 146, 18, "BITTE", RED, center=34)
    text(c, 146, 26, "RUHE", RED, center=34)


def nachbar(c):
    room(c, "#e9c9c0", "#dab3a8", "#8a5a48", "#754a3b")
    c.box(116, 8, 48, 86, "#3d2f3a")
    c.r(118, 10, 44, 80, "#6e5a78")
    c.box(150, 8, 14, 86, "#f4efe2")
    c.r(152, 52, 3, 4, YELLOW2)
    c.paste(person("jule", -1, arm="up"), 122, 42)
    c.disc(134, 82, 11, INK, 9)
    c.disc(134, 82, 10, RED, 8)
    c.r(124, 76, 21, 3, WHITE)
    c.r(124, 86, 21, 3, WHITE)
    c.paste(person("nara", 1), 84, 52)
    c.box(10, 62, 60, 24, "#3f7fae")
    c.box(6, 72, 10, 32, "#336a94")
    c.box(64, 72, 10, 32, "#336a94")
    c.box(15, 82, 50, 16, "#5c9cc9")
    c.paste(parrot(), 36, 67)
    c.line(28, 70, 36, 78, WOOD3)
    c.line(52, 70, 46, 78, WOOD3)
    picture(c, 24, 14, 32, 24, 1)
    for x, y in ((58, 52), (66, 46), (22, 50)):
        c.r(x, y - 6, 1, 7, INK)
        c.r(x - 2, y, 3, 2, INK)
        c.r(x, y - 6, 3, 1, INK)
    c.box(172, 40, 12, 9, PAPER)


def plaene(c):
    sky(c, horizon=76)
    cloud(c, 120, 14)
    tree(c, 158, 80, 16)
    tree(c, 186, 82, 12)
    c.r(0, 78, W, 42, "#d8cbb2")
    c.dither(120, 78, 72, 6, GRASS2)
    c.r(120, 74, 72, 5, GRASS)
    c.box(0, 0, 112, 84, "#4d8f7b")
    c.box(6, 26, 62, 44, "#f6e3b4")
    c.r(8, 28, 58, 40, LIGHT)
    for x in (24, 46):
        c.r(x, 28, 2, 40, "#4d8f7b")
    c.box(78, 26, 24, 58, "#32665a")
    c.r(82, 30, 16, 24, LIGHT)
    text(c, 0, 5, "CAFÉ".replace("É", "E"), WHITE, center=112)
    c.r(0, 13, 116, 13, INK)
    for i, x in enumerate(range(0, 114, 10)):
        c.r(x, 14, 10, 9, RED if i % 2 else WHITE)
        c.r(x + 1, 23, 8, 2, RED if i % 2 else WHITE)
    c.paste(person("nara", 1, "sit"), 22, 60)
    c.paste(person("jule", -1, "sit"), 76, 60)
    c.d.ellipse((47, 84, 79, 91), fill=WHITE, outline=INK)
    c.r(62, 91, 3, 20, INK)
    c.box(54, 78, 7, 7, YELLOW)
    c.box(68, 78, 7, 7, TEAL)
    c.paste(person("vogt", -1, arm="out"), 134, 58)
    c.box(118, 74, 20, 14, PAPER)
    c.r(120, 76, 16, 2, INK)
    for y in (80, 83, 86):
        c.r(120, y, 7, 1, STONE2)
        c.r(129, y, 7, 1, STONE2)
    c.paste(parrot(), 104, 94)


def waere(c):
    sky(c, horizon=78)
    cloud(c, 14, 14)
    houses(c, 78)
    c.r(0, 76, W, 44, GRASS)
    c.dither(0, 78, W, 4, GRASS2)
    c.dither(0, 104, W, 16, GRASS2, 6)
    c.r(92, 40, 14, 54, INK)
    c.r(93, 40, 12, 53, WOOD2)
    c.r(93, 40, 5, 53, WOOD)
    c.poly(WOOD2, (88, 94), (93, 84), (105, 84), (111, 94))
    for x, y, r in ((98, 24, 26), (68, 32, 16), (130, 32, 16), (84, 14, 18), (116, 14, 18)):
        c.disc(x, y, r, LEAF2, r * 3 // 4)
    for x, y, r in ((95, 20, 23), (66, 29, 13), (127, 29, 13), (82, 11, 15), (114, 11, 15)):
        c.disc(x, y, r, LEAF, r * 3 // 4)
    for x, y in ((74, 20), (90, 10), (112, 14), (126, 26), (98, 26), (64, 30)):
        c.disc(x, y, 4, LEAF3, 2)
    c.paste(parrot("sit", True), 122, 34)
    c.paste(person("jule", 1, arm="up"), 40, 60)
    c.paste(person("vogt", 1), 12, 58)
    c.paste(person("nara", 1, arm="out"), 68, 62)
    c.box(92, 82, 5, 8, INK)
    c.paste(person("aydin", -1), 126, 60)
    c.paste(person("ade", -1), 156, 58)
    for x, y in ((8, 112), (60, 116), (112, 112), (150, 115), (184, 110)):
        c.disc(x, y, 1, PINK)
        c.p(YELLOW, (x, y))
    c.disc(110, 108, 5, "#6b452e", 3)
    c.r(114, 108, 3, 2, "#d9a06a")
    c.p(INK, (115, 107))


def video(c):
    room(c, "#2f3a5c", "#283150", "#45425a", "#38354a")
    c.box(10, 8, 74, 48, INK)
    c.r(13, 11, 68, 42, SKY)
    c.r(13, 40, 68, 13, GRASS)
    big = parrot().img.resize((32, 34), 0)
    c.paste(big, 26, 16)
    c.poly(WHITE, (62, 24), (74, 31), (62, 38))
    text(c, 92, 12, "500 000", WHITE)
    for i, x in enumerate((94, 105, 116)):
        c.disc(x, 26, 2, RED)
        c.disc(x + 4, 26, 2, RED)
        c.poly(RED, (x - 2, 27), (x + 6, 27), (x + 2, 32))
    c.poly("#5a6690", (150, 0), (168, 0), (192, 60), (120, 60))
    c.box(150, 0, 18, 8, INK)
    c.paste(person("nara", 1, "sit"), 58, 58)
    c.box(52, 92, 22, 14, "#b5472f")
    c.paste(person("presse", -1, "sit"), 118, 58)
    c.box(128, 92, 22, 14, "#b5472f")
    c.box(90, 90, 22, 4, WOOD3)
    c.r(99, 94, 4, 16, WOOD2)
    c.paste(parrot("fly", True), 100, 60)
    c.box(98, 80, 4, 8, "#9a96a3")
    c.box(160, 56, 22, 16, "#1d1a26")
    c.box(153, 60, 8, 8, GLASS2)
    c.p(RED, (178, 59), (179, 59))
    c.line(170, 72, 162, 110, INK, 2)
    c.line(171, 72, 182, 110, INK, 2)


def versammlung(c):
    c.r(0, 0, W, H, "#8a5a48")
    for x in range(0, W, 12):
        c.r(x, 0, 1, 70, "#754a3b")
    c.r(0, 0, W, 8, "#6a4335")
    for x in (10, 158):
        c.box(x, 14, 24, 46, "#f4efe2")
        c.r(x + 3, 17, 18, 40, "#6f8ea5")
        for i in range(0, 40, 6):
            c.p("#c9dbe6", (x + 6 + i % 9, 19 + i), (x + 14 - i % 7, 22 + i))
    c.box(50, 10, 92, 22, WHITE)
    text(c, 50, 14, "UNSER PARK", GRASS2, center=92)
    text(c, 50, 23, "BLEIBT!", RED, center=92)
    c.box(30, 72, 132, 16, WOOD)
    c.r(32, 74, 128, 2, WOOD3)
    c.paste(person("klein", 1, arm="out"), 50, 24)
    c.box(44, 54, 32, 20, WOOD2)
    c.box(41, 50, 38, 5, WOOD3)
    c.paste(person("nara", -1, arm="up"), 98, 22)
    for i in range(7):
        c.box(128, 68 - i * 4, 22, 5, WHITE)
    c.paste(parrot(), 131, 28)
    c.r(0, 88, W, 32, "#4d3a48")
    crowd(c, 92, ("#5b8a57", "#d8545a", "#ee8a3c", "#34313f", "#3aa39a", "#a9cbe8"), -2)
    crowd(c, 108, ("#7a5aa6", "#ffc93c", "#a9cbe8", "#d8545a"), 5)


def pruefung(c):
    sky(c, "#ffcf8f", "#ffe9c2", 80)
    houses(c, 84, "#e3b58d", "#d9a67f")
    c.r(0, 0, 66, 92, "#f0c987")
    for y in range(0, 92, 10):
        c.r(0, y, 66, 1, "#dfb06a")
    c.box(14, 16, 40, 76, STONE3)
    c.box(19, 24, 30, 68, "#3f7d68")
    c.r(23, 30, 22, 24, "#32665a")
    c.box(27, 4, 13, 10, BLUE)
    text(c, 27, 7, "8", WHITE, center=13)
    c.box(56, 48, 9, 13, YELLOW)
    street(c)
    tree(c, 176, 92, 13)
    c.paste(person("vogt", 1, arm="up"), 44, 50)
    c.paste(person("nara", 0, arm="up"), 82, 50)
    c.box(99, 44, 22, 15, WHITE)
    c.r(102, 48, 15, 1, STONE2)
    c.r(102, 51, 11, 1, STONE2)
    c.disc(115, 55, 2, RED)
    c.paste(person("aydin", -1, arm="up"), 120, 50)
    c.paste(person("jule", -1, arm="up"), 146, 52)
    c.paste(parrot("fly"), 92, 22)
    for i in range(46):
        x, y = (i * 47 + 9) % 124 + 66, (i * 29 + 5) % 62
        c.r(x, y, 2, 2, (RED, YELLOW, TEAL, PINK, BLUE)[i % 5])


SCENES = {"hallo": hallo, "wohnung": wohnung, "fuenf-uhr": fuenf, "broetchen": broetchen, "tee": tee,
          "wo-ist": markt, "wochenende": wochenende, "zug": zug, "sofa": sofa, "arbeit": arbeit, "kurs": kurs,
          "paket": paket, "fest": fest, "gespraech": gespraech, "amt": amt, "nachbar": nachbar,
          "plaene": plaene, "waere": waere, "video": video, "versammlung": versammlung, "pruefung": pruefung}


def draw(name):
    c = Canvas(W, H, INK)
    SCENES[name](c)
    return c.img
