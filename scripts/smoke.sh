#!/usr/bin/env bash
# Teste de fumaça no emulador: abre o app, percorre as telas principais e tira prints.
set -u
APK="$1"; OUT="$2"
PKG=dev.victorlima.idiomas
mkdir -p "$OUT"
fail=0

shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$OUT/$1.png"; echo "print: $1"; }

# Toca no centro do primeiro elemento cujo texto (ou descrição) contém $1.
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  # O emulador às vezes mostra "isn't responding" de outro app: toca em "Wait" e segue.
  if grep -q "isn&apos;t responding\|isn't responding" /tmp/ui.xml; then
    # Toca em "Wait" (o voltar nem sempre fecha esse aviso)
    w=$(python3 -c "import re;x=open('/tmp/ui.xml',encoding='utf-8').read();m=re.search(r'text=\"Wait\"[^>]*bounds=\"\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]',x);print('%d %d'%((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else '')")
    if [ -n "$w" ]; then adb shell input tap $w; else adb shell input keyevent 4; fi
    sleep 2
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  fi
  local b
  b=$(python3 - "$1" <<'PY'
import re,sys
t=sys.argv[1]
x=open('/tmp/ui.xml',encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>', x):
    n=m.group(0)
    tx=re.search(r' text="([^"]*)"', n); cd=re.search(r' content-desc="([^"]*)"', n)
    s=(tx.group(1) if tx else '')+' '+(cd.group(1) if cd else '')
    if t in s:
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        x1,y1,x2,y2=map(int,b.groups()); print((x1+x2)//2,(y1+y2)//2); break
PY
)
  if [ -z "$b" ]; then echo "não achei: $1"; fail=1; return 1; fi
  adb shell input tap $b
  echo "toque: $1 ($b)"
}

crashed() {
  if adb logcat -d | grep -q "FATAL EXCEPTION"; then
    echo "::error::O app fechou com erro"; adb logcat -d | grep -A 30 "FATAL EXCEPTION" | head -60
    return 0
  fi
  return 1
}

adb install -r "$APK" || exit 1
adb logcat -c
sleep 20
adb shell settings put global hide_error_dialogs 1 || true
adb shell am start -n $PKG/.MainActivity
shot 01-hoje 8
crashed && exit 1

# A tarefa de revisão abre direto os cartões
tap_text "Começar" && shot 02-revisao-direta 3
adb shell input keyevent 4; sleep 2
tap_text "Bloco focado 1, manhã" && shot 05-licao-entender 3
adb shell input swipe 540 1800 540 700 400; shot 06-licao-entender-rolagem 2
tap_text "vamos praticar" && shot 07-licao-praticar 3
tap_text "Sua resposta" && sleep 1 && adb shell input text "wohne" && adb shell input keyevent 66 && shot 08-exercicio-certo 2
tap_text "Continuar" && sleep 1 && tap_text "Sua resposta" && sleep 1 && adb shell input text "heisst" && adb shell input keyevent 66 && shot 09-exercicio-errado 2
crashed && exit 1
sleep 1
{ tap_text "Concluir tarefa" || adb shell input tap 540 2230; } && shot 03-comemoracao 1
sleep 3
shot 04-hoje-depois 1
tap_text "Trilha" && shot 11-trilha 3
tap_text "English" && shot 12-trilha-ingles 2
tap_text "Progresso" && shot 13-progresso 3
adb shell input swipe 540 1900 540 700 400; shot 13b-progresso-rolagem 2
tap_text "Hoje" && sleep 2 && adb shell input swipe 900 1500 150 1500 300 && shot 14-hoje-terca 3
# Inglês da terça: substitutos (cartões de vocabulário)
adb shell input swipe 540 1900 540 600 400; sleep 1; adb shell input swipe 540 1900 540 600 400; shot 15-hoje-terca-ingles 2
crashed && exit 1
# Praticar: baralho
tap_text "Praticar" && shot 16-praticar 3
adb shell input swipe 540 1900 540 900 400; shot 17-praticar-baralhos 2
adb shell input swipe 540 900 540 1900 400; sleep 1
tap_text "Estudar" && shot 18-revisao-frente 3
tap_text "Mostrar resposta" && shot 19-revisao-verso 2
tap_text "Bom" && shot 20-revisao-proximo 2
crashed && exit 1
adb shell input keyevent 4; sleep 2
tap_text "English" && sleep 1 && tap_text "Estudar" && sleep 2 && tap_text "Mostrar resposta" && sleep 1
adb shell input swipe 540 1600 540 600 300; sleep 1
shot 21-revisao-ingles 2
adb shell input keyevent 4; sleep 2
# Shadowing
tap_text "Deutsch" && sleep 1 && tap_text "Shadowing" && shot 22-shadowing-lista 2
tap_text "Ich heiße Lukas" && shot 23-shadowing-frase 4
tap_text "Texto todo" && shot 24-shadowing-texto 2
crashed && exit 1
adb shell input keyevent 4; sleep 2
tap_text "Testes" && shot 25-testes 3
adb shell input swipe 540 1900 540 900 400; shot 26-testes-rolagem 2
crashed && exit 1
# Conversa (sem chave: mostra o pedido da chave)
tap_text "Praticar" && sleep 2 && tap_text "Conversa" && shot 30-conversa-aba 2
tap_text "Conversa com o Claude" && shot 31-conversa-intro 3
crashed && exit 1
adb shell input keyevent 4; sleep 2
# Configurações
tap_text "Hoje" && sleep 2 && tap_text "Configurações" && shot 27-config 3
adb shell input swipe 540 1900 540 600 400; shot 28-config-rolagem 2
adb shell input swipe 540 1900 540 600 400; shot 29-config-fim 2
crashed && exit 1
adb shell input keyevent 4; sleep 2
# Leitura real: post compartilhado de outro app
adb shell "am start -a android.intent.action.SEND -t text/plain -n $PKG/.ui.reading.CaptureActivity --es android.intent.extra.TEXT 'Wie findet ihr eure Wohnung? Ich habe gestern endlich eine Zusage bekommen! Die Miete ist aber ziemlich hoch.'"
shot 32-leitura-post 4
tap_text "Zusage" && tap_text "ziemlich" && shot 33-leitura-palavras 2
tap_text "Escrever o que entendi" && sleep 1 && tap_text "Em 1 ou 2 frases" && sleep 1 && adb shell input text "Ele%sconseguiu%sum%sapartamento%scaro" && sleep 1 && adb shell input keyevent 4 && shot 34-leitura-palpite 2
tap_text "Agora traduzir" && shot 35-leitura-nota 2
tap_text "Quase tudo" && tap_text "Salvar leitura" && sleep 2
crashed && exit 1
# Uma palavra selecionada noutro app
adb shell "am start -a android.intent.action.PROCESS_TEXT -t text/plain -n $PKG/.ui.reading.CaptureActivity --es android.intent.extra.PROCESS_TEXT 'Miete'"
shot 36-leitura-palavra 4
tap_text "O que você acha que significa" && sleep 1 && adb shell input text "aluguel" && adb shell input keyevent 4 && sleep 1 && tap_text "Guardar no baralho" && sleep 2
crashed && exit 1
# O baralho da leitura na revisão
adb shell am start -n $PKG/.MainActivity; sleep 3
tap_text "Praticar" && sleep 2 && tap_text "Cartões" && sleep 1 && shot 37-praticar-leitura 2
adb shell input swipe 540 1900 540 900 400; tap_text "Da leitura" && shot 38-leitura-frente 3
tap_text "Mostrar resposta" && shot 39-leitura-verso 2
crashed && exit 1
# Ligar ao site: o link mostra o endereço e pede confirmação; sem servidor, o app avisa e segue
adb shell "am start -a android.intent.action.VIEW -d 'idiomas://parear?url=https%3A%2F%2Fexemplo.invalid%2Festudar&codigo=abc'"
sleep 2; tap_text "Ligar o app a" ; shot 40-site-confirmar 2
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
b=$(adb shell cat /sdcard/ui.xml | python3 -c "import re,sys;m=re.search(r'text=\"Ligar\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',sys.stdin.read());print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else None")
[ -n "$b" ] && adb shell input tap $b && shot 41-site-sem-contato 4
crashed && exit 1
echo "fail=$fail"
exit 0
