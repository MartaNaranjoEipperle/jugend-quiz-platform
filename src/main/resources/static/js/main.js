const API_BASE = '/api/game';

// CSRF-Token aus den Meta-Tags auslesen (für sichere Fetch-Requests)
const tokenMeta = document.querySelector('meta[name="csrfToken"]');
const headerMeta = document.querySelector('meta[name="csrfHeader"]');

const csrfToken = tokenMeta ? tokenMeta.getAttribute('content') : '';
const csrfHeader = headerMeta ? headerMeta.getAttribute('content') : 'X-CSRF-TOKEN';

document.addEventListener('DOMContentLoaded', () => {
  checkBackendStatus();

  // Event-Listener für Lobby beitreten
  const formJoin = document.getElementById('formJoin');
  if (formJoin) {
    formJoin.addEventListener('submit', handleJoin);
  }

  // Event-Listener für Lobby erstellen (neuer Button)
  const btnCreateLobby = document.getElementById('btnCreateLobby');
  if (btnCreateLobby) {
    btnCreateLobby.addEventListener('click', handleCreateLobby);
  }
});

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
  box.classList.remove('hidden');
  box.className = `mt-4 p-3 rounded-xl border text-xs font-mono break-all ${isError ? 'bg-rose-950/80 border-rose-500/50 text-rose-200' : 'bg-emerald-950/80 border-emerald-500/50 text-emerald-200'}`;
  box.innerText = typeof msg === 'object' ? JSON.stringify(msg, null, 2) : msg;
}

// 1. Lobby beitreten
async function handleJoin(e) {
  e.preventDefault();
  const username = document.getElementById('joinUsername').value;
  const lobbyCode = document.getElementById('joinLobbyCode').value;

  try {
    const res = await fetch(`${API_BASE}/join`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        [csrfHeader]: csrfToken // CSRF-Token im Header mitschicken
      },
      body: JSON.stringify({ username, lobbyCode })
    });
    const data = await res.json();
    showOutput(data, !res.ok);
  } catch (err) {
    showOutput('Fehler bei der Verbindung zum Server', true);
  }
}

// 2. Neue Lobby generieren
async function handleCreateLobby() {
  try {
    const res = await fetch('/api/lobbies/create', {
      method: 'POST',
      headers: {
        [csrfHeader]: csrfToken // CSRF-Token für POST-Request
      }
    });
    
    if (!res.ok) {
      throw new Error('Fehler beim Erstellen der Lobby');
    }

    const lobby = await res.json();
    
    // Generierten Code auf der Oberfläche anzeigen
    const display = document.getElementById('lobbyCodeDisplay');
    if (display) {
      display.classList.remove('hidden');
      display.innerText = `Lobby erfolgreich erstellt! Code: ${lobby.lobbyCode}`;
    }
    
    // Den Code direkt in das Beitritts-Eingabefeld eintragen
    const joinCodeInput = document.getElementById('joinLobbyCode');
    if (joinCodeInput) {
      joinCodeInput.value = lobby.lobbyCode;
    }
  } catch (err) {
    console.error('Fehler beim Erstellen der Lobby', err);
    alert('Konnte keine Lobby erstellen.');
  }
}