const QuizRoom = (() => {
  let cachedQuestions = [];
  let currentQuestion = null;
  let currentQuestionId = null;
  let questionShownAt = null;
  let timerInterval = null;
  let activePlayers = new Set();
  let roundCount = 0;
  let localPoints = 0;
  let answeredCount = 0;
  let correctCount = 0;
  let roundHistory = [];
  let selectedCategory = null;
  let gameActive = false;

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
      'Ernährung & Kochen',
      'Recht & Pflichten',
      'Alltag & Energie',
      'Gesundheit & Hilfe',
      'Sicherheit & Notfälle'
    ];
  }

  function setSelectedCategory(category) {
    selectedCategory = category;
    syncControls();
  }

  function getSelectedCategory() {
    return selectedCategory;
  }

  function syncControls() {
    const btnStartGame = document.getElementById('btnStartGame');
    const btnNextRound = document.getElementById('btnNextRound');

    if (btnStartGame) {
      if (gameActive) {
        btnStartGame.classList.add('hidden');
        btnStartGame.disabled = true;
      } else if (selectedCategory) {
        btnStartGame.classList.remove('hidden');
        btnStartGame.disabled = false;
        btnStartGame.classList.remove('opacity-50', 'cursor-not-allowed');
        const label = selectedCategory === 'PROFI'
          ? 'Spiel starten (Profi – 20 Fragen)'
          : `Spiel starten (${selectedCategory})`;
        btnStartGame.innerText = label;
      } else {
        btnStartGame.classList.remove('hidden');
        btnStartGame.disabled = true;
        btnStartGame.classList.add('opacity-50', 'cursor-not-allowed');
        btnStartGame.innerText = 'Erst Kategorie wählen';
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
    currentQuestion = null;
    currentQuestionId = null;
    questionShownAt = null;

    const scoreBadge = document.getElementById('scoreBadge');
    if (scoreBadge) scoreBadge.innerText = 'Punkte: 0';
  }

  function enterRoom(lobbyCode, username) {
    const lobbyView = document.getElementById('lobbyView');
    const roomView = document.getElementById('roomView');
    const roomCodeBadge = document.getElementById('roomCodeBadge');
    const roundBadge = document.getElementById('roundBadge');
    const timerBadge = document.getElementById('timerBadge');

    gameActive = false;
    selectedCategory = null;
    resetRunStats();

    if (lobbyView) lobbyView.classList.add('hidden');
    if (roomView) roomView.classList.remove('hidden');
    if (roomCodeBadge) roomCodeBadge.innerText = lobbyCode;
    if (roundBadge) roundBadge.innerText = 'Bitte zuerst eine Kategorie wählen';
    if (timerBadge) timerBadge.innerText = 'Zeit: 0s';

    activePlayers = new Set();
    if (username) {
      addPlayer(username);
    }

    syncControls();
  }

  function leaveRoom() {
    stopTimer();
    gameActive = false;
    selectedCategory = null;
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

  function addPlayer(name) {
    if (!name) return;
    activePlayers.add(name);
    const list = document.getElementById('playersList');
    if (!list) return;

    list.innerHTML = '';
    activePlayers.forEach((player) => {
      const chip = document.createElement('span');
      chip.className = 'px-3 py-1 rounded-full text-xs font-semibold bg-blue-950/80 text-cyan-200 border border-cyan-400/25';
      chip.innerText = player;
      list.appendChild(chip);
    });
  }

  function startRoundStopwatch() {
    stopTimer();
    questionShownAt = performance.now();
    const timerBadge = document.getElementById('timerBadge');
    let elapsedSeconds = 0;

    if (timerBadge) timerBadge.innerText = 'Zeit: 0s';

    timerInterval = setInterval(() => {
      elapsedSeconds += 1;
      if (timerBadge) {
        timerBadge.innerText = `Zeit: ${elapsedSeconds}s`;
      }
    }, 1000);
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

  function renderGameFinished(event) {
    stopTimer();
    gameActive = false;
    currentQuestionId = null;
    syncControls();

    const questionBox = document.getElementById('questionBox');
    const questionCategory = document.getElementById('questionCategory');
    const questionMeta = document.getElementById('questionMeta');
    const questionText = document.getElementById('questionText');
    const optionsEl = document.getElementById('answerOptions');
    const feedbackBox = document.getElementById('feedbackBox');
    const timerBadge = document.getElementById('timerBadge');

    const totalPoints = updateScoreDisplay(event.score);

    if (timerBadge) timerBadge.innerText = 'Fertig';
    if (questionBox) questionBox.classList.remove('hidden');
    if (questionCategory) questionCategory.innerText = 'Auswertung';
    if (questionMeta) {
      questionMeta.innerText = `${roundCount} Runden · ${correctCount}/${answeredCount} richtig`;
    }
    if (questionText) {
      questionText.innerText = `Quiz beendet – Dein Ergebnis: ${totalPoints} Punkte`;
    }

    if (optionsEl) {
      optionsEl.innerHTML = '';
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
      }
    }

    if (feedbackBox) {
      feedbackBox.classList.remove('hidden');
      feedbackBox.innerText =
        'Richtige Antwort: 100 Punkte minus benötigte Sekunden (mindestens 10 Punkte). Kein Zeitlimit – jede Runde zählt neu ab 0s.';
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

    currentQuestion = q;
    currentQuestionId = q.id ?? null;

    questionBox.classList.remove('hidden');
    if (feedbackBox) {
      feedbackBox.classList.add('hidden');
      feedbackBox.innerText = '';
    }

    if (categoryEl) {
      categoryEl.innerText = q.kategorie?.name || q.category || 'Allein Wohnen';
    }
    if (metaEl) {
      metaEl.innerText = roundCount > 0 ? `Runde ${roundCount} · Ohne Zeitlimit` : 'Ohne Zeitlimit';
    }
    questionEl.innerText = q.fragetext || q.questionText || q.text || '';

    const options = q.optionen || q.options || q.answerOptions || [];
    optionsEl.innerHTML = '';

    if (options.length === 0) {
      const hint = document.createElement('p');
      hint.className = 'text-xs text-slate-400';
      hint.innerText = 'Keine Antwortoptionen im Event enthalten – klicke auf „Nächste Runde“ oder prüfe die Live-Events.';
      optionsEl.appendChild(hint);
      startRoundStopwatch();
      return;
    }

    const letters = ['A', 'B', 'C', 'D'];
    options.forEach((opt, idx) => {
      const btn = document.createElement('button');
      btn.type = 'button';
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
          question: q.fragetext || q.questionText || q.text || 'Frage',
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
            : `${prefix}Klicke auf „Nächste Runde“.`;
        }

        if (typeof onSelectAnswer === 'function') {
          onSelectAnswer(currentQuestionId, opt.id);
        }
      });

      optionsEl.appendChild(btn);
    });

    startRoundStopwatch();
  }

  function handleEvent(event, onSelectAnswer, showOutputFn) {
    if (typeof showOutputFn === 'function') {
      showOutputFn(event, false);
    }
    if (!event || typeof event !== 'object') return;

    if (event.sender) {
      addPlayer(event.sender);
    }

    const roundBadge = document.getElementById('roundBadge');
    const feedbackBox = document.getElementById('feedbackBox');

    if (typeof event.score === 'number') {
      updateScoreDisplay(event.score);
    }

    if (event.type === 'GAME_FINISHED' || event.type === 'GAME_OVER' || event.type === 'GAME_ENDED') {
      if (roundBadge) roundBadge.innerText = 'Quiz beendet!';
      renderGameFinished(event);
      return;
    }

    if (event.type === 'GAME_STARTED') {
      gameActive = true;
      resetRunStats();
      roundCount = 1;
      syncControls();
      if (roundBadge) roundBadge.innerText = 'Runde 1 – Spiel gestartet';
    } else if (event.type === 'NEXT_ROUND') {
      roundCount += 1;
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
    } else if (event.type === 'PLAYER_JOINED' && event.payload && feedbackBox) {
      feedbackBox.classList.remove('hidden');
      feedbackBox.innerText = event.payload;
    }
  }

  return {
    preloadQuestions,
    getCategories,
    setSelectedCategory,
    getSelectedCategory,
    enterRoom,
    leaveRoom,
    handleEvent
  };
})();