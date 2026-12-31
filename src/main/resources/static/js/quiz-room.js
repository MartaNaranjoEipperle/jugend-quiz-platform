/**
 * quiz-room.js – Client-Logik im Spielraum (Modul "QuizRoom").
 * Rendert Fragen, Antwortoptionen, Timer, Punkte und das Abschluss-Ranking und verwaltet
 * Host/Spieler-Zustand. Die Kommunikation mit dem Server (STOMP) übernimmt main.js.
 */
const QuizRoom = (() => {
  /** Anzeigename mit großem Anfangsbuchstaben (nur Darstellung). */
  const dn = (name) => (window.PlayerStyle ? PlayerStyle.display(name) : name);
  const MIN_PLAYERS = 2;

  let cachedQuestions = [];
  let currentQuestion = null;
  let currentQuestionId = null;
  let lastRenderedQuestionKey = null;
  let questionShownAt = null;
  let timerInterval = null;
  let activePlayers = new Set();
  let currentUsername = null;
  let hostUsername = null;
  let roundCount = 0;
  let localPoints = 0;
  let answeredCount = 0;
  let correctCount = 0;
  let roundHistory = [];
  let participatedInRun = false;
  let selectedCategory = null;
  let gameActive = false;
  let onStateChangedCallback = null;

  async function preloadQuestions(apiBase) {
    try {
      const res = await fetch(`${apiBase}/questions`);
      if (res.ok) {
        const data = await res.json();
        if (Array.isArray(data)) {
          cachedQuestions = data;
        }
      }
    } catch (e) {
      console.warn('Fragen konnten vorab nicht geladen werden:', e);
    }
  }

  function getCategories() {
    const names = new Set();
    cachedQuestions.forEach((q) => {
      const name = q.kategorie?.name || q.category;
      if (typeof name === 'string' && name.trim().length > 0) {
        names.add(name.trim());
      }
    });
    if (names.size > 0) {
      return Array.from(names);
    }
    return [
      'Miete & Wohnung',
      'Haushalt & Finanzen',
      'Recht & Pflichten',
      'Ernährung & Kochen',
      'Gesundheit & Hilfe'
    ];
  }

  function setOnStateChanged(cb) {
    onStateChangedCallback = cb;
  }

  function notifyStateChanged() {
    if (typeof onStateChangedCallback === 'function') {
      onStateChangedCallback({
        selectedCategory,
        amIHost: isLocalUserHost(),
        hostUsername,
        playerCount: activePlayers.size,
        hasEnoughPlayers: hasEnoughPlayers(),
        gameActive
      });
    }
  }

  function isLocalUserHost() {
    if (!currentUsername) return false;
    if (!hostUsername) return true;
    return currentUsername.trim().toLowerCase() === hostUsername.trim().toLowerCase();
  }

  function hasEnoughPlayers() {
    return activePlayers.size >= MIN_PLAYERS;
  }

  function isGameActive() {
    return gameActive;
  }

  function getPlayerCount() {
    return activePlayers.size;
  }

  function setHost(newHost) {
    if (typeof newHost === 'string' && newHost.trim().length > 0) {
      hostUsername = newHost.trim();
      renderPlayers();
      syncControls();
      notifyStateChanged();
    }
  }

  function setSelectedCategory(category, broadcast = true) {
    if (gameActive) return;
    if (broadcast && !isLocalUserHost()) {
      return;
    }
    selectedCategory = category;
    syncControls();
    notifyStateChanged();
  }

  function getSelectedCategory() {
    return selectedCategory;
  }

  function syncControls() {
    const btnStartGame = document.getElementById('btnStartGame');
    const btnNextRound = document.getElementById('btnNextRound');
    const roundBadge = document.getElementById('roundBadge');
    const amIHost = isLocalUserHost();
    const enoughPlayers = hasEnoughPlayers();

    if (!gameActive && roundBadge) {
      if (!enoughPlayers) {
        roundBadge.innerText = amIHost
          ? 'Du bist noch alleine im Raum – warte auf mindestens 1 weiteren Spieler…'
          : `Warte auf weitere Spieler (aktuell ${activePlayers.size}/${MIN_PLAYERS})…`;
      } else if (amIHost) {
        roundBadge.innerText = `Alle bereit (${activePlayers.size} Spieler) – wähle eine Kategorie und starte!`;
      } else {
        const hostLabel = dn(hostUsername) || 'der Host';
        roundBadge.innerText = `Host ist ${hostLabel} – nur der Host darf Kategorie wählen & starten`;
      }
    }

    if (btnStartGame) {
      if (gameActive) {
        btnStartGame.classList.add('hidden');
        btnStartGame.disabled = true;
      } else if (!amIHost) {
        btnStartGame.classList.remove('hidden');
        btnStartGame.disabled = true;
        btnStartGame.classList.add('opacity-50', 'cursor-not-allowed');
        const hostLabel = dn(hostUsername) || 'Host';
        btnStartGame.innerText = `Nur Host (${hostLabel}) darf starten`;
      } else if (!enoughPlayers) {
        btnStartGame.classList.remove('hidden');
        btnStartGame.disabled = true;
        btnStartGame.classList.add('opacity-50', 'cursor-not-allowed');
        btnStartGame.innerText = 'Du bist noch alleine – warte auf anderen Spieler (1/2)';
      } else if (selectedCategory) {
        btnStartGame.classList.remove('hidden');
        btnStartGame.disabled = false;
        btnStartGame.classList.remove('opacity-50', 'cursor-not-allowed');
        const label = selectedCategory === 'PROFI'
          ? 'Spiel starten (Profi – 20 Fragen)'
          : selectedCategory === 'MINI'
            ? 'Spiel starten (Mini – 5 Fragen)'
            : `Spiel starten (${selectedCategory})`;
        btnStartGame.innerText = label;
      } else {
        btnStartGame.classList.remove('hidden');
        btnStartGame.disabled = true;
        btnStartGame.classList.add('opacity-50', 'cursor-not-allowed');
        btnStartGame.innerText = 'Erst Kategorie wählen (Du bist Host)';
      }
    }

    if (btnNextRound) {
      if (gameActive) {
        btnNextRound.classList.remove('hidden');
        btnNextRound.disabled = false;
      } else {
        btnNextRound.classList.add('hidden');
        btnNextRound.disabled = true;
      }
    }
  }

  function calculatePointsForAnswer(isCorrect, elapsedMs) {
    const secondsUsed = Math.max(0, Math.round(elapsedMs / 1000));
    if (isCorrect !== true) {
      return { points: 0, secondsUsed };
    }
    const points = Math.max(10, 100 - secondsUsed);
    return { points, secondsUsed };
  }

  function resetRunStats() {
    roundCount = 0;
    localPoints = 0;
    answeredCount = 0;
    correctCount = 0;
    roundHistory = [];
    participatedInRun = false;
    currentQuestion = null;
    currentQuestionId = null;
    lastRenderedQuestionKey = null;
    questionShownAt = null;

    const scoreBadge = document.getElementById('scoreBadge');
    if (scoreBadge) scoreBadge.innerText = 'Punkte: 0';
  }

  function enterRoom(lobbyCode, username) {
    const lobbyView = document.getElementById('lobbyView');
    const roomView = document.getElementById('roomView');
    const roomCodeBadge = document.getElementById('roomCodeBadge');
    const timerBadge = document.getElementById('timerBadge');

    gameActive = false;
    selectedCategory = null;
    currentUsername = username || 'Spieler';
    hostUsername = null;
    resetRunStats();

    if (lobbyView) lobbyView.classList.add('hidden');
    if (roomView) roomView.classList.remove('hidden');
    if (roomCodeBadge) roomCodeBadge.innerText = lobbyCode;
    if (timerBadge) timerBadge.innerText = 'Zeit: 0s';

    activePlayers = new Set();
    if (username) {
      addPlayer(username);
    }

    syncControls();
    notifyStateChanged();
  }

  function leaveRoom() {
    stopTimer();
    hideCountdown();
    gameActive = false;
    selectedCategory = null;
    currentUsername = null;
    hostUsername = null;
    resetRunStats();
    activePlayers.clear();

    const lobbyView = document.getElementById('lobbyView');
    const roomView = document.getElementById('roomView');
    const questionBox = document.getElementById('questionBox');
    const playersList = document.getElementById('playersList');

    if (questionBox) questionBox.classList.add('hidden');
    if (playersList) playersList.innerHTML = '';
    if (roomView) roomView.classList.add('hidden');
    if (lobbyView) lobbyView.classList.remove('hidden');

    syncControls();
  }

  function renderPlayers() {
    const list = document.getElementById('playersList');
    if (!list) return;

    list.innerHTML = '';
    activePlayers.forEach((player) => {
      const isPlayerHost = hostUsername && player.toLowerCase() === hostUsername.toLowerCase();
      const isMe = currentUsername && player.toLowerCase() === currentUsername.toLowerCase();

      const chip = document.createElement('span');
      chip.className = isPlayerHost
        ? 'px-3 py-1 rounded-full text-xs font-bold bg-amber-500/20 text-amber-200 border border-amber-400/50'
        : 'px-3 py-1 rounded-full text-xs font-semibold bg-blue-950/80 text-cyan-200 border border-cyan-400/25';

      let text = dn(player);
      if (isPlayerHost) text += ' · Host';
      if (isMe) text += ' (Du)';
      chip.innerText = text;
      chip.dataset.player = player;
      if (window.PlayerStyle) PlayerStyle.apply(chip, player);
      list.appendChild(chip);
    });
  }

  function addPlayer(name) {
    if (!name) return;
    activePlayers.add(name);
    renderPlayers();
    syncControls();
    notifyStateChanged();
  }

  function removePlayer(name) {
    if (!name) return;
    const target = name.trim().toLowerCase();
    for (const existing of Array.from(activePlayers)) {
      if (existing.toLowerCase() === target) {
        activePlayers.delete(existing);
      }
    }
    if (hostUsername && hostUsername.toLowerCase() === target) {
      const firstRemaining = activePlayers.values().next().value || null;
      hostUsername = firstRemaining;
    }
    renderPlayers();
    syncControls();
    notifyStateChanged();
  }

  function syncPlayers(playersArray, replaceExisting = false) {
    if (!Array.isArray(playersArray)) return;
    if (replaceExisting) {
      activePlayers = new Set();
    }
    playersArray.forEach((p) => {
      if (p) activePlayers.add(p);
    });
    renderPlayers();
    syncControls();
    notifyStateChanged();
  }

  /**
   * Lädt die Namensfarben neu vom Server und färbt alle sichtbaren Spielernamen (Chips, Ranking) nach.
   * Nötig, weil Mitspieler ihre Farbe auch nach dem Beitritt ändern können; der Cache im Browser
   * wäre sonst veraltet (z. B. im Abschluss-Ranking).
   */
  async function refreshNameColors() {
    if (!window.PlayerStyle) return;
    await PlayerStyle.load();
    document.querySelectorAll('#playersList [data-player], #answerOptions [data-player]').forEach((el) => {
      el.style.color = PlayerStyle.color(el.dataset.player) || '';
    });
  }

  /** Zeigt die verbleibende Zeit der Frage als Countdown mit Fortschrittsbalken; der Server beendet die Runde nach Ablauf selbst. */
  function ensureCountdownBar() {
    let wrap = document.getElementById('questionCountdown');
    if (wrap) return wrap;
    const anchor = document.getElementById('questionText');
    if (!anchor || !anchor.parentNode) return null;
    wrap = document.createElement('div');
    wrap.id = 'questionCountdown';
    wrap.className = 'hidden space-y-1';
    wrap.innerHTML =
      '<div class="flex items-center justify-between text-xs font-mono">' +
      '<span class="text-slate-400">Verbleibende Zeit</span>' +
      '<span id="questionCountdownText" class="text-base font-bold text-amber-300"></span></div>' +
      '<div class="h-2 w-full rounded-full bg-slate-800 overflow-hidden">' +
      '<div id="questionCountdownBar" class="h-full rounded-full bg-emerald-400" style="width:100%"></div></div>';
    anchor.parentNode.insertBefore(wrap, anchor.nextSibling);
    return wrap;
  }

  function hideCountdown() {
    const wrap = document.getElementById('questionCountdown');
    if (wrap) wrap.classList.add('hidden');
  }

  function startRoundStopwatch(limitSeconds) {
    stopTimer();
    questionShownAt = performance.now();
    const startedAt = questionShownAt;
    let lastTickSecond = null;
    const timerBadge = document.getElementById('timerBadge');
    const wrap = limitSeconds ? ensureCountdownBar() : null;
    const textEl = document.getElementById('questionCountdownText');
    const barEl = document.getElementById('questionCountdownBar');
    if (!limitSeconds) hideCountdown();

    const render = () => {
      const elapsed = (performance.now() - startedAt) / 1000;
      if (!limitSeconds) {
        if (timerBadge) timerBadge.innerText = `Zeit: ${Math.floor(elapsed)}s`;
        return;
      }
      const remaining = Math.max(0, limitSeconds - elapsed);
      const secondsLeft = Math.ceil(remaining);
      const fraction = Math.max(0, Math.min(1, remaining / limitSeconds));
      const color = fraction > 0.5 ? 'bg-emerald-400' : fraction > 0.25 ? 'bg-amber-400' : 'bg-red-500';
      if (timerBadge) {
        timerBadge.innerText = remaining <= 0 ? 'Zeit abgelaufen' : `Noch ${secondsLeft}s`;
      }
      if (secondsLeft <= 5 && secondsLeft > 0 && secondsLeft !== lastTickSecond) {
        lastTickSecond = secondsLeft;
        if (window.Sfx) Sfx.tick();
      }
      if (wrap) wrap.classList.remove('hidden');
      if (textEl) {
        textEl.innerText = remaining <= 0 ? 'Zeit abgelaufen' : `${secondsLeft} s`;
        textEl.className = `text-base font-bold ${fraction > 0.25 ? 'text-amber-300' : 'text-red-400'}`;
      }
      if (barEl) {
        barEl.style.width = `${fraction * 100}%`;
        barEl.className = `h-full rounded-full ${color}`;
      }
      if (remaining <= 0) stopTimer();
    };
    render();
    timerInterval = setInterval(render, 200);
  }

  function stopTimer() {
    if (timerInterval) {
      clearInterval(timerInterval);
      timerInterval = null;
    }
  }

  function findQuestionFromEvent(event) {
    const embedded = event.question || event.currentQuestion || event.frage || null;
    if (embedded) return embedded;

    if (event.questionId != null && cachedQuestions.length > 0) {
      const found = cachedQuestions.find((item) => item.id === event.questionId);
      if (found) return found;
    }

    if (typeof event.payload === 'string' && event.payload.trim().length > 0) {
      const matchedByText = cachedQuestions.find(
        (item) => (item.fragetext || item.questionText || item.text) === event.payload.trim()
      );
      if (matchedByText) return matchedByText;

      return {
        id: event.questionId ?? null,
        fragetext: event.payload,
        optionen: []
      };
    }

    return null;
  }

  function updateScoreDisplay(serverScore) {
    const scoreBadge = document.getElementById('scoreBadge');
    const finalScore = typeof serverScore === 'number' ? serverScore : localPoints;
    if (scoreBadge) {
      scoreBadge.innerText = `Punkte: ${finalScore}`;
    }
    return finalScore;
  }

  function extractRankingEntries(event, localTotalPoints) {
    const byName = new Map();

    const addEntry = (name, score) => {
      if (!name || typeof name !== 'string') return;
      const cleanName = name.trim();
      if (!cleanName) return;
      const numericScore = typeof score === 'number' && !Number.isNaN(score) ? score : 0;
      const key = cleanName.toLowerCase();
      if (!byName.has(key) || numericScore > byName.get(key).score) {
        byName.set(key, { name: cleanName, score: numericScore });
      }
    };

    if (event && typeof event.payload === 'string') {
      const trimmed = event.payload.trim();
      if (trimmed.startsWith('{') && trimmed.endsWith('}')) {
        let parsed = null;
        try {
          parsed = JSON.parse(trimmed);
        } catch (_) {
          const inner = trimmed.slice(1, -1).trim();
          if (inner.length > 0) {
            parsed = {};
            inner.split(',').forEach((pair) => {
              const parts = pair.split('=');
              if (parts.length === 2) {
                const k = parts[0].trim();
                const v = Number(parts[1].trim());
                if (k && !Number.isNaN(v)) {
                  parsed[k] = v;
                }
              }
            });
          }
        }
        if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
          Object.entries(parsed).forEach(([playerName, pts]) => {
            addEntry(playerName, Number(pts));
          });
        }
      }
    }

    if (event && Array.isArray(event.players)) {
      event.players.forEach((p) => {
        if (typeof p === 'string') {
          addEntry(p, 0);
        } else if (p && typeof p === 'object') {
          addEntry(p.username || p.name, p.score ?? p.points ?? 0);
        }
      });
    }

    activePlayers.forEach((playerName) => {
      if (!byName.has(playerName.toLowerCase())) {
        addEntry(playerName, 0);
      }
    });

    if (currentUsername) {
      const meKey = currentUsername.toLowerCase();
      const existingMe = byName.get(meKey);
      const bestMeScore = participatedInRun
        ? Math.max(
            localTotalPoints,
            typeof event?.score === 'number' ? event.score : 0,
            existingMe ? existingMe.score : 0
          )
        : (existingMe ? existingMe.score : 0);
      addEntry(currentUsername, bestMeScore);
    }

    const entries = [];
    byName.forEach((val) => entries.push(val));
    entries.sort((a, b) => b.score - a.score || a.name.localeCompare(b.name));
    return entries;
  }

  function renderGameFinished(event) {
    stopTimer();
    hideCountdown();
    if (window.Jokers) Jokers.showFinished();
    if (window.Sfx) Sfx.finish();
    gameActive = false;
    selectedCategory = null;
    currentQuestionId = null;
    lastRenderedQuestionKey = null;
    syncControls();
    notifyStateChanged();

    const questionBox = document.getElementById('questionBox');
    const questionCategory = document.getElementById('questionCategory');
    const questionMeta = document.getElementById('questionMeta');
    const questionText = document.getElementById('questionText');
    const optionsEl = document.getElementById('answerOptions');
    const feedbackBox = document.getElementById('feedbackBox');
    const timerBadge = document.getElementById('timerBadge');

    const isLatecomer = !participatedInRun && roundHistory.length === 0;
    const totalPoints = updateScoreDisplay(isLatecomer ? 0 : event.score);
    const rankingEntries = extractRankingEntries(event, totalPoints);

    if (timerBadge) timerBadge.innerText = 'Lobby offen';
    if (questionBox) questionBox.classList.remove('hidden');
    if (questionCategory) {
      questionCategory.innerText = isLatecomer ? 'Aktuelles Ranking' : 'Ranking & Auswertung';
    }
    if (questionMeta) {
      questionMeta.innerText = isLatecomer
        ? 'Nachzügler-Ansicht · Chat & nächste Runde offen'
        : `${roundCount} Runden · ${correctCount}/${answeredCount} richtig`;
    }
    if (questionText) {
      questionText.innerText = isLatecomer
        ? 'Die letzte Runde ist beendet – hier siehst du das aktuelle Ranking und den Lobby-Chat.'
        : `Quiz beendet – Dein Ergebnis: ${totalPoints} Punkte`;
    }

    if (optionsEl) {
      optionsEl.innerHTML = '';

      const rankingSection = document.createElement('div');
      rankingSection.className = 'p-3.5 rounded-2xl bg-slate-950/90 border border-cyan-400/30 space-y-2';

      const rankingTitle = document.createElement('div');
      rankingTitle.className = 'text-xs font-bold uppercase tracking-wider text-cyan-300';
      rankingTitle.innerText = 'Ranking im Raum';
      rankingSection.appendChild(rankingTitle);

      rankingEntries.forEach((entry, idx) => {
        const isMe = currentUsername && entry.name.toLowerCase() === currentUsername.toLowerCase();
        const row = document.createElement('div');
        row.className = isMe
          ? 'flex items-center justify-between px-3 py-2 rounded-xl bg-amber-500/15 border border-amber-400/40 text-xs font-bold text-amber-200'
          : 'flex items-center justify-between px-3 py-2 rounded-xl bg-slate-900/90 border border-white/10 text-xs font-semibold text-slate-200';

        const medal = idx === 0 ? '🥇' : idx === 1 ? '🥈' : idx === 2 ? '🥉' : `#${idx + 1}`;
        const left = document.createElement('span');
        left.className = 'flex items-center gap-2';
        const avatar = document.createElement('img');
        // Zeitstempel verhindert, dass der Browser ein altes Profilbild aus dem Cache zeigt
        avatar.src = window.PlayerStyle
          ? PlayerStyle.avatarUrl(entry.name, Date.now())
          : `/api/profile/avatar/${encodeURIComponent(entry.name)}?v=${Date.now()}`;
        avatar.alt = '';
        avatar.className = 'w-6 h-6 rounded-full object-cover border border-white/20';
        const labelEl = document.createElement('span');
        labelEl.innerText = `${medal} ${dn(entry.name)}${isMe ? ' (Du)' : ''}`;
        left.append(avatar, labelEl);
        left.dataset.player = entry.name;
        if (window.PlayerStyle) PlayerStyle.apply(left, entry.name);

        const right = document.createElement('span');
        right.className = 'font-mono text-emerald-300';
        right.innerText = `${entry.score} Pkt`;

        row.appendChild(left);
        row.appendChild(right);
        rankingSection.appendChild(row);
      });

      optionsEl.appendChild(rankingSection);
      refreshNameColors();

      if (!isLatecomer) {
        const ownHeader = document.createElement('div');
        ownHeader.className = 'text-xs font-bold uppercase tracking-wider text-slate-400 pt-2';
        ownHeader.innerText = 'Deine beantworteten Fragen';
        optionsEl.appendChild(ownHeader);

        if (roundHistory.length > 0) {
          roundHistory.forEach((item, idx) => {
            const row = document.createElement('div');
            row.className = 'p-3 rounded-xl bg-slate-950/80 border border-white/10 text-xs space-y-1';

            const top = document.createElement('div');
            top.className = 'flex items-center justify-between gap-2 font-semibold';
            top.innerText = `${idx + 1}. ${item.question}`;

            const status = document.createElement('span');
            status.className = item.isCorrect === true
              ? 'text-emerald-300 font-mono'
              : item.isCorrect === false
                ? 'text-rose-300 font-mono'
                : 'text-cyan-300 font-mono';
            status.innerText = item.isCorrect === true
              ? `+${item.points} Pkt (${item.secondsUsed}s)`
              : item.isCorrect === false
                ? `0 Pkt (${item.secondsUsed}s)`
                : `Beantwortet (${item.secondsUsed}s)`;

            top.appendChild(status);
            row.appendChild(top);

            const chosen = document.createElement('p');
            chosen.className = 'text-slate-400';
            chosen.innerText = `Deine Wahl: ${item.chosenText}`;
            row.appendChild(chosen);

            if (item.explanation) {
              const exp = document.createElement('p');
              exp.className = 'text-cyan-200/90';
              exp.innerText = item.explanation;
              row.appendChild(exp);
            }

            optionsEl.appendChild(row);
          });
        } else {
          const emptyHint = document.createElement('p');
          emptyHint.className = 'text-xs text-slate-400';
          emptyHint.innerText = 'Keine eigenen Antworten in dieser Runde erfasst.';
          optionsEl.appendChild(emptyHint);
        }
      }
    }

    if (feedbackBox) {
      feedbackBox.classList.remove('hidden');
      feedbackBox.innerText = isLatecomer
        ? 'Nutzt den Chat, um die nächste Kategorie abzusprechen – der Host kann jetzt eine neue Runde starten.'
        : 'Richtige Antwort: 100 Punkte minus benötigte Sekunden (mindestens 10 Punkte). Nutzt den Chat für die nächste Runde!';
    }
  }

  function renderQuestion(q, onSelectAnswer) {
    const questionBox = document.getElementById('questionBox');
    const categoryEl = document.getElementById('questionCategory');
    const metaEl = document.getElementById('questionMeta');
    const questionEl = document.getElementById('questionText');
    const optionsEl = document.getElementById('answerOptions');
    const feedbackBox = document.getElementById('feedbackBox');

    if (!q || !questionBox || !questionEl || !optionsEl) return;

    participatedInRun = true;

    const qText = q.fragetext || q.questionText || q.text || '';
    const renderKey = `${roundCount}-${q.id ?? qText}`;
    if (lastRenderedQuestionKey === renderKey) {
      return;
    }
    lastRenderedQuestionKey = renderKey;

    currentQuestion = q;
    currentQuestionId = q.id ?? null;

    questionBox.classList.remove('hidden');

    if (categoryEl) {
      categoryEl.innerText = q.kategorie?.name || q.category || 'Allein Wohnen';
    }
    if (metaEl) {
      const limitText = q.zeitlimit ? `${q.zeitlimit}s Zeitlimit` : 'Ohne Zeitlimit';
      metaEl.innerText = roundCount > 0 ? `Runde ${roundCount} · ${limitText}` : limitText;
    }
    questionEl.innerText = qText;

    const rawOptions = q.optionen || q.options || q.answerOptions || [];
    const options = [...rawOptions];
    for (let i = options.length - 1; i > 0; i -= 1) {
      const j = Math.floor(Math.random() * (i + 1));
      [options[i], options[j]] = [options[j], options[i]];
    }

    optionsEl.innerHTML = '';

    if (options.length === 0) {
      const hint = document.createElement('p');
      hint.className = 'text-xs text-slate-400';
      hint.innerText = 'Keine Antwortoptionen im Event enthalten – klicke auf „Nächste Runde“ oder prüfe die Live-Events.';
      optionsEl.appendChild(hint);
      startRoundStopwatch(q.zeitlimit);
      return;
    }

    if (feedbackBox) {
      feedbackBox.classList.add('hidden');
      feedbackBox.innerText = '';
    }

    const letters = ['A', 'B', 'C', 'D'];
    options.forEach((opt, idx) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.dataset.optionId = String(opt.id); // wird für den Joker 50:50 benötigt
      btn.className = 'w-full flex items-center gap-3 text-left px-4 py-3 rounded-xl bg-slate-800/90 hover:bg-blue-700 border border-white/10 text-xs md:text-sm font-semibold text-white transition-all';

      const badge = document.createElement('span');
      badge.className = 'w-6 h-6 rounded-lg bg-slate-950/80 text-cyan-300 flex items-center justify-center font-mono text-xs shrink-0';
      badge.innerText = letters[idx] || String(idx + 1);

      const label = document.createElement('span');
      const optionText = opt.text || opt.label || '';
      label.innerText = optionText;

      btn.appendChild(badge);
      btn.appendChild(label);

      btn.addEventListener('click', () => {
        stopTimer();
        answeredCount += 1;
        if (window.Jokers) Jokers.onAnswered();

        const elapsedMs = questionShownAt ? performance.now() - questionShownAt : 0;
        const hasCorrectFlag = typeof opt.richtig === 'boolean';
        const isCorrect = hasCorrectFlag ? opt.richtig : null;
        const { points, secondsUsed } = calculatePointsForAnswer(isCorrect, elapsedMs);

        if (isCorrect === true) {
          correctCount += 1;
          localPoints += points;
          updateScoreDisplay();
        }

        roundHistory.push({
          question: qText || 'Frage',
          chosenText: optionText,
          isCorrect,
          points,
          secondsUsed,
          explanation: q.erklaerung || ''
        });

        optionsEl.querySelectorAll('button').forEach((b) => {
          b.disabled = true;
          b.classList.add('opacity-50', 'cursor-not-allowed');
        });
        btn.classList.remove('opacity-50', 'bg-slate-800/90');
        btn.classList.add(
          isCorrect === false ? 'bg-rose-700/90' : 'bg-emerald-700',
          'border-white/30'
        );

        if (feedbackBox) {
          feedbackBox.classList.remove('hidden');
          const prefix = isCorrect === true
            ? `Richtig nach ${secondsUsed}s (+${points} Punkte)! `
            : isCorrect === false
              ? `Leider falsch nach ${secondsUsed}s (0 Punkte). `
              : `Antwort nach ${secondsUsed}s gesendet. `;
          feedbackBox.innerText = q.erklaerung
            ? `${prefix}${q.erklaerung}`
            : `${prefix}In die nächste Runde geht es, sobald alle geantwortet haben.`;
        }

        if (typeof onSelectAnswer === 'function') {
          onSelectAnswer(currentQuestionId, opt.id);
        }
      });

      optionsEl.appendChild(btn);
    });

    if (window.Jokers) Jokers.onQuestionRendered(optionsEl);
    startRoundStopwatch(q.zeitlimit);
  }

  /**
   * Übernimmt die vom Server berechnete Wertung (serverseitige Zeit, Serienbonus, Joker) für den
   * eigenen Spieler und ersetzt damit die lokale Schätzung in Punktestand und Rückmeldung.
   */
  function applyOwnResult(event) {
    if (!window.Jokers || !event.sender || !currentUsername) return;
    if (event.sender.toLowerCase() !== currentUsername.toLowerCase()) return;
    const result = Jokers.parsePayload(event.payload);
    if (!result) return;

    if (typeof result.gesamt === 'number') {
      localPoints = result.gesamt;
      updateScoreDisplay();
    }
    const last = roundHistory[roundHistory.length - 1];
    if (last) {
      last.points = result.punkte;
      last.isCorrect = result.richtig;
    }
    Jokers.setSerie(result.serie, result.bonus);
    if (window.Sfx) { if (result.richtig) Sfx.correct(); else Sfx.wrong(); }

    const feedbackBox = document.getElementById('feedbackBox');
    if (feedbackBox) {
      let text;
      if (result.richtig) {
        text = `Richtig! +${result.punkte} Punkte`;
        const details = [];
        if (result.bonus > 0) details.push(`Bonus für richtige Antworten hintereinander +${result.bonus}`);
        if (result.doppelt) details.push('Doppelte Punkte');
        if (details.length > 0) text += ` (${details.join(', ')})`;
        text += '.';
      } else {
        text = 'Leider falsch oder zu spät (0 Punkte).';
      }
      const erklaerung = currentQuestion && currentQuestion.erklaerung ? ` ${currentQuestion.erklaerung}` : '';
      feedbackBox.classList.remove('hidden');
      feedbackBox.innerText = text + erklaerung;
    }
  }

  function handleEvent(event, onSelectAnswer, showOutputFn) {
    if (typeof showOutputFn === 'function') {
      showOutputFn(event, false);
    }
    if (!event || typeof event !== 'object') return;

    if (event.type === 'GAME_STARTED') {
      gameActive = true;
      resetRunStats();
      if (window.Jokers) Jokers.reset();
      participatedInRun = true;
      roundCount = 1;
    } else if (event.type === 'NEXT_ROUND') {
      gameActive = true;
      roundCount += 1;
    }

    if (event.type === 'PLAYER_LEFT' && event.sender) {
      removePlayer(event.sender);
    }
    if (event.host) {
      setHost(event.host);
    }
    if (Array.isArray(event.players)) {
      syncPlayers(event.players, event.type === 'PLAYER_LEFT');
    }
    if (event.type !== 'PLAYER_LEFT' && event.sender) {
      addPlayer(event.sender);
    }

    const roundBadge = document.getElementById('roundBadge');
    const feedbackBox = document.getElementById('feedbackBox');

    if (typeof event.score === 'number') {
      updateScoreDisplay(event.score);
    }

    if (event.type === 'CATEGORY_SELECTED') {
      selectedCategory = event.payload || null;
      syncControls();
      notifyStateChanged();
      return;
    }

    if (event.type === 'JOKER_USED') {
      if (window.Jokers) Jokers.handleEvent(event);
      return;
    }

    if (
      event.type === 'NOT_HOST' ||
      event.type === 'NOT_ENOUGH_PLAYERS' ||
      event.type === 'WAITING_FOR_ANSWERS'
    ) {
      if (feedbackBox && event.payload) {
        feedbackBox.classList.remove('hidden');
        feedbackBox.innerText = event.payload;
      }
      return;
    }

    if (event.type === 'ANSWER_SUBMITTED') {
      applyOwnResult(event);
      if (feedbackBox && typeof event.totalPlayers === 'number' && event.totalPlayers > 0) {
        feedbackBox.classList.remove('hidden');
        const currentText = feedbackBox.innerText ? `${feedbackBox.innerText} · ` : '';
        if (event.answeredCount >= event.totalPlayers) {
          feedbackBox.innerText = `${currentText}Alle ${event.totalPlayers}/${event.totalPlayers} Spieler haben geantwortet – ihr könnt jetzt auf „Nächste Runde“ klicken!`;
        } else {
          feedbackBox.innerText = `${currentText}Antworten im Raum: ${event.answeredCount}/${event.totalPlayers} (nächste Runde erst, wenn alle gedrückt haben).`;
        }
      }
      return;
    }

    if (event.type === 'GAME_FINISHED' || event.type === 'GAME_OVER' || event.type === 'GAME_ENDED') {
      if (roundBadge) roundBadge.innerText = 'Quiz beendet – neue Runde & Chat offen!';
      renderGameFinished(event);
      return;
    }

    if (event.type === 'GAME_STARTED') {
      refreshNameColors();
      syncControls();
      notifyStateChanged();
      if (roundBadge) roundBadge.innerText = 'Runde 1 – Spiel gestartet';
    } else if (event.type === 'NEXT_ROUND') {
      syncControls();
      notifyStateChanged();
      if (roundBadge) roundBadge.innerText = `Runde ${roundCount}`;
    }

    if (
      event.type === 'GAME_STARTED' ||
      event.type === 'NEXT_ROUND' ||
      event.question ||
      event.currentQuestion ||
      event.frage
    ) {
      const q = findQuestionFromEvent(event);
      if (q) {
        renderQuestion(q, onSelectAnswer);
      } else if (event.type === 'NEXT_ROUND') {
        renderGameFinished(event);
      }
    }
  }

  return {
    preloadQuestions,
    getCategories,
    setOnStateChanged,
    isLocalUserHost,
    hasEnoughPlayers,
    isGameActive,
    getPlayerCount,
    setSelectedCategory,
    getSelectedCategory,
    enterRoom,
    leaveRoom,
    handleEvent
  };
})();
