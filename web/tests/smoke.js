// Percorre o site num navegador de verdade, com dois "aparelhos", e confere que o progresso passa de um ao outro.
// Uso: node web/tests/smoke.js http://localhost:8080/ [pasta para prints]. Precisa de um servidor com dados vazios.
import assert from "node:assert/strict";
import { createRequire } from "node:module";

const { chromium } = createRequire(import.meta.url)("playwright");
const [url, shots] = process.argv.slice(2);
const browser = await chromium.launch({ channel: process.env.BROWSER_CHANNEL });
const errors = [];

async function device(options) {
  const context = await browser.newContext({ locale: "pt-BR", ...options });
  await context.clock.install({ time: new Date("2027-01-10T09:00:00") }); // domingo da semana 1, com check
  const page = await context.newPage();
  page.on("pageerror", (e) => errors.push(e.message));
  page.on("console", (m) => m.type() === "error" && errors.push(m.text()));
  page.go = async (hash) => { await page.goto(`${url}#/${hash}`); await page.locator("#main > *").first().waitFor(); };
  page.shot = (name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true });
  page.synced = () => page.evaluate(async () => { const { Store, request } = await import("./js/store.js"); await new Store(localStorage, request).sync(); });
  return page;
}

const pc = await device({ viewport: { width: 1280, height: 860 } });
const phone = await device({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true });

// Todas as lições abrem, nas duas fases, sem parte desconhecida.
await pc.go("hoje");
const content = await (await pc.request.get(`${url}content.json`)).json();
let lessons = 0;
for (const w of content.weeks) for (const d of w.days) for (const b of d.blocks) {
  await pc.go(`licao/${w.language}/${d.date}/${b.id}`);
  await pc.locator("article.lesson h1", { hasText: b.title }).waitFor();
  assert.equal(await pc.getByText("Esta parte só abre no app.").count(), 0);
  const next = pc.getByRole("button", { name: "Entendi, vamos praticar" });
  if (await next.count()) { await next.click(); assert.equal(await pc.getByText("Esta parte só abre no app.").count(), 0); }
  lessons++;
}

// Exercício de lacuna, do começo ao fim.
const find = (type) => {
  for (const w of content.weeks) for (const d of w.days) for (const b of d.blocks) for (const p of b.parts) if (p.type === type) return { key: `${w.language}/${d.date}/${b.id}`, part: p, block: b };
};
const fill = find("fill");
await pc.go(`licao/${fill.key}`);
await pc.shot("licao-entender");
await pc.getByRole("button", { name: "2 · Praticar" }).click();
const deck = pc.locator("section.card", { hasText: "Complete" }).first();
for (const [i, item] of fill.part.items.entries()) {
  await deck.getByLabel("Sua resposta").fill(i === 1 ? "errado" : item.answers[0]);
  await pc.keyboard.press("Enter");
  if (i === 1) await pc.shot("licao-praticar");
  await pc.keyboard.press("Enter");
}
await deck.getByText(`${fill.part.items.length - 1} de ${fill.part.items.length} certos`).waitFor();
await pc.getByRole("button", { name: "Concluir tarefa" }).click();
await pc.locator(".today").waitFor();

// Cartões com o teclado.
await pc.go("revisar/de");
await pc.shot("cartao-frente");
await pc.keyboard.press("Space");
await pc.shot("cartao-verso");
await pc.keyboard.press("4");
await pc.locator(".new").waitFor();
await pc.keyboard.press("Space");
await pc.keyboard.press("3");

// Leitura real: palavras viram cartões.
await pc.go("leitura/de");
await pc.getByLabel("Texto").fill("Ich suche eine Wohnung in Berlin. Die Miete ist sehr hoch!");
await pc.getByRole("button", { name: "Começar a ler" }).click();
await pc.getByRole("button", { name: "Wohnung" }).click();
await pc.shot("leitura");
await pc.getByRole("button", { name: "Escrever o que entendi" }).click();
await pc.getByLabel("Seu palpite").fill("Alguém procura apartamento.");
await pc.getByRole("button", { name: "Agora traduzir" }).click();
await pc.getByRole("button", { name: "2 Quase tudo" }).click();
await pc.getByRole("button", { name: "Salvar leitura e 1 palavra" }).click();
await pc.synced();

// O outro aparelho recebe tudo, muda e devolve.
await phone.go("praticar/de");
await phone.synced();
await phone.reload();
await phone.getByText("Da leitura").waitFor();
await phone.shot("celular-praticar");
await phone.go("hoje");
await phone.shot("celular-hoje");
const check = phone.getByRole("checkbox").first();
await check.click();
await phone.synced();
const read = (page) => page.evaluate(() => JSON.parse(localStorage.getItem("idiomas:v1")).local);
await pc.synced();
const [a, b] = [await read(pc), await read(phone)];
assert.deepEqual(a, b);
assert.equal(Object.keys(a.done).length, 2);
assert.equal(Object.keys(a.cards).length, 2);
assert.equal(a.readings.length, 1);

for (const p of ["hoje", "praticar/en", "praticar/de/shadowing", "testes", "trilha/de", "progresso", "config", "cartoes/de"]) {
  await pc.go(p);
  await pc.reload();
  await pc.locator("#main .page").waitFor();
  await pc.shot(`pc-${p.replaceAll("/", "-")}`);
  await phone.go(p);
  const wide = await phone.evaluate(() => document.documentElement.scrollWidth - innerWidth);
  assert.ok(wide <= 0, `${p} passa ${wide}px da tela do celular`);
}
await pc.go("config");
await pc.getByRole("button", { name: "Mostrar código" }).click();
await pc.getByRole("link", { name: "Ligar o app" }).waitFor();
assert.deepEqual(errors, []);
console.log(`ok: ${lessons} lições abertas, exercício, cartões, leitura e progresso igual nos dois aparelhos`);
await browser.close();
