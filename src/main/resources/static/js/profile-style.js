/**
 * profile-style.js – lädt die Namensfarben aller Spieler (GET /api/profile/styles)
 * und stellt Hilfsfunktionen bereit, um Namen farbig und mit Profilbild anzuzeigen.
 */
window.PlayerStyle = (() => {
  let colors = {};
  const HEX = /^#[0-9a-fA-F]{6}$/;

  async function load() {
    try {
      const res = await fetch('/api/profile/styles', { credentials: 'same-origin' });
      if (res.ok) colors = await res.json();
    } catch (_) { /* Farben sind nur Zierde – Fehler ignorieren */ }
  }

  function color(name) {
    const c = name ? colors[name] : null;
    return c && HEX.test(c) ? c : null;
  }

  /** Färbt ein Element in der Namensfarbe des Spielers (falls gesetzt). */
  function apply(el, name) {
    const c = color(name);
    if (c && el) el.style.color = c;
  }

  /** URL des Profilbilds (liefert ohne Upload das Standard-Männchen). */
  function avatarUrl(name, bust) {
    return '/api/profile/avatar/' + encodeURIComponent(name) + (bust ? '?v=' + bust : '');
  }

  /**
   * Anzeigename: erster Buchstabe groß ("anna" → "Anna"). Nur für die Anzeige –
   * der gespeicherte Benutzername (Schlüssel im Spiel) bleibt unverändert.
   */
  function display(name) {
    if (!name) return name;
    const s = String(name);
    return s.charAt(0).toUpperCase() + s.slice(1);
  }

  document.addEventListener('DOMContentLoaded', load);
  return { load, color, apply, avatarUrl, display };
})();
