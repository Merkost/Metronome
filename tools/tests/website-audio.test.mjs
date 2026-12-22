import assert from "node:assert/strict";
import test from "node:test";
import { createClick } from "../../docs/click.js";

const sound = { ok: true, arrayBuffer: async () => "wood" };
const settle = () => new Promise(resolve => setImmediate(resolve));

function fixture(t, { fetch = async () => sound, resume = async () => {} } = {}) {
  const timers = new Set();
  const visuals = new Set();
  const notes = [];
  const beats = [];
  const clock = { now: 0, tempo: 120 };
  class AudioContext {
    get currentTime() { return clock.now; }
    resume = resume;
    async decodeAudioData(file) { return file; }
    createGain() { return { gain: {}, connect() {} }; }
    createBufferSource() {
      return {
        playbackRate: {},
        connect() {},
        start(time) { this.time = time; notes.push(this); },
        stop() { this.stopped = true; this.onended?.(); },
      };
    }
  }
  const previous = globalThis.window;
  globalThis.window = { AudioContext };
  t.after(() => {
    if (previous === undefined) delete globalThis.window;
    else globalThis.window = previous;
  });
  t.mock.method(globalThis, "fetch", fetch);
  t.mock.method(globalThis, "setInterval", callback => { timers.add(callback); return callback; });
  t.mock.method(globalThis, "clearInterval", callback => timers.delete(callback));
  t.mock.method(globalThis, "setTimeout", callback => { visuals.add(callback); return callback; });
  t.mock.method(globalThis, "clearTimeout", callback => visuals.delete(callback));
  const click = createClick({
    sound: "/sounds/wood.mp3",
    tempo: () => clock.tempo,
    onBeat: (count, beat, interval) => beats.push([count, beat, interval]),
  });
  const tick = now => {
    clock.now = now;
    for (const timer of timers) timer();
  };
  const draw = () => {
    for (const action of [...visuals]) {
      visuals.delete(action);
      action();
    }
  };
  return { click, clock, notes, beats, timers, visuals, tick, draw };
}

test("the playable logo accents each first beat and releases audio and visuals on Stop", async t => {
  const { click, notes, beats, tick, draw, timers, visuals } = fixture(t);
  assert.equal(await click.start(), true);
  for (let i = 0; i < 5; i++) {
    tick(i / 2);
    draw();
  }
  assert.deepEqual(notes.map(n => n.playbackRate.value), [1.12, 1, 1, 1, 1.12]);
  assert.deepEqual(beats.map(b => b[1]), [0, 1, 2, 3, 0]);
  tick(2.5);
  click.stop();
  assert.equal(timers.size, 0);
  assert.equal(visuals.size, 0);
  assert.ok(notes.every(note => note.stopped));
});

test("a stalled tab skips missed beats instead of firing a cluster of late clicks", async t => {
  const { click, notes, tick, draw, beats } = fixture(t);
  await click.start();
  draw();
  tick(3);
  draw();
  assert.deepEqual(notes.map(n => n.time), [0.06, 3.06]);
  assert.deepEqual(beats.at(-1), [6, 2, 0.5]);
  click.stop();
});

test("stopping during context resume avoids a stale download", async t => {
  let finish;
  const { click, notes } = fixture(t, { resume: () => new Promise(resolve => { finish = resolve; }) });
  const first = click.start();
  click.stop();
  finish();
  assert.equal(await first, false);
  assert.equal(globalThis.fetch.mock.callCount(), 0);
  assert.equal(notes.length, 0);
});

test("a canceled fetch failure cannot stop a successful restart", async t => {
  let reject;
  const firstFetch = new Promise((_, fail) => { reject = fail; });
  let attempts = 0;
  const { click, timers, notes } = fixture(t, { fetch: () => ++attempts === 1 ? firstFetch : sound });
  const first = click.start();
  await settle();
  click.stop();
  assert.equal(await click.start(), true);
  reject(new Error("offline"));
  assert.equal(await first, false);
  assert.equal(timers.size, 1);
  assert.equal(notes.length, 1);
  click.stop();
});

test("a late decode cannot overwrite the new sound", async t => {
  let finish;
  const late = new Promise(resolve => { finish = resolve; });
  let attempts = 0;
  const { click, notes, tick } = fixture(t, {
    fetch: async () => ++attempts === 1 ? { ok: true, arrayBuffer: () => late } : sound,
  });
  const first = click.start();
  await settle();
  click.stop();
  await click.start();
  finish("old");
  assert.equal(await first, false);
  tick(0.5);
  assert.deepEqual(notes.map(n => n.buffer), ["wood", "wood"]);
  click.stop();
});

test("a current load failure is reported and can be retried", async t => {
  let ready = false;
  const { click, timers } = fixture(t, { fetch: async () => ready ? sound : { ok: false } });
  await assert.rejects(click.start(), /Sound unavailable/);
  assert.equal(timers.size, 0);
  ready = true;
  assert.equal(await click.start(), true);
  click.stop();
});
