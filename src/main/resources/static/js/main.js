const API_BASE = '/api/game';

const tokenMeta =
  document.querySelector('meta[name="_csrf"]') ||
  document.querySelector('meta[name="csrfToken"]');
const headerMeta =
  document.querySelector('meta[name="_csrf_header"]') ||
  document.querySelector('meta[name="csrfHeader"]');

const csrfToken = tokenMeta ? tokenMeta.getAttribute('content') : '';
const csrfHeader = headerMeta ? headerMeta.getAttribute('content') : 'X-CSRF-TOKEN';

let stompClient = null;
let lobbySub = null;
let gameSub = null;
let currentLobbyCode = null;
let questionStartTime = null;
let lastBroadcastCategory = null;
let lastChatFingerprint = null;
let lastChatAt = 0;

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

document.addEventListener('DOMContentLoaded', () => {
  checkBackendStatus();
  if (typeof QuizRoom !== 'undefined') {
    QuizRoom.preloadQuestions(API_BASE);
    QuizRoom.setOnStateChanged((state) => {
      if (state.gameActive) {
        hideLobbySetupPanels();
        return;
      }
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
        showOutput('Bitte zuerst eine Kategorie oder „Profi“ auswählen.', true);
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

function hideLobbySetupPanels() {
  const picker = document.getElementById('categoryPicker');
  const chatBox = document.getElementById('lobbyChatBox');
  if (picker) picker.classList.add('hidden');
  if (chatBox) chatBox.classList.add('hidden');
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
      <span class="text-xs font-bold uppercase tracking-wider text-cyan-300">Lobby-Chat vor dem Start</span>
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
    nameSpan.innerText = `${sender || 'Spieler'}:`;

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
      ? `Aktuelle Auswahl des Hosts: ${activeSelection === 'PROFI' ? 'Profi – 20 Fragen Mix' : activeSelection}`
      : '1. Kategorie (wartet auf Auswahl durch den Host)';
  picker.appendChild(title);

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
    const res = await fetch(`${API_BASE}/status`);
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
  if (event.type === 'CHAT' && event.payload) {
    appendChatMessage(event.sender, event.payload, false);
  }
  if (event.type === 'PLAYER_JOINED' && event.payload) {
    const hostSuffix = event.host ? ` (Host: ${event.host})` : '';
    appendChatMessage(null, `${event.payload}${hostSuffix}`, true);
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
  e.preventDefault();
  const username = getCurrentUsername();
  const lobbyCode = document.getElementById('joinLobbyCode').value.trim().toUpperCase();
  lastBroadcastCategory = null;
  lastChatFingerprint = null;

  try {
    const res = await fetch(`${API_BASE}/join`, {
      method: 'POST',
      headers: getCsrfHeaders(true),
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
      showOutput(data || `HTTP ${res.status} beim Beitreten zur Lobby`, true);
      const box = document.getElementById('outputBox');
      if (box) box.classList.remove('hidden');
      return;
    }

    if (typeof QuizRoom !== 'undefined') {
      QuizRoom.enterRoom(lobbyCode, username);
    }
    const chatMessages = document.getElementById('lobbyChatMessages');
    if (chatMessages) chatMessages.innerHTML = '';
    getOrCreateLobbyChatBox().classList.remove('hidden');
    renderCategoryPicker(null);
    connectStomp(lobbyCode, username, onStompEvent);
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

function handleLeaveRoom() {
  hideLobbySetupPanels();
  lastBroadcastCategory = null;
  lastChatFingerprint = null;

  cleanupStomp();
  currentLobbyCode = null;
  if (typeof QuizRoom !== 'undefined') {
    QuizRoom.leaveRoom();
  }
}

async function handleCreateLobby() {
  try {
    const res = await fetch(`${API_BASE}/lobby/create`, {
      method: 'POST',
      headers: getCsrfHeaders(false)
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
  stompClient.send(`/app/game/${currentLobbyCode}/move`, {}, JSON.stringify({
    type: 'START_GAME',
    sender,
    payload: category
  }));
}

function sendAnswer(sender, questionId, answerOptionId) {
  if (!stompClient || !currentLobbyCode || !stompClient.connected) return;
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

function sendNextRound(sender) {
  if (!stompClient || !currentLobbyCode || !stompClient.connected) return;
  stompClient.send(`/app/game/${currentLobbyCode}/move`, {}, JSON.stringify({
    type: 'NEXT_ROUND',
    sender
  }));
}