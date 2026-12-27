// Hoje, Trilha, Testes, Progresso e Configurações.
import * as core from "./core.js";
import { LANGS, LANG_CODES } from "./core.js";
import { onVoices, setVoicePrefs, speak, voicePrefs, voicesFor } from "./speech.js";
import { badge, bar, button, copyText, h, icon, langTabs, longDate, minutesText, plural, ring, shortDate, stat, toast, WEEK_SHORT } from "./ui.js";

const day = (iso) => longDate(iso, core.weekday(iso));
/** Endereço de uma tarefa: revisão pura vai direto para os cartões. */
const taskHref = (key, { lang, block }) => (core.isReviewOnly(block) ? `#/revisar/${lang}?volta=${key}` : `#/licao/${key}`);

function dayTasks(app, date) {
  return LANG_CODES.map((lang) => {
    const d = app.library.day(lang, date);
    return d && { lang, day: d, tasks: d.blocks.map((block) => {
      const key = core.blockKey(lang, date, block.id);
      return { key, lang, block, done: key in app.store.progress.done };
    }) };
  }).filter(Boolean);
}

export function todayPage(app, date) {
  const { store, library } = app, p = store.progress, today = core.isoDay();
  date = library.dates.includes(date) ? date : library.focusDate();
  if (!library.dates.length) return h("p", "Nenhuma lição encontrada.");
  const habit = core.habitDay(p, today, library.isAudio), run = core.streak(p, today, library.isAudio);
  const groups = dayTasks(app, date), tasks = groups.flatMap((g) => g.tasks);
  const sum = (list) => list.reduce((n, t) => n + t.block.minutes, 0);
  const total = sum(tasks), left = sum(tasks.filter((t) => !t.done)), next = tasks.find((t) => !t.done);
  const hour = new Date().getHours(), hello = hour >= 5 && hour < 12 ? "Bom dia" : hour >= 12 && hour < 18 ? "Boa tarde" : "Boa noite";
  const wait = core.daysBetween(today, library.dates[0]);
  const monday = core.addDays(date, -core.weekday(date));
  const label = { [today]: "Hoje · ", [core.addDays(today, 1)]: "Amanhã · ", [core.addDays(today, -1)]: "Ontem · " }[date] ?? "";
  const at = library.dates.indexOf(date), step = (n) => library.dates[at + n];
  const arrow = (n, name, ico) => h(step(n) ? "a.round" : "span.round.off", { href: step(n) ? `#/hoje/${step(n)}` : null, "aria-label": name, title: name }, icon(ico));

  return h("div.page.today",
    h("header.row", h("h2.grow", p.settings.name ? `${hello}, ${p.settings.name}` : hello),
      h("span.streak", { class: habit.done ? "on" : "", title: `Sequência de dias. Restam ${plural(run.freezesLeft, "folga", "folgas")} no mês.` }, icon("flame"), String(run.days)),
      h("span", { title: `Meta de hoje: ${habit.goal} min` }, ring(habit.minutes / habit.goal, String(habit.minutes), "clay"))),
    !habit.done && h("p.note", h("strong", "Dia mínimo"), ` cartões ${Math.min(core.MIN_CARD_MINUTES, habit.cardMinutes)}/${core.MIN_CARD_MINUTES} min · áudio ${habit.audio ? "✓" : "falta"} · ou ${habit.goal} min no total`),
    wait > 0 && h("p.note.sand", `Prévia: o plano começa em ${plural(wait, "dia", "dias")} (${shortDate(library.dates[0])})`),
    h("div.row", arrow(-1, "Dia anterior", "back"), h("nav.weekstrip.grow", { "aria-label": "Semana" }, WEEK_SHORT.map((name, i) => {
      const d = core.addDays(monday, i), has = library.dates.includes(d), all = has ? dayTasks(app, d).flatMap((g) => g.tasks) : [];
      return h(has ? "a" : "span", { href: has ? `#/hoje/${d}` : null, class: d === date ? "on" : "", ariaCurrent: d === date ? "date" : null },
        h("small", name), ring(all.length ? all.filter((t) => t.done).length / all.length : 0, String(+d.slice(8)), "ok"));
    })), arrow(1, "Próximo dia", "next")),
    h("div", h("p.muted", label + day(date)), h("h1", left ? `${minutesText(total)} de estudo` : "Dia concluído"), left > 0 && left < total && h("p.muted", `Faltam ${minutesText(left)}`)),
    groups.some((g) => g.day.evaluation) && h("p.note.sand", h("strong", "Dia de avaliação."), " Cronometrado e sem consulta."),
    next ? h("a.hero", { class: next.lang, href: taskHref(next.key, next) }, h("small", `PRÓXIMA · ${LANGS[next.lang].label.toUpperCase()} · ${next.block.minutes} min`),
      h("strong", next.block.title), h("span", next.block.when), h("span.btn", "Começar"))
      : h("p.hero.finished", h("strong", "Tudo feito por aqui")),
    h("div.columns", groups.map(({ lang, day: d, tasks: list }) => {
      const n = list.filter((t) => t.done).length;
      return h("section.card.tasks", { class: lang }, h("header.row", badge(lang), h("h3.grow", `${LANGS[lang].label} · ${minutesText(sum(list))}`), h("span.small.muted", `${n} de ${list.length}`)),
        h("p.muted.small", d.focus), bar(n / list.length, "accent"),
        h("ul", list.map((t) => h("li", { class: t.done ? "done" : "" },
          h("button.check", { type: "button", role: "checkbox", ariaChecked: String(t.done), "aria-label": `${t.block.title}: feita`, onclick: () => {
            store.update((s) => core.setDone(s, t.key, lang, t.block.minutes, !t.done));
            app.render();
          } }, t.done && icon("check")),
          h("a.grow", { href: taskHref(t.key, t) }, h("span", t.block.title), h("small", t.block.when)), h("span.small.muted", `${t.block.minutes} min`)))));
    })));
}

const START = "2027-01-04";
const MILESTONES = {
  4: ["Teste mensal de janeiro", "30 e 31 jan · leitura, escuta, escrita e fala"],
  8: ["Teste mensal de fevereiro", "27 e 28 fev · 4 habilidades, cronometrado"],
};
export function pathPage(app, lang = "de") {
  const weeks = app.library.weeksOf(lang), done = app.store.progress.done, stops = [];
  const mark = (title, text) => h("li.milestone", h("span.knob", icon("path")), h("div", h("strong", title), h("p.muted.small", text)));
  for (let n = 1; n <= Math.max(8, weeks.at(-1)?.week ?? 0); n++) {
    const w = weeks.find((x) => x.week === n);
    if (!w) stops.push(h("li.planned", h("span.knob", String(n)), h("div", h("strong.muted", `Semana ${n}`), h("p.muted.small", `abre em ${shortDate(core.addDays(START, 7 * (n - 1)))}`))));
    else {
      stops.push(h("li", h("span.knob.full", String(n)), h("details.card", { open: true }, h("summary", h("small.accenttext", `SEMANA ${n}`), h("strong", w.title), h("span.muted.small", w.theme)),
        h("ul.lines", w.days.map((d) => {
          const k = d.blocks.filter((b) => core.blockKey(lang, d.date, b.id) in done).length;
          return h("li", h("a.line", { href: `#/hoje/${d.date}` }, ring(k / d.blocks.length, "", "ok"), h("span.grow", h("strong", `${d.label} ${shortDate(d.date)}`), h("small", d.title)), h("span.small.muted", `${k}/${d.blocks.length}`)));
        })))));
    }
    if (MILESTONES[n]) stops.push(mark(...MILESTONES[n]));
  }
  stops.push(mark("Simulado trimestral", "fim de março · prova oficial e nível estimado"), lang === "de" ? mark("Prova de alemão B1", "junho de 2027") : mark("Meta de inglês: C1", "vocabulário ativo"));
  return h("div.page", { class: lang }, langTabs(lang, (l) => { location.hash = `#/trilha/${l}`; }), h("h1", lang === "de" ? "A1 → B1" : "B2 → C1"),
    h("p.muted", lang === "de" ? "Cerca de 9h por semana, prova em junho de 2027" : "Cerca de 5h por semana, foco em vocabulário ativo"), h("ol.path", stops));
}

const EXAMS = [
  ["Teste de partida", "2027-01-02", "2 e 3 jan · diagnóstico das 4 habilidades nos dois idiomas"],
  ["Teste mensal de janeiro", "2027-01-30", "30 e 31 jan · leitura, escuta, escrita e fala, cronometrado"],
  ["Teste mensal de fevereiro", "2027-02-27", "27 e 28 fev · 4 habilidades, cronometrado"],
  ["Simulado trimestral", "2027-03-27", "fim de março · prova oficial e nível estimado por habilidade"],
];
export function testsPage(app) {
  const { store, library } = app, p = store.progress, today = core.isoDay();
  const checks = library.weeks.flatMap((w) => w.days.filter((d) => d.evaluation).map((d) => ({ week: w.week, date: d.date, lang: w.language, blocks: d.blocks })));
  const dates = [...new Set(checks.map((c) => c.date))].sort();
  const next = [...EXAMS.map(([title, date]) => ({ title, date })), ...dates.map((date) => ({ date, title: `Check da semana ${checks.find((c) => c.date === date).week}` }))]
    .filter((x) => x.date >= today).sort((a, b) => a.date.localeCompare(b.date))[0];
  const wait = next && core.daysBetween(today, next.date);
  const score = (block) => {
    const ids = block.parts.filter((x) => x.type === "summary").flatMap((x) => x.groups.flatMap((g) => g.ids)), all = ids.map((id) => p.scores[id]);
    if (!ids.length || !all.every(Boolean)) return null;
    return core.percent({ correct: all.reduce((n, s) => n + s.correct, 0), total: all.reduce((n, s) => n + s.total, 0) });
  };
  const notas = p.grades.filter((g) => core.NOTAS_TIPOS.includes(g.tipo)).sort((a, b) => a.data.localeCompare(b.data));
  return h("div.page", h("h1", "Testes"), h("p.muted", "Check toda semana no domingo, teste das 4 habilidades no fim do mês e simulado no fim do trimestre."),
    next && h("p.hero.finished.ink", h("small", "PRÓXIMO TESTE"), h("strong", next.title), h("span", wait === 0 ? "Hoje" : wait === 1 ? "Amanhã" : `Em ${wait} dias · ${day(next.date)}`)),
    h("h2", "Checks semanais"),
    dates.map((date) => h("section.card", h("p.muted.small", `Semana ${checks.find((c) => c.date === date).week} · ${day(date)}`), checks.filter((c) => c.date === date).map((c) =>
      h("ul.lines", { class: c.lang }, c.blocks.map((b) => {
        const key = core.blockKey(c.lang, date, b.id), s = score(b);
        return h("li", h("a.line", { href: taskHref(key, { lang: c.lang, block: b }) }, badge(c.lang), h("span.grow", h("strong", b.title), h("small", `${b.when} · ${b.minutes} min`)), h("span.small.muted", s != null ? `${s}%` : key in p.done ? "feito" : "")));
      }))))),
    h("h2", "Notas das avaliações"),
    p.grades.length ? h("section.card", h("ul.lines", [...p.grades].sort((a, b) => b.data.localeCompare(a.data)).map((g) => h("li", h("span.line", badge(g.idioma === "alemao" ? "de" : "en"),
      h("span.grow", h("strong", g.habilidade.replaceAll("_", " ").replace(/^./, (c) => c.toUpperCase())), h("small", `${shortDate(g.data)} · ${g.tipo}`)), h("strong", `${g.nota}%`))))),
    notas.length ? h("div", button("Copiar JSON para o notas.json", () => copyText(JSON.stringify(notas), "JSON copiado"), { ico: "copy" })) : h("p.muted.small", "Checks semanais ficam só aqui. Testes mensais e simulados vão para o notas.json."))
      : h("p.muted", "Os resultados dos checks de domingo aparecem aqui."),
    h("h2", "Provas maiores"), h("ul.list", EXAMS.map(([title, , text]) => h("li", h("span.item", icon("path"), h("span.grow", h("strong", title), h("small", text)))))));
}

export function progressPage(app) {
  const { store, library } = app, p = store.progress, today = core.isoDay();
  const run = core.streak(p, today, library.isAudio), week = [...Array(7)].map((_, i) => core.addDays(today, i - 6));
  const minutes = week.map((d) => p.minutes[d] ?? 0), max = Math.max(60, ...minutes);
  return h("div.page", h("h1", "Progresso"),
    h("section.card", h("div.stats", stat(run.days, "dias seguidos"), stat(run.freezesLeft, "folgas no mês"), stat(minutes.reduce((a, b) => a + b, 0), "min em 7 dias"))),
    h("section.card", h("h3", "Minutos por dia"), h("ol.bars", week.map((d, i) => h("li", { class: d === today ? "on" : "", "aria-label": `${day(d)}: ${minutes[i]} min` },
      h("small", minutes[i] ? String(minutes[i]) : ""), h("i", { style: { height: `${(minutes[i] / max) * 100}%` } }), h("small", WEEK_SHORT[core.weekday(d)]))))),
    h("div.columns", LANG_CODES.map((lang) => {
      const all = [...library.blocks].filter(([, b]) => b.lang === lang), done = all.filter(([k]) => k in p.done);
      return h("section.card.center", { class: lang }, badge(lang), ring(all.length ? done.length / all.length : 0, `${done.length}/${all.length}`, "big accent"),
        h("p.muted.small", "tarefas feitas"), h("strong", minutesText(done.reduce((n, [, b]) => n + b.block.minutes, 0))));
    })));
}

export function settingsPage(app) {
  const { store, library } = app, s = store.progress.settings;
  const set = (change) => { store.update((p) => Object.assign(p.settings, change)); };
  const goal = h("output", `${s.dailyGoal} min`);
  const voices = h("div.stack"), rate = voicePrefs().rate ?? 1, rateText = h("output", `${rate.toFixed(2).replace(".", ",")}×`);
  const drawVoices = () => voices.replaceChildren(...LANG_CODES.map((lang) => {
    const tts = library.tts(lang), list = voicesFor(tts);
    return h("label.labeled", h("span", `Voz do ${LANGS[lang].label.toLowerCase()}`), h("select", { disabled: !list.length, onchange: (e) => {
      setVoicePrefs({ [tts]: e.target.value });
      speak(lang === "de" ? "Hallo! Ich lerne jeden Tag ein bisschen Deutsch." : "Hi! Consistency beats intensity.", tts);
    } }, list.length ? list.map((v) => h("option", { value: v.voiceURI, selected: v.voiceURI === voicePrefs()[tts] }, v.name)) : h("option", "Nenhuma voz neste navegador")));
  }));
  drawVoices();
  onVoices(drawVoices);

  const pairing = h("section.card", h("h3", "App Android"), h("p.muted", "Ligue o app a este site para os dois usarem o mesmo progresso. O celular precisa estar na rede de casa ou na VPN."),
    button("Mostrar código", async () => {
      try {
        const { token } = await app.api("api/pairing");
        const url = new URL(".", location.href.split("#")[0]).href.replace(/\/$/, "");
        const show = (code) => pairing.replaceChildren(h("h3", "App Android"),
          h("p.muted", "Neste celular, toque em Ligar o app. Em outro aparelho, abra o app em Configurações › Site e digite o endereço e o código."),
          h("div", h("a.btn.primary", { href: `idiomas://parear?url=${encodeURIComponent(url)}&codigo=${encodeURIComponent(code)}` }, icon("phone"), "Ligar o app")),
          h("label.labeled", h("span", "Endereço"), h("input", { readOnly: true, value: url })), h("label.labeled", h("span", "Código"), h("input", { readOnly: true, value: code })),
          h("p.muted.small", "Se o app pedir usuário e senha de app, crie a senha no Authentik: suas configurações › Credentials › New App Password. Ponha uma validade longa em Expires on. A sua senha normal não serve."),
          h("p.muted.small", "Quem tem o código lê e muda o seu progresso. Se ele vazar, gere outro: o app para de sincronizar até receber o novo."),
          h("div", button("Gerar outro código", async () => {
            try { show((await app.api("api/pairing", { method: "POST", headers: { "Content-Type": "application/json" }, body: "{}" })).token); toast("Código novo. O antigo não vale mais."); } catch { toast("Não consegui gerar o código agora."); }
          })));
        show(token);
      } catch { toast("Não consegui falar com o servidor."); }
    }, { ico: "phone" }));

  return h("div.page", h("h1", "Configurações"),
    h("section.card", h("h3", "Perfil"), h("label.labeled", h("span", "Seu nome"), h("input", { type: "text", value: s.name, onchange: (e) => set({ name: e.target.value.trim() }) })),
      h("label.labeled", h("span", "Meta diária ", goal), h("input", { type: "range", min: 10, max: 240, step: 10, value: s.dailyGoal, oninput: (e) => { goal.textContent = `${e.target.value} min`; }, onchange: (e) => set({ dailyGoal: +e.target.value }) }))),
    h("section.card", h("h3", "Voz neste navegador"), voices, h("label.labeled", h("span", "Velocidade ", rateText), h("input", { type: "range", min: 0.6, max: 1.3, step: 0.05, value: rate,
      oninput: (e) => { rateText.textContent = `${(+e.target.value).toFixed(2).replace(".", ",")}×`; }, onchange: (e) => setVoicePrefs({ rate: +e.target.value }) }))),
    pairing,
    h("section.card", h("h3", "Dados"), h("p.muted", "O progresso fica neste navegador e no servidor de casa. Conversa com o Claude, lembretes e Google Drive continuam só no app."),
      h("div", button("Baixar uma cópia", () => {
        const url = URL.createObjectURL(new Blob([JSON.stringify(store.progress)], { type: "application/json" }));
        h("a", { href: url, download: `idiomas-backup-${core.isoDay()}.json` }).click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      }))));
}
