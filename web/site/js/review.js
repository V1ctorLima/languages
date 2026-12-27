// Praticar: baralhos, sessão de revisão, busca de cartões, shadowing e leitura real.
import * as core from "./core.js";
import { LANGS } from "./core.js";
import { addCardForm, followText, listenButton, noVoice } from "./lesson.js";
import { speak, stop } from "./speech.js";
import { bar, button, decimal, h, icon, langTabs, plural, ring, stat, toast } from "./ui.js";

const lower = (lang) => LANGS[lang].label.toLowerCase();
const top = (href, ...children) => h("header.lessonbar", h("a.round", { href, "aria-label": "Fechar", title: "Fechar" }, icon("close")), ...children);
const backTo = (app, params, fallback) => (app.library.at(params.get("volta") ?? "") ? `#/licao/${params.get("volta")}` : fallback);
const translateUrl = (text, lang) => `https://translate.google.com/?sl=${lang}&tl=pt&op=translate&text=${encodeURIComponent(text.slice(0, 4000))}`;

export function practicePage(app, lang = "de", section = "cartoes") {
  const { store, deck, library } = app, p = store.progress;
  const sections = [["cartoes", "Cartões"], ["shadowing", "Shadowing"]];
  const root = h("div.page", { class: lang }, h("h1", "Praticar"),
    langTabs(lang, (l) => { location.hash = `#/praticar/${l}/${section}`; }),
    h("nav.segmented", sections.map(([id, label]) => h("a", { href: `#/praticar/${lang}/${id}`, class: id === section ? "on" : "" }, label))));
  if (section === "shadowing") {
    root.append(h("p.muted", "Ouça uma frase e repita junto, imitando ritmo e entonação. O tempo conta como áudio no dia mínimo."),
      h("ul.list", library.shadowTexts(lang).map((t) => h("li", h("a.item", { href: `#/shadowing/${t.id}` }, h("span.dot", icon("wave")),
        h("span.grow", h("strong", t.title), h("small", `${t.subtitle} · ${plural(t.sentences.length, "frase", "frases")}`)))))));
    return root;
  }
  const c = deck.counts(lang, p), todo = c.due + c.fresh, perDay = deck.newPerDay(lang, p);
  const setPerDay = (n) => { store.update((s) => { s.newPerDay[lang] = Math.min(100, Math.max(0, n)); }); app.render(); };
  const week = core.readingAverage(p, lang, core.addDays(core.isoDay(), -6), core.isoDay());
  const mine = p.customCards.filter((x) => x.lang === lang).reverse();
  root.append(
    h("section.card", h("div.stats", stat(c.due, "para revisar"), stat(c.fresh, "novos hoje"), stat(c.learned, "no baralho"), stat(c.mature, "maduros")),
      h("div.row", todo ? h("a.btn.accent.grow", { href: `#/revisar/${lang}` }, `Estudar ${plural(todo, "cartão", "cartões")}`) : h("span.btn.done.grow", "Tudo em dia"),
        h("a.btn", { href: `#/cartoes/${lang}` }, "Ver todos")),
      h("div.row", h("span.grow.muted", "Novos por dia"), h("button.round", { type: "button", "aria-label": "Menos", onclick: () => setPerDay(perDay - 5) }, "−"),
        h("strong", String(perDay)), h("button.round", { type: "button", "aria-label": "Mais", onclick: () => setPerDay(perDay + 5) }, "+"))),
    h("a.item.boxed", { href: `#/leitura/${lang}` }, h("span.dot", icon("book")), h("span.grow", h("strong", "Leitura real"),
      h("small", week ? `Nesta semana: ${plural(week.n, "leitura", "leituras")}, palpite médio ${decimal(week.avg)} de 3` : "Cole um post, toque nas palavras novas e dê nota ao seu palpite."))),
    h("h2", "Baralhos"),
    h("ul.list", deck.decks(lang, p).map((d) => {
      const n = deck.counts(lang, p, d.id);
      return h("li", h(n.due + n.fresh ? "a.item" : "span.item", { href: n.due + n.fresh ? `#/revisar/${lang}?baralho=${d.id}` : null }, ring(n.total ? n.learned / n.total : 0, "", "accent"),
        h("span.grow", h("strong", d.title), h("small", `${plural(n.total, "cartão", "cartões")} · ${n.learned} no baralho`)),
        n.due > 0 && h("span.count.due", { title: "para revisar" }, String(n.due)), n.fresh > 0 && h("span.count.fresh", { title: "novos hoje" }, String(n.fresh))));
    })),
    h("p.muted.small", "Azul: para revisar. Verde: novos hoje."),
    h("details.card", h("summary", "Novo cartão"), addCardForm({ ...app, lang }, lang === "de"
      ? { front: "Palavra em alemão, com artigo", back: "Significado em português" } : {})),
  );
  if (mine.length) {
    root.append(h("h2", "Seus cartões"), h("ul.list", mine.map((x) => h("li", h("span.item", h("span.grow", h("strong", x.front), h("small", x.back || "falta conferir")),
      h("button.round", { type: "button", "aria-label": `Apagar ${x.front}`, title: "Apagar", onclick: (e) => {
        // Dois toques para apagar: some também do app.
        const b = e.currentTarget;
        if (!b.classList.contains("sure")) { b.classList.add("sure"); toast("Toque de novo para apagar"); setTimeout(() => b.classList.remove("sure"), 3000); return; }
        store.update((s) => { s.customCards = s.customCards.filter((k) => k.id !== x.id); delete s.cards[x.id]; });
        app.render();
      } }, icon("trash")))))));
  }
  return root;
}

/** Uma sessão: vira com espaço, responde com 1 a 4. */
export function reviewPage(app, lang, params) {
  const { store, deck, library } = app, tts = library.tts(lang);
  const back = params.get("volta"), block = params.get("bloco"), deckId = params.get("baralho");
  if (block) store.update((p) => { if (!p.unlocked.includes(block)) p.unlocked.push(block); });
  const queue = deck.queue(lang, store.progress, { block, deckId });
  const from = library.at(back ?? "");
  const auto = from && core.isReviewOnly(from.block);
  const href = auto ? `#/hoje/${from.day.date}` : backTo(app, params, `#/praticar/${lang}`);
  let pos = 0, open = false, right = 0, tick = Date.now();
  const root = h("div.lesson.review", { class: lang });
  const flip = () => { open = true; draw(); };
  const answer = (rating) => {
    const c = queue[pos], now = Date.now(), seconds = Math.min(60, Math.max(1, Math.floor((now - tick) / 1000)));
    const next = store.update((p) => core.rate(p, c, rating, seconds, now));
    tick = now;
    if (rating !== "AGAIN") right++;
    if (next.due - now < 20 * 60000) queue.push(c); // volta em minutos: entra de novo no fim
    pos++;
    open = false;
    draw();
  };
  const finish = () => {
    if (auto && !(back in store.progress.done)) store.update((p) => core.setDone(p, back, lang, from.block.minutes, true));
    return [h("div.center.stack", h("h1", pos ? "Revisão feita" : "Nada pendente agora"),
      pos > 0 && h("p.muted", `${plural(pos, "resposta", "respostas")}, ${Math.round((100 * right) / pos)}% lembradas`),
      h("a.btn.primary", { href }, "Voltar"))];
  };
  const draw = () => {
    stop();
    if (pos >= queue.length) return root.replaceChildren(top(href), ...finish());
    const c = queue[pos], state = store.progress.cards[c.id], now = Date.now(), today = core.isoDay();
    const foreign = c.speakFront ? c.front : c.back;
    const listen = listenButton(core.speakable(foreign), tts, { rate: 0.85 });
    const face = h("div.bigcard", { class: open ? "back" : "", onclick: (e) => { if (!open && !e.target.closest("button")) flip(); } });
    if (!open) {
      face.append(...[!state && h("span.new", "NOVA"), h("p.front", c.front), c.context && contextLine(c),
        c.speakFront ? listen : h("p.accenttext", `Diga em ${lower(lang)}`), h("p.muted.small", "Tente lembrar, depois toque")].filter(Boolean));
    } else {
      face.append(...[h("p.muted", c.front), c.unchecked ? checkMeaning(c) : h("p.answer", c.back),
        c.guess && h("p.muted.small", `Seu palpite: ${c.guess}`), c.note && h("p.small.accenttext", c.note),
        c.example && h("p.reading", c.example, h("br"), h("span.muted", c.exampleTranslation ?? "")), c.context && contextLine(c), listen].filter(Boolean));
    }
    root.replaceChildren(top(href, bar(pos / queue.length, "accent grow"), h("strong.muted", String(queue.length - pos))), noVoice(tts) ?? "", face,
      h("footer.actions", open
        ? h("div.ratings", core.RATINGS.map(([id, label], i) => h("button", { type: "button", class: id.toLowerCase(), onclick: () => answer(id) },
          h("strong", label), h("small", core.preview(state, id, now, today)), h("kbd", String(i + 1)))))
        : button("Mostrar resposta", flip, { kind: "primary wide" })));
    if (open !== c.speakFront && store.progress.settings.autoPlay !== false) speak(core.speakable(foreign), tts, { rate: 0.9 });
  };
  const checkMeaning = (c) => {
    const input = h("input", { type: "text", placeholder: "Significado", "aria-label": "Significado" });
    return h("form.stack", { onsubmit: (e) => {
      e.preventDefault();
      const back = input.value.trim();
      if (!back) return;
      store.update((p) => { const own = p.customCards.find((x) => x.id === c.id); if (own) Object.assign(own, { back, checked: true }); });
      Object.assign(c, { back, unchecked: false });
      draw();
    } }, h("p.muted", "Confira o significado e guarde no cartão."), input, h("div.row",
      h("a.btn", { href: translateUrl(c.context || c.front, lang), target: "_blank", rel: "noopener" }, icon("external"), "Tradutor"), h("button.btn.accent", { type: "submit" }, "Salvar")));
  };
  app.onKey((e) => {
    if (pos >= queue.length || e.target.closest("input, textarea")) return;
    if (!open && (e.key === " " || e.key === "Enter") && !e.target.closest("button, a")) { e.preventDefault(); flip(); }
    else if (open && core.RATINGS[+e.key - 1]) answer(core.RATINGS[+e.key - 1][0]);
  });
  draw();
  return root;
}

function contextLine(c) {
  const i = c.context.toLowerCase().indexOf(c.front.toLowerCase());
  return h("p.reading.muted", i < 0 ? c.context : [c.context.slice(0, i), h("mark", c.context.slice(i, i + c.front.length)), c.context.slice(i + c.front.length)]);
}

export function browsePage(app, lang) {
  const { store, deck, library } = app, p = store.progress, now = Date.now(), tts = library.tts(lang);
  const all = deck.decks(lang, p).flatMap((d) => d.cards.map((c) => ({ c, deck: d.title })));
  const list = h("ul.list");
  const status = (s) => {
    if (!s) return ["nova", "good"];
    if (s.phase !== "REVIEW") return ["aprendendo", "warnt"];
    if (s.due <= now) return ["para revisar", "duet"];
    const d = Math.floor((s.due - now) / 86400000);
    return [`volta em ${d >= 30 ? `${Math.floor(d / 30)} m` : d ? `${d} d` : `${Math.max(1, Math.floor((s.due - now) / 3600000))} h`}`, "muted"];
  };
  const draw = (q = "") => list.replaceChildren(...all.filter(({ c }) => `${c.front} ${c.back}`.toLowerCase().includes(q.toLowerCase())).map(({ c, deck: title }) => {
    const [label, cls] = status(p.cards[c.id]);
    return h("li", h("button.item", { type: "button", onclick: () => speak(core.speakable(c.speakFront ? c.front : c.back), tts, { rate: 0.9 }) },
      h("span.grow", h("strong", c.front), h("small", `${c.back} · ${title}`)), h("span.small", { class: cls }, label)));
  }));
  draw();
  return h("div.page", { class: lang }, top(`#/praticar/${lang}`, h("h2.grow", `Cartões de ${lower(lang)} · ${all.length}`)),
    h("input", { type: "search", placeholder: "Buscar palavra ou tradução", "aria-label": "Buscar", oninput: (e) => draw(e.target.value) }), list);
}

export function shadowPage(app, id, params) {
  const { store, library } = app, lang = id.slice(0, 2), tts = library.tts(lang);
  const text = library.shadowTexts(lang).find((t) => t.id === id);
  if (!text) return h("p", "Texto não encontrado.");
  let i = 0, rate = 0.85, heard = false;
  const started = Date.now();
  // O tempo só conta se você ouviu ao menos uma frase; mais de 30 min parado na página não conta.
  app.onLeave(() => {
    const m = heard ? store.update((p) => core.addShadowing(p, lang, Math.min(1800, Math.round((Date.now() - started) / 1000)))) : 0;
    if (m) toast(`+${m} min de shadowing`);
  });
  const root = h("div.lesson", { class: lang });
  const draw = (play) => {
    stop();
    const line = followText(text.sentences[i]);
    const listen = listenButton(text.sentences[i], tts, { rate, onRange: line.mark, cls: "big" });
    listen.addEventListener("click", () => { heard = true; });
    const go = (n) => { i += n; heard = true; draw(true); };
    root.replaceChildren(top(backTo(app, params, `#/praticar/${lang}/shadowing`), bar((i + 1) / text.sentences.length, "accent grow"), h("strong.muted", `${i + 1}/${text.sentences.length}`)),
      noVoice(tts) ?? "", h("section.card.center.big", line, listen,
        h("nav.segmented", [[0.7, "0,7×"], [0.85, "0,85×"], [1, "1×"]].map(([r, label]) => h("button", { type: "button", class: r === rate ? "on" : "", onclick: () => { rate = r; draw(true); } }, label)))),
      h("p.muted.center", "Ouça, depois repita junto com a voz. Só avance quando a frase sair no ritmo."),
      h("footer.actions", h("div.row", button("Anterior", () => go(-1), { disabled: i === 0 }),
        button("Próxima", () => go(1), { kind: "primary grow", disabled: i === text.sentences.length - 1 }))));
    if (play) listen.play();
  };
  draw(false);
  return root;
}

export function readingPage(app, lang, params) {
  const { store } = app, today = core.isoDay(), max = core.maxWords(today), block = params.get("bloco") ?? "";
  const href = app.library.at(block) ? `#/licao/${block}` : `#/praticar/${lang}`;
  let step = 0, text = "", url = "", guess = "", score = -1;
  const picked = new Map(); // "frase:posição" → {word, sentence}
  const root = h("div.lesson", { class: lang });
  const go = (n) => { step = n; draw(); scrollTo(0, 0); };
  const steps = [
    () => {
      const area = h("textarea", { rows: 10, value: text, placeholder: "Texto", "aria-label": "Texto", oninput: () => { text = area.value; next.disabled = !text.trim(); } });
      const next = button("Começar a ler", () => go(1), { kind: "primary wide", disabled: !text.trim() });
      return [h("p.muted", "Cole o texto do post, ou de qualquer coisa real que esteja lendo."), area,
        h("input", { type: "url", value: url, placeholder: "Link (opcional)", "aria-label": "Link", oninput: (e) => { url = e.target.value; } }), next];
    },
    () => {
      const count = h("p.small.muted");
      const update = () => { count.textContent = `${picked.size} de ${max} palavras`; };
      update();
      return [h("strong", "Leia sem tradutor. Toque nas palavras que não conhece."), count,
        h("section.card.words", core.readingSentences(text).map((sentence, si) => h("p.reading", sentence.split(" ").flatMap((raw, wi) => {
          const word = core.tokens(raw)[0], key = `${si}:${wi}`;
          if (!word) return [raw, " "];
          return [h("button", { type: "button", class: picked.has(key) ? "on" : "", ariaPressed: String(picked.has(key)), onclick: (e) => {
            if (picked.has(key)) picked.delete(key);
            else if (picked.size < max) picked.set(key, { word, sentence: sentence.slice(0, 300) });
            else return toast(`Já são ${max} palavras. Tire uma para trocar.`);
            e.currentTarget.classList.toggle("on", picked.has(key));
            e.currentTarget.ariaPressed = String(picked.has(key));
            update();
          } }, raw), " "];
        })))), button("Escrever o que entendi", () => go(2), { kind: "primary wide" }), button("Trocar o texto", () => { picked.clear(); go(0); }, { kind: "link" })];
    },
    () => {
      const next = button("Agora traduzir", () => go(3), { kind: "primary wide", disabled: !guess.trim() });
      return [h("strong", "O que o texto diz?"), h("textarea", { rows: 4, value: guess, placeholder: "Em 1 ou 2 frases, em português, antes de traduzir", "aria-label": "Seu palpite",
        oninput: (e) => { guess = e.target.value; next.disabled = !guess.trim(); } }), next, button("Voltar ao texto", () => go(1), { kind: "link" })];
    },
    () => [h("strong", "Traduza e compare com o seu palpite."), h("p.sand", `Seu palpite: ${guess}`),
      h("div", h("a.btn", { href: translateUrl(text, lang), target: "_blank", rel: "noopener" }, icon("external"), "Abrir no tradutor")),
      h("strong", "Quanto o palpite acertou?"),
      h("div.ratings", ["Errei", "Só o assunto", "Quase tudo", "Certinho"].map((label, n) => h("button", { type: "button", class: n === score ? "on" : "", onclick: () => { score = n; draw(); } }, h("strong", String(n)), h("small", label)))),
      button(picked.size ? `Salvar leitura e ${plural(picked.size, "palavra", "palavras")}` : "Salvar leitura", () => {
        store.update((p) => core.saveReading(p, { lang, text, url, guess, score, words: [...picked.values()], block }, today, Date.now()));
        toast(picked.size ? "Leitura salva. As palavras estão no baralho Da leitura." : "Leitura salva");
        location.hash = href;
      }, { kind: "primary wide", disabled: score < 0 })],
  ];
  const draw = () => root.replaceChildren(top(href, h("h2.grow", `Leitura real · ${LANGS[lang].label}`)), ...steps[step]());
  draw();
  return root;
}
