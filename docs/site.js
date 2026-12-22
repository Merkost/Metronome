import { animate, pressable, Scales } from "./motion.js";
import { startInstrument } from "./instrument.js";

const root = document.documentElement;
const systemDark = matchMedia("(prefers-color-scheme: dark)");
const themeButtons = document.querySelectorAll(".theme-toggle");
const isDark = () =>
  root.dataset.appearance
    ? root.dataset.appearance === "dark"
    : systemDark.matches;

function drawAppearance() {
  for (const button of themeButtons) {
    button.setAttribute(
      "aria-label",
      `Use ${isDark() ? "light" : "dark"} appearance`,
    );
  }
}

try {
  const saved = localStorage.getItem("metronome-site-appearance");
  if (["light", "dark"].includes(saved)) root.dataset.appearance = saved;
} catch {}

for (const button of themeButtons)
  button.addEventListener("click", () => {
    root.dataset.appearance = isDark() ? "light" : "dark";
    try {
      localStorage.setItem(
        "metronome-site-appearance",
        root.dataset.appearance,
      );
    } catch {}
    drawAppearance();
  });
systemDark.addEventListener("change", drawAppearance);

drawAppearance();
root.classList.add("site-active");

for (const element of document.querySelectorAll(
  ".button,.icon-button,.store",
))
  pressable(element, Scales.subtle);

for (const item of document.querySelectorAll(".faq-item")) {
  const summary = item.querySelector("summary");
  const answer = item.querySelector(".faq-answer");
  const icon = summary.querySelector(".icon");
  let open = item.open;
  let revision = 0;
  summary.addEventListener("click", (event) => {
    event.preventDefault();
    const id = ++revision;
    open = !open;
    const start = item.open ? answer.getBoundingClientRect().height : 0;
    item.open = true;
    answer.style.height = "auto";
    const end = open ? answer.scrollHeight : 0;
    answer.style.height = `${start}px`;
    animate(
      icon,
      { transform: open ? "rotate(0deg)" : "rotate(45deg)" },
      { transform: open ? "rotate(45deg)" : "rotate(0deg)" },
      "standard",
    );
    animate(
      answer,
      { height: `${start}px`, opacity: open ? 0 : 1 },
      { height: `${end}px`, opacity: open ? 1 : 0 },
      "emphasized",
      "reveal",
    ).then(() => {
      if (id !== revision) return;
      item.open = open;
      answer.style.height = "auto";
    });
  });
}

const instrument = document.querySelector(".instrument");
if (instrument) startInstrument(instrument);

for (const gallery of document.querySelectorAll(".stage-gallery")) {
  const buttons = gallery.querySelectorAll("[data-screen]");
  for (const button of buttons) {
    button.addEventListener("click", () => {
      gallery.dataset.view = button.dataset.screen;
      for (const choice of buttons)
        choice.setAttribute("aria-pressed", String(choice === button));
    });
  }
}
