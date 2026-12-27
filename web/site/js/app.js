// Entrada: carrega as lições, cuida do endereço (#/…), do menu e do aviso de sincronização.
import { Deck, LANG_CODES, Library } from "./core.js";
import { lessonPage } from "./lesson.js";
import { pathPage, progressPage, settingsPage, testsPage, todayPage } from "./pages.js";
import { browsePage, practicePage, readingPage, reviewPage, shadowPage } from "./review.js";
import { stop } from "./speech.js";
import { request, Store } from "./store.js";
import { h, icon } from "./ui.js";

const MENU = [["hoje", "Hoje", "today"], ["praticar", "Praticar", "cards"], ["testes", "Testes", "tests"], ["trilha", "Trilha", "path"], ["progresso", "Progresso", "progress"], ["config", "Ajustes", "settings"]];
/** Páginas que mostram o progresso e podem ser redesenhadas quando ele chega do outro lado. */
const REDRAW = new Set(["hoje", "praticar", "testes", "trilha", "progresso"]);

const main = document.getElementById("main"), nav = document.getElementById("nav"), sync = document.getElementById("sync");
let leaving = [], onkey = null, page = "";

const lang = (x) => (LANG_CODES.includes(x) ? x : "de");
const ROUTES = {
  hoje: (app, [date]) => todayPage(app, date),
  licao: (app, parts) => lessonPage(app, parts.join("/")),
  praticar: (app, [l, section]) => practicePage(app, lang(l), section),
  revisar: (app, [l], params) => reviewPage(app, lang(l), params),
  cartoes: (app, [l]) => browsePage(app, lang(l)),
  shadowing: (app, parts, params) => shadowPage(app, parts.join("/"), params),
  leitura: (app, [l], params) => readingPage(app, lang(l), params),
  trilha: (app, [l]) => pathPage(app, lang(l)),
  testes: testsPage,
  progresso: progressPage,
  config: settingsPage,
};

async function api(path, options) {
  const res = await fetch(path, { cache: "no-store", redirect: "manual", ...options });
  if (!res.ok) throw new Error(`erro ${res.status}`);
  return res.json();
}

function render() {
  leaving.forEach((f) => f());
  leaving = [];
  onkey = null;
  stop();
  const [path, query] = location.hash.replace(/^#\/?/, "").split("?");
  const [name, ...parts] = path.split("/").map(decodeURIComponent);
  page = ROUTES[name] ? name : "hoje";
  main.replaceChildren(ROUTES[page](app, parts, new URLSearchParams(query)));
  drawNav();
}

function drawNav() {
  const p = app.store.progress;
  const due = LANG_CODES.reduce((n, l) => { const c = app.deck.counts(l, p); return n + c.due + c.fresh; }, 0);
  nav.replaceChildren(...MENU.map(([id, label, ico]) => h("a", { href: `#/${id}`, class: id === page ? "on" : "", ariaCurrent: id === page ? "page" : null },
    icon(ico), h("span", label), id === "praticar" && due > 0 && h("b", { title: "cartões para hoje" }, String(due)))));
}

function drawSync() {
  const { state, at } = app.store.status;
  const time = at ? new Date(at).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" }) : "";
  sync.className = state;
  sync.replaceChildren(...{
    idle: [], syncing: ["Sincronizando…"], ok: [`Sincronizado às ${time}`],
    offline: ["Sem contato com o servidor. Seu estudo está guardado neste navegador."],
    login: ["O login venceu. ", h("button", { type: "button", onclick: () => location.reload() }, "Entrar de novo")],
  }[state]);
}

const app = { render, api, onLeave: (f) => leaving.push(f), onKey: (f) => { onkey = f; } };

try {
  const content = await api("content.json");
  app.library = new Library(content.weeks);
  app.deck = new Deck(app.library, content.decks);
  app.store = new Store(localStorage, request);
  app.store.addEventListener("status", drawSync);
  app.store.addEventListener("change", drawNav);
  app.store.addEventListener("remote", () => (REDRAW.has(page) && !main.contains(document.activeElement?.closest("input, textarea")) ? render() : drawNav()));
  addEventListener("hashchange", () => { render(); scrollTo(0, 0); });
  addEventListener("keydown", (e) => { if (!e.ctrlKey && !e.metaKey && !e.altKey) onkey?.(e); });
  // Outra aba deste navegador gravou.
  addEventListener("storage", () => { app.store.reload(); if (REDRAW.has(page)) render(); });
  document.addEventListener("visibilitychange", () => app.store.sync());
  addEventListener("online", () => app.store.sync());
  addEventListener("pagehide", () => leaving.forEach((f) => f()));
  setInterval(() => { if (!document.hidden) app.store.sync(); }, 60000);
  render();
  app.store.sync();
} catch (e) {
  console.error(e);
  main.replaceChildren(h("div.page", h("h1", "Não consegui abrir as lições"), h("p.muted", "Confira a rede e o login e tente de novo."), h("div", h("button.btn.primary", { type: "button", onclick: () => location.reload() }, "Tentar de novo"))));
}
