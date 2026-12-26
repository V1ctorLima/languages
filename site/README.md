# Kiez: alemão do A1 ao B1 em pixel art

Site estático com 21 episódios de uma história só, um por semana do cronograma de alemão (semanas 1 a 21, até o
simulado B1). Cada casa da rua é um episódio com áudio, tradução escondida, palavras tocáveis, a gramática da semana e
exercícios. As semanas 14 a 21 trazem também um texto no formato da prova, com richtig ou falsch.

A ideia do formato (leitura graduada com áudio e palavras tocáveis) vem de sites como o frank-korean e o
frank-mandarin. O código, os textos, os desenhos e os personagens daqui são próprios.

## Rodar

```sh
cd site && python3 -m http.server 8000
```

Não há etapa de build no site: HTML, CSS e JavaScript puros. O progresso e as palavras ficam no `localStorage`.

## Mudar o conteúdo

| Arquivo | O que é |
|---|---|
| `data/src/*.json` | Os episódios: falas, nota de gramática, lacunas, perguntas e texto de prova |
| `data/src/words.txt` | O dicionário: lema, tradução, formas que aparecem no texto e observação |
| `data/sounds.json` | A página de sons |
| `scripts/art/` | O código que desenha as cenas, as casas e os personagens |

Depois de editar:

```sh
python3 site/scripts/build_words.py          # confere o dicionário e gera data/stories.json e data/words.json
python3 site/scripts/art/build_art.py        # precisa de Pillow
python3 site/scripts/build_audio.py VOZES    # precisa de sherpa-onnx, soundfile e ffmpeg
```

`build_words.py` falha se alguma palavra da história não estiver no dicionário. Quando a mesma forma tem dois sentidos,
marque o certo no texto: `kauft{einkaufen}`.

## Créditos

- Vozes: Piper `de_DE-thorsten-high` e `de_DE-kerstin-low`, treinadas com dados CC0. São sintéticas.
- Fontes: Barlow e Pixelify Sans, OFL (`fonts/LICENSES.txt`).

## Prévia em poucos arquivos

`python3 site/scripts/build_preview.py PASTA` junta o site em 30 arquivos (imagens e fontes dentro do `index.html`, áudios em pacotes por episódio), para publicar onde há limite de arquivos. O site normal não precisa disso.
