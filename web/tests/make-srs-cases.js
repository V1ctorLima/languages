// Gera srs-cases.json com a agenda do site; o teste em Kotlin confere se o app calcula o mesmo.
import { writeFileSync } from "node:fs";
import { RATINGS, schedule } from "../site/js/core.js";

const now = 1799000000000, today = "2027-01-04", cases = [], seen = new Set();
let states = [null];
for (let depth = 0; depth < 4; depth++) {
  const nexts = [];
  for (const state of states) for (const [rating] of RATINGS) {
    const next = schedule(state, rating, now, today);
    cases.push({ state, rating, next });
    const k = JSON.stringify({ ...next, reps: 0 });
    if (!seen.has(k)) { seen.add(k); nexts.push(next); }
  }
  states = nexts;
}
writeFileSync(new URL("srs-cases.json", import.meta.url), JSON.stringify({ now, today, cases }).replaceAll('{"state"', '\n{"state"') + "\n");
