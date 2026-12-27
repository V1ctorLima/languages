// Junta o progresso dos dois lados (site e app). A mesma regra existe em Kotlin, em
// app/.../data/ProgressMerge.kt, e as duas passam pelos mesmos casos: web/tests/merge-cases.json.
//
// base   = como estava na última sincronização (null na primeira vez)
// local  = como está neste aparelho
// remote = como está no servidor

const COUNTERS = ["minutes", "newIntroduced", "shadowing", "reviewSeconds"];
const MAPS = ["done", "answers", "scores", "newPerDay"];

/** JSON com as chaves em ordem, para comparar valores. */
export function canon(v) {
  if (Array.isArray(v)) return "[" + v.map(canon).join(",") + "]";
  if (v && typeof v === "object") return "{" + Object.keys(v).sort().map((k) => JSON.stringify(k) + ":" + canon(v[k])).join(",") + "}";
  return JSON.stringify(v ?? null);
}
export const same = (a, b) => canon(a) === canon(b);

const keysOf = (...objs) => [...new Set(objs.flatMap((o) => Object.keys(o)))];

/** Vale quem mudou desde a base; se os dois mudaram, `both` decide. Apagar de um lado perde para mudar do outro. */
function mergeMap(base, local, remote, both = (l) => l) {
  const out = {};
  for (const k of keysOf(remote, local)) {
    const b = base[k], l = local[k], r = remote[k];
    let v;
    if (same(l, b)) v = r;
    else if (same(r, b)) v = l;
    else if (l === undefined) v = r;
    else if (r === undefined) v = l;
    else v = both(l, r);
    if (v !== undefined) out[k] = v;
  }
  return out;
}

/**
 * Contadores somam o que cada lado andou desde a base. Sem base não dá para saber o que já foi contado
 * dos dois lados (um backup restaurado, por exemplo), então fica o maior.
 */
function mergeCount(b, l, r, first) {
  return first ? Math.max(l, r) : Math.max(0, r + l - b);
}
function mergeCounters(base, local, remote, first) {
  const out = {};
  for (const k of keysOf(remote, local)) out[k] = mergeCount(base[k] ?? 0, local[k] ?? 0, remote[k] ?? 0, first);
  return out;
}

/** Lista como mapa: a chave é o valor (com número, para repetidos) ou o id. A ordem é a do servidor, depois os daqui. */
function mergeList(base, local, remote, id) {
  const index = (list) => {
    const seen = {}, out = {};
    for (const x of list) {
      const k = id ? id(x) : canon(x);
      seen[k] = (seen[k] ?? 0) + 1;
      out[`${k}#${seen[k]}`] = x;
    }
    return out;
  };
  return Object.values(mergeMap(index(base), index(local), index(remote)));
}

const newerCard = (l, r) => (l.reps !== r.reps ? (l.reps > r.reps ? l : r) : l.due >= r.due ? l : r);
const longer = (l, r) => (r.length > l.length ? r : l);

/** Notas de prova: uma por data, idioma e habilidade. Conversas podem repetir no mesmo dia. */
function oneGradePerTest(list) {
  const key = (g) => `${g.data}|${g.idioma}|${g.habilidade}`;
  return list.filter((g, i) => g.tipo === "conversa" || !list.slice(i + 1).some((o) => o.tipo !== "conversa" && key(o) === key(g)));
}

export function merge(base, local, remote) {
  if (!remote) return local;
  const first = !base;
  const at = (doc, field, empty) => doc?.[field] ?? empty;
  const three = (field, empty) => [at(base, field, empty), at(local, field, empty), at(remote, field, empty)];
  // Campos que esta versão não conhece seguem a regra geral: vale quem mudou.
  const out = mergeMap(base ?? {}, local, remote);
  for (const f of COUNTERS) out[f] = mergeCounters(...three(f, {}), first);
  for (const f of MAPS) out[f] = mergeMap(...three(f, {}));
  out.texts = mergeMap(...three("texts", {}), longer);
  out.cards = mergeMap(...three("cards", {}), newerCard);
  const [bl, ll, rl] = three("byLang", {});
  out.byLang = {};
  for (const k of keysOf(rl, ll)) {
    out.byLang[k] = {};
    for (const f of ["minutes", "reviewSeconds", "shadowMinutes"]) {
      out.byLang[k][f] = mergeCount(bl[k]?.[f] ?? 0, ll[k]?.[f] ?? 0, rl[k]?.[f] ?? 0, first);
    }
  }
  out.unlocked = mergeList(...three("unlocked", []));
  out.customCards = mergeList(...three("customCards", []), (c) => c.id);
  out.readings = mergeList(...three("readings", []));
  out.grades = oneGradePerTest(mergeList(...three("grades", [])));
  out.settings = mergeMap(...three("settings", {}));
  return out;
}
