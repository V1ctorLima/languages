// Peças de tela: criação de elementos, ícones e componentes usados em várias páginas.
import { LANGS } from "./core.js";

/** h("div.classe", {onclick}, filhos…). Propriedades com valor null são ignoradas. */
export function h(spec, props, ...children) {
  if (props === null || typeof props !== "object" || props instanceof Node || Array.isArray(props)) {
    children.unshift(props);
    props = {};
  }
  const [tag, ...classes] = spec.split(".");
  const el = document.createElement(tag || "div");
  if (classes.length) el.className = classes.join(" ");
  for (const [k, v] of Object.entries(props)) {
    if (v == null) continue;
    if (k === "style") for (const [name, value] of Object.entries(v)) el.style.setProperty(name, value);
    else if (k === "class") el.classList.add(...v.split(" ").filter(Boolean));
    else if (k in el && k !== "list" && k !== "form") el[k] = v;
    else el.setAttribute(k, v);
  }
  el.append(...children.flat(Infinity).filter((c) => c != null && c !== false));
  return el;
}

const PATHS = {
  today: "M7 2v3M17 2v3M3 9h18M5 4h14a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z",
  cards: "M8 3h11a2 2 0 0 1 2 2v11M5 7h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z",
  tests: "M12 8v5l3 2M9 2h6M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16z",
  path: "M5 21V4M5 4h12l-2.5 4L17 12H5",
  progress: "M4 20V11M10 20V4M16 20v-7M21 20H3",
  settings: "M4 7h10M18 7h2M4 17h2M10 17h10M16 4.5v5M8 14.5v5",
  volume: "M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM15.5 9a4 4 0 0 1 0 6M18 6.5a8 8 0 0 1 0 11",
  stop: "M7 7h10v10H7z",
  close: "M6 6l12 12M18 6L6 18",
  back: "M15 5l-7 7 7 7",
  next: "M9 5l7 7-7 7",
  check: "M5 12.5l4.5 4.5L19 7.5",
  external: "M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5",
  book: "M12 6.5C10 5 7 4.5 4 5v13c3-.5 6 0 8 1.5 2-1.5 5-2 8-1.5V5c-3-.5-6 0-8 1.5zM12 6.5V19",
  copy: "M9 9h11v11H9zM5 15H4V4h11v1",
  wave: "M4 10v4M8 7v10M12 4v16M16 7v10M20 10v4",
  flame: "M12 3c1 4 5 5.5 5 10.5A5 5 0 0 1 7 13.5c0-2 1-3 1.5-4.5 1 .5 1.5 1.5 1.5 2.5C11.5 9.5 12.5 6.5 12 3z",
  trash: "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13",
  phone: "M8 2.5h8a1.5 1.5 0 0 1 1.5 1.5v16a1.5 1.5 0 0 1-1.5 1.5H8A1.5 1.5 0 0 1 6.5 20V4A1.5 1.5 0 0 1 8 2.5zM11 18.5h2",
};
export function icon(name) {
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("aria-hidden", "true");
  svg.classList.add("icon");
  const p = document.createElementNS(svg.namespaceURI, "path");
  p.setAttribute("d", PATHS[name]);
  svg.append(p);
  return svg;
}

/** HTML simples das lições: só <b>, <i> e <br>. O resto vira texto. */
export function rich(spec, text, props = {}) {
  const el = h(spec, props);
  let into = el;
  for (const piece of text.split(/(<\/?[bi]>|<br\s*\/?>)/i)) {
    if (/^<br/i.test(piece)) into.append(h("br"));
    else if (/^<[bi]>$/i.test(piece)) { const child = h(piece[1].toLowerCase()); into.append(child); into = child; }
    else if (/^<\//.test(piece)) into = into === el ? el : into.parentNode;
    else into.append(piece);
  }
  return el;
}

export const button = (label, onclick, { kind = "", ico, disabled, title } = {}) =>
  h("button.btn", { type: "button", onclick, disabled, title, class: kind }, ico && icon(ico), label);

export const badge = (lang) => h("span.badge", { class: lang }, lang.toUpperCase());

export function bar(fraction, cls = "") {
  return h("div.bar", { class: cls }, h("i", { style: { width: `${Math.min(1, Math.max(0, fraction)) * 100}%` } }));
}

/** Anel de progresso com um texto no meio. */
export function ring(fraction, text = "", cls = "") {
  const f = Math.min(1, Math.max(0, fraction));
  return h("span.ring", { class: cls, style: { "--f": `${f * 360}deg` } }, h("span", text));
}

export const stat = (value, label) => h("div.stat", h("strong", String(value)), h("span", label));

export function langTabs(lang, onPick) {
  return h("div.tabs", { role: "group", "aria-label": "Idioma" }, Object.values(LANGS).map((l) =>
    h("button", { type: "button", class: l.code === lang ? `on ${l.code}` : "", ariaPressed: String(l.code === lang), onclick: () => onPick(l.code) }, l.native)));
}

let toastTimer;
export function toast(text) {
  const el = document.getElementById("toast");
  el.textContent = text;
  el.classList.add("on");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove("on"), 3000);
}
export async function copyText(text, message) {
  try {
    await navigator.clipboard.writeText(text);
    toast(message);
  } catch {
    toast("O navegador não deixou copiar. Selecione o texto e copie.");
  }
}

/** Campo de texto com as letras alemãs à mão, para teclados que não têm. */
export function withUmlauts(input, lang) {
  if (lang !== "de") return input;
  return h("div.field", input, h("div.keys", ["ä", "ö", "ü", "ß"].map((c) =>
    h("button", {
      type: "button", tabIndex: -1, "aria-label": `Inserir ${c}`,
      onmousedown: (e) => e.preventDefault(),
      onclick: () => {
        if (input.readOnly) return;
        input.setRangeText(c, input.selectionStart, input.selectionEnd, "end");
        input.dispatchEvent(new Event("input", { bubbles: true }));
        input.focus();
      },
    }, c))));
}

const MONTHS = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];
const WEEKDAYS = ["segunda", "terça", "quarta", "quinta", "sexta", "sábado", "domingo"];
export const WEEK_SHORT = ["Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"];
export const longDate = (iso, wd) => `${WEEKDAYS[wd]}, ${+iso.slice(8)} de ${MONTHS[+iso.slice(5, 7) - 1]}`;
export const shortDate = (iso) => `${+iso.slice(8)}/${+iso.slice(5, 7)}`;
export const minutesText = (m) => (m < 60 ? `${m} min` : `${Math.floor(m / 60)}h${m % 60 ? String(m % 60).padStart(2, "0") : ""}`);
export const plural = (n, one, many) => `${n} ${n === 1 ? one : many}`;
export const decimal = (n) => n.toFixed(1).replace(".", ",");
