"""Falha se faltar algum áudio ou imagem que o site usa."""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def load(name):
    return json.loads((ROOT / "data" / name).read_text(encoding="utf-8"))


need = {f"audio/w/{key}.mp3" for key in load("words.json")["words"]}
need |= {f"audio/w/{name}.mp3" for sound in load("sounds.json") for *_, name in sound["words"]}
for story in load("stories.json"):
    sid = story["id"]
    need |= {f"art/cena/{sid}.png", f"art/casa/{sid}-0.png", f"art/casa/{sid}-1.png"}
    need |= {f"art/rosto/{line[0]}.png" for line in story["lines"] if line[0] != "narr"}
    need |= {f"audio/{sid}/{i:02d}.mp3" for i in range(1, len(story["lines"]) + 1)}
    need |= {f"audio/{sid}/t{i}.mp3" for i in range(1, len(story.get("text", {}).get("de", [])) + 1)}
missing = sorted(name for name in need if not (ROOT / name).exists())
if missing:
    sys.exit("Faltam:\n" + "\n".join(missing))
print(f"{len(need)} arquivos conferidos")
