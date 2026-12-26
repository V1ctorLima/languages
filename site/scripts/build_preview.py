"""Junta o site em poucos arquivos para publicar como prévia (Artifact).

Uso: python build_preview.py PASTA_DE_SAIDA
index.html leva CSS, fontes, imagens e textos; cada pacote som/*.json leva os
áudios de um episódio ou de uma faixa de palavras.
"""
import base64
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACKS = 8  # pacotes de palavras


def b64(path):
    return base64.b64encode(path.read_bytes()).decode()


def script_json(value):
    return json.dumps(value, ensure_ascii=False, separators=(",", ":")).replace("<", "\\u003c")


def main():
    out = Path(sys.argv[1])
    (out / "som").mkdir(parents=True, exist_ok=True)
    packs, where = {}, {}
    words = sorted((ROOT / "audio/w").glob("*.mp3"))
    for i, path in enumerate(words):
        where[path.stem] = i * PACKS // len(words)
    for path in sorted((ROOT / "audio").glob("*/*.mp3")):
        folder = path.parent.name
        name = f"w{where[path.stem]}" if folder == "w" else folder
        packs.setdefault(name, {})[f"{folder}/{path.stem}"] = b64(path)
    for name, pack in packs.items():
        (out / "som" / f"{name}.json").write_text(json.dumps(pack, separators=(",", ":")), encoding="utf-8")

    art = {str(p.relative_to(ROOT)): "data:image/png;base64," + b64(p) for p in sorted((ROOT / "art").rglob("*.png"))}
    data = {n: json.loads((ROOT / f"data/{n}.json").read_text(encoding="utf-8")) for n in ("stories", "sounds", "words")}
    css = (ROOT / "css/site.css").read_text(encoding="utf-8")
    css = re.sub(r"url\(\.\./(fonts/[^)]+)\)", lambda m: f"url(data:font/woff2;base64,{b64(ROOT / m[1])})", css)
    css = css.replace("../art/rua.png", art["art/rua.png"])
    hook = """
const kiezArt=%s,kiezData=%s,kiezWhere=%s,kiezPacks={},kiezUrls={};
window.kiezAsset=(path)=>{
  if(kiezArt[path])return kiezArt[path];
  const key=path.slice(6,-4),[folder,name]=key.split("/"),pack=folder==="w"?"w"+kiezWhere[name]:folder;
  if(kiezUrls[key])return kiezUrls[key];
  kiezPacks[pack]??=fetch(`som/${pack}.json`).then((r)=>{if(!r.ok)throw new Error(pack);return r.json()});
  return kiezPacks[pack].then((p)=>kiezUrls[key]??=URL.createObjectURL(new Blob([Uint8Array.from(atob(p[key]),(c)=>c.charCodeAt(0))],{type:"audio/mpeg"})))
    .catch(()=>{delete kiezPacks[pack];return ""});
};
window.kiezData=kiezData;
""" % (script_json(art), script_json(data), script_json(where))
    html = (ROOT / "index.html").read_text(encoding="utf-8")
    html = html.replace('<link rel="stylesheet" href="css/site.css">', f"<style>{css}</style>")
    html = re.sub(r'"(art/[^"]+)"', lambda m: f'"{art[m[1]]}"', html)
    app = (ROOT / "js/app.js").read_text(encoding="utf-8")
    html = html.replace('<script src="js/app.js"></script>', f"<script>{hook}</script>\n<script>{app}</script>")
    (out / "index.html").write_text(html, encoding="utf-8")
    print(f"{1 + len(packs)} arquivos em {out}")


if __name__ == "__main__":
    main()
