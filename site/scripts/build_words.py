"""Confere as histórias de data/src contra data/src/words.txt e gera data/stories.json e data/words.json.

Falha se alguma palavra das histórias não tiver entrada no dicionário.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NAMES = {"Nara", "Costa", "Krümel", "Vogt", "Aydin", "Berlin", "Brasilien", "Recife", "Hamburg",
         "Naras", "Stein", "Adeyemi", "Klein", "Jule", "Jules", "Tomas", "Miriam", "Bernd"}
TOKEN = re.compile(r"([A-Za-zÄÖÜäöüßé]+(?:-[A-Z][a-z]+)?)(?:\{([^}]+)\})?")
ARTICLE = re.compile(r"^(der|die|das) \S+")


def slug(text):
    for a, b in (("ä", "ae"), ("ö", "oe"), ("ü", "ue"), ("ß", "ss")):
        text = text.replace(a, b).replace(a.upper(), b.capitalize())
    prefix = "u-" if text in ("Sie", "Ihnen", "Ihr") else ""  # separa Sie de sie
    return prefix + re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")


def load_words():
    words, forms = {}, {}
    for raw in (ROOT / "data/src/words.txt").read_text(encoding="utf-8").splitlines():
        if not raw.strip() or raw.startswith("#"):
            continue
        parts = [p.strip() for p in raw.split("|")]
        head, pt, form_list = parts[:3]
        key, _, shown = head.rpartition(" > ")
        singular, _, plural = shown.partition(", ")
        key = key or slug(singular)
        if key in words:
            sys.exit(f"Entrada repetida: {key}")
        match = ARTICLE.match(singular)
        words[key] = {"de": singular, "pt": pt}
        if match:
            words[key]["art"] = match.group(1)
        if plural:
            words[key]["plural"] = plural
        if len(parts) > 3:
            words[key]["note"] = parts[3]
        for form in form_list.split(","):
            if form and form != "#":
                if form in forms:
                    sys.exit(f"Forma repetida: {form}")
                forms[form] = key
    return words, forms


def find(token, forms):
    """Procura a forma exata e, no começo da frase, a versão com minúscula."""
    return forms.get(token) or forms.get(token[0].lower() + token[1:])


def main():
    words, forms = load_words()
    stories = [s for f in sorted((ROOT / "data/src").glob("*.json"))
               for s in json.loads(f.read_text(encoding="utf-8"))]
    missing, used = [], set()
    for story in stories:
        for de in [line[1] for line in story["lines"]] + story.get("text", {}).get("de", []):
            for token, mark in TOKEN.findall(de):
                if token in NAMES:
                    continue
                key = mark or find(token, forms)
                if key not in words:
                    missing.append(f"{story['id']}: {token} ({mark or 'sem marca'})")
                used.add(key)
    if missing:
        sys.exit("Palavras sem entrada:\n" + "\n".join(missing))
    unused = set(words) - used
    if unused:
        sys.exit("Entradas que nenhuma história usa: " + ", ".join(sorted(unused)))
    (ROOT / "data/stories.json").write_text(
        json.dumps(stories, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    out = {"names": sorted(NAMES), "forms": forms, "words": words}
    (ROOT / "data/words.json").write_text(
        json.dumps(out, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(stories)} histórias, {len(words)} palavras")


if __name__ == "__main__":
    main()
