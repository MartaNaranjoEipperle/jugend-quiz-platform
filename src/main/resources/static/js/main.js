const API_BASE = '/api/game';

// CSRF-Token aus den Meta-Tags auslesen (unterstützt _csrf und csrfToken)
const tokenMeta =
  document.querySelector('meta[name="_csrf"]') ||
  document.querySelector('meta[name="csrfToken"]');
const headerMeta =
  document.querySelector('meta[name="_csrf_header"]') ||
  document.querySelector('meta[name="csrfHeader"]');

const csrfToken = tokenMeta ? tokenMeta.getAttribute('content') : '';
const csrfHeader = headerMeta ? headerMeta.getAttribute('content') : 'X-CSRF-TOKEN';

let stompClient = null;
let currentLobbyCode = null;
let questionStartTime = null;

document.addEventListener('DOMContentLoaded', () => {
  checkBackendStatus();
  if (typeof QuizRoom !== 'undefined') {
    QuizRoom.preloadQuestions(API_BASE);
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
      const chosen = typeof QuizRoom !== 'undefined' ? QuizRoom.getSelectedCategory() : null;
      if (!chosen) {
        showOutput('Bitte zuerst eine Kategorie oder „Profi“ auswählen.', true);
        return;
      }
      const picker = document.getElementById('categoryPicker');
      if (picker) picker.classList.add('hidden');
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

function getOrCreateCategoryPicker() {
  let picker = document.getElementById('categoryPicker');
  if (picker) return picker;

  const btnStartGame = document.getElementById('btnStartGame');
  picker = document.createElement('div');
  picker.id = 'categoryPicker';
  picker.className = 'mt-3 p-3 rounded-2xl bg-slate-900/95 border border-cyan-400/30 space-y-2.5';

  if (btnStartGame && btnStartGame.parentElement) {
    btnStartGame.parentElement.insertBefore(picker, btnStartGame);
  } else {
    document.body.appendChild(picker);
  }
  return picker;
}

function renderCategoryPicker(activeSelection = null) {
  const picker = getOrCreateCategoryPicker();
  const categories = typeof QuizRoom !== 'undefined' && typeof QuizRoom.getCategories === 'function'
    ? QuizRoom.getCategories()
    : [];

  picker.innerHTML = '';

  const title = document.createElement('div');
  title.className = 'text-xs font-bold uppercase tracking-wider text-cyan-300';
  title.innerText = '1. Kategorie wählen – danach „Spiel starten“ klicken';
  picker.appendChild(title);

  // Profi-Button: 20 Fragen gemischt aus allen Kategorien
  const profiBtn = document.createElement('button');
  profiBtn.type = 'button';
  const isProfiSelected = activeSelection === 'PROFI';
  profiBtn.className = `w-full px-3.5 py-2.5 rounded-xl bg-gradient-to-r from-amber-500 to-orange-600 hover:from-amber-400 hover:to-orange-500 text-slate-950 font-extrabold text-xs md:text-sm transition-all shadow ${isProfiSelected ? 'ring-2 ring-white' : ''}`;
  profiBtn.innerText = isProfiSelected
    ? '✓ Profi – 20 Fragen Mix (ausgewählt)'
    : 'Profi – 20 Fragen Mix (alle Kategorien)';
  profiBtn.addEventListener('click', () => {
    if (typeof QuizRoom !== 'undefined') {
      QuizRoom.setSelectedCategory('PROFI');
    }
    renderCategoryPicker('PROFI');
  });
  picker.appendChild(profiBtn);

  if (categories.length > 0) {
    const grid = document.createElement('div');
    grid.className = 'grid grid-cols-1 sm:grid-cols-2 gap-2 pt-1';

    categories.forEach((cat) => {
      const isSelected = activeSelection === cat;
      const catBtn = document.createElement('button');
      catBtn.type = 'button';
      catBtn.className = `px-3 py-2 rounded-xl border text-xs font-semibold text-left transition-all ${
        isSelected
          ? 'bg-blue-700 border-cyan-300 text-white'
          : 'bg-slate-800 hover:bg-blue-700 border-white/10 text-white'
      }`;
      catBtn.innerText = isSelected ? `✓ ${cat}` : cat;
      catBtn.addEventListener('click', () => {
        if (typeof QuizRoom !== 'undefined') {
          QuizRoom.setSelectedCategory(cat);
        }
        renderCategoryPicker(cat);
      });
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
  if (event && event.type === 'GAME_STARTED') {
    const picker = document.getElementById('categoryPicker');
    if (picker) picker.classList.add('hidden');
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

// 1. Lobby beitreten und STOMP-Verbindung aufbauen
async function handleJoin(e) {
  e.preventDefault();
  const username = getCurrentUsername();
  const lobbyCode = document.getElementById('joinLobbyCode').value.trim().toUpperCase();

  try {
    const res = await fetch(`${API_BASE}/join`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        [csrfHeader]: csrfToken
      },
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
      showOutput(data, true);
      const box = document.getElementById('outputBox');
      if (box) box.classList.remove('hidden');
      return;
    }

    if (typeof QuizRoom !== 'undefined') {
      QuizRoom.enterRoom(lobbyCode, username);
    }
    renderCategoryPicker(null);
    connectStomp(lobbyCode, username, onStompEvent);
  } catch (err) {
    showOutput(`Fehler bei der Verbindung zum Server: ${err.message}`, true);
  }
}

function handleLeaveRoom() {
  const picker = document.getElementById('categoryPicker');
  if (picker) picker.classList.add('hidden');

  if (stompClient && stompClient.connected) {
    stompClient.disconnect(() => {});
  }
  stompClient = null;
  currentLobbyCode = null;
  if (typeof QuizRoom !== 'undefined') {
    QuizRoom.leaveRoom();
  }
}

// 2. Neue Lobby generieren
async function handleCreateLobby() {
  try {
    const res = await fetch(`${API_BASE}/lobby/create`, {
      method: 'POST',
      headers: {
        [csrfHeader]: csrfToken
      }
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

// 3. STOMP-WebSocket verbinden und Topics abonnieren
function connectStomp(lobbyCode, username, onEvent) {
  if (typeof SockJS === 'undefined' || typeof Stomp === 'undefined') {
    showOutput('SockJS oder Stomp.js ist im HTML nicht eingebunden.', true);
    return;
  }

  currentLobbyCode = lobbyCode;
  const socket = new SockJS('/ws');
  stompClient = Stomp.over(socket);
  stompClient.debug = null;

  stompClient.connect({}, () => {
    stompClient.subscribe(`/topic/lobby/${lobbyCode}`, (msg) => {
      onEvent(JSON.parse(msg.body));
    });

    stompClient.subscribe(`/topic/game/${lobbyCode}`, (msg) => {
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
  if (!stompClient || !currentLobbyCode) return;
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
  if (!stompClient || !currentLobbyCode) return;
  stompClient.send(`/app/game/${currentLobbyCode}/move`, {}, JSON.stringify({
    type: 'NEXT_ROUND',
    sender
  }));
}