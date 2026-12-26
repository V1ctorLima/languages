"""Desenha todas as imagens do site em art/. Uso: python build_art.py"""
from pathlib import Path

import buildings
import scenes
from pix import Canvas, bust, parrot, person

OUT = Path(__file__).resolve().parents[2] / "art"
FACE_BG = {"nara": "#ffe9b0", "vogt": "#cfe3c4", "aydin": "#ffd0c4", "brandt": "#c8ebe6", "stein": "#ded0f0",
           "ade": "#ffd9b0", "klein": "#d5e4f2", "jule": "#f7cbd9", "mae": "#c5e8e2"}


def save(img, name):
    path = OUT / name
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.suffix == ".png" and img.getextrema()[3][0] == 255:
        img = img.convert("RGB")
    img.save(path)


def parrot_face(bg):
    c = Canvas(34, 34, bg)
    bird = parrot().img
    c.paste(bird.resize((bird.width * 2, bird.height * 2), 0), 1, 1)
    return c.img


def main():
    for name in scenes.SCENES:
        save(scenes.draw(name), f"cena/{name}.png")
        save(buildings.draw(name, False), f"casa/{name}-0.png")
        save(buildings.draw(name, True), f"casa/{name}-1.png")
    row = Canvas(96, 156)
    buildings.ground(row, 60)
    save(row.img, "rua.png")
    for name, bg in FACE_BG.items():
        save(bust(name, bg).img, f"rosto/{name}.png")
    save(parrot_face("#d8f0c8"), "rosto/kru.png")
    for pose in ("sit", "fly", "sleep"):
        save(parrot(pose).img, f"papagaio-{pose}.png")
    for kind in (0, 1):
        save(buildings.square(kind), f"casa/praca-{kind}.png")
    cast = Canvas(176, 58)
    for i, (name, look, arm) in enumerate((("vogt", 1, None), ("nara", 1, "up"), ("aydin", -1, None),
                                           ("ade", 0, None), ("jule", -1, "up"), ("stein", -1, None))):
        cast.paste(person(name, look, arm=arm), i * 29, 4)
    cast.paste(parrot("fly", True), 46, 0)
    save(cast.img, "turma.png")
    speaker = Canvas(34, 34, "#d5dbe8")
    speaker.box(8, 12, 7, 10, "#5a6690")
    speaker.poly("#5a6690", (14, 13), (22, 6), (22, 28), (14, 21), line="#23202e")
    for x, y, h in ((25, 13, 8), (28, 10, 14)):
        speaker.r(x, y, 1, h, "#23202e")
    save(speaker.img, "rosto/ansage.png")


if __name__ == "__main__":
    main()
