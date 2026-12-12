/**
 * profile.js – Logik der Profilseite: Profilbild, Namensfarbe, Passwort ändern, Konto löschen.
 * Alle Aufrufe gehen an /api/profile und wirken nur auf den angemeldeten Benutzer.
 */
(() => {
  const API = '/api/profile';
  const username = document.body.dataset.username;
  const MAX_BYTES = 1024 * 1024;

  const token = document.querySelector('meta[name="csrfToken"]')?.content || '';
  const header = document.querySelector('meta[name="csrfHeader"]')?.content || 'X-CSRF-TOKEN';
  const $ = (id) => document.getElementById(id);

  function headers(json = true) {
    const h = { [header]: token };
    if (json) h['Content-Type'] = 'application/json';
    return h;
  }

  function showMessage(text, isError = false) {
    const box = $('profileMessage');
    box.textContent = text;
    box.className = 'p-3 rounded-xl text-xs border ' + (isError
      ? 'bg-rose-950/80 border-rose-500/50 text-rose-200'
      : 'bg-emerald-950/80 border-emerald-500/50 text-emerald-200');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  /** Sendet eine Anfrage; bei Fehler wird die Server-Meldung angezeigt. */
  async function request(path, options) {
    const res = await fetch(API + path, { credentials: 'same-origin', ...options });
    const text = await res.text();
    if (!res.ok) throw new Error(text || `Fehler (HTTP ${res.status})`);
    return text ? JSON.parse(text) : {};
  }

  function refreshAvatar() {
    $('avatarPreview').src = `${API}/avatar/${encodeURIComponent(username)}?v=${Date.now()}`;
  }

  // ----- Namensfarbe -----
  const colorInput = $('colorInput');
  const namePreview = $('namePreview');
  const savedColor = document.body.dataset.color;
  if (savedColor) colorInput.value = savedColor;
  namePreview.style.color = savedColor || '';
  colorInput.addEventListener('input', () => { namePreview.style.color = colorInput.value; });

  $('btnSaveColor').addEventListener('click', async () => {
    try {
      await request('/color', { method: 'PUT', headers: headers(), body: JSON.stringify({ color: colorInput.value }) });
      showMessage('Namensfarbe gespeichert.');
    } catch (e) { showMessage(e.message, true); }
  });
  $('btnResetColor').addEventListener('click', async () => {
    try {
      await request('/color', { method: 'PUT', headers: headers(), body: JSON.stringify({ color: '' }) });
      namePreview.style.color = '';
      showMessage('Standardfarbe wiederhergestellt.');
    } catch (e) { showMessage(e.message, true); }
  });

  // ----- Profilbild -----
  $('btnUploadAvatar').addEventListener('click', async () => {
    const file = $('avatarFile').files[0];
    if (!file) return showMessage('Bitte zuerst ein Bild auswählen.', true);
    if (file.size > MAX_BYTES) return showMessage('Das Bild ist zu groß (maximal 1 MB).', true);
    const form = new FormData();
    form.append('file', file);
    try {
      await request('/avatar', { method: 'POST', headers: headers(false), body: form });
      refreshAvatar();
      $('avatarFile').value = '';
      showMessage('Profilbild gespeichert.');
    } catch (e) { showMessage(e.message, true); }
  });
  $('btnRemoveAvatar').addEventListener('click', async () => {
    try {
      await request('/avatar', { method: 'DELETE', headers: headers(false) });
      refreshAvatar();
      showMessage('Profilbild entfernt.');
    } catch (e) { showMessage(e.message, true); }
  });

  // ----- Passwort -----
  $('btnChangePassword').addEventListener('click', async () => {
    const current = $('pwCurrent').value;
    const next = $('pwNew').value;
    if (next !== $('pwRepeat').value) return showMessage('Die neuen Passwörter stimmen nicht überein.', true);
    try {
      await request('/password', { method: 'PUT', headers: headers(), body: JSON.stringify({ currentPassword: current, newPassword: next }) });
      ['pwCurrent', 'pwNew', 'pwRepeat'].forEach((id) => { $(id).value = ''; });
      showMessage('Passwort geändert.');
    } catch (e) { showMessage(e.message, true); }
  });

  // ----- Konto löschen (mit Rückfrage) -----
  $('btnAskDelete').addEventListener('click', () => $('deleteConfirm').classList.remove('hidden'));
  $('btnCancelDelete').addEventListener('click', () => {
    $('deleteConfirm').classList.add('hidden');
    $('deletePassword').value = '';
  });
  $('btnConfirmDelete').addEventListener('click', async () => {
    try {
      await request('', { method: 'DELETE', headers: headers(), body: JSON.stringify({ password: $('deletePassword').value }) });
      window.location.href = '/login?deleted';
    } catch (e) { showMessage(e.message, true); }
  });
})();
