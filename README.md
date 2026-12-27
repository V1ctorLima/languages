# Idiomas

App Android pessoal para estudar **alemão (A1 → B1, prova em jun/2027)** e **inglês (B2 → C1, vocabulário ativo)**
seguindo o plano do projeto: blocos curtos ao longo do dia, conteúdo antes dos exercícios, checks semanais,
testes mensais e simulados trimestrais.

## Instalar no celular (com atualização automática)

1. Instale o [Obtainium](https://github.com/ImranR98/Obtainium/releases/latest) (baixe o `app-arm64-v8a-release.apk`).
2. No Obtainium, toque em **Adicionar app**, cole `https://github.com/V1ctorLima/languages` e confirme.
3. Toque em **Instalar**. Daí em diante, cada build nova aparece como atualização (e, no Android 12+, pode instalar sozinha em segundo plano).

Cada push na branch padrão gera uma release `v0.1.N` com o `idiomas.apk` pelo GitHub Actions (`.github/workflows/android.yml`).

## Como o app é organizado

| Aba | O que faz |
|---|---|
| **Hoje** | Deslize entre os dias. Cada dia mostra a próxima tarefa em destaque e as tarefas de alemão e inglês. |
| **Lição** | Duas etapas: **Entender** (texto, tabela, áudio com destaque palavra a palavra, cartões de vocabulário) e **Praticar** (um exercício por vez, com correção na hora). |
| **Trilha** | As 8 primeiras semanas por idioma, com testes mensais, simulado e a prova. |
| **Progresso** | Sequência de dias, minutos, tarefas por idioma e as notas dos checks, prontas para copiar para o `notas.json`. |

## No navegador

A pasta [`web/`](web) tem o site com as mesmas lições e cartões, para rodar num servidor em casa. Com o app ligado a ele
(Configurações › Site), o progresso é o mesmo nos dois.

## Lições

As lições ficam em [`content/`](content), um arquivo por idioma e semana (`de-week01.json`, `en-week01.json`).
Para adicionar uma semana, crie `de-week03.json` no mesmo formato: o app lê todos os arquivos da pasta. Os ids dos
exercícios não podem repetir os de outra semana, porque são eles que guardam as notas e as respostas.

Tipos de parte aceitos (campo `type`):

- Conteúdo: `text` (HTML simples: `<b>`, `<i>`, `<br>`), `heading`, `table`, `audio`, `vocab`, `chips`, `links`, `prompt`, `copy`
- Prática: `fill`, `choice`, `dictation`, `write`, `form`, `numbers`, `timer`, `summary`, `wordstats`

Tudo antes do primeiro exercício aparece em **Entender**; do primeiro exercício em diante, em **Praticar**.

## Stack

Kotlin, Jetpack Compose com Material 3, Navigation Compose (transição de contêiner entre a tarefa e a lição,
voltar preditivo), DataStore para o progresso e a voz de texto para fala do próprio Android. Só Android, minSdk 26.

## Notas das avaliações

O app guarda as notas dos checks em **Progresso › Notas das avaliações**. O botão *Copiar JSON* gera as linhas no formato de
`personal-stuff/data/idiomas/notas.json`, que o Goals for Life lê.
