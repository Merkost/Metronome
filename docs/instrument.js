import { createClick } from "./click.js";
import { pressable } from "./motion.js";

const lean = 30.96;
const pivot = "3878 4615.7";
const range = { min: 40, max: 220 };
const reduced = matchMedia("(prefers-reduced-motion: reduce)");

function createArm(element) {
  let angle = lean;
  let frame;

  function draw(value) {
    angle = value;
    element.setAttribute("transform", `rotate(${value.toFixed(2)} ${pivot})`);
  }

  function run(step) {
    cancelAnimationFrame(frame);
    if (reduced.matches) return draw(lean);
    let before = performance.now();
    const tick = (now) => {
      const more = step(now, Math.min(0.032, (now - before) / 1000));
      before = now;
      if (more) frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
  }

  return {
    settle(from = angle) {
      let speed = 0;
      draw(from);
      run((now, delta) => {
        speed += (-70 * (angle - lean) - 7 * speed) * delta;
        const value = angle + speed * delta;
        const resting = Math.abs(speed) < 0.2 && Math.abs(value - lean) < 0.05;
        draw(resting ? lean : value);
        return !resting;
      });
    },
    swing(count, interval) {
      const started = performance.now();
      const side = count % 2 === 0 ? 1 : -1;
      const offset = angle - lean * side;
      run((now) => {
        const time = Math.max(0, now - started) / 1000;
        const turn = Math.min(1, time / interval);
        const catchUp = offset * Math.exp(-14 * time);
        draw(lean * side * Math.cos(Math.PI * turn) + catchUp);
        return turn < 1;
      });
    },
  };
}

export function startInstrument(root) {
  const find = (selector) => root.querySelector(selector);
  const play = find(".instrument-play");
  const error = find(".instrument-error");
  const lights = [...find(".lights").children];
  const arm = createArm(find(".arm"));
  let tempo = 80;
  let playing = false;

  const click = createClick({
    sound: "/sounds/wood.mp3",
    tempo: () => tempo,
    onBeat(count, beat, interval) {
      lights.forEach((light, index) =>
        light.classList.toggle("is-active", index === beat),
      );
      arm.swing(count, interval);
    },
  });

  function draw() {
    root.classList.toggle("is-playing", playing);
    play.setAttribute(
      "aria-label",
      playing ? "Stop the metronome" : "Play the metronome",
    );
    play.querySelector("span").textContent = playing ? "Stop" : "Play";
    if (playing) return;
    lights.forEach((light, index) =>
      light.classList.toggle("is-active", index === 0),
    );
  }

  function stop() {
    if (!playing) return;
    playing = false;
    click.stop();
    arm.settle();
    draw();
  }

  async function toggle() {
    if (playing) return stop();
    playing = true;
    error.hidden = true;
    draw();
    try {
      await click.start();
    } catch {
      stop();
      error.hidden = false;
    }
  }

  function change(step) {
    tempo = Math.min(range.max, Math.max(range.min, tempo + step));
    find(".tempo-value").textContent = tempo;
    for (const button of root.querySelectorAll("[data-step]"))
      button.setAttribute(
        "aria-disabled",
        String(tempo === (button.dataset.step < 0 ? range.min : range.max)),
      );
  }

  for (const button of root.querySelectorAll("[data-step]")) {
    const step = Number(button.dataset.step);
    let wait;
    let repeat;
    let held = false;
    const release = () => {
      clearTimeout(wait);
      clearInterval(repeat);
    };
    button.addEventListener("pointerdown", (event) => {
      release();
      held = false;
      if (event.button !== 0 || !event.isPrimary) return;
      wait = setTimeout(() => {
        held = true;
        change(step);
        repeat = setInterval(() => change(step), 60);
      }, 400);
    });
    window.addEventListener("blur", release);
    for (const event of ["pointerup", "pointercancel", "pointerleave", "blur"])
      button.addEventListener(event, release);
    button.addEventListener("click", (event) => {
      if ((!held || event.detail === 0) && button.getAttribute("aria-disabled") !== "true") change(step);
      held = false;
    });
    button.addEventListener("contextmenu", (event) => event.preventDefault());
    pressable(button);
  }

  pressable(play);
  play.addEventListener("click", toggle);
  find(".instrument-body").addEventListener("click", toggle);
  document.addEventListener("visibilitychange", () => {
    if (document.hidden) stop();
  });
  window.addEventListener("pagehide", stop);
  draw();
  root.classList.add("is-ready");
  arm.settle(0);
}
