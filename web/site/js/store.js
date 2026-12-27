// O progresso neste navegador e a sincronização com o servidor (e, por ele, com o app Android).
import { emptyProgress } from "./core.js";
import { canon, merge, same } from "./merge.js";

const KEY = "idiomas:v1";
const copy = (x) => JSON.parse(JSON.stringify(x));

/**
 * `save` guarda, numa gravação só, o progresso daqui e o que se sabe do servidor:
 * local = progresso atual; base = como estava na última sincronização; pending = envio sem confirmação.
 */
export class Store extends EventTarget {
  constructor(storage, request) {
    super();
    this.storage = storage;
    this.request = request;
    this.status = { state: "idle", at: 0 };
    this.reload();
  }

  reload() {
    const saved = JSON.parse(this.storage.getItem(KEY) ?? "null") ?? { local: {}, store: null, base: null, pending: null };
    const local = { ...emptyProgress(), ...saved.local };
    local.settings = { ...emptyProgress().settings, ...local.settings };
    this.save = { ...saved, local };
  }

  write(save) {
    this.save = save;
    this.storage.setItem(KEY, JSON.stringify(save));
  }

  get progress() { return this.save.local; }

  /** Muda o progresso e agenda o envio. Relê antes, porque outra aba pode ter gravado. */
  update(change) {
    this.reload();
    const local = copy(this.save.local);
    const result = change(local);
    this.write({ ...this.save, local });
    this.dispatchEvent(new Event("change"));
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.sync(), 1500);
    return result;
  }

  setStatus(state) {
    this.status = { state, at: state === "ok" ? Date.now() : this.status.at };
    this.dispatchEvent(new Event("status"));
  }

  /** Uma sincronização por vez; um pedido durante outra roda logo depois dela. */
  sync() {
    if (this.running) { this.again = true; return this.running; }
    this.running = (async () => {
      do { this.again = false; await this.once(); } while (this.again);
    })().finally(() => { this.running = null; });
    return this.running;
  }

  async once() {
    this.setStatus("syncing");
    try {
      const locks = globalThis.navigator?.locks;
      const run = () => this.exchange();
      await (locks ? locks.request(KEY, run) : run());
      this.setStatus("ok");
    } catch (e) {
      this.setStatus(e.code === "login" ? "login" : "offline");
    }
  }

  async exchange() {
    for (let attempt = 0; attempt < 5; attempt++) {
      const remote = await this.request("GET");
      this.reload();
      this.settle(remote);
      const { local, base } = this.save;
      const merged = merge(base, local, remote.doc);
      if (remote.doc && same(merged, remote.doc)) {
        this.adopt(local, merged, remote.store);
        return;
      }
      const id = crypto.randomUUID?.() ?? [...crypto.getRandomValues(new Uint8Array(16))].map((b) => b.toString(16).padStart(2, "0")).join("");
      this.write({ ...this.save, pending: { id, sent: local, merged } });
      const res = await this.request("PUT", { rev: remote.rev, id, doc: merged });
      if (!res.conflict) {
        this.reload();
        if (this.save.pending?.id === id) this.adopt(local, merged, remote.store);
        return;
      }
    }
    throw new Error("conflito");
  }

  /** Outro servidor: a base não vale. Envio sem resposta: confere se o servidor chegou a gravar. */
  settle(remote) {
    if (this.save.store && this.save.store !== remote.store) this.write({ ...this.save, store: null, base: null, pending: null });
    const { pending } = this.save;
    if (!pending) return;
    if (remote.acks.includes(pending.id)) this.adopt(pending.sent, pending.merged, remote.store);
    else this.write({ ...this.save, pending: null });
  }

  /** `merged` já inclui `sent`; o que mudou aqui depois de `sent` entra por cima. */
  adopt(sent, merged, store) {
    const local = same(this.save.local, sent) ? merged : merge(sent, this.save.local, merged);
    const changed = canon(local) !== canon(this.save.local);
    this.write({ local, base: merged, store, pending: null });
    if (changed) this.dispatchEvent(new Event("remote"));
  }
}

/** Pedidos ao servidor. O login vencido aparece como um desvio para a página do Authentik. */
export async function request(method, body) {
  const res = await fetch("api/state", {
    method, cache: "no-store", redirect: "manual",
    headers: body ? { "Content-Type": "application/json" } : {},
    body: body && JSON.stringify(body),
  });
  if (res.type === "opaqueredirect" || res.status === 401 || res.status === 403) throw Object.assign(new Error("login"), { code: "login" });
  if (res.status === 409) return { conflict: true };
  if (!res.ok) throw new Error(`erro ${res.status}`);
  return res.json();
}
