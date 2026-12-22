const lookahead = 0.12;
const beats = 4;

export function createClick({ sound, tempo, onBeat }) {
  const sources = new Set();
  const visuals = new Set();
  let context;
  let buffer;
  let timer;
  let playing = false;
  let next = 0;
  let count = 0;
  let generation = 0;

  async function load() {
    const response = await fetch(sound);
    if (!response.ok) throw new Error("Sound unavailable");
    return context.decodeAudioData(await response.arrayBuffer());
  }

  function later(time, action) {
    const delay = time - context.currentTime + (context.outputLatency || 0);
    const visual = setTimeout(
      () => {
        visuals.delete(visual);
        action();
      },
      Math.max(0, delay * 1000),
    );
    visuals.add(visual);
  }

  function strike(time, accent) {
    const source = context.createBufferSource();
    const gain = context.createGain();
    source.buffer = buffer;
    source.playbackRate.value = accent ? 1.12 : 1;
    gain.gain.value = 0.65;
    source.connect(gain);
    gain.connect(context.destination);
    source.start(time);
    sources.add(source);
    source.onended = () => sources.delete(source);
  }

  function schedule() {
    if (!playing) return;
    const now = context.currentTime;
    const interval = 60 / tempo();
    if (next < now - 0.02) {
      const missed = Math.ceil((now - next) / interval);
      next += missed * interval;
      count += missed;
    }
    if (next < now + lookahead) {
      const beat = count;
      strike(next, beat % beats === 0);
      later(next, () => onBeat(beat, beat % beats, interval));
      count += 1;
      next += interval;
    }
  }

  return {
    async start() {
      if (playing) return true;
      const id = ++generation;
      try {
        context ??= new (window.AudioContext || window.webkitAudioContext)();
        await context.resume();
        if (id !== generation) return false;
        const decoded = buffer ?? await load();
        if (id !== generation) return false;
        buffer = decoded;
      } catch (error) {
        if (id !== generation) return false;
        throw error;
      }
      playing = true;
      count = 0;
      next = context.currentTime + 0.06;
      schedule();
      timer = setInterval(schedule, 25);
      return true;
    },
    stop() {
      generation += 1;
      playing = false;
      clearInterval(timer);
      for (const source of sources) source.stop();
      sources.clear();
      for (const visual of visuals) clearTimeout(visual);
      visuals.clear();
    },
  };
}
