// A lição: Entender e Praticar, com uma tela para cada tipo de parte.
import * as core from "./core.js";
import { LANGS } from "./core.js";
import { speak, stop, voicesFor } from "./speech.js";
import { badge, bar, button, copyText, decimal, h, icon, plural, rich, ring, stat, toast, withUmlauts } from "./ui.js";

/** Onde cada conjunto de exercícios parou, enquanto a página está aberta. */
const positions = new Map();

const card = (...children) => h("section.card", ...children);

export function noVoice(tts) {
  return voicesFor(tts).length ? null : h("p.warn",
    `Este navegador não tem voz em ${tts.startsWith("de") ? "alemão" : "inglês"}. O Chrome e o Edge costumam trazer; nos outros, instale a voz no sistema.`);
}

/** Botão redondo de ouvir. Um segundo toque para. */
export function listenButton(text, tts, { rate = 1, onRange, label = "Ouvir", cls = "" } = {}) {
  let playing = false;
  const el = h("button.listen", { type: "button", "aria-label": label, title: label, class: cls }, icon("volume"));
  const set = (on) => { playing = on; el.classList.toggle("on", on); el.replaceChildren(icon(on ? "stop" : "volume")); if (!on) onRange?.(0, 0); };
  el.play = (r = rate) => {
    if (speak(text, tts, { rate: r, onRange, onEnd: () => set(false) })) set(true);
    else toast("Este navegador não tem voz para este idioma.");
  };
  el.onclick = () => { if (playing) { stop(); set(false); } else el.play(); };
  return el;
}

/** Texto que destaca o trecho falado. */
export function followText(text) {
  const el = h("p.reading", text);
  el.mark = (a, b) => {
    if (b > a) el.replaceChildren(text.slice(0, a), h("mark", text.slice(a, b)), text.slice(b));
    else el.replaceChildren(text);
  };
  return el;
}

export function addCardForm(ctx, { front = "Frente", back = "Verso" } = {}) {
  const f = h("input", { type: "text", autocapitalize: "off", "aria-label": front, placeholder: front });
  const b = h("textarea", { rows: 2, "aria-label": back, placeholder: back });
  return h("form.stack", {
    onsubmit: (e) => {
      e.preventDefault();
      if (!f.value.trim() || !b.value.trim()) return toast("Preencha a frente e o verso.");
      ctx.store.update((p) => core.addCard(p, ctx.lang, f.value, b.value));
      f.value = b.value = "";
      f.focus();
      toast("Cartão adicionado ao baralho");
    },
  }, withUmlauts(f, ctx.lang), b, h("button.btn.accent", { type: "submit" }, "Adicionar ao baralho"));
}

/* ---------- exercícios, um item por vez ---------- */

function exercise(part, title, ctx, item) {
  const root = card(), total = part.items.length;
  const draw = (focus) => {
    const saved = ctx.store.progress.scores[part.id];
    const pos = positions.get(part.id) ?? { results: [] };
    positions.set(part.id, pos);
    const i = pos.results.length;
    const segments = h("div.segments", part.items.map((_, n) => h("i", {
      class: saved ? (n < saved.correct ? "ok" : "") : n < i ? (pos.results[n] ? "ok" : "bad") : n === i ? "now" : "",
    })));
    const head = h("header.row", h("strong.grow", title), !saved && h("span.muted", `${i + 1} de ${total}`));
    if (saved) {
      const pct = core.percent(saved);
      const message = pct >= 90 ? "Excelente!" : pct >= 70 ? "Muito bem" : pct >= 50 ? "Quase lá" : "Vale revisar o conteúdo";
      root.replaceChildren(head, segments, h("div.row.result", ring(pct / 100, `${pct}%`, "big ok"),
        h("div", h("h3", message), h("p.muted", `${saved.correct} de ${saved.total} certos`),
          button("Refazer", () => {
            positions.delete(part.id);
            ctx.store.update((p) => {
              delete p.scores[part.id];
              part.items.forEach((_, n) => delete p.answers[`${part.id}-${n}`]);
            });
            draw(true);
          }))));
      return;
    }
    const answer = (value) => ctx.store.update((p) => { p.answers[`${part.id}-${i}`] = value; });
    const next = (ok) => {
      stop();
      pos.results.push(ok);
      if (pos.results.length === total) {
        positions.delete(part.id);
        ctx.store.update((p) => { p.scores[part.id] = { correct: pos.results.filter(Boolean).length, total }; });
        ctx.refresh();
      }
      draw(true);
    };
    const body = h("div.stack");
    root.replaceChildren(head, segments, body);
    item(part.items[i], body, { answer, next, focus });
  };
  draw(false);
  return root;
}

function promptLine(text) {
  return h("p.reading.prompt", text.split("___").flatMap((t, i) => (i ? [h("span.gap", "____"), t] : [t])));
}

/** Campo de resposta com verificação: Enter verifica e, depois, continua. */
function typed(body, { answer, next, focus }, { lang, placeholder, judge, solution, extra }) {
  const input = h("input", { type: "text", autocapitalize: "off", autocomplete: "off", spellcheck: false, placeholder, "aria-label": placeholder });
  const feedback = h("div", { role: "status" });
  const submit = h("button.btn.primary", { type: "submit" }, "Verificar");
  let verdict = null;
  body.append(h("form.stack", {
    onsubmit: (e) => {
      e.preventDefault();
      if (verdict) return next(verdict === "ok");
      if (!input.value.trim()) return;
      verdict = judge(input.value);
      answer(input.value);
      input.readOnly = true;
      input.classList.add(verdict);
      feedback.replaceChildren(h("div.feedback", { class: verdict },
        h("strong", { ok: "Certo!", almost: "Quase: confira acentos e tremas", bad: "Ainda não" }[verdict]),
        verdict !== "ok" && h("p", `Resposta: ${solution}`), extra && h("p.muted", extra)));
      submit.textContent = "Continuar";
    },
  }, withUmlauts(input, lang), feedback, submit));
  if (focus) input.focus();
}

/* ---------- partes ---------- */

const PARTS = {
  text: (p) => rich("p.reading", p.html),
  heading: (p) => h("h2", p.text),
  table: (p) => card(h("div.scroll", h("table", h("tbody", p.rows.map((r) => h("tr", r.map((c) => rich("td", c)))))))),
  audio(p, ctx) {
    const text = followText(p.text);
    const main = listenButton(p.text, ctx.tts, { rate: 0.95, onRange: text.mark });
    const translation = h("p.reading.muted", { hidden: true }, p.translation ?? "");
    const toggle = button("Mostrar tradução", () => {
      translation.hidden = !translation.hidden;
      toggle.textContent = translation.hidden ? "Mostrar tradução" : "Esconder tradução";
    }, { kind: "link" });
    return card(
      h("div.row", main, h("strong.grow", "Áudio"), button("Devagar", () => main.play(0.7))),
      noVoice(ctx.tts), text, p.translation && toggle, translation,
      h("div", button("Fazer shadowing deste texto", () => ctx.shadow(p.text), { ico: "wave" })),
    );
  },
  vocab(p, ctx) {
    let i = 0, flipped = false, list = false;
    const root = h("section.stack");
    const say = (v) => speak(core.speakable(v.term), ctx.tts, { rate: 0.9 });
    const go = (n) => { i = (i + n + p.items.length) % p.items.length; flipped = false; draw(); root.querySelector(".flash")?.focus(); };
    const draw = () => {
      const v = p.items[i];
      root.replaceChildren(
        h("div.row", h("strong.grow", list ? plural(p.items.length, "palavra", "palavras") : `Cartão ${i + 1} de ${p.items.length}`),
          button(list ? "Cartões" : "Lista", () => { list = !list; draw(); })),
        list
          ? card(h("ul.lines", p.items.map((x) => h("li", h("button.line", { type: "button", onclick: () => say(x) }, h("strong.grow", x.term), h("span.muted", x.meaning))))))
          : h("div.row", h("button.round", { type: "button", "aria-label": "Palavra anterior", onclick: () => go(-1) }, icon("back")),
            h("button.flash", {
              type: "button", class: flipped ? "back" : "",
              onclick: () => { flipped = !flipped; if (flipped) say(v); draw(); root.querySelector(".flash").focus(); },
              onkeydown: (e) => { if (e.key === "ArrowRight") go(1); if (e.key === "ArrowLeft") go(-1); },
            }, h("span", flipped ? v.meaning : v.term), h("small", flipped ? v.term : "toque para virar")),
            h("button.round", { type: "button", "aria-label": "Próxima palavra", onclick: () => go(1) }, icon("next"))),
      );
    };
    draw();
    return root;
  },
  chips: (p) => chips(p.items),
  copy: (p) => h("div", button(p.label, () => copyText(p.text, p.message ?? "Copiado"), { ico: "copy" })),
  prompt: (p) => card(
    h("strong", p.title), h("p.muted.small", "Prompt para usar com a IA, depois de tentar sozinho."),
    h("details", h("summary", "Ver o prompt"), h("p.sand", p.text)),
    h("div.row", button("Copiar", () => copyText(p.text, "Prompt copiado"), { ico: "copy" }),
      h("a.btn.clay", { href: `https://claude.ai/new?q=${encodeURIComponent(p.text)}`, target: "_blank", rel: "noopener" }, icon("external"), "Abrir no Claude"))),
  links: (p) => card(h("ul.lines", p.items.map((l) => h("li", l.url
    ? h("a.line", { href: l.url, target: "_blank", rel: "noopener" }, icon("external"), h("span.grow", l.title))
    : h("span.line.muted", icon("book"), h("span.grow", l.title)))))),
  fill: (p, ctx) => exercise(p, "Complete", ctx, (item, body, step) => {
    body.append(promptLine(item.prompt));
    typed(body, step, {
      lang: ctx.lang, placeholder: "Sua resposta", solution: item.answers[0],
      judge: (a) => (core.isCorrect(a, item.answers) ? "ok" : core.isAlmost(a, item.answers) ? "almost" : "bad"),
    });
  }),
  dictation: (p, ctx) => exercise(p, "Ditado: escreva o que ouvir", ctx, (item, body, step) => {
    const listen = listenButton(item.audio, ctx.tts, { rate: 0.9, cls: "big" });
    body.append(h("div.row", listen, button("Devagar", () => listen.play(0.65))), noVoice(ctx.tts) ?? "");
    typed(body, step, {
      lang: ctx.lang, placeholder: "O que você ouviu", solution: item.answers[0], extra: `Áudio: ${item.audio}`,
      judge: (a) => (core.isCorrectNumber(a, item.answers) || core.isCorrect(a, item.answers) ? "ok" : "bad"),
    });
    if (step.focus) listen.play();
  }),
  choice: (p, ctx) => exercise(p, p.items.some((x) => x.audio) ? "Ouça e escolha" : "Escolha a resposta", ctx, (item, body, step) => {
    if (item.audio) {
      const listen = listenButton(item.audio, ctx.tts, { rate: 0.95, cls: "big" });
      body.append(h("div.row", listen, h("span.muted", "Ouvir")), noVoice(ctx.tts) ?? "");
      if (step.focus) listen.play();
    }
    const go = h("div");
    const options = item.options.map((o, n) => h("button.option", {
      type: "button",
      onclick: () => {
        step.answer(String(n));
        options.forEach((el, k) => { el.disabled = true; if (k === item.answer) el.classList.add("ok"); else if (k === n) el.classList.add("bad"); });
        const next = button("Continuar", () => step.next(n === item.answer), { kind: "primary" });
        go.replaceChildren(next);
        next.focus();
      },
    }, o));
    body.append(promptLine(item.prompt), h("div.stack.tight", options), go);
    if (step.focus) options[0].focus();
  }),
  write(p, ctx) {
    const area = h("textarea.reading", { rows: p.minWords > 40 ? 10 : 4, placeholder: p.placeholder ?? "", value: ctx.store.progress.texts[p.id] ?? "", "aria-label": "Seu texto" });
    const count = h("div"), found = h("div.stack.tight");
    let timer;
    const save = () => { clearTimeout(timer); if (area.value !== (ctx.store.progress.texts[p.id] ?? "")) ctx.store.update((s) => { s.texts[p.id] = area.value; }); };
    const draw = () => {
      const n = core.wordCount(area.value), ok = n >= p.minWords;
      count.replaceChildren(h("div.row", bar(n / Math.max(1, p.minWords), ok ? "ok grow" : "grow"), h("strong.small", { class: ok ? "good" : "muted" }, `${n} de ${p.minWords} palavras`)));
      if (!p.detect || !ctx.week.targetWords?.length) return;
      const used = core.hits(area.value, ctx.week.targetWords), generic = core.genericHits(area.value, ctx.week.genericWords ?? []);
      found.replaceChildren(...[
        used.length && h("p.muted.small", "Substitutos usados"), used.length && chips(used, "ok"),
        generic.length && h("p.muted.small", "Palavras genéricas que ainda aparecem"), generic.length && chips(generic.map(([w, n]) => `${w} × ${n}`), "bad"),
      ].filter(Boolean));
    };
    area.oninput = () => { draw(); clearTimeout(timer); timer = setTimeout(save, 600); };
    area.onblur = save;
    ctx.onLeave(save);
    draw();
    return h("section.stack", h("strong", "Escreva sem tradutor e sem IA"), withUmlauts(area, ctx.lang), count, found);
  },
  form: (p, ctx) => fields(p, ctx, "text"),
  numbers: (p, ctx) => fields(p, ctx, "decimal"),
  timer(p, ctx) {
    let round = 0, left = p.seconds[0], end = 0, timer = null;
    const root = card();
    const clock = (s) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;
    const pause = () => { clearInterval(timer); timer = null; };
    const tick = () => {
      left = Math.max(0, Math.round((end - Date.now()) / 1000));
      if (left === 0) {
        pause();
        toast(round + 1 < p.seconds.length ? "Rodada terminada" : "Tempo!");
        if (round + 1 < p.seconds.length) left = p.seconds[++round];
      }
      draw();
    };
    const draw = () => root.replaceChildren(h("div.row.result", ring(left / p.seconds[round], clock(left), "big accent"), h("div.stack.tight",
      h("strong", p.seconds.length > 1 ? `Rodada ${round + 1} de ${p.seconds.length}` : "Cronômetro"),
      h("div.row",
        button(timer ? "Pausar" : left < p.seconds[round] ? "Continuar" : "Iniciar", () => {
          if (timer) pause(); else { end = Date.now() + left * 1000; timer = setInterval(tick, 250); }
          draw();
        }, { kind: "accent" }),
        button("Zerar", () => { pause(); round = 0; left = p.seconds[0]; draw(); })))));
    ctx.onLeave(pause);
    draw();
    return root;
  },
  summary: (p, ctx) => live(ctx, () => {
    const scores = ctx.store.progress.scores;
    const rows = p.groups.map((g) => {
      const list = g.ids.map((id) => scores[id]).filter(Boolean);
      const sum = { correct: list.reduce((n, s) => n + s.correct, 0), total: list.reduce((n, s) => n + s.total, 0) };
      return { label: g.label, pct: core.percent(sum), done: list.length === g.ids.length };
    });
    const complete = rows.every((r) => r.done);
    return [h("h3", "Resultado da semana"),
      ...rows.map((r) => h("div", h("div.row", h("span.grow", r.label), h("strong", { class: r.done ? "" : "muted" }, r.done ? `${r.pct}%` : "falta fazer")), bar(r.done ? r.pct / 100 : 0, "accent"))),
      button("Salvar no histórico", () => {
        ctx.store.update((s) => core.saveGrades(s, rows.map((r) => ({
          data: ctx.date, idioma: LANGS[ctx.lang].idioma, tipo: "semanal", habilidade: core.skillKey(r.label), nota: r.pct,
          nivel_estimado: "", obs: `Check da semana ${ctx.week.week}`,
        }))));
        toast("Notas salvas em Testes");
      }, { kind: "accent", disabled: !complete }),
      !complete && h("p.muted.small", "Faça todos os exercícios acima para liberar.")];
  }),
  wordstats: (p, ctx) => live(ctx, () => {
    const text = ctx.store.progress.texts[p.source] ?? "";
    if (!text.trim()) return [h("p.muted", "O texto de sábado ainda está vazio. Ele aparece aqui quando você escrever.")];
    const generic = core.genericHits(text, ctx.week.genericWords ?? []), n = generic.reduce((s, [, k]) => s + k, 0);
    return [h("div.stats", stat(n, "palavras genéricas"), stat(decimal((n * 100) / Math.max(1, core.wordCount(text))), "por 100 palavras"),
      stat(core.hits(text, ctx.week.targetWords ?? []).length, "substitutos usados")),
    generic.length > 0 && chips(generic.map(([w, k]) => `${w} × ${k}`), "bad")];
  }),
  review(p, ctx) {
    const c = ctx.deck.counts(ctx.lang, ctx.store.progress), n = c.due + c.fresh;
    return h("a.launch", { href: `#/revisar/${ctx.lang}?volta=${ctx.key}${p.newCards ? `&bloco=${ctx.key}` : ""}` }, icon("cards"),
      h("span", h("strong", p.newCards ? "Começar a revisão com as palavras novas" : "Revisar agora"),
        h("small", n ? `${plural(n, "cartão", "cartões")} de ${LANGS[ctx.lang].label.toLowerCase()} esperando` : "Nada pendente agora")));
  },
  reading(p, ctx) {
    const done = ctx.store.progress.readings.filter((r) => r.block === ctx.key);
    return card(h("strong", "Leitura real"), p.hint && rich("p.muted.small", p.hint),
      done.length > 0 && h("p.good.small", `Feita: ${plural(done.length, "post", "posts")}, palpite ${done.map((r) => `${r.score}/3`).join(" · ")}`),
      h("div", h("a.btn.accent", { href: `#/leitura/${ctx.lang}?bloco=${ctx.key}` }, done.length ? "Ler outro post" : "Começar a leitura")));
  },
  readingstats(p, ctx) {
    const from = core.addDays(ctx.date, 1 - p.days), a = core.readingAverage(ctx.store.progress, ctx.lang, from, ctx.date);
    return card(h("strong", "Leitura real da semana"), h("p.muted", a
      ? `${plural(a.n, "leitura", "leituras")}, palpite médio ${decimal(a.avg)} de 3` : "Nenhuma leitura registrada nesta semana."));
  },
  addcards: (p, ctx) => card(h("strong", "Novo cartão"), p.hint && h("p.muted.small", p.hint), addCardForm(ctx)),
};

const chips = (items, cls = "") => h("ul.chips", { class: cls }, items.map((t) => h("li", t)));

/** Cartão que se redesenha quando um exercício da lição termina. */
function live(ctx, content) {
  const root = card();
  const draw = () => root.replaceChildren(...content().filter(Boolean));
  ctx.onRefresh(draw);
  draw();
  return root;
}

function fields(p, ctx, inputMode) {
  return card(p.fields.map((label, i) => {
    const key = `${p.id}-${i}`;
    let timer;
    const save = () => { clearTimeout(timer); if (input.value !== (ctx.store.progress.answers[key] ?? "")) ctx.store.update((s) => { s.answers[key] = input.value; }); };
    const input = h("input", { type: "text", inputMode, value: ctx.store.progress.answers[key] ?? "", oninput: () => { clearTimeout(timer); timer = setTimeout(save, 600); }, onblur: save });
    ctx.onLeave(save);
    return h("label.labeled", h("span", label), input);
  }));
}

/* ---------- a página da lição ---------- */

export function lessonPage(app, key) {
  const found = app.library.at(key);
  if (!found) return h("p", "Lição não encontrada.");
  const { lang, week, day, block } = found;
  const [learn, practice] = core.phases(block);
  const both = learn.length > 0 && practice.length > 0;
  let phase = learn.length ? 0 : 1, refreshers = [];
  const ctx = {
    ...app, lang, week, key, date: day.date, tts: app.library.tts(lang),
    refresh: () => refreshers.forEach((f) => f()),
    onRefresh: (f) => refreshers.push(f),
    shadow: (text) => { location.hash = `#/shadowing/${app.library.shadowTexts(lang).find((t) => t.text === text).id}?volta=${key}`; },
  };
  const root = h("article.lesson", { class: lang });
  const show = (n) => { phase = n; stop(); draw(); scrollTo(0, 0); };
  const draw = () => {
    refreshers = [];
    const done = key in app.store.progress.done;
    root.replaceChildren(
      h("header.lessonbar",
        h("a.round", { href: `#/hoje/${day.date}`, "aria-label": "Fechar lição", title: "Fechar" }, icon("close")),
        both && h("div.phases", ["1 · Entender", "2 · Praticar"].map((t, i) =>
          h("button", { type: "button", class: i <= phase ? "on" : "", ariaCurrent: i === phase ? "step" : null, onclick: () => show(i) }, t)))),
      h("div.title", h("p.row.small", badge(lang), h("span.muted", `${block.when} · ${block.minutes} min`)), h("h1", block.title),
        both && h("p.muted", phase === 0 ? "Primeiro entenda. Os exercícios vêm depois." : "Agora é com você.")),
      ...(phase === 0 ? learn : practice).map((p) => PARTS[p.type]?.(p, ctx) ?? h("p.warn", "Esta parte só abre no app.")),
      h("footer.actions", phase === 0 && both
        ? button("Entendi, vamos praticar", () => show(1), { kind: "primary wide" })
        : button(done ? "Concluída · voltar" : "Concluir tarefa", () => {
          if (!done) {
            app.store.update((p) => core.setDone(p, key, lang, block.minutes, true));
            toast(`Feito! +${block.minutes} min de ${LANGS[lang].label.toLowerCase()}`);
          }
          location.hash = `#/hoje/${day.date}`;
        }, { kind: done ? "done wide" : "primary wide" })));
  };
  draw();
  return root;
}
