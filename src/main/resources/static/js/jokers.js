/**
 * jokers.js – Joker-Leiste und Serien-Anzeige im Spielraum.
 *
 * Jeder Spieler hat pro Partie zwei Joker (nur vor der eigenen Antwort einsetzbar):
 *   - 50:50: blendet zwei falsche Antworten der aktuellen Frage aus
 *   - Doppelte Punkte: die Punkte dieser Runde (inkl. Serienbonus) zählen doppelt, wenn die Antwort stimmt
 * Dazu zeigt die Leiste die aktuelle Serie richtiger Antworten (Serienbonus).
 *
 * Die Regeln werden ausschließlich vom Server geprüft und angewandt (USE_JOKER → JOKER_USED); der Client
 * zeigt nur an, was der Server bestätigt hat. Gesendet wird über sendJoker() aus main.js.
 */
window.Jokers = (() => {
  let fiftyUsed = false;
  let doubleUsed = false;
  let doubleActive = false;
  let answered = false;
  let serie = 0;
  let finished = false; // Spiel beendet: nur noch Zusammenfassung zeigen
  let bonusTotal = 0; // Summe der Bonuspunkte in diesem Spiel
  let bar = null;
  let btnFifty = null;
  let btnDouble = null;
  let info = null;

  function me() {
    return typeof getCurrentUsername === 'function' ? getCurrentUsername() : null;
  }

  function isMe(name) {
    const mine = me();
    return !!name && !!mine && String(name).toLowerCase() === String(mine).toLowerCase();
  }

  function makeButton(label, onClick) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'px-3 py-1.5 rounded-lg bg-amber-500/90 hover:bg-amber-400 text-slate-950 text-xs font-extrabold transition-all disabled:opacity-40 disabled:cursor-not-allowed';
    btn.textContent = label;
    btn.addEventListener('click', onClick);
    return btn;
  }

  function request(type) {
    if (answered) return;
    if (typeof sendJoker === 'function') sendJoker(me(), type);
  }

  function build(optionsEl) {
    if (bar && bar.isConnected) return;
    bar = document.createElement('div');
    bar.id = 'jokerBar';
    bar.className = 'flex flex-wrap items-center gap-2 mb-3';
    btnFifty = makeButton('50:50', () => request('FIFTY_FIFTY'));
    btnDouble = makeButton('Doppelte Punkte', () => request('DOUBLE'));
    info = document.createElement('span');
    info.className = 'ml-auto text-xs font-semibold text-amber-300';
    bar.append(btnFifty, btnDouble, info);
    optionsEl.parentElement.insertBefore(bar, optionsEl);
  }

  function refresh() {
    if (!bar) return;
    btnFifty.disabled = fiftyUsed || answered;
    btnFifty.textContent = fiftyUsed ? '50:50 (verbraucht)' : '50:50';
    btnDouble.disabled = doubleUsed || answered;
    btnDouble.textContent = doubleActive
      ? 'Doppelte Punkte aktiv'
      : doubleUsed ? 'Doppelte Punkte (verbraucht)' : 'Doppelte Punkte';
    if (finished) {
      btnFifty.disabled = true;
      btnDouble.disabled = true;
      info.textContent = `Spiel beendet · Bonuspunkte in diesem Spiel: ${bonusTotal}`;
      return;
    }
    const hint = serie >= 1
      ? `Gerade ${serie} richtig hintereinander – die nächste richtige Antwort gibt +${Math.min(serie, 5) * 10} Bonus`
      : 'Bonus gibt es, wenn du mehrere Fragen hintereinander richtig beantwortest';
    info.textContent = `Bonuspunkte in diesem Spiel: ${bonusTotal} · ${hint}`;
  }

  /** Neues Spiel: alle Joker wieder verfügbar, Serie zurücksetzen. */
  function reset() {
    fiftyUsed = false;
    doubleUsed = false;
    doubleActive = false;
    answered = false;
    serie = 0;
    bonusTotal = 0;
    finished = false;
    if (bar) {
      bar.remove();
      bar = null;
    }
  }

  /** Neue Frage wurde angezeigt: Leiste aufbauen bzw. für die neue Runde zurücksetzen. */
  function onQuestionRendered(optionsEl) {
    answered = false;
    doubleActive = false;
    build(optionsEl);
    refresh();
  }

  /** Der eigene Spieler hat geantwortet: Joker sind für diese Runde gesperrt. */
  function onAnswered() {
    answered = true;
    refresh();
  }

  /** Spielende: Hinweis zur laufenden Serie ausblenden, nur die Bonus-Summe zeigen. */
  function showFinished() {
    finished = true;
    refresh();
  }

  function setSerie(value, bonus) {
    serie = Number.isFinite(value) ? value : 0;
    if (Number.isFinite(bonus) && bonus > 0) bonusTotal += bonus;
    refresh();
  }

  /** Verarbeitet JOKER_USED; nur Joker des eigenen Spielers wirken auf die Oberfläche. */
  function handleEvent(event) {
    if (!event || event.type !== 'JOKER_USED' || !isMe(event.sender)) return;
    const payload = String(event.payload || '');
    if (payload.startsWith('FIFTY_FIFTY:')) {
      const ids = payload.substring('FIFTY_FIFTY:'.length).split(',');
      document.querySelectorAll('#answerOptions button[data-option-id]').forEach((btn) => {
        if (ids.includes(btn.dataset.optionId)) {
          btn.disabled = true;
          btn.classList.add('opacity-25', 'line-through');
        }
      });
      fiftyUsed = true;
    } else if (payload === 'DOUBLE') {
      doubleUsed = true;
      doubleActive = true;
    }
    refresh();
  }

  /** Liest die Wertung aus dem ANSWER_SUBMITTED-Payload ("richtig=true, punkte=120, bonus=20, ..."). */
  function parsePayload(payload) {
    if (!payload || typeof payload !== 'string' || !payload.includes('richtig=')) return null;
    const map = {};
    payload.split(',').forEach((part) => {
      const [key, value] = part.split('=').map((s) => s.trim());
      if (key) map[key] = value;
    });
    return {
      richtig: map.richtig === 'true',
      punkte: parseInt(map.punkte, 10) || 0,
      bonus: parseInt(map.bonus, 10) || 0,
      doppelt: map.doppelt === 'true',
      serie: parseInt(map.serie, 10) || 0,
      gesamt: Number.isFinite(parseInt(map.gesamt, 10)) ? parseInt(map.gesamt, 10) : null
    };
  }

  return { reset, onQuestionRendered, onAnswered, setSerie, showFinished, handleEvent, parsePayload };
})();
