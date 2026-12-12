/**
 * stats.js – zeigt die persönliche Statistik und die Spielhistorie (GET /api/stats/me).
 * Container sind Elemente mit dem Attribut data-stats (optional data-limit = Anzahl der Partien).
 * Es wird DOM-Erzeugung mit textContent genutzt, damit keine Daten als HTML interpretiert werden.
 */
window.Stats = (() => {
  function el(tag, cls, text) {
    const node = document.createElement(tag);
    if (cls) node.className = cls;
    if (text !== undefined) node.textContent = text;
    return node;
  }

  function tile(label, value) {
    const box = el('div', 'bg-slate-950/70 rounded-xl px-3 py-2 text-center');
    box.append(el('div', 'text-lg font-extrabold text-cyan-300', String(value)), el('div', 'text-[10px] uppercase tracking-wider text-slate-400', label));
    return box;
  }

  function render(container, data, limit) {
    container.innerHTML = '';
    if (!data || data.gespielt === 0) {
      container.append(el('p', 'text-xs text-slate-400', 'Noch keine Partie gespielt – starte ein Spiel, um deine Statistik zu füllen.'));
      return;
    }
    const grid = el('div', 'grid grid-cols-3 sm:grid-cols-4 gap-2');
    grid.append(
      tile('Gespielt', data.gespielt),
      tile('Gewonnen', data.gewonnen),
      tile('Verloren', data.verloren),
      tile('Siegquote', `${data.siegquoteProzent}%`),
      tile('Bester Score', data.besterScore),
      tile('Gesamtpunkte', data.gesamtPunkte),
      tile('Längste Serie', data.laengsteSerie)
    );
    container.append(grid);

    const list = el('ul', 'mt-3 space-y-1 text-xs');
    (data.letzteSpiele || []).slice(0, limit).forEach((g) => {
      const li = el('li', 'flex items-center justify-between bg-slate-950/70 rounded-lg px-3 py-1.5 gap-2');
      const left = el('span', 'text-slate-300', `${g.datum} · ${g.kategorie}`);
      const mid = el('span', 'text-slate-400', `Platz ${g.rang}/${g.anzahlSpieler} · ${g.richtig}/${g.runden} richtig · Serie ${g.besteSerie} · ${g.joker} Joker`);
      const right = el('span', g.gewonnen ? 'font-bold text-emerald-400' : 'font-bold text-rose-300',
        `${g.punkte} Pkt · ${g.gewonnen ? 'Sieg' : 'Niederlage'}`);
      li.append(left, mid, right);
      list.append(li);
    });
    container.append(list);
  }

  async function load(container) {
    const limit = parseInt(container.dataset.limit || '5', 10);
    try {
      const res = await fetch('/api/stats/me', { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      render(container, await res.json(), limit);
    } catch (err) {
      container.textContent = `Statistik konnte nicht geladen werden: ${err.message}`;
    }
  }

  /** Aktualisiert alle Statistik-Container der Seite (z. B. nach Spielende). */
  function refresh() {
    document.querySelectorAll('[data-stats]').forEach(load);
  }

  document.addEventListener('DOMContentLoaded', refresh);
  return { refresh };
})();
