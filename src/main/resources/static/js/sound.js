/**
 * sound.js – kleine Soundeffekte, komplett im Browser erzeugt (Web Audio API).
 * Es werden keine Audiodateien geladen, daher gibt es auch keine Lizenzfragen.
 * Über den Knopf neben der Zeitanzeige lässt sich der Ton stummschalten (wird gemerkt).
 */
window.Sfx = (() => {
  const STORAGE_KEY = 'quizMuted';
  let ctx = null;
  let muted = false;
  let button = null;

  try { muted = localStorage.getItem(STORAGE_KEY) === '1'; } catch (_) { /* Speicher evtl. gesperrt */ }

  function context() {
    if (!ctx) {
      const Ctor = window.AudioContext || window.webkitAudioContext;
      if (!Ctor) return null;
      try { ctx = new Ctor(); } catch (_) { return null; }
    }
    if (ctx.state === 'suspended') ctx.resume().catch(() => {});
    return ctx;
  }

  /** Spielt einen einzelnen Ton: Frequenz in Hz, Startzeit/Dauer in Sekunden. */
  function tone(freq, start, duration, type = 'sine', volume = 0.15) {
    const c = context();
    if (!c || muted) return;
    const t0 = c.currentTime + start;
    const osc = c.createOscillator();
    const gain = c.createGain();
    osc.type = type;
    osc.frequency.value = freq;
    gain.gain.setValueAtTime(0.0001, t0);
    gain.gain.exponentialRampToValueAtTime(volume, t0 + 0.02);
    gain.gain.exponentialRampToValueAtTime(0.0001, t0 + duration);
    osc.connect(gain).connect(c.destination);
    osc.start(t0);
    osc.stop(t0 + duration + 0.05);
  }

  function correct() { tone(660, 0, 0.12); tone(880, 0.1, 0.2); }
  function wrong() { tone(220, 0, 0.18, 'sawtooth', 0.1); tone(165, 0.15, 0.28, 'sawtooth', 0.1); }
  function tick() { tone(1000, 0, 0.05, 'square', 0.05); }
  function finish() {
    [523, 659, 784, 1047].forEach((f, i) => tone(f, i * 0.14, 0.25));
  }

  function renderButton() {
    if (button) button.textContent = muted ? '🔇 Ton aus' : '🔊 Ton an';
  }

  function toggle() {
    muted = !muted;
    try { localStorage.setItem(STORAGE_KEY, muted ? '1' : '0'); } catch (_) { /* egal */ }
    renderButton();
    if (!muted) correct(); // kurzer Probeton
  }

  function init() {
    const badge = document.getElementById('timerBadge');
    if (!badge || button) return;
    button = document.createElement('button');
    button.type = 'button';
    button.className = 'ml-2 px-2 py-0.5 rounded-lg bg-slate-800 hover:bg-slate-700 border border-white/10 text-[11px] font-semibold text-slate-200';
    button.addEventListener('click', toggle);
    badge.parentNode.insertBefore(button, badge.nextSibling);
    renderButton();
  }

  document.addEventListener('DOMContentLoaded', init);
  // Browser erlauben Ton erst nach einer Nutzeraktion
  document.addEventListener('pointerdown', () => { if (!muted) context(); }, { once: true });

  return { correct, wrong, tick, finish, toggle };
})();
