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
echo "fail=$fail"
exit 0
