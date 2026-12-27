// Leitura em voz alta com as vozes do navegador (Web Speech API).
const synth = globalThis.speechSynthesis;
const VOICE_KEY = "idiomas:voices";

const loadPrefs = () => JSON.parse(localStorage.getItem(VOICE_KEY) ?? "{}");
export function setVoicePrefs(change) {
  localStorage.setItem(VOICE_KEY, JSON.stringify({ ...loadPrefs(), ...change }));
}
export const voicePrefs = loadPrefs;

const tagOf = (v) => v.lang.replace("_", "-").toLowerCase();
/** Vozes do idioma, as da mesma região primeiro. */
export function voicesFor(tts) {
  const tag = tts.toLowerCase(), base = tag.slice(0, 2);
  return (synth?.getVoices() ?? []).filter((v) => tagOf(v).startsWith(base))
    .sort((a, b) => (tagOf(b) === tag) - (tagOf(a) === tag) || a.name.localeCompare(b.name));
}
export const onVoices = (fn) => synth?.addEventListener("voiceschanged", fn);

let current = 0;
export function stop() {
  current++;
  synth?.cancel();
}

/**
 * Lê `text`. onRange(início, fim) acompanha a leitura e onEnd avisa o fim (ou a parada).
 * Vai frase por frase: vozes de rede do Chrome cortam falas longas.
 */
export function speak(text, tts, { rate = 1, onRange, onEnd } = {}) {
  stop();
  const voices = voicesFor(tts), prefs = loadPrefs();
  if (!voices.length) { onEnd?.(); return false; }
  const voice = voices.find((v) => v.voiceURI === prefs[tts]) ?? voices[0];
  const turn = current;
  const pieces = [...text.matchAll(/[^.!?…]+[.!?…]*["“”»]?\s*/g)];
  pieces.forEach((m, i) => {
    const u = new SpeechSynthesisUtterance(m[0]);
    Object.assign(u, { voice, lang: voice.lang, rate: rate * (prefs.rate ?? 1) });
    const mine = (fn) => (e) => { if (turn === current) fn(e); };
    u.onstart = mine(() => onRange?.(m.index, m.index + m[0].trimEnd().length));
    u.onboundary = mine((e) => {
      if (e.name && e.name !== "word") return;
      const len = e.charLength || (m[0].slice(e.charIndex).match(/^[^\s.,!?;:]+/)?.[0].length ?? 0);
      if (len) onRange?.(m.index + e.charIndex, m.index + e.charIndex + len);
    });
    const finish = mine(() => { current++; onEnd?.(); });
    if (i === pieces.length - 1) u.onend = finish;
    u.onerror = (e) => { if (e.error !== "canceled" && e.error !== "interrupted") finish(e); };
    synth.speak(u);
  });
  return true;
}
