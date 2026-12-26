"use strict";
{
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];
  const esc = (s) => String(s).replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);

  const START = new Date(2027, 0, 4); // segunda-feira da semana 1 do cronograma
  const LEVELS = [
    { id: "a1", name: "A1", from: 1, to: 4, about: "Janeiro: apresentar-se, casa, horas e compras." },
    { id: "a2", name: "A2", from: 5, to: 13, about: "Fevereiro e março: saúde, cidade, viagem, trabalho e festa." },
    { id: "b1", name: "B1", from: 14, to: 21, about: "Abril e maio: a luta para salvar o parque, com textos no formato da prova." },
  ];
  const CAST = {
    vogt: "Herr Vogt", nara: "Nara", kru: "Krümel", aydin: "Frau Aydin", brandt: "Dr. Brandt",
    ansage: "Alto-falante", stein: "Frau Stein", ade: "Herr Adeyemi", klein: "Herr Klein", jule: "Jule",
    mae: "Naras Mutter",
  };
  const TOKEN = /([A-Za-zÄÖÜäöüßé]+(?:-[A-Z][a-z]+)?)(?:\{([^}]+)\})?/g;

  // A prévia em página única troca estes caminhos por arquivos embutidos (scripts/build_preview.py).
  const asset = window.kiezAsset || ((path) => path);
  const withArt = (html) => html.replace(/src="(art\/[^"]+)"/g, (_, path) => `src="${asset(path)}"`);

  let stories, sounds, dict, names;

  /* ---------- o que fica salvo neste navegador ---------- */
  const KEY = "kiez:v1";
  const state = { done: {}, words: [], answers: {}, slow: false, echo: false, trans: false };
  try { Object.assign(state, JSON.parse(localStorage.getItem(KEY)) || {}); } catch { /* sem armazenamento */ }
  const save = () => {
    try { localStorage.setItem(KEY, JSON.stringify(state)); } catch { /* segue sem salvar */ }
    $("#count").textContent = state.words.length || "";
  };

  /* ---------- texto ---------- */
  const plain = (de) => de.replace(/\{[^}]+\}/g, "");
  const keyOf = (token, mark) =>
    names.has(token) ? null : mark || dict.forms[token] || dict.forms[token[0].toLowerCase() + token.slice(1)];

  function tappable(de) {
    let out = "", last = 0;
    for (const m of de.matchAll(TOKEN)) {
      const key = keyOf(m[1], m[2]);
      out += esc(de.slice(last, m.index));
      out += key
        ? `<button class="w${state.words.includes(key) ? " saved" : ""}" data-w="${esc(key)}">${esc(m[1])}</button>`
        : esc(m[1]);
      last = m.index + m[0].length;
    }
    return out + esc(de.slice(last));
  }
  const headword = (w) => (w.art ? `<span class="${w.art}">${esc(w.de)}</span>` : esc(w.de));

  /* ---------- áudio ---------- */
  const audio = new Audio();
  let run = 0; // cada reprodução nova cancela a anterior

  async function speak(src) {
    const mine = run;
    const url = await asset(`audio/${src}.mp3`);
    if (mine !== run) return false;
    return new Promise((resolve) => {
      audio.src = url;
      audio.playbackRate = state.slow ? 0.75 : 1;
      audio.onended = () => resolve(true);
      audio.onerror = () => resolve(false);
      audio.play().catch(() => resolve(false));
    });
  }
  function stop() {
    run++;
    audio.pause();
    $$(".playing, .your-turn").forEach((el) => el.classList.remove("playing", "your-turn"));
    $("#play").textContent = "Ouvir tudo";
  }
  async function once(src, el) {
    stop();
    const mine = run;
    el?.classList.add("playing");
    await speak(src);
    if (mine === run) el?.classList.remove("playing");
  }
  async function playAll() {
    stop();
    const mine = run;
    $("#play").textContent = "Parar";
    for (const li of $$(".lines li")) {
      li.classList.add("playing");
      li.scrollIntoView({ block: "center", behavior: matchMedia("(prefers-reduced-motion:reduce)").matches ? "auto" : "smooth" });
      const ok = await speak(li.dataset.a);
      if (mine !== run) return;
      li.classList.remove("playing");
      if (!ok) break;
      if (state.echo) {
        li.classList.add("your-turn");
        await new Promise((r) => setTimeout(r, (audio.duration * 1300) / audio.playbackRate + 500));
        if (mine !== run) return;
        li.classList.remove("your-turn");
      }
    }
    stop();
  }

  /* ---------- rua ---------- */
  const levelOf = (week) => LEVELS.find((l) => week >= l.from && week <= l.to);
  const currentWeek = () => Math.floor((new Date() - START) / 6048e5) + 1;

  function viewStreet() {
    const now = currentWeek();
    const next = stories.find((s) => !state.done[s.id]);
    const open = stories.filter((s) => state.done[s.id]).length;
    const house = (s) => `
      <li><a href="#${s.id}">
        ${s.week === now ? '<span class="now">Esta semana</span>' : ""}
        <img src="art/casa/${s.id}-${state.done[s.id] ? 1 : 0}.png" alt="" width="192" height="224">
        <div><strong lang="de">${esc(s.title)}</strong><span>Semana ${s.week}${state.done[s.id] ? ", lida" : ""}</span></div>
      </a></li>`;
    return `
      <section class="intro"><div class="wrap"><div class="txt">
        <h1 tabindex="-1">Uma rua em Berlim, do A1 ao B1</h1>
        <p>Nara chegou do Recife sem falar alemão e achou um papagaio no apartamento. Cada casa é um episódio da história e segue uma semana do seu cronograma. Termine o episódio e as persianas abrem.</p>
        <div class="row">
          ${next ? `<a class="btn main" href="#${next.id}">${open ? "Continuar" : "Começar"}: ${esc(next.title)}</a>` : ""}
          <a class="btn" href="#sons">Aprender os sons</a>
        </div>
        <p><strong>${open} de ${stories.length} casas abertas</strong></p></div>
        <img class="cast" src="art/turma.png" alt="Personagens da história: Herr Vogt, Nara, o papagaio Krümel, Frau Aydin, Herr Adeyemi, Jule e Frau Stein" width="528" height="174">
      </div></section>
      ${LEVELS.map((l) => `
        <section class="street" style="background:var(--${l.id})">
          <div class="wrap"><h2>${l.name}</h2><p>${l.about}</p></div>
          <ul class="houses">${stories.filter((s) => levelOf(s.week) === l).map(house).join("")}</ul>
        </section>`).join("")}`;
  }

  /* Completa a última fila de cada rua com pracinhas, para a calçada não ficar vazia. */
  function fillStreets() {
    $$(".houses").forEach((ul) => {
      $$(".square", ul).forEach((li) => li.remove());
      const cols = getComputedStyle(ul).gridTemplateColumns.split(" ").length;
      const gap = (cols - (ul.children.length % cols)) % cols;
      for (let i = 0; i < gap; i++)
        ul.insertAdjacentHTML("beforeend", withArt(`<li class="square" aria-hidden="true"><img src="art/casa/praca-${i % 2}.png" alt="" width="192" height="224"></li>`));
    });
  }

  /* ---------- episódio ---------- */
  function viewStory(s) {
    const level = levelOf(s.week);
    const line = ([who, de, pt], i) => {
      const src = `${s.id}/${String(i + 1).padStart(2, "0")}`;
      const narr = who === "narr";
      return `
        <li class="${narr ? "narr" : "talk"}" data-a="${src}">
          ${narr ? '<span class="face-gap"></span>' : `<img class="face" src="art/rosto/${who}.png" alt="" width="68" height="68">`}
          <div class="say">
            ${narr ? "" : `<p class="who">${CAST[who]}</p>`}
            <p class="de" lang="de">${tappable(de)}</p>
            <button class="peek">ver tradução</button>
            <p class="pt" hidden>${esc(pt)}</p>
          </div>
          <button class="icon" data-line aria-label="Ouvir a frase"><i></i></button>
        </li>`;
    };
    const quiz = (list, tf) => `
      <ol class="quiz">${list.map(([q, options, right]) => `
        <li><p class="q" lang="de">${esc(q)}</p>
          <div class="opts" data-right="${right}">${options.map((o) =>
            `<button class="btn" lang="de">${esc(o)}</button>`).join("")}</div></li>`).join("")}
      </ol><p class="result" role="status"${tf ? ' data-tf="1"' : ""}></p>`;
    const text = s.text && `
      <section class="part tint"><div class="wrap col">
        <h2>Leitura de prova: ${esc(s.text.kind)}</h2>
        <p class="hint">Leia uma vez sem traduzir e marque richtig ou falsch. Só depois confira a tradução.</p>
        <div class="paper" style="background:var(--bg)"><h3 lang="de">${esc(s.text.title)}</h3>
          ${s.text.de.map((de, i) => `
            <div data-a="${s.id}/t${i + 1}"><div style="display:block">
              <p class="de" lang="de">${tappable(de)}</p>
              <button class="peek">ver tradução</button><p class="pt" hidden>${esc(s.text.pt[i])}</p></div>
              <button class="icon" data-line aria-label="Ouvir o parágrafo"><i></i></button></div>`).join("")}
        </div><br>
        ${quiz(s.text.tf.map(([q, ok]) => [q, ["Richtig", "Falsch"], ok ? 0 : 1]), true)}
      </div></section>`;
    const answers = state.answers[s.id] || [];
    const next = stories[stories.indexOf(s) + 1];
    return `
      <section class="stage" style="background:var(--${level.id})"><div class="wrap">
        <div class="scene"><img src="art/cena/${s.id}.png" alt="Cena do episódio: ${esc(s.titlePt)}" width="768" height="480"></div>
        <div class="about">
          <h1 tabindex="-1" lang="de">${esc(s.title)}</h1>
          <p>${esc(s.titlePt)}</p>
          <dl><dt>Nível</dt><dd>${level.name}, semana ${s.week}</dd>
            <dt>Tema</dt><dd>${esc(s.theme)}</dd><dt>Gramática</dt><dd>${esc(s.grammar)}</dd></dl>
        </div>
      </div></section>
      <section class="part"><div class="wrap col">
        <h2>A história</h2>
        <p class="hint">Ouça antes de ler. Toque em uma palavra para ver o que ela significa. No modo Eco, o áudio para depois de cada frase para você repetir, como o Krümel.</p>
        <ol class="lines">${s.lines.map(line).join("")}</ol>
      </div></section>
      <section class="part" style="background:var(--${level.id})"><div class="wrap">
        <h2>${esc(s.note.title)}</h2>
        <p class="rule">${esc(s.note.text)}</p>
        <div class="pairs">${s.note.pairs.map(([de, pt]) => `<div><b lang="de">${esc(de)}</b>${esc(pt)}</div>`).join("")}</div>
      </div></section>
      <section class="part"><div class="wrap col">
        <h2>Complete</h2>
        <p class="hint">Sem voltar ao texto. Se não tiver ß, ä, ö ou ü no teclado, escreva ss, ae, oe ou ue.</p>
        <form id="fill"><ol class="fill">${s.fill.map(([q, , hint], i) => `
          <li><label for="f${i}" lang="de">${esc(q).replace("___",
            `<input id="f${i}" lang="de" autocomplete="off" autocapitalize="off" spellcheck="false" value="${esc(answers[i] || "")}">`)}
            <small lang="pt-BR" data-hint="${esc(hint)}">${esc(hint)}</small></label></li>`).join("")}</ol>
          <button class="btn main">Conferir</button><p class="result" role="status"></p></form>
      </div></section>
      ${text || ""}
      <section class="part${text ? "" : " tint"}"><div class="wrap col">
        <h2>Você entendeu a história?</h2><br>${quiz(s.quiz)}
      </div></section>
      <section class="part end" style="background:var(--${level.id})"><div class="wrap">
        <img id="house" src="art/casa/${s.id}-${state.done[s.id] ? 1 : 0}.png" alt="" width="192" height="224">
        <div class="do"><h2 lang="de">${esc(s.place)}</h2>
          <p id="endmsg">${state.done[s.id] ? "Esta casa já está aberta." : "Leu, ouviu e fez os exercícios? Abra as persianas."}</p>
          <div class="row"><button class="btn main" id="finish">${state.done[s.id] ? "Fechar para reler" : "Abrir as persianas"}</button>
          <a class="btn" href="#${next ? next.id : "rua"}">${next ? "Próximo episódio" : "Voltar para a rua"}</a></div></div>
      </div></section>`;
  }

  const fold = (t) => t.trim().toLowerCase().replace(/ä/g, "ae").replace(/ö/g, "oe").replace(/ü/g, "ue").replace(/ß/g, "ss");

  function checkFill(s) {
    let right = 0, blank = 0;
    s.fill.forEach(([, answer], i) => {
      const input = $(`#f${i}`), li = input.closest("li"), small = $("small", li);
      const empty = !input.value.trim(), ok = fold(input.value) === fold(answer);
      li.className = empty ? "" : ok ? "right" : "wrong";
      small.textContent = small.dataset.hint + (empty || ok ? "" : `. Resposta: ${answer}`);
      right += ok; blank += empty;
    });
    $("#fill .result").textContent = `${right} de ${s.fill.length} certas${blank ? `, ${blank} em branco` : ""}.`;
  }

  function choose(btn) {
    const box = btn.parentElement, right = +box.dataset.right, all = [...box.children];
    if (box.dataset.done) return;
    box.dataset.done = all.indexOf(btn) === right ? "1" : "0";
    all[right].classList.add("right");
    if (box.dataset.done === "0") btn.classList.add("wrong");
    const list = box.closest(".quiz"), boxes = $$(".opts", list), answered = boxes.filter((b) => b.dataset.done);
    const good = answered.filter((b) => b.dataset.done === "1").length;
    list.nextElementSibling.textContent = `${good} de ${boxes.length} certas${answered.length < boxes.length ? " até agora" : ""}.`;
  }

  function finish(s) {
    const open = !state.done[s.id];
    if (open) {
      const d = new Date();
      state.done[s.id] = [d.getFullYear(), d.getMonth() + 1, d.getDate()].map((n) => String(n).padStart(2, "0")).join("-");
    } else delete state.done[s.id];
    save();
    $("#house").src = asset(`art/casa/${s.id}-${open ? 1 : 0}.png`);
    $("#finish").textContent = open ? "Fechar para reler" : "Abrir as persianas";
    $("#endmsg").textContent = open ? "Persianas abertas! Volte em alguns dias e ouça de novo sem ler." : "Casa fechada. Bom reler!";
  }

  /* ---------- palavra ---------- */
  function examples(key) {
    const found = [];
    for (const s of stories) {
      s.lines.forEach(([, de], i) => {
        if ([...de.matchAll(TOKEN)].some((m) => keyOf(m[1], m[2]) === key))
          found.push({ s, de: plain(de), src: `${s.id}/${String(i + 1).padStart(2, "0")}` });
      });
    }
    return found;
  }
  function showWord(key) {
    const w = dict.words[key], box = $("#word"), kept = state.words.includes(key);
    const here = location.hash.slice(1);
    const list = examples(key).sort((a, b) => (a.s.id === here) - (b.s.id === here)).slice(0, 3);
    box.innerHTML = `
      <div class="top"><p class="head" lang="de">${headword(w)}</p>
        <button class="icon" data-say="w/${esc(key)}" aria-label="Ouvir a palavra"><i></i></button>
        <button class="icon close" data-close aria-label="Fechar">×</button></div>
      <p style="font-size:19px">${esc(w.pt)}</p>
      ${w.plural ? `<p class="muted">Plural: <span lang="de">${esc(w.plural)}</span></p>` : ""}
      ${w.note ? `<p class="muted">${esc(w.note)}</p>` : ""}
      ${list.length ? `<ul>${list.map((e) => `<li><span lang="de">${esc(e.de)}</span>
        <button class="icon" data-say="${e.src}" aria-label="Ouvir o exemplo"><i></i></button></li>`).join("")}</ul>` : ""}
      <button class="btn${kept ? "" : " main"}" data-keep="${esc(key)}">${kept ? "Tirar das minhas palavras" : "Guardar palavra"}</button>`;
    box.hidden = false;
  }
  function keep(key) {
    const i = state.words.indexOf(key);
    if (i < 0) state.words.push(key); else state.words.splice(i, 1);
    save();
    $$(".w").forEach((b) => b.dataset.w === key && b.classList.toggle("saved", i < 0));
  }

  /* ---------- sons e palavras guardadas ---------- */
  function viewSounds() {
    return `
      <section class="top-band"><div class="wrap"><h1 tabindex="-1">Os sons do alemão</h1>
        <p>O alemão se lê quase como se escreve. Aprenda estes ${sounds.length} sons e você lê quase qualquer palavra em voz alta. Ouça, repita e só depois passe para o próximo.</p></div></section>
      <section class="part"><div class="wrap sounds">${sounds.map((x) => `
        <article><h2 lang="de">${esc(x.sign)}</h2><p>${esc(x.tip)}</p>
          <ul>${x.words.map(([de, pt, src]) => `<li><button class="icon" data-say="w/${src}" aria-label="Ouvir ${esc(de)}"><i></i></button>
            <span><b lang="de">${esc(de)}</b> ${esc(pt)}</span></li>`).join("")}</ul></article>`).join("")}</div></section>
      <section class="part tint"><div class="wrap"><h2>As cores dos artigos</h2>
        <p class="hint">Todo substantivo tem um gênero, e quase nunca dá para adivinhar. No site, cada artigo tem sempre a mesma cor.</p>
        <p class="genders" lang="de"><span class="der">der Tisch</span><span class="die">die Tür</span><span class="das">das Haus</span></p></div></section>`;
  }
  function viewWords() {
    const rows = state.words.filter((k) => dict.words[k]).map((k) => {
      const w = dict.words[k];
      return `<li><button class="icon" data-say="w/${esc(k)}" aria-label="Ouvir ${esc(w.de)}"><i></i></button>
        <b lang="de">${headword(w)}</b><button class="mean">${esc(w.pt)}</button>
        <button class="icon close" data-drop="${esc(k)}" aria-label="Tirar ${esc(w.de)}">×</button></li>`;
    }).reverse();
    return `
      <section class="top-band"><div class="wrap"><h1 tabindex="-1">Minhas palavras</h1>
        <p>As palavras que você guardou nas histórias. Esconda a tradução e tente lembrar antes de tocar para ver.</p></div></section>
      <section class="part"><div class="wrap col">${rows.length ? `
        <div class="row"><button class="btn main" id="hide" aria-pressed="false">Esconder tradução</button>
          <button class="btn" id="copy">Copiar para o Anki</button></div><p class="result" role="status"></p>
        <ul class="list">${rows.join("")}</ul>` : `
        <div class="empty"><img src="art/papagaio-sleep.png" alt=""><div><h2>Nenhuma palavra ainda</h2>
          <p class="hint">Abra um episódio, toque em uma palavra e escolha Guardar palavra.</p>
          <a class="btn main" href="#rua">Ir para a rua</a></div></div>`}</div></section>`;
  }
  async function copyAnki() {
    const text = state.words.map((k) => dict.words[k]).filter(Boolean)
      .map((w) => `${w.de}${w.plural ? `, ${w.plural}` : ""}\t${w.pt}`).join("\n");
    let msg = "Copiado. No Anki, cole em um arquivo .txt e use Importar.";
    try { await navigator.clipboard.writeText(text); } catch { msg = "O navegador não deixou copiar."; }
    $(".result").textContent = msg;
  }

  /* ---------- navegação ---------- */
  let story;
  function route(first) {
    stop();
    const id = location.hash.slice(1) || "rua";
    story = stories.find((s) => s.id === id);
    $("#word").hidden = true;
    $("#player").hidden = !story;
    $("#main").className = story && state.trans ? "show-pt" : "";
    $("#main").innerHTML = withArt(
      story ? viewStory(story) : id === "sons" ? viewSounds() : id === "palavras" ? viewWords() : viewStreet());
    if (story) { applyTrans(); asset(`audio/${story.id}/01.mp3`); } else fillStreets();
    document.title = story ? `${story.title} · Kiez` : "Kiez";
    $$("nav a").forEach((a) => {
      if (a.hash === `#${id}`) a.setAttribute("aria-current", "page"); else a.removeAttribute("aria-current");
    });
    if (first !== true) { scrollTo(0, 0); $("h1")?.focus({ preventScroll: true }); }
  }
  function applyTrans() {
    $("#main").classList.toggle("show-pt", state.trans);
    $$(".pt").forEach((p) => { p.hidden = !state.trans; });
    $$(".peek").forEach((b) => { b.textContent = "ver tradução"; });
  }
  function toggle(btn, name) {
    state[name] = !state[name];
    btn.setAttribute("aria-pressed", state[name]);
    save();
  }

  document.addEventListener("click", (e) => {
    const b = e.target.closest("button");
    if (!b) return;
    const d = b.dataset;
    if (d.w) showWord(d.w);
    else if (d.say) once(d.say);
    else if ("line" in d) { const el = b.closest("[data-a]"); once(el.dataset.a, el); }
    else if ("close" in d) $("#word").hidden = true;
    else if (d.keep) { keep(d.keep); showWord(d.keep); }
    else if (d.drop) { keep(d.drop); route(true); }
    else if (b.matches(".peek")) {
      const p = b.nextElementSibling;
      p.hidden = !p.hidden;
      b.textContent = p.hidden ? "ver tradução" : "esconder tradução";
    }
    else if (b.matches(".mean")) b.classList.toggle("seen");
    else if (b.closest(".opts")) choose(b);
    else if (b.id === "finish") finish(story);
    else if (b.id === "play") { if (b.textContent === "Parar") stop(); else playAll(); }
    else if (b.id === "slow") { toggle(b, "slow"); audio.playbackRate = state.slow ? 0.75 : 1; }
    else if (b.id === "echo") toggle(b, "echo");
    else if (b.id === "trans") { toggle(b, "trans"); applyTrans(); }
    else if (b.id === "copy") copyAnki();
    else if (b.id === "hide") {
      const on = $("#main").classList.toggle("hide-pt");
      b.setAttribute("aria-pressed", on);
      $$(".seen").forEach((x) => x.classList.remove("seen"));
    }
  });
  document.addEventListener("submit", (e) => { e.preventDefault(); if (e.target.id === "fill") checkFill(story); });
  document.addEventListener("input", (e) => {
    if (!story || !e.target.closest("#fill")) return;
    state.answers[story.id] = $$("#fill input").map((i) => i.value);
    save();
  });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape") $("#word").hidden = true; });
  addEventListener("hashchange", route);
  addEventListener("resize", fillStreets);

  /* ---------- início ---------- */
  Promise.all(["stories", "sounds", "words"].map((f) => window.kiezData?.[f] || fetch(`data/${f}.json`).then((r) => {
    if (!r.ok) throw new Error(f);
    return r.json();
  }))).then(([a, b, c]) => {
    stories = a; sounds = b; dict = c; names = new Set(c.names);
    for (const n of ["slow", "echo", "trans"]) $(`#${n}`).setAttribute("aria-pressed", state[n]);
    save();
    route(true);
  }).catch(() => {
    $("#main").innerHTML = '<p class="wrap loading">Não consegui carregar as histórias. Recarregue a página.</p>';
  });
}
