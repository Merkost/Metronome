import { readFileSync, mkdirSync } from "node:fs";
import { chromium } from "../web/design-review/node_modules/playwright-core/index.mjs";

const docs = new URL("../docs/", import.meta.url);
const output = new URL("../.github/assets/", import.meta.url);
mkdirSync(output, { recursive: true });
const data = (file, mime) => "data:" + mime + ";base64," + readFileSync(new URL(file, docs)).toString("base64");
const font = data("fonts/inter-var.woff2", "font/woff2");
const phone = data("screenshots/phone-light.webp", "image/webp");
const stage = data("screenshots/gig-cued.webp", "image/webp");
const mark = readFileSync(new URL("logo.svg", docs), "utf8").match(/<path[^>]*\/>/)[0];

const browser = await chromium.launch({ channel: "chrome" });
try {
  const page = await browser.newPage({ viewport: { width: 1120, height: 526 }, deviceScaleFactor: 2 });
  await page.setContent(`<!doctype html>
    <html lang="en"><head><meta charset="utf-8"><style>
      @font-face { font-family: Inter; src: url("${font}"); font-weight: 100 900 }
      body { margin: 0; font-family: Inter; color: black; background: transparent }
      main { isolation: isolate; position: relative; box-sizing: border-box; border-radius: 40px;
        height: 526px; overflow: hidden; padding: 58px 60px; display: flex; flex-direction: column;
        align-items: flex-start; justify-content: space-between; background: #f3f3f3 }
      header { display: flex; align-items: center; gap: 12px; font-weight: 700; font-size: 32px; letter-spacing: -.055em }
      svg { width: 36px; height: 35px }
      h1 { margin: 0 0 0 -4px; font-size: 66px; letter-spacing: -.059em; font-weight: 675; line-height: 1.015 }
      p { color: #585858; font-size: 24px; font-weight: 485; letter-spacing: -.025em; margin: 0 }
      figure { position: absolute; margin: 0; width: 232px; border-radius: 38px; border: 6px solid #111;
        padding: 16px 0 12px; overflow: hidden; right: 314px; top: 62px; background: white;
        box-shadow: 0 0 0 1px #999, 0 20px 42px -15px rgb(0 0 0 / 22%) }
      .gig { top: -56px; right: 48px; background: black; box-shadow: 0 0 0 1px #666, 0 18px 42px -12px rgb(0 0 0 / 32%) }
      img { display: block; width: 100% }
      @media (prefers-color-scheme: dark) {
        main { background: #171717; color: white }
        p { color: #b5b5b5 }
        figure { box-shadow: 0 0 0 1px #737373, 0 20px 48px -16px black }
      }
    </style></head><body>
      <main>
        <header><svg viewBox="1130 1100 5600 5400">${mark}</svg>Metronome</header>
        <h1>Precise timing.<br>Better practice.</h1>
        <p>Free. No ads. No account.</p>
        <figure><img src="${phone}" alt="Practice screen"></figure>
        <figure class="gig"><img src="${stage}" alt="Stage screen"></figure>
      </main>
    </body></html>`);
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all([...document.images].map(image => image.decode()));
  });
  for (const colorScheme of ["light", "dark"]) {
    await page.emulateMedia({ colorScheme });
    await page.screenshot({ path: new URL("metronome-" + colorScheme + ".png", output).pathname, omitBackground: true });
  }
} finally {
  await browser.close();
}
