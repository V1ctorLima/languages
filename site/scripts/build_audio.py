"""Gera os áudios das frases, das palavras e dos sons com vozes Piper em alemão.

Uso: python build_audio.py PASTA_DAS_VOZES [--parte 0/2] [--refazer kru]
As vozes vêm de https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models
(vits-piper-de_DE-thorsten-high e vits-piper-de_DE-kerstin-low, ambas CC0).
Precisa de sherpa-onnx (testado com a 1.12.40; a 2.0 não lê estas vozes sozinha),
soundfile e ffmpeg. Só gera os arquivos que faltam. Use
--refazer para regravar as falas de um personagem e --parte para dividir o
trabalho entre processos.
"""
import argparse
import json
import re
import subprocess
import tempfile
from pathlib import Path

import sherpa_onnx
import soundfile

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "audio"
# personagem: (voz, velocidade final, tom). Tom acima de 1 deixa a voz mais aguda.
CAST = {
    "narr": ("thorsten-high", 0.8, 1.0),
    "vogt": ("thorsten-high", 0.8, 0.87),
    "nara": ("kerstin-low", 0.8, 1.0),
    "aydin": ("kerstin-low", 0.8, 0.92),
    "brandt": ("kerstin-low", 0.78, 0.88),
    "ansage": ("kerstin-low", 0.8, 0.95),
    "stein": ("kerstin-low", 0.8, 0.85),
    "jule": ("kerstin-low", 0.85, 1.08),
    "mae": ("kerstin-low", 0.8, 0.9),
    "ade": ("thorsten-high", 0.8, 0.94),
    "klein": ("thorsten-high", 0.85, 1.1),
    "kru": ("thorsten-high", 0.75, 1.25),
    "word": ("thorsten-high", 0.72, 1.0),
}


def load_voice(folder, name):
    base = Path(folder) / f"vits-piper-de_DE-{name}"
    vits = sherpa_onnx.OfflineTtsVitsModelConfig(
        model=str(base / f"de_DE-{name}.onnx"),
        tokens=str(base / "tokens.txt"),
        data_dir=str(base / "espeak-ng-data"))
    model = sherpa_onnx.OfflineTtsModelConfig(vits=vits, num_threads=2)
    return sherpa_onnx.OfflineTts(sherpa_onnx.OfflineTtsConfig(model=model))


def jobs():
    stories = json.loads((ROOT / "data/stories.json").read_text(encoding="utf-8"))
    for story in stories:
        for i, (who, de, _) in enumerate(story["lines"], 1):
            yield f"{story['id']}/{i:02d}.mp3", who, re.sub(r"\{[^}]+\}", "", de)
        for i, de in enumerate(story.get("text", {}).get("de", []), 1):
            yield f"{story['id']}/t{i}.mp3", "narr", re.sub(r"\{[^}]+\}", "", de)
    words = json.loads((ROOT / "data/words.json").read_text(encoding="utf-8"))["words"]
    for key, word in words.items():
        text = word["de"].rstrip("-")
        yield f"w/{key}.mp3", "word", text + "."
    for sound in json.loads((ROOT / "data/sounds.json").read_text(encoding="utf-8")):
        for de, _, name in sound["words"]:
            yield f"w/{name}.mp3", "word", de + "."


def main():
    cli = argparse.ArgumentParser()
    cli.add_argument("voices")
    cli.add_argument("--parte", default="0/1")
    cli.add_argument("--refazer", default="")
    args = cli.parse_args()
    part, total = map(int, args.parte.split("/"))
    voices = {}
    made = 0
    for n, (name, who, text) in enumerate(jobs()):
        target = OUT / name
        if n % total != part or (target.exists() and who != args.refazer):
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        voice, speed, pitch = CAST[who]
        if voice not in voices:
            voices[voice] = load_voice(args.voices, voice)
        audio = voices[voice].generate(text, sid=0, speed=speed / pitch)
        rate = audio.sample_rate
        trim = "silenceremove=start_periods=1:start_threshold=-60dB:start_silence=0.05"
        chain = (f"asetrate={int(rate * pitch)},aresample=24000,{trim},areverse,{trim},areverse,"
                 "loudnorm=I=-18:TP=-2,aresample=24000,adelay=60,apad=pad_dur=0.12")
        with tempfile.NamedTemporaryFile(suffix=".wav") as wav:
            soundfile.write(wav.name, audio.samples, rate)
            subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", wav.name, "-af", chain,
                            "-ac", "1", "-b:a", "48k", str(target)], check=True)
        made += 1
    print(f"{made} áudios gerados")


if __name__ == "__main__":
    main()
