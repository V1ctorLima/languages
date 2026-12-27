import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
import test from "node:test";
import * as core from "../site/js/core.js";
import { merge, same } from "../site/js/merge.js";
import { Store } from "../site/js/store.js";

const read = (p) => JSON.parse(readFileSync(new URL(p, import.meta.url)));
const weeks = readdirSync(new URL("../../content/", import.meta.url))
  .filter((f) => /week\d+\.json$/.test(f)).map((f) => read(`../../content/${f}`));

test("casos de junção (os mesmos do app)", () => {
  for (const c of read("merge-cases.json")) {
    const out = merge(c.base, c.local, c.remote);
    for (const [k, v] of Object.entries(c.expected)) assert.deepEqual(out[k], v, c.name);
  }
});

test("agenda dos cartões (os mesmos casos do app)", () => {
  const { now, today, cases } = read("srs-cases.json");
  for (const c of cases) assert.deepEqual(core.schedule(c.state, c.rating, now, today), c.next);
});

/** Servidor de mentira com as regras do server.py. */
function fakeServer() {
  const s = { store: "s1", rev: 0, acks: [], doc: null, loseReply: false };
  s.request = async (method, body) => {
    if (method === "GET") return JSON.parse(JSON.stringify({ store: s.store, rev: s.rev, acks: s.acks, doc: s.doc }));
    if (body.rev !== s.rev) return { conflict: true };
    Object.assign(s, { rev: s.rev + 1, acks: [...s.acks, body.id], doc: JSON.parse(JSON.stringify(body.doc)) });
    if (s.loseReply) { s.loseReply = false; throw new Error("rede"); }
    return { rev: s.rev };
  };
  return s;
}
function client(server) {
  const data = {};
  const store = new Store({ getItem: (k) => data[k] ?? null, setItem: (k, v) => { data[k] = v; } }, server.request);
  const act = store.update.bind(store);
  store.update = (f) => { const r = act(f); clearTimeout(store.timer); return r; };
  return store;
}
const study = (n) => (p) => { p.minutes.d = (p.minutes.d ?? 0) + n; };

test("dois aparelhos terminam iguais, sem perder nem repetir minutos", async () => {
  const server = fakeServer(), a = client(server), b = client(server);
  a.update(study(10));
  await a.sync();
  await b.sync();
  a.update(study(5));
  b.update(study(7));
  await Promise.all([a.sync(), b.sync()]);
  await a.sync();
  await b.sync();
  assert.equal(a.progress.minutes.d, 22);
  assert.ok(same(a.progress, b.progress));
  assert.ok(same(a.progress, server.doc));
});

test("resposta perdida depois de gravar não conta duas vezes", async () => {
  const server = fakeServer(), a = client(server);
  a.update(study(10));
  server.loseReply = true;
  await a.sync();
  assert.equal(a.status.state, "offline");
  a.update(study(3));
  await a.sync();
  assert.equal(a.progress.minutes.d, 13);
  assert.equal(server.doc.minutes.d, 13);
});

test("estudo durante o envio é mantido", async () => {
  const server = fakeServer(), a = client(server), inner = server.request;
  a.update(study(10));
  a.request = async (m, body) => { const r = await inner(m, body); if (m === "PUT" && !a.extra) { a.extra = true; a.update(study(4)); } return r; };
  await a.sync();
  assert.equal(a.progress.minutes.d, 14);
  await a.sync();
  assert.equal(server.doc.minutes.d, 14);
});

test("hábito: folgas seguram a sequência", () => {
  const p = core.emptyProgress();
  for (const d of ["2027-01-04", "2027-01-05", "2027-01-08"]) p.minutes[d] = 60;
  assert.deepEqual(core.streak(p, "2027-01-08", () => false), { days: 3, freezesLeft: 0 });
  p.minutes["2027-01-08"] = 0;
  assert.equal(core.streak(p, "2027-01-08", () => false).days, 2);
});

test("correção e tarefa", () => {
  assert.ok(core.isCorrect("Heisst!", ["heißt"]));
  assert.ok(core.isCorrectNumber("3.90", ["3,90"]));
  assert.ok(core.isCorrectNumber("7h30", ["7:30"]));
  assert.ok(!core.isCorrect("", ["x"]));
  const p = core.emptyProgress();
  core.setDone(p, "k", "de", 25, true, "d");
  core.setDone(p, "k", "de", 25, true, "d");
  assert.equal(p.minutes.d, 25);
  core.setDone(p, "k", "de", 25, false, "d");
  assert.equal(p.minutes.d, 0);
  assert.deepEqual(p.done, {});
});

test("todas as partes das lições têm tela", () => {
  const ui = readFileSync(new URL("../site/js/lesson.js", import.meta.url), "utf8");
  for (const w of weeks) for (const d of w.days) for (const b of d.blocks) for (const p of b.parts) {
    assert.match(ui, new RegExp(`^  ${p.type}[(:]`, "m"), p.type);
  }
});

test("nenhuma semana repete id de exercício nem palavra de outra", () => {
  const ids = new Set(), words = new Set();
  const once = (seen, key) => { assert.ok(!seen.has(key), `repetido: ${key}`); seen.add(key); };
  for (const w of weeks) for (const d of w.days) for (const b of d.blocks) for (const p of b.parts) {
    if (p.id) once(ids, p.id);
    if (p.type === "vocab") for (const v of p.items) once(words, `${w.language}|${v.term}`);
  }
});
