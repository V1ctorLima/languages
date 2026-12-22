#!/usr/bin/env python3
"""Gera o ícone adaptativo (vetor) a partir de uma grade de pixel art.
Uso: python3 scripts/make_icon.py B"""
import json, sys, pathlib
root = pathlib.Path(__file__).resolve().parent.parent
grids = json.loads((root / "scripts/logo-grids.json").read_text())
key = sys.argv[1] if len(sys.argv) > 1 else "B"
grid, pal = grids[key], grids["P"]
n = len(grid)
cell = 66 / n          # dentro da zona segura de 108dp
off = (108 - 66) / 2

def paths(color_filter):
    out = {}
    for y, row in enumerate(grid):
        x = 0
        while x < len(row):
            c = row[x]
            if c == "." or not color_filter(c):
                x += 1; continue
            x2 = x
            while x2 < len(row) and row[x2] == c: x2 += 1
            X, Y, W = off + x * cell, off + y * cell, (x2 - x) * cell
            out.setdefault(c, []).append(f"M{X:.3f},{Y:.3f}h{W:.3f}v{cell:.3f}h{-W:.3f}z")
            x = x2
    return out

def drawable(groups, colorfn):
    body = "\n".join(
        f'    <path android:fillColor="{colorfn(c)}" android:pathData="{"".join(p)}" />'
        for c, p in groups.items())
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp"\n'
            '    android:viewportWidth="108" android:viewportHeight="108">\n'
            f"{body}\n</vector>\n")

res = root / "app/src/main/res/drawable"
(res / "ic_launcher_foreground.xml").write_text(drawable(paths(lambda c: True), lambda c: "#FF%02X%02X%02X" % tuple(pal[c])))
# monocromático: silhueta sem os brancos (olho, brilhos)
mono = {"K": sum(paths(lambda c: c not in "Ww").values(), [])}
(res / "ic_launcher_monochrome.xml").write_text(drawable(mono, lambda c: "#FF000000"))
print("ok", key)
