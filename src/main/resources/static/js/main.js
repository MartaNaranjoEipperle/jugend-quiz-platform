/**
 * main.js – Haupt-Client der Quiz-Plattform.
 * Zuständig für: Lobby-Liste, Lobby erstellen/beitreten/verlassen, STOMP-/WebSocket-Verbindung,
 * Chat, Heartbeat (Inaktivitäts-Logout) und Highscore-Anzeige. Die Spiellogik im Raum
 * (Fragen, Timer, Ranking) liegt in quiz-room.js.
 */
const API_BASE = '/api/game';
const LOBBY_API = '/api/lobbies';
const USER_API = '/api/users';

const tokenMeta =
  document.querySelector('meta[name="_csrf"]') ||
  document.querySelector('meta[name="csrfToken"]');
const headerMeta =
  document.querySelector('meta[name="_csrf_header"]') ||
  document.querySelector('meta[name="csrfHeader"]');

const csrfToken = tokenMeta ? tokenMeta.getAttribute('content') : '';
const csrfHeader = headerMeta ? headerMeta.getAttribute('content') : 'X-CSRF-TOKEN';

/** Anzeigename mit großem Anfangsbuchstaben (nur Darstellung, nicht der gespeicherte Name). */
const dn = (name) => (window.PlayerStyle ? PlayerStyle.display(name) : name);

/** Vom Host gewählte Rundenzahl (0 = Standard der Kategorie). */
let chosenRounds = 0;

let stompClient = null;
let lobbySub = null;
let gameSub = null;
let currentLobbyCode = null;
let currentSessionUsername = null;
let sessionEnteredAt = 0;
let questionStartTime = null;
let lastBroadcastCategory = null;
let lastChatFingerprint = null;
let lastChatAt = 0;
let lobbiesPollInterval = null;
let expiryTickInterval = null;
let heartbeatInterval = null;
let latestLobbiesCache = [];

function isAuthPage() {
  const path = window.location.pathname.toLowerCase();
  return path.includes('/login') || path.includes('/signup');
}

function getCookieValue(name) {
  const match = document.cookie.match(new RegExp('(^| )' + name + '=([^;]+)'));
  return match ? decodeURIComponent(match[2]) : '';
}

function getCsrfHeaders(includeJsonContentType = true) {
  const headers = {};
  if (includeJsonContentType) {
    headers['Content-Type'] = 'application/json';
  }
  const cookieToken = getCookieValue('XSRF-TOKEN');
  if (cookieToken) {
    headers['X-XSRF-TOKEN'] = cookieToken;
  } else if (csrfToken) {
    headers[csrfHeader] = csrfToken;
  }
  return headers;
}

function formatCountdown(seconds) {
  const safe = Math.max(0, Math.floor(Number(seconds) || 0));
  const mins = String(Math.floor(safe / 60)).padStart(2, '0');
  const secs = String(safe % 60).padStart(2, '0');
  return `${mins}:${secs}`;
}

function sendHeartbeat() {
  if (document.hidden || isAuthPage()) return;
  const input = document.getElementById('joinUsername');
  const username = currentSessionUsername || (input && input.value.trim()) || '';
  if (!username) return;

  fetch(`${USER_API}/heartbeat`, {
    method: 'POST',
    headers: getCsrfHeaders(true),
    credentials: 'same-origin',
    body: JSON.stringify({
      username,
      lobbyCode: currentLobbyCode || ''
    })
  })
    .then((res) => (res.ok ? res.json() : null))
    .then((data) => {
      // Seite war eingeloggt (Abmelden-Formular vorhanden), Session ist aber abgelaufen
      const wasLoggedIn = !!document.querySelector('form[action*="logout" i]');
      if (data && data.authenticated === false && wasLoggedIn) {
        window.location.href = '/login?expired';
      }
    })
    .catch(() => {});
}

async function handleLogoutRequest(event) {
  const username = currentSessionUsername || getCurrentUsername();
  const lobbyCode = currentLobbyCode || '';

  if (lobbyCode && stompClient && stompClient.connected) {
    try {
      stompClient.send(`/app/lobby/${lobbyCode}`, {}, JSON.stringify({
        type: 'PLAYER_LEFT',
        sender: username,
        payload: `${username} hat sich abgemeldet und die Lobby verlassen`
      }));
    } catch (_) {}
  }

  cleanupStomp();
  currentLobbyCode = null;
  currentSessionUsername = null;
  sessionEnteredAt = 0;

  if (typeof QuizRoom !== 'undefined') {
    QuizRoom.leaveRoom();
  }

  try {
    await fetch(`${USER_API}/logout`, {
      method: 'POST',
      headers: getCsrfHeaders(true),
      credentials: 'same-origin',
      body: JSON.stringify({ username, lobbyCode })
    });
  } catch (_) {}

  if (event && event.target && event.target.tagName === 'FORM') {
    event.target.submit();
  }
}

function bindLogoutHooks() {
  const logoutButtons = document.querySelectorAll(
    '[id*="logout" i], [id*="abmeld" i], [data-action="logout"], a[href*="logout" i]'
  );
  logoutButtons.forEach((el) => {
    if (el.dataset.lobbyLogoutBound) return;
    el.dataset.lobbyLogoutBound = '1';
    el.addEventListener('click', (e) => {
      if (el.tagName === 'A' || el.type === 'submit') {
        e.preventDefault();
      }
      handleLogoutRequest(e);
    });
  });

  const logoutForms = document.querySelectorAll('form[action*="logout" i]');
  logoutForms.forEach((form) => {
    if (form.dataset.lobbyLogoutFormBound) return;
    form.dataset.lobbyLogoutFormBound = '1';
    form.addEventListener('submit', (e) => {
      e.preventDefault();
      handleLogoutRequest(e);
    });
  });
}

function showStartingWaitNotice() {
  hideLobbySetupPanels();
  const roundBadge = document.getElementById('roundBadge');
  if (roundBadge) {
    roundBadge.innerText = 'Spiel wird gestartet – bitte kurz warten…';
  }
  const questionBox = document.getElementById('questionBox');
  const questionCategory = document.getElementById('questionCategory');
  const questionText = document.getElementById('questionText');
  const optionsEl = document.getElementById('answerOptions');
  if (questionBox && questionText) {
    questionBox.classList.remove('hidden');
    if (questionCategory) questionCategory.innerText = 'Start läuft';
    questionText.innerText = 'Spiel wird gestartet – bitte kurz warten…';
    if (optionsEl) optionsEl.innerHTML = '';
  }
}

function getOrCreateOpenLobbiesBox() {
  let box = document.getElementById('openLobbiesBox');
  if (box) return box;

  const formJoin = document.getElementById('formJoin');
  box = document.createElement('div');
  box.id = 'openLobbiesBox';
  box.className = 'mt-4 p-3.5 rounded-2xl bg-slate-900/90 border border-white/15 space-y-2.5';

  const header = document.createElement('div');
  header.className = 'flex items-center justify-between gap-2';

  const title = document.createElement('span');
  title.className = 'text-xs font-bold uppercase tracking-wider text-cyan-300';
  title.innerText = 'Offene Lobbys (leer löscht nach 5:00)';

  const refreshBtn = document.createElement('button');
  refreshBtn.id = 'btnRefreshLobbies';
  refreshBtn.type = 'button';
  refreshBtn.className = 'px-2.5 py-1 rounded-lg bg-slate-800 hover:bg-slate-700 border border-white/15 text-xs font-semibold text-cyan-200 transition-all';
  refreshBtn.innerText = 'Aktualisieren';
  refreshBtn.addEventListener('click', () => {
    loadOpenLobbies();
  });

  header.appendChild(title);
  header.appendChild(refreshBtn);

  const list = document.createElement('div');
  list.id = 'openLobbiesList';
  list.className = 'space-y-2 text-xs text-slate-300';
  list.innerHTML = '<p class="text-slate-400">Lade offene Lobbys...</p>';

  box.appendChild(header);
  box.appendChild(list);

  if (formJoin && formJoin.parentElement) {
    formJoin.parentElement.insertBefore(box, formJoin.nextSibling);
  } else {
    document.body.appendChild(box);
  }

  return box;
}

function extractPlayerNamesFromLobby(lobby) {
  if (!lobby || typeof lobby !== 'object') return [];
  const raw =
    lobby.playerNames ||
    lobby.players ||
    lobby.teilnehmer ||
    lobby.participants ||
    lobby.users ||
    [];
  if (!Array.isArray(raw)) return [];

  return raw
    .map((p) => {
      if (typeof p === 'string') return p.trim();
      if (p && typeof p === 'object') {
        return String(p.username || p.name || '').trim();
      }
      return '';
    })
    .filter((name) => name.length > 0);
}

function renderOpenLobbies(lobbies) {
  getOrCreateOpenLobbiesBox();
  const list = document.getElementById('openLobbiesList');
  if (!list) return;

  list.innerHTML = '';

  if (!Array.isArray(lobbies) || lobbies.length === 0) {
    const empty = document.createElement('p');
    empty.className = 'text-slate-400';
    empty.innerText = 'Aktuell sind keine offenen Lobbys vorhanden. Erstelle eine neue Lobby oder tritt per Code bei.';
    list.appendChild(empty);
    return;
  }

  lobbies.forEach((lobby) => {
    const code = String(lobby.lobbyCode || lobby.code || '').trim().toUpperCase();
    if (!code) return;

    const players = extractPlayerNamesFromLobby(lobby);
    const maxPlayers = typeof lobby.maxPlayers === 'number' ? lobby.maxPlayers : null;
    const countLabel = maxPlayers
      ? `${players.length}/${maxPlayers} Spieler`
      : `${players.length} Spieler`;

    const row = document.createElement('div');
    row.className = 'flex items-center justify-between gap-2 p-2.5 rounded-xl bg-slate-950/80 border border-white/10';

    const info = document.createElement('div');
    info.className = 'min-w-0 space-y-0.5';

    const topLine = document.createElement('div');
    topLine.className = 'flex items-center flex-wrap gap-2 font-mono font-bold text-cyan-200';
    topLine.innerText = code;

    const countBadge = document.createElement('span');
    countBadge.className = 'font-sans text-[11px] font-semibold text-slate-400';
    countBadge.innerText = `(${countLabel})`;
    topLine.appendChild(countBadge);

    if (players.length === 0 && typeof lobby.secondsUntilExpiry === 'number') {
      const timerSpan = document.createElement('span');
      timerSpan.className = 'font-mono text-[11px] font-semibold text-amber-300';
      timerSpan.innerText = `⏳ Verschwindet in ${formatCountdown(lobby.secondsUntilExpiry)}`;
      topLine.appendChild(timerSpan);
    }

    const namesLine = document.createElement('div');
    namesLine.className = 'text-[11px] text-slate-300 truncate';
    namesLine.innerText = players.length > 0
      ? `Teilnehmer: ${players.map(dn).join(', ')}`
      : 'Teilnehmer: Noch niemand beigetreten';

    info.appendChild(topLine);
    info.appendChild(namesLine);

    const joinBtn = document.createElement('button');
    joinBtn.type = 'button';
    joinBtn.className = 'px-3 py-1.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white font-bold text-xs shrink-0 transition-all';
    joinBtn.innerText = 'Beitreten';
    joinBtn.addEventListener('click', () => {
      const codeInput = document.getElementById('joinLobbyCode');
      if (codeInput) codeInput.value = code;
      const formJoin = document.getElementById('formJoin');
      if (formJoin && typeof formJoin.requestSubmit === 'function') {
        formJoin.requestSubmit();
      } else {
        handleJoin(new Event('submit', { cancelable: true }));
      }
    });

    row.appendChild(info);
    row.appendChild(joinBtn);
    list.appendChild(row);
  });
}

/**
 * Lädt die globale Highscore-Liste (GET /api/game/highscores) und zeigt sie an.
 * Es wird bewusst textContent statt innerHTML genutzt, damit Benutzernamen
 * nicht als HTML interpretiert werden (XSS-Schutz).
 */
async function loadHighscores() {
  const list = document.getElementById('highscoreList');
  if (!list) return;
  try {
    const res = await fetch(`${API_BASE}/highscores`, {
      headers: { Accept: 'application/json' },
      credentials: 'same-origin'
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const players = await res.json();
    list.innerHTML = '';
    if (!Array.isArray(players) || players.length === 0) {
      const empty = document.createElement('li');
      empty.className = 'text-slate-400';
      empty.textContent = 'Noch keine Ergebnisse – spielt eure erste Runde!';
      list.appendChild(empty);
      return;
    }
    players.forEach((p, idx) => {
      const li = document.createElement('li');
      li.className = 'flex justify-between bg-slate-950/70 rounded-lg px-3 py-1.5';
      const name = document.createElement('span');
      name.className = 'flex items-center gap-2';
      const img = document.createElement('img');
      // Der Zeitabschnitt (10 s) in der URL verhindert, dass der Browser ein altes Profilbild wiederverwendet,
      // obwohl der Spieler inzwischen ein neues gespeichert hat.
      img.src = `/api/profile/avatar/${encodeURIComponent(p.username)}?v=${Math.floor(Date.now() / 10000)}`;
      img.alt = '';
      img.className = 'w-5 h-5 rounded-full object-cover';
      const label = document.createElement('span');
      label.textContent = `${idx + 1}. ${dn(p.username)}`;
      if (p.nameColor && /^#[0-9a-fA-F]{6}$/.test(p.nameColor)) label.style.color = p.nameColor;
      name.append(img, label);
      const score = document.createElement('span');
      score.className = 'font-mono text-cyan-300';
      score.textContent = `${p.score} Punkte`;
      li.append(name, score);
      list.appendChild(li);
    });
  } catch (err) {
    list.textContent = `Highscores konnten nicht geladen werden: ${err.message}`;
  }
}

/** Lädt die offenen Lobbys (und aktualisiert dabei auch die Highscores). */
async function loadOpenLobbies() {
  if (isAuthPage()) return;
  loadHighscores();
  getOrCreateOpenLobbiesBox();
  const list = document.getElementById('openLobbiesList');
  if (!list) return;

  try {
    const res = await fetch(`${LOBBY_API}`, {
      method: 'GET',
      headers: { Accept: 'application/json' },
      credentials: 'same-origin'
    });

    if (!res.ok) {
      const text = await res.text();
      list.innerHTML = `<p class="text-rose-300">Offene Lobbys konnten nicht geladen werden (HTTP ${res.status}${text ? ': ' + text : ''}).</p>`;
      return;
    }

    const data = await res.json();
    latestLobbiesCache = Array.isArray(data)
      ? data.map((item) => ({ ...item, _syncedAt: Date.now() }))
      : [];
    renderOpenLobbies(latestLobbiesCache);
  } catch (err) {
    list.innerHTML = `<p class="text-rose-300">Fehler beim Laden der offenen Lobbys: ${err.message}</p>`;
  }
}

function tickLobbyCountdowns() {
  if (isAuthPage()) return;
  if (!Array.isArray(latestLobbiesCache) || latestLobbiesCache.length === 0) return;
  const lobbyView = document.getElementById('lobbyView');
  if (lobbyView && lobbyView.classList.contains('hidden')) return;

  const now = Date.now();
  let changed = false;
  latestLobbiesCache = latestLobbiesCache.map((item) => {
    if (typeof item.secondsUntilExpiry !== 'number') return item;
    const elapsedSec = Math.floor((now - (item._syncedAt || now)) / 1000);
    const nextSec = Math.max(0, item.secondsUntilExpiry - elapsedSec);
    if (nextSec !== item._displaySeconds) {
      changed = true;
    }
    return { ...item, _displaySeconds: nextSec };
  });

  if (changed) {
    renderOpenLobbies(
      latestLobbiesCache.map((item) => ({
        ...item,
        secondsUntilExpiry: typeof item._displaySeconds === 'number' ? item._displaySeconds : item.secondsUntilExpiry
      }))
    );
  }
}

document.addEventListener('DOMContentLoaded', () => {
  if (!isAuthPage()) {
    checkBackendStatus();
    loadOpenLobbies();
    bindLogoutHooks();

    if (lobbiesPollInterval) {
      clearInterval(lobbiesPollInterval);
    }
    lobbiesPollInterval = setInterval(() => {
      const lobbyView = document.getElementById('lobbyView');
      const isLobbyVisible = !lobbyView || !lobbyView.classList.contains('hidden');
      if (isLobbyVisible && !isAuthPage()) {
        loadOpenLobbies();
      }
    }, 5000);

    if (expiryTickInterval) {
      clearInterval(expiryTickInterval);
    }
    expiryTickInterval = setInterval(tickLobbyCountdowns, 1000);

    if (heartbeatInterval) {
      clearInterval(heartbeatInterval);
    }
    heartbeatInterval = setInterval(sendHeartbeat, 30000);

    document.addEventListener('visibilitychange', () => {
      if (!document.hidden && !isAuthPage()) {
        sendHeartbeat();
      }
    });
  }

  if (typeof QuizRoom !== 'undefined') {
    QuizRoom.preloadQuestions(API_BASE);
    QuizRoom.setOnStateChanged((state) => {
      if (state.gameActive) {
        hideLobbySetupPanels();
        return;
      }
      // Lobby ist offen (z. B. nach Spielende): Chat wieder einblenden
      if (currentLobbyCode) getOrCreateLobbyChatBox().classList.remove('hidden');
      renderCategoryPicker(state.selectedCategory);
      if (
        state.amIHost &&
        state.selectedCategory &&
        state.selectedCategory !== lastBroadcastCategory &&
        stompClient &&
        stompClient.connected &&
        currentLobbyCode
      ) {
        lastBroadcastCategory = state.selectedCategory;
        stompClient.send(`/app/lobby/${currentLobbyCode}`, {}, JSON.stringify({
          type: 'CATEGORY_SELECTED',
          sender: getCurrentUsername(),
          payload: state.selectedCategory
        }));
      }
    });
  }

  const formJoin = document.getElementById('formJoin');
  if (formJoin) {
    formJoin.addEventListener('submit', handleJoin);
  }

  const btnCreateLobby = document.getElementById('btnCreateLobby');
  if (btnCreateLobby) {
    btnCreateLobby.addEventListener('click', handleCreateLobby);
  }

  const btnStartGame = document.getElementById('btnStartGame');
  if (btnStartGame) {
    btnStartGame.disabled = true;
    btnStartGame.classList.add('opacity-50', 'cursor-not-allowed');
    btnStartGame.innerText = 'Erst Kategorie wählen';
    btnStartGame.addEventListener('click', () => {
      if (typeof QuizRoom !== 'undefined' && !QuizRoom.isLocalUserHost()) {
        showOutput('Nur der Host darf die Kategorie wählen und das Spiel starten.', true);
        return;
      }
      if (typeof QuizRoom !== 'undefined' && !QuizRoom.hasEnoughPlayers()) {
        showOutput('Du bist noch alleine im Raum – warte auf mindestens einen weiteren Spieler.', true);
        return;
      }
      const chosen = typeof QuizRoom !== 'undefined' ? QuizRoom.getSelectedCategory() : null;
      if (!chosen) {
        showOutput('Bitte zuerst eine Kategorie, „Profi“ oder „Mini“ auswählen.', true);
        return;
      }

      btnStartGame.disabled = true;
      btnStartGame.innerText = 'Startet…';
      showStartingWaitNotice();
      sendStartGame(getCurrentUsername(), chosen);
    });
  }

  const btnNextRound = document.getElementById('btnNextRound');
  if (btnNextRound) {
    btnNextRound.classList.add('hidden');
    btnNextRound.addEventListener('click', () => {
      sendNextRound(getCurrentUsername());
    });
  }

  const btnLeaveRoom = document.getElementById('btnLeaveRoom');
  if (btnLeaveRoom) {
    btnLeaveRoom.addEventListener('click', handleLeaveRoom);
  }

  const btnToggleRaw = document.getElementById('btnToggleRaw');
  if (btnToggleRaw) {
    btnToggleRaw.addEventListener('click', () => {
      const box = document.getElementById('outputBox');
      if (box) box.classList.toggle('hidden');
    });
  }
});

function getCurrentUsername() {
  const input = document.getElementById('joinUsername');
  return input && input.value.trim() ? input.value.trim() : 'Spieler';
}

function clearChatBox() {
  const list = document.getElementById('lobbyChatMessages');
  if (list) list.innerHTML = '';
  lastChatFingerprint = null;
  lastChatAt = 0;
}

function hideLobbySetupPanels() {
  const picker = document.getElementById('categoryPicker');
  const chatBox = document.getElementById('lobbyChatBox');
  if (picker) picker.classList.add('hidden');
  if (chatBox) chatBox.classList.add('hidden');
}

function showLobbySetupPanels() {
  if (typeof QuizRoom !== 'undefined' && typeof QuizRoom.isGameActive === 'function' && QuizRoom.isGameActive()) {
    hideLobbySetupPanels();
    return;
  }
  getOrCreateLobbyChatBox().classList.remove('hidden');
  const currentCat = typeof QuizRoom !== 'undefined' && typeof QuizRoom.getSelectedCategory === 'function'
    ? QuizRoom.getSelectedCategory()
    : null;
  renderCategoryPicker(currentCat);
}

function getOrCreateCategoryPicker() {
  let picker = document.getElementById('categoryPicker');
  if (picker) return picker;

  const btnStartGame = document.getElementById('btnStartGame');
  picker = document.createElement('div');
  picker.id = 'categoryPicker';
  picker.className = 'mt-3 p-3.5 rounded-2xl bg-slate-900/95 border border-cyan-400/30 space-y-2.5';

  if (btnStartGame && btnStartGame.parentElement) {
    btnStartGame.parentElement.insertBefore(picker, btnStartGame);
  } else {
    document.body.appendChild(picker);
  }
  return picker;
}

function getOrCreateLobbyChatBox() {
  let chatBox = document.getElementById('lobbyChatBox');
  if (chatBox) return chatBox;

  const btnStartGame = document.getElementById('btnStartGame');
  chatBox = document.createElement('div');
  chatBox.id = 'lobbyChatBox';
  chatBox.className = 'mt-3 p-3.5 rounded-2xl bg-slate-900/95 border border-white/15 space-y-2';

  chatBox.innerHTML = `
    <div class="flex items-center justify-between">
      <span class="text-xs font-bold uppercase tracking-wider text-cyan-300">Lobby-Chat (nur ab deinem Beitritt)</span>
      <span class="text-[11px] text-slate-400">Begrüßen & Kategorie abstimmen</span>
    </div>
    <div id="lobbyChatMessages" class="max-h-36 overflow-y-auto space-y-1.5 p-2 rounded-xl bg-slate-950/80 border border-white/10 text-xs"></div>
    <form id="lobbyChatForm" class="flex gap-2">
      <input id="lobbyChatInput" type="text" placeholder="Hallo zusammen, seid ihr bereit? Welche Kategorie?"
        class="flex-1 px-3 py-2 rounded-xl bg-slate-950 border border-white/15 text-xs text-white placeholder-slate-500 focus:outline-none focus:border-cyan-400" />
      <button type="submit"
        class="px-3.5 py-2 rounded-xl bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-bold text-xs transition-all">
        Senden
      </button>
    </form>
  `;

  if (btnStartGame && btnStartGame.parentElement) {
    btnStartGame.parentElement.insertBefore(chatBox, btnStartGame);
  } else {
    document.body.appendChild(chatBox);
  }

  const form = chatBox.querySelector('#lobbyChatForm');
  const input = chatBox.querySelector('#lobbyChatInput');
  if (form && input) {
    form.addEventListener('submit', (e) => {
      e.preventDefault();
      const text = input.value.trim();
      if (!text || !stompClient || !currentLobbyCode) return;
      sendHeartbeat();
      stompClient.send(`/app/lobby/${currentLobbyCode}`, {}, JSON.stringify({
        type: 'CHAT',
        sender: getCurrentUsername(),
        payload: text
      }));
      input.value = '';
    });
  }

  return chatBox;
}

function appendChatMessage(sender, text, isSystem = false) {
  if (typeof QuizRoom !== 'undefined' && typeof QuizRoom.isGameActive === 'function' && QuizRoom.isGameActive()) {
    return;
  }
  if (!currentLobbyCode || Date.now() < sessionEnteredAt) {
    return;
  }

  const now = Date.now();
  const fingerprint = `${isSystem ? 'SYS' : (sender || '')}|${text}`;
  if (fingerprint === lastChatFingerprint && now - lastChatAt < 1000) {
    return;
  }
  lastChatFingerprint = fingerprint;
  lastChatAt = now;

  const chatBox = getOrCreateLobbyChatBox();
  chatBox.classList.remove('hidden');
  const list = document.getElementById('lobbyChatMessages');
  if (!list) return;

  const line = document.createElement('div');
  if (isSystem) {
    line.className = 'text-cyan-300/90 italic';
    line.innerText = text;
  } else {
    const isMe = sender && sender.toLowerCase() === getCurrentUsername().toLowerCase();
    line.className = 'leading-relaxed';
    const nameSpan = document.createElement('span');
    nameSpan.className = isMe ? 'font-bold text-amber-300 mr-1.5' : 'font-bold text-cyan-300 mr-1.5';
    nameSpan.innerText = `${dn(sender) || 'Spieler'}:`;
    if (window.PlayerStyle) PlayerStyle.apply(nameSpan, sender);

    const msgSpan = document.createElement('span');
    msgSpan.className = 'text-slate-200';
    msgSpan.innerText = text;

    line.appendChild(nameSpan);
    line.appendChild(msgSpan);
  }

  list.appendChild(line);
  list.scrollTop = list.scrollHeight;
}

function renderCategoryPicker(activeSelection = null) {
  if (typeof QuizRoom !== 'undefined' && typeof QuizRoom.isGameActive === 'function' && QuizRoom.isGameActive()) {
    hideLobbySetupPanels();
    return;
  }

  const picker = getOrCreateCategoryPicker();
  const categories = typeof QuizRoom !== 'undefined' && typeof QuizRoom.getCategories === 'function'
    ? QuizRoom.getCategories()
    : [];
  const amIHost = typeof QuizRoom !== 'undefined' && typeof QuizRoom.isLocalUserHost === 'function'
    ? QuizRoom.isLocalUserHost()
    : true;
  const enoughPlayers = typeof QuizRoom !== 'undefined' && typeof QuizRoom.hasEnoughPlayers === 'function'
    ? QuizRoom.hasEnoughPlayers()
    : false;

  picker.innerHTML = '';

  const roleBanner = document.createElement('div');
  roleBanner.className = amIHost
    ? 'p-2.5 rounded-xl bg-amber-500/15 border border-amber-400/40 text-amber-200 text-xs font-semibold'
    : 'p-2.5 rounded-xl bg-slate-800/90 border border-white/10 text-slate-300 text-xs';
  roleBanner.innerText = amIHost
    ? '★ Du bist der Host! Nur du darfst eine Kategorie wählen und das Spiel starten.'
    : 'Hinweis: Nur der Host darf die Kategorie wählen und das Spiel starten. Nutze den Chat unten zum Abstimmen!';
  picker.appendChild(roleBanner);

  if (!enoughPlayers) {
    const waitBanner = document.createElement('div');
    waitBanner.className = 'p-2.5 rounded-xl bg-cyan-950/80 border border-cyan-400/40 text-cyan-200 text-xs font-semibold';
    waitBanner.innerText = 'Du bist noch alleine im Raum – warte auf mindestens einen weiteren Spieler (min. 2 Spieler), bevor das Spiel starten kann.';
    picker.appendChild(waitBanner);
  }

  const title = document.createElement('div');
  title.className = 'text-xs font-bold uppercase tracking-wider text-cyan-300 pt-1';
  title.innerText = amIHost
    ? '1. Kategorie wählen – danach „Spiel starten“ klicken'
    : activeSelection
      ? `Aktuelle Auswahl des Hosts: ${activeSelection === 'PROFI' ? 'Profi – 20 Fragen Mix' : activeSelection === 'MINI' ? 'Mini – 5 Fragen Mix' : activeSelection}`
      : '1. Kategorie (wartet auf Auswahl durch den Host)';
  picker.appendChild(title);

  if (amIHost) {
    const roundsRow = document.createElement('div');
    roundsRow.className = 'flex items-center gap-2 text-xs text-slate-300';
    const roundsLabel = document.createElement('label');
    roundsLabel.htmlFor = 'roundsSelect';
    roundsLabel.textContent = 'Anzahl Runden:';
    const roundsSelect = document.createElement('select');
    roundsSelect.id = 'roundsSelect';
    roundsSelect.className = 'bg-slate-900 border border-white/10 rounded-lg px-2 py-1 text-white';
    [[0, 'Standard'], [5, '5'], [10, '10'], [15, '15'], [20, '20']].forEach(([value, text]) => {
      const option = document.createElement('option');
      option.value = String(value);
      option.textContent = text;
      option.selected = value === chosenRounds;
      roundsSelect.appendChild(option);
    });
    roundsSelect.addEventListener('change', () => {
      chosenRounds = parseInt(roundsSelect.value, 10) || 0;
    });
    roundsRow.append(roundsLabel, roundsSelect);
    picker.appendChild(roundsRow);
  }

  const profiBtn = document.createElement('button');
  profiBtn.type = 'button';
  profiBtn.disabled = !amIHost;
  const isProfiSelected = activeSelection === 'PROFI';
  profiBtn.className = `w-full px-3.5 py-2.5 rounded-xl bg-gradient-to-r from-amber-500 to-orange-600 text-slate-950 font-extrabold text-xs md:text-sm transition-all shadow ${
    isProfiSelected ? 'ring-2 ring-white' : ''
  } ${amIHost ? 'hover:from-amber-400 hover:to-orange-500' : 'opacity-65 cursor-not-allowed'}`;
  profiBtn.innerText = isProfiSelected
    ? '✓ Profi – 20 Fragen Mix (ausgewählt)'
    : 'Profi – 20 Fragen Mix (alle Kategorien)';
  if (amIHost) {
    profiBtn.addEventListener('click', () => {
      if (typeof QuizRoom !== 'undefined') {
        QuizRoom.setSelectedCategory('PROFI', true);
      }
    });
  }
  picker.appendChild(profiBtn);

  const miniBtn = document.createElement('button');
  miniBtn.type = 'button';
  miniBtn.disabled = !amIHost;
  const isMiniSelected = activeSelection === 'MINI';
  miniBtn.className = `w-full px-3.5 py-2.5 rounded-xl bg-gradient-to-r from-emerald-500 to-teal-600 text-slate-950 font-extrabold text-xs md:text-sm transition-all shadow ${
    isMiniSelected ? 'ring-2 ring-white' : ''
  } ${amIHost ? 'hover:brightness-110' : 'opacity-65 cursor-not-allowed'}`;
  miniBtn.innerText = isMiniSelected
    ? '✓ Mini – 5 Fragen Mix (ausgewählt)'
    : 'Mini – 5 Fragen Mix (schnelle Runde)';
  if (amIHost) {
    miniBtn.addEventListener('click', () => {
      if (typeof QuizRoom !== 'undefined') {
        QuizRoom.setSelectedCategory('MINI', true);
      }
    });
  }
  picker.appendChild(miniBtn);

  if (categories.length > 0) {
    const grid = document.createElement('div');
    grid.className = 'grid grid-cols-1 sm:grid-cols-2 gap-2 pt-1';

    categories.forEach((cat) => {
      const isSelected = activeSelection === cat;
      const catBtn = document.createElement('button');
      catBtn.type = 'button';
      catBtn.disabled = !amIHost;
      catBtn.className = `px-3 py-2 rounded-xl border text-xs font-semibold text-left transition-all ${
        isSelected
          ? 'bg-blue-700 border-cyan-300 text-white'
          : 'bg-slate-800 border-white/10 text-white'
      } ${amIHost ? 'hover:bg-blue-700' : 'opacity-65 cursor-not-allowed'}`;
      catBtn.innerText = isSelected ? `✓ ${cat}` : cat;
      if (amIHost) {
        catBtn.addEventListener('click', () => {
          if (typeof QuizRoom !== 'undefined') {
            QuizRoom.setSelectedCategory(cat, true);
          }
        });
      }
      grid.appendChild(catBtn);
    });

    picker.appendChild(grid);
  }

  picker.classList.remove('hidden');
}

async function checkBackendStatus() {
  try {
    const res = await fetch(`${API_BASE}/status`, { credentials: 'same-origin' });
    if (res.ok) {
      const ping = document.getElementById('statusPing');
      const text = document.getElementById('statusText');
      if (ping) ping.className = 'w-2.5 h-2.5 rounded-full bg-emerald-500 shadow-[0_0_8px_#80B82D]';
      if (text) text.innerText = 'Backend Verbunden';
    }
  } catch (e) {
    const ping = document.getElementById('statusPing');
    const text = document.getElementById('statusText');
    if (ping) ping.className = 'w-2.5 h-2.5 rounded-full bg-rose-500';
    if (text) text.innerText = 'Backend Offline';
  }
}

function showOutput(msg, isError = false) {
  const box = document.getElementById('outputBox');
  if (!box) return;
  box.className = `mt-2 p-3 rounded-xl border text-xs font-mono break-all ${isError ? 'bg-rose-950/80 border-rose-500/50 text-rose-200' : 'bg-slate-950/90 border-white/10 text-emerald-200'}`;
  box.innerText = typeof msg === 'object' ? JSON.stringify(msg, null, 2) : msg;
}

function onStompEvent(event) {
  if (!event || typeof event !== 'object') return;
  if (event.type === 'GAME_STARTED' || event.type === 'NEXT_ROUND') {
    hideLobbySetupPanels();
  }
  if (event.type === 'GAME_FINISHED' || event.type === 'GAME_OVER' || event.type === 'GAME_ENDED') {
    lastBroadcastCategory = null;
    showLobbySetupPanels();
    loadOpenLobbies();
    if (window.Stats) setTimeout(() => Stats.refresh(), 700); // Statistik nach Spielende aktualisieren
  }
  if (event.type === 'CHAT' && event.payload) {
    appendChatMessage(event.sender, event.payload, false);
  }
  if (event.type === 'PLAYER_JOINED' && event.payload) {
    const hostSuffix = event.host ? ` (Host: ${event.host})` : '';
    appendChatMessage(null, `${event.payload}${hostSuffix}`, true);
  }
  if (event.type === 'PLAYER_LEFT' && event.sender) {
    const msg = event.payload || `${event.sender} hat den Raum verlassen`;
    const hostSuffix = event.host ? ` · Neuer Host: ${event.host}` : '';
    appendChatMessage(null, `${msg}${hostSuffix}`, true);
  }
  if (typeof QuizRoom !== 'undefined') {
    QuizRoom.handleEvent(
      event,
      (questionId, answerOptionId) => {
        sendAnswer(getCurrentUsername(), questionId, answerOptionId);
      },
      showOutput
    );
  } else {
    showOutput(event, false);
  }
}

async function handleJoin(e) {
  if (e && typeof e.preventDefault === 'function') {
    e.preventDefault();
  }
  const username = getCurrentUsername();
  const codeInput = document.getElementById('joinLobbyCode');
  const lobbyCode = codeInput ? codeInput.value.trim().toUpperCase() : '';
  lastBroadcastCategory = null;

  try {
    const res = await fetch(`${LOBBY_API}/join`, {
      method: 'POST',
      headers: getCsrfHeaders(true),
      credentials: 'same-origin',
      body: JSON.stringify({ username, lobbyCode })
    });

    const rawText = await res.text();
    let data;
    try {
      data = JSON.parse(rawText);
    } catch {
      data = rawText;
    }

    if (!res.ok) {
      const errMsg = typeof data === 'object' && data && data.message
        ? data.message
        : (typeof data === 'string' && data.trim() ? data : `HTTP ${res.status} beim Beitreten zur Lobby`);
      showOutput(errMsg, true);
      const box = document.getElementById('outputBox');
      if (box) box.classList.remove('hidden');
      loadOpenLobbies();
      return;
    }

    if (window.PlayerStyle) await PlayerStyle.load(); // aktuelle Namensfarben der Mitspieler
    sessionEnteredAt = Date.now();
    currentSessionUsername = username;
    clearChatBox();

    if (typeof QuizRoom !== 'undefined') {
      QuizRoom.enterRoom(lobbyCode, username);
    }
    getOrCreateLobbyChatBox().classList.remove('hidden');
    renderCategoryPicker(null);
    connectStomp(lobbyCode, username, onStompEvent);
    loadOpenLobbies();
  } catch (err) {
    showOutput(`Fehler bei der Verbindung zum Server: ${err.message}`, true);
  }
}

function cleanupStomp() {
  if (lobbySub) {
    try { lobbySub.unsubscribe(); } catch (_) {}
    lobbySub = null;
  }
  if (gameSub) {
    try { gameSub.unsubscribe(); } catch (_) {}
    gameSub = null;
  }
  if (stompClient && stompClient.connected) {
    try { stompClient.disconnect(() => {}); } catch (_) {}
  }
  stompClient = null;
}

async function handleLeaveRoom() {
  const codeToLeave = currentLobbyCode;
  const userToLeave = currentSessionUsername || getCurrentUsername();

  hideLobbySetupPanels();
  clearChatBox();
  lastBroadcastCategory = null;
  sessionEnteredAt = 0;

  if (codeToLeave && stompClient && stompClient.connected) {
    try {
      stompClient.send(`/app/lobby/${codeToLeave}`, {}, JSON.stringify({
        type: 'PLAYER_LEFT',
        sender: userToLeave,
        payload: `${userToLeave} hat die Lobby ${codeToLeave} verlassen`
      }));
    } catch (_) {}
  }

  cleanupStomp();
  currentLobbyCode = null;
  currentSessionUsername = null;

  if (typeof QuizRoom !== 'undefined') {
    QuizRoom.leaveRoom();
  }

  if (codeToLeave) {
    try {
      await fetch(`${LOBBY_API}/leave`, {
        method: 'POST',
        headers: getCsrfHeaders(true),
        credentials: 'same-origin',
        body: JSON.stringify({ username: userToLeave, lobbyCode: codeToLeave })
      });
    } catch (_) {}
  }

  loadOpenLobbies();
}

async function handleCreateLobby() {
  try {
    const res = await fetch(`${LOBBY_API}/create`, {
      method: 'POST',
      headers: getCsrfHeaders(false),
      credentials: 'same-origin'
    });

    const rawText = await res.text();
    if (!res.ok) {
      showOutput(`Fehler ${res.status}: ${rawText || res.statusText}`, true);
      const box = document.getElementById('outputBox');
      if (box) box.classList.remove('hidden');
      return;
    }

    const lobby = JSON.parse(rawText);

    const display = document.getElementById('lobbyCodeDisplay');
    if (display) {
      display.classList.remove('hidden');
      display.innerText = `Lobby erfolgreich erstellt! Code: ${lobby.lobbyCode}`;
    }

    const joinCodeInput = document.getElementById('joinLobbyCode');
    if (joinCodeInput) {
      joinCodeInput.value = lobby.lobbyCode;
    }

    loadOpenLobbies();
  } catch (err) {
    console.error('Fehler beim Erstellen der Lobby', err);
    showOutput(`Fehler beim Erstellen der Lobby: ${err.message}`, true);
  }
}

function connectStomp(lobbyCode, username, onEvent) {
  if (typeof SockJS === 'undefined' || typeof Stomp === 'undefined') {
    showOutput('SockJS oder Stomp.js ist im HTML nicht eingebunden.', true);
    return;
  }

  cleanupStomp();
  currentLobbyCode = lobbyCode;
  const socket = new SockJS('/ws');
  stompClient = Stomp.over(socket);
  stompClient.debug = null;

  stompClient.connect({}, () => {
    lobbySub = stompClient.subscribe(`/topic/lobby/${lobbyCode}`, (msg) => {
      onEvent(JSON.parse(msg.body));
    });

    gameSub = stompClient.subscribe(`/topic/game/${lobbyCode}`, (msg) => {
      const event = JSON.parse(msg.body);
      if (event.type === 'GAME_STARTED' || event.type === 'NEXT_ROUND') {
        questionStartTime = performance.now();
      }
      onEvent(event);
    });

    stompClient.send(`/app/lobby/${lobbyCode}`, {}, JSON.stringify({
      type: 'PLAYER_JOINED',
      sender: username,
      payload: `${username} ist der Lobby ${lobbyCode} beigetreten`
    }));
  }, () => {
    showOutput('WebSocket-Verbindung fehlgeschlagen.', true);
  });
}

function sendStartGame(sender, category = 'PROFI') {
  if (!stompClient || !currentLobbyCode) {
    showOutput('Erst einer Lobby beitreten, bevor das Spiel startet.', true);
    return;
  }
  sendHeartbeat();
  stompClient.send(`/app/game/${currentLobbyCode}/move`, {}, JSON.stringify({
    type: 'START_GAME',
    sender,
    payload: category,
    rounds: chosenRounds
  }));
}

function sendAnswer(sender, questionId, answerOptionId) {
  if (!stompClient || !currentLobbyCode || !stompClient.connected) return;
  sendHeartbeat();
  const responseTimeMs = questionStartTime
    ? Math.round(performance.now() - questionStartTime)
    : 0;

  stompClient.send(`/app/game/${currentLobbyCode}/move`, {}, JSON.stringify({
    type: 'SUBMIT_ANSWER',
    sender,
    questionId,
    answerOptionId,
    responseTimeMs
  }));
}

/** Joker einsetzen ("FIFTY_FIFTY" oder "DOUBLE"); der Server prüft und bestätigt per JOKER_USED. */
function sendJoker(sender, jokerType) {
  if (!stompClient || !currentLobbyCode || !stompClient.connected) return;
  sendHeartbeat();
  stompClient.send(`/app/game/${currentLobbyCode}/move`, {}, JSON.stringify({
    type: 'USE_JOKER',
    sender,
    payload: jokerType
  }));
}

function sendNextRound(sender) {
  if (!stompClient || !currentLobbyCode || !stompClient.connected) return;
  sendHeartbeat();
  stompClient.send(`/app/game/${currentLobbyCode}/move`, {}, JSON.stringify({
    type: 'NEXT_ROUND',
    sender
  }));
}


// Seite aktualisiert oder geschlossen: Spieler sofort aus der Lobby nehmen,
// damit er nicht als "Geist" in der Lobby stehen bleibt.
window.addEventListener('pagehide', () => {
  const codeToLeave = currentLobbyCode;
  const userToLeave = currentSessionUsername;
  if (!codeToLeave || !userToLeave) return;

  if (stompClient && stompClient.connected) {
    try {
      stompClient.send(`/app/lobby/${codeToLeave}`, {}, JSON.stringify({
        type: 'PLAYER_LEFT',
        sender: userToLeave,
        payload: `${userToLeave} hat die Lobby ${codeToLeave} verlassen`
      }));
    } catch (_) {}
  }

  try {
    fetch(`${LOBBY_API}/leave`, {
      method: 'POST',
      headers: getCsrfHeaders(true),
      credentials: 'same-origin',
      keepalive: true,
      body: JSON.stringify({ username: userToLeave, lobbyCode: codeToLeave })
    }).catch(() => {});
  } catch (_) {}
});


// Warnung beim Schließen/Neuladen der Seite während eines laufenden Spiels (Nutzer-Abbruch, siehe Leitfaden 7.5).
window.addEventListener('beforeunload', (event) => {
  if (typeof QuizRoom !== 'undefined' && QuizRoom.isGameActive()) {
    event.preventDefault();
    event.returnValue = '';
  }
});
