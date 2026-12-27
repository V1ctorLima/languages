// As regras do app em JavaScript: correção, repetição espaçada, hábito diário, baralhos e leitura real.
// Cada parte segue o arquivo Kotlin de mesmo assunto em app/src/main/java/.../data. Mudou lá, mude aqui.

export const LANGS = {
  de: { code: "de", label: "Alemão", native: "Deutsch", idioma: "alemao" },
  en: { code: "en", label: "Inglês", native: "English", idioma: "ingles" },
};
export const LANG_CODES = Object.keys(LANGS);

/* ---------- datas (sempre AAAA-MM-DD, no fuso do aparelho) ---------- */

export function isoDay(d = new Date()) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}
export function addDays(iso, n) {
  const d = new Date(iso + "T00:00:00Z");
  d.setUTCDate(d.getUTCDate() + n);
  return d.toISOString().slice(0, 10);
}
export const daysBetween = (a, b) => Math.round((Date.parse(b) - Date.parse(a)) / 86400000);
/** 0 = segunda … 6 = domingo. */
export const weekday = (iso) => (new Date(iso + "T00:00:00Z").getUTCDay() + 6) % 7;

/* ---------- progresso (Progress, em ProgressStore.kt) ---------- */

export const emptyProgress = () => ({
  done: {}, answers: {}, texts: {}, scores: {}, minutes: {}, grades: [], cards: {}, newIntroduced: {}, unlocked: [],
  customCards: [], newPerDay: {}, shadowing: {}, reviewSeconds: {}, readings: [], byLang: {},
  settings: { name: "", dailyGoal: 60 },
});

/* ---------- lições (Content.kt, ContentRepository.kt) ---------- */

const PRACTICE = new Set(["fill", "choice", "dictation", "write", "form", "numbers", "timer", "summary", "wordstats"]);

export function phases(block) {
  const first = block.parts.findIndex((p) => PRACTICE.has(p.type));
  return first < 0 ? [block.parts, []] : [block.parts.slice(0, first), block.parts.slice(first)];
}
const plainReview = (p) => p.type === "review" && !p.newCards;
/** Tarefa que é só "revise os cartões": abre direto a revisão. */
export const isReviewOnly = (b) =>
  b.parts.some(plainReview) && b.parts.every((p) => p.type === "text" || p.type === "heading" || plainReview(p));

export const blockKey = (lang, date, id) => `${lang}/${date}/${id}`;

export class Library {
  constructor(weeks) {
    this.weeks = [...weeks].sort((a, b) => a.week - b.week);
    this.dates = [...new Set(weeks.flatMap((w) => w.days.map((d) => d.date)))].sort();
    this.blocks = new Map();
    for (const w of this.weeks) for (const d of w.days) for (const b of d.blocks) {
      this.blocks.set(blockKey(w.language, d.date, b.id), { lang: w.language, week: w, day: d, block: b });
    }
  }
  weeksOf(lang) { return this.weeks.filter((w) => w.language === lang); }
  day(lang, date) { return this.weeksOf(lang).flatMap((w) => w.days).find((d) => d.date === date); }
  at(key) { return this.blocks.get(key); }
  isAudio = (key) => !!this.at(key)?.block.parts.some((p) => p.type === "audio");
  tts(lang) { return this.weeksOf(lang)[0]?.tts ?? (lang === "de" ? "de-DE" : "en-GB"); }
  /** Hoje, se houver lição; senão a próxima data com lição; senão a última. */
  focusDate(today = isoDay()) {
    if (this.dates.includes(today)) return today;
    return this.dates.find((d) => d > today) ?? this.dates.at(-1) ?? today;
  }
  /** Todos os áudios das lições, para shadowing. */
  shadowTexts(lang) {
    const seen = new Set(), out = [];
    for (const [key, { lang: l, week, day, block }] of this.blocks) {
      if (l !== lang) continue;
      block.parts.forEach((p, i) => {
        if (p.type !== "audio" || seen.has(p.text)) return;
        seen.add(p.text);
        const words = p.text.replace(/^[—\s]+/, "").split(/\s+/);
        out.push({
          id: `${key}/${i}`, lang, text: p.text, translation: p.translation, sentences: shadowSentences(p.text),
          title: words.length <= 6 ? words.join(" ") : words.slice(0, 6).join(" ") + "…",
          subtitle: `Semana ${week.week} · ${day.label} ${+day.date.slice(8)}/${+day.date.slice(5, 7)}`,
        });
      });
    }
    return out;
  }
}
export const shadowSentences = (text) =>
  text.trim().split(/(?<=[.!?])\s+(?=[A-ZÄÖÜ—"„])/).map((s) => s.trim().replace(/^—/, "").trim()).filter(Boolean);

/* ---------- correção (Grading.kt) ---------- */

export const norm = (s) => s.toLowerCase()
  .replaceAll("ä", "ae").replaceAll("ö", "oe").replaceAll("ü", "ue").replaceAll("ß", "ss")
  .replace(/[.,!?;:"'’]/g, " ").replace(/\s+/g, " ").trim();
const normNumber = (s) => s.replace(/\s/g, "").replace(/[./]/g, ",").replace("h", ":");
const strip = (s) => norm(s).normalize("NFD").replace(/\p{M}/gu, "");

export const isCorrect = (a, accepted) => !!norm(a) && accepted.some((x) => norm(x) === norm(a));
export const isCorrectNumber = (a, accepted) => !!normNumber(a) && accepted.some((x) => normNumber(x) === normNumber(a));
export const isAlmost = (a, accepted) => !!strip(a) && accepted.some((x) => strip(x) === strip(a));
export const wordCount = (t) => (t.match(/\S+/g) ?? []).length;

const phrase = (w) => w.trim().split(" ").map((x) => x.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")).join("\\s+");
/** Palavras-alvo usadas no texto. */
export const hits = (text, words) => words.filter((w) => new RegExp(`\\b${phrase(w)}\\w*\\b`, "i").test(text));
/** Palavras genéricas e quantas vezes aparecem. */
export const genericHits = (text, words) =>
  words.map((w) => [w, (text.match(new RegExp(`\\b${phrase(w)}\\b`, "gi")) ?? []).length]).filter(([, n]) => n > 0);

export const percent = (s) => (s.total === 0 ? 0 : Math.floor((100 * s.correct) / s.total));
export const skillKey = (label) => label.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "").replaceAll("uso do ", "").replaceAll(" ", "_");

/* ---------- repetição espaçada (Srs.kt) ---------- */

const MIN = 60000, DAY = 86400000;
const LEARN = [MIN, 10 * MIN], RELEARN = [10 * MIN];
export const NEW_PER_DAY = 20;
export const RATINGS = [["AGAIN", "Errei"], ["HARD", "Difícil"], ["GOOD", "Bom"], ["EASY", "Fácil"]];

export function schedule(state, rating, now, today) {
  const s = state ?? { phase: "LEARNING", due: 0, interval: 0, ease: 2.5, step: 0, reps: 0, lapses: 0, introduced: today };
  const reps = s.reps + 1;
  const dueIn = (days) => now + Math.round(days * DAY);
  const review = (interval, more = {}) => ({ ...s, ...more, phase: "REVIEW", step: 0, interval, due: dueIn(interval), reps });
  if (s.phase !== "REVIEW") {
    const learning = s.phase === "LEARNING";
    const steps = learning ? LEARN : RELEARN;
    if (rating === "AGAIN") return { ...s, step: 0, due: now + steps[0], reps };
    if (rating === "HARD") return { ...s, due: now + Math.round(steps[Math.min(s.step, steps.length - 1)] * 1.5), reps };
    if (rating === "EASY") return review(learning ? 4 : Math.max(2, s.interval * 1.5));
    if (s.step + 1 < steps.length) return { ...s, step: s.step + 1, due: now + steps[s.step + 1], reps };
    return review(learning ? 1 : Math.max(1, s.interval));
  }
  if (rating === "AGAIN") {
    return {
      ...s, phase: "RELEARNING", step: 0, lapses: s.lapses + 1, ease: Math.max(1.3, s.ease - 0.2),
      interval: Math.max(1, s.interval * 0.5), due: now + RELEARN[0], reps,
    };
  }
  if (rating === "HARD") return review(Math.max(s.interval + 1, s.interval * 1.2), { ease: Math.max(1.3, s.ease - 0.15) });
  if (rating === "GOOD") return review(Math.max(s.interval + 1, s.interval * s.ease));
  return review(Math.max(s.interval + 2, s.interval * s.ease * 1.3), { ease: s.ease + 0.15 });
}

/** Texto curto do próximo intervalo, para o botão. */
export function preview(state, rating, now, today) {
  const ms = Math.max(0, schedule(state, rating, now, today).due - now);
  if (ms < 60 * MIN) return `${Math.max(1, Math.floor(ms / MIN))} min`;
  if (ms < DAY) return `${Math.floor(ms / (60 * MIN))} h`;
  if (ms < 30 * DAY) return `${Math.round(ms / DAY)} d`;
  if (ms < 365 * DAY) return `${Math.round(ms / (30 * DAY))} m`;
  return `${(ms / (365 * DAY)).toFixed(1).replace(".", ",")} a`;
}
export const isMature = (s) => s.phase === "REVIEW" && s.interval >= 21;

/** A parte falável de um cartão: sem plural nem observações. */
export const speakable = (term) => term.split(",")[0].split("(")[0].split("/")[0].trim();

const uniqueById = (cards) => [...new Map(cards.map((c) => [c.id, c]).reverse()).values()].reverse();

export class Deck {
  constructor(library, files) {
    this.fixed = library.weeks.map((w) => ({
      id: `lessons-${w.language}-${w.week}`, lang: w.language, title: `Lições · semana ${w.week}`,
      cards: uniqueById(w.days.flatMap((d) => d.blocks.flatMap((b) => b.parts.filter((p) => p.type === "vocab").flatMap((p) =>
        p.items.map((v) => ({
          id: `${w.language}|${v.term}`, lang: w.language, front: v.term, back: v.meaning, speakFront: true,
          block: blockKey(w.language, d.date, b.id),
        })))))),
    })).concat(files.map((f) => ({
      id: f.id, lang: f.language, title: f.title,
      cards: f.cards.map((c) => ({
        id: `${f.language}|${f.id}|${c.front}`, lang: f.language, front: c.front, back: c.back,
        example: c.example, exampleTranslation: c.exampleTranslation, speakFront: f.direction !== "produce",
      })),
    })));
  }
  decks(lang, p) {
    const own = p.customCards.filter((c) => c.lang === lang);
    const reading = own.filter((c) => c.source === "leitura").map((c) => ({
      ...c, speakFront: true, custom: true, unchecked: c.checked === false,
    }));
    const mine = own.filter((c) => c.source !== "leitura").map((c) => ({
      id: c.id, lang, front: c.front, back: c.back, speakFront: lang !== "en", custom: true,
    }));
    const all = this.fixed.filter((d) => d.lang === lang);
    if (reading.length) all.push({ id: `read-${lang}`, lang, title: "Da leitura", cards: reading });
    if (mine.length) all.push({ id: `mine-${lang}`, lang, title: "Meus cartões", cards: mine });
    return all;
  }
  cards(lang, p, deckId) {
    const decks = this.decks(lang, p);
    return uniqueById((deckId ? decks.filter((d) => d.id === deckId) : decks).flatMap((d) => d.cards));
  }
  newPerDay = (lang, p) => p.newPerDay[lang] ?? NEW_PER_DAY;
  newLeft = (lang, p, today) => Math.max(0, this.newPerDay(lang, p) - (p.newIntroduced[`${today}|${lang}`] ?? 0));
  counts(lang, p, deckId, now = Date.now(), today = isoDay()) {
    const all = this.cards(lang, p, deckId);
    const states = all.map((c) => p.cards[c.id]).filter(Boolean);
    return {
      due: states.filter((s) => s.due <= now).length,
      fresh: Math.min(all.length - states.length, this.newLeft(lang, p, today)),
      learned: states.length, mature: states.filter(isMature).length, total: all.length,
    };
  }
  /** Vencidos primeiro (mais atrasados antes), depois os novos do dia; os da lição `block` na frente. */
  queue(lang, p, { block, deckId } = {}, now = Date.now(), today = isoDay()) {
    const all = this.cards(lang, p, deckId);
    const due = all.filter((c) => p.cards[c.id]?.due <= now).sort((a, b) => p.cards[a.id].due - p.cards[b.id].due);
    const rank = (c) => (block && c.block === block ? 0 : 1);
    const fresh = all.filter((c) => !p.cards[c.id]).sort((a, b) => rank(a) - rank(b)).slice(0, this.newLeft(lang, p, today));
    return [...due, ...fresh];
  }
}

/* ---------- hábito diário (Habit.kt) ---------- */

export const MIN_CARD_MINUTES = 10;
const FREEZES = 2;

export function habitDay(p, date, isAudio) {
  const cardMinutes = Math.floor(((p.reviewSeconds[date] ?? 0) + 30) / 60);
  const audio = (p.shadowing[date] ?? 0) > 0 || Object.entries(p.done).some(([k, d]) => d === date && isAudio(k));
  const minutes = p.minutes[date] ?? 0, goal = Math.max(1, p.settings.dailyGoal ?? 60);
  return { cardMinutes, audio, minutes, goal, done: (cardMinutes >= MIN_CARD_MINUTES && audio) || minutes >= goal };
}

export function streak(p, today, isAudio) {
  const first = [...Object.keys(p.minutes), ...Object.keys(p.reviewSeconds), ...Object.values(p.done)].sort()[0];
  const used = {}, month = (d) => d.slice(0, 7);
  let pending = [], days = 0;
  let d = habitDay(p, today, isAudio).done ? today : addDays(today, -1);
  while (first && d >= first) {
    if (habitDay(p, d, isAudio).done) {
      for (const x of pending) used[month(x)] = (used[month(x)] ?? 0) + 1;
      pending = [];
      days++;
    } else {
      if ((used[month(d)] ?? 0) + pending.filter((x) => month(x) === month(d)).length >= FREEZES) break;
      pending.push(d);
    }
    d = addDays(d, -1);
  }
  return { days, freezesLeft: FREEZES - (used[month(today)] ?? 0) };
}

/* ---------- leitura real (ReadingCapture.kt) ---------- */

export const tokens = (text) => text.split(/\s+/)
  .map((w) => w.replace(/^[^\p{L}\p{Nd}]+|[^\p{L}\p{Nd}]+$/gu, "")).filter((w) => /\p{L}/u.test(w));
export const maxWords = (date) => (date < "2027-02-01" ? 5 : 8);
export const readingSentences = (text) =>
  text.replace(/[ \t]+/g, " ").split(/(?<=[.!?…])\s+|\n+/).map((s) => s.trim()).filter(Boolean);

export function readingAverage(p, lang, from, to) {
  const list = p.readings.filter((r) => r.lang === lang && r.date >= from && r.date <= to);
  return list.length ? { avg: list.reduce((s, r) => s + r.score, 0) / list.length, n: list.length } : null;
}

export function saveReading(p, { lang, text, url, guess, score, words, block }, today, now) {
  const have = new Set(p.customCards.filter((c) => c.lang === lang).map((c) => c.front.toLowerCase()));
  for (const { word, sentence } of words) {
    if (have.has(word.toLowerCase())) continue;
    have.add(word.toLowerCase());
    p.customCards.push({
      id: `${lang}|read|${now++}`, lang, front: word, back: "", added: today,
      context: sentence, guess: "", source: "leitura", checked: false, note: "",
    });
  }
  p.readings.push({
    date: today, lang, excerpt: text.replace(/\s+/g, " ").slice(0, 160), url: url.trim(), guess: guess.trim(), score,
    words: words.map((w) => w.word), block,
  });
}

/* ---------- ações (AppViewModel.kt): recebem o progresso e o modificam ---------- */

const bump = (map, key, n) => { map[key] = Math.max(0, (map[key] ?? 0) + n); };
function bumpLang(p, date, lang, change) {
  const d = (p.byLang[`${date}|${lang}`] ??= { minutes: 0, reviewSeconds: 0, shadowMinutes: 0 });
  for (const [k, n] of Object.entries(change)) d[k] = Math.max(0, d[k] + n);
}

export function setDone(p, key, lang, blockMinutes, done, today = isoDay()) {
  if (key in p.done === done) return;
  if (done) p.done[key] = today; else delete p.done[key];
  const n = done ? blockMinutes : -blockMinutes;
  bump(p.minutes, today, n);
  bumpLang(p, today, lang, { minutes: n });
}

export function rate(p, card, rating, seconds, now = Date.now(), today = isoDay()) {
  const old = p.cards[card.id];
  p.cards[card.id] = schedule(old, rating, now, today);
  if (!old) bump(p.newIntroduced, `${today}|${card.lang}`, 1);
  // Tempo de revisão: conta para o dia mínimo e para os minutos do dia.
  const whole = (before) => Math.floor((before + seconds) / 60) - Math.floor(before / 60);
  bump(p.minutes, today, whole(p.reviewSeconds[today] ?? 0));
  bumpLang(p, today, card.lang, { minutes: whole(p.byLang[`${today}|${card.lang}`]?.reviewSeconds ?? 0), reviewSeconds: seconds });
  bump(p.reviewSeconds, today, seconds);
  return p.cards[card.id];
}

export function addShadowing(p, lang, seconds, today = isoDay()) {
  const m = Math.floor((seconds + 30) / 60);
  if (m <= 0) return 0;
  bump(p.shadowing, today, m);
  bump(p.minutes, today, m);
  bumpLang(p, today, lang, { minutes: m, shadowMinutes: m });
  return m;
}

export function addCard(p, lang, front, back, today = isoDay(), now = Date.now()) {
  p.customCards.push({
    id: `${lang}|custom|${now}`, lang, front: front.trim(), back: back.trim(), added: today,
    context: "", guess: "", source: "", checked: true, note: "",
  });
}

export function saveGrades(p, entries) {
  const key = (g) => `${g.data}|${g.idioma}|${g.habilidade}`;
  const keys = new Set(entries.map(key));
  p.grades = p.grades.filter((g) => !keys.has(key(g))).concat(entries);
}
export const NOTAS_TIPOS = ["mensal", "simulado", "diagnostico"];
