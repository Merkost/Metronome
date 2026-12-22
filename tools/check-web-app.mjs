import assert from "node:assert/strict";
import { existsSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { chromium } from "../web/design-review/node_modules/playwright-core/index.mjs";

const app = new URL("../shared/build/dist/wasmJs/productionExecutable/", import.meta.url);
const site = new URL("../docs/", import.meta.url);
const origin = "https://metronome.test";
assert.ok(existsSync(new URL("index.html", app)), "Run ./gradlew -PwebBuild=true :shared:wasmJsBrowserDistribution first");

const browser = await chromium.launch({ channel: "chrome" });
try {
  const page = await browser.newPage({ viewport: { width: 390, height: 844 }, locale: "en-US", reducedMotion: "reduce" });
  page.setDefaultTimeout(10000);
  const errors = [];
  page.on("pageerror", error => errors.push(error.message));
  await page.route("**/*", route => {
    const url = new URL(route.request().url());
    if (url.origin !== origin) return route.abort();
    const root = url.pathname.startsWith("/app/") ? app : site;
    const path = url.pathname.replace(/^\/(app\/)?/, "") || "index.html";
    const file = new URL(path, root);
    if (!file.href.startsWith(root.href) || !existsSync(file)) {
      errors.push(url.pathname);
      return route.fulfill({ status: 404 });
    }
    return route.fulfill({ path: fileURLToPath(file) });
  });

  const button = name => page.getByRole("button", { name, disabled: false });
  const press = async control => {
    await control.waitFor();
    await control.scrollIntoViewIfNeeded();
    const box = await control.boundingBox();
    assert.ok(box?.width && box.height, `Missing bounds for ${control}`);
    await page.mouse.click(box.x + box.width / 2, box.y + box.height / 2);
  };
  const tap = name => press(button(name));

  await page.goto(origin + "/app/");
  await Promise.race([
    page.locator("canvas").first().waitFor({ timeout: 30000 }),
    page.waitForEvent("pageerror", { timeout: 30000 }).then(error => { throw error; }),
  ]);
  await tap(/^Skip$/);
  await tap(/^Practice/);
  await tap(/^Close Practice$/);
  await page.getByRole("dialog").waitFor({ state: "detached" });
  await button(/^Start metronome$/).waitFor();
  console.log("Practice opens and returns control to the metronome");

  await tap(/^Practice/);
  await tap(/^Gig mode/);
  await tap(/^Create a setlist$/);
  await tap(/^Paste songs$/);
  const dialog = page.getByRole("dialog");
  await press(dialog.getByRole("textbox"));
  await dialog.getByRole("textbox", { name: "Your songs" }).waitFor();
  await page.waitForTimeout(500);
  await page.keyboard.insertText([
    "Friday Night Set",
    "",
    "1. Midnight Train - 92 BPM, 4/4",
    "2. Blue in Green - 66 BPM, 3/4",
    "3. Chasing Light - 128 BPM, 4/4",
  ].join("\n"));
  await dialog.getByText("Setlist: Friday Night Set", { exact: true }).waitFor();
  await tap(/^Add songs$/);
  await dialog.waitFor({ state: "detached" });
  await tap(/^Save$/);
  await tap(/^Play Friday Night Set on stage$/);
  await tap(/^Start$/);
  await button(/^Stop$/).waitFor();
  await tap(/^Next song$/);
  await button(/^Go now$/).waitFor();
  await tap(/^Stop$/);
  await page.getByRole("heading", { name: /Song 2 of 3/ }).waitFor();
  await button(/^Start$/).waitFor();
  assert.deepEqual(errors, []);
  console.log("The first tap starts the saved setlist and Stop leaves the next song ready");
} finally {
  await browser.close();
}
