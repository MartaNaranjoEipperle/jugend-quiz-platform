# Jugend Quiz Platform – Quiz „Allein Wohnen“

Multiplayer-Quiz im Browser: Spieler registrieren sich, melden sich an, treffen sich in einer Lobby
(Spieler-Matching über einen Lobby-Code), spielen gemeinsam in Echtzeit, sehen am Ende das
Raum-Ranking und haben eine persönliche Spielhistorie mit Statistik (gespielt / gewonnen / verloren).

**Technik:** Java 25 · Spring Boot 4 (Web MVC, Security, Data JPA, WebSocket/STOMP) · Thymeleaf ·
JWT · MySQL (oder H2 lokal) · Frontend mit JavaScript + Tailwind (per CDN).

## Voraussetzungen

| Was | Version / Hinweis |
|---|---|
| JDK | **25** (in `pom.xml` als `java.version` festgelegt) |
| Maven | nicht nötig – der Maven-Wrapper (`mvnw` / `mvnw.cmd`) liegt bei |
| Internet | nötig für Maven-Abhängigkeiten und die CDN-Skripte im Browser (Tailwind, SockJS, STOMP) |
| Browser | aktueller Chrome, Firefox oder Safari |

## Schnellstart (ohne Datenbank-Zugang)

Im Ordner dieser README (dort, wo die `pom.xml` liegt):

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=h2      # macOS / Linux
mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"   # Windows
```

Danach im Browser **http://localhost:8081** öffnen.

Das Profil `h2` nutzt eine lokale In-Memory-Datenbank. Beim Start werden automatisch angelegt:

* **Fragen:** alle Fragen des Katalogs (5 Kategorien),
* **Demo-Spieler** (Passwort für alle: `quiz1234`),
* **vier bereits gespielte Partien** (Spielhistorie), damit Statistik und Highscores sofort Daten zeigen.

| Benutzername | E-Mail | Gesamtscore | Partien (gewonnen) |
|---|---|---|---|
| anna | anna@quiz.com | 740 | 3 (2) |
| ben | ben@quiz.com | 700 | 4 (1) |
| clara | clara@quiz.com | 470 | 3 (1) |
| david | david@quiz.com | 150 | 2 (0) |

Der Login funktioniert mit **Benutzername oder E-Mail**. Die Daten gehen beim Beenden verloren und werden
beim nächsten Start neu erzeugt.

Tests ausführen: `./mvnw test` (nutzt automatisch das Profil `h2`). Die Tests (`ActiveGameStateTest`,
`SerieUndJokerTest`, `PlayerDtoTest`) laufen ohne Datenbank; Näheres im Abschnitt „Tests“ weiter unten.

## Start mit der MySQL-Datenbank der TH Lübeck

Zugangsdaten stehen bewusst **nicht** im Repository, sondern werden als Umgebungsvariablen übergeben
(die Datenbank ist ggf. nur im Hochschulnetz / per VPN erreichbar):

```bash
export DB_URL="jdbc:mysql://dmg.th-luebeck.de:3306/MIB5_GruppeE?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USER="MIB5_GruppeE"
export DB_PASSWORD="<Passwort>"
./mvnw spring-boot:run
```

Optional: `JWT_SECRET` setzt das Signaturgeheimnis für die REST-Tokens (sonst Entwicklungs-Standardwert).
Die Tabellen werden von Hibernate automatisch angelegt (`ddl-auto=update`); Fragen, Demo-Spieler und
Demo-Partien werden nur eingefügt, wenn die jeweilige Tabelle leer ist.

## So probiert man die Anwendung aus (Spieler-Matching braucht mind. 2 Spieler)

1. **Registrieren:** „Registrieren“ → Benutzername, E-Mail, Passwort (oder direkt mit einem Demo-Spieler einloggen).
2. **Login** mit Benutzername oder E-Mail + Passwort, z. B. `anna` / `quiz1234`.
3. **Lobby erstellen:** „Lobby Code generieren“ → der 6-stellige Code erscheint (Anna ist Host).
4. **Zweiter Spieler:** in einem *privaten Fenster* (oder anderen Browser) als `ben` einloggen und
   die Lobby unter „Offene Lobbys“ bzw. per Code betreten.
5. **Spiel starten:** Der Host wählt eine Kategorie (oder „Profi“ = 20 Fragen aus allen Kategorien, „Mini“ = 5 Fragen aus allen Kategorien für eine schnelle Runde), optional die Anzahl der Runden (5–20) und startet. Je Frage gibt es ein
   Zeitlimit (20 s); schnell und richtig antworten bringt mehr Punkte (max. 100, min. 10). Die Zeit misst der
   Server. Wer nicht rechtzeitig antwortet, bekommt 0 Punkte, die Runde bleibt nie hängen. Die nächste Runde
   beginnt, sobald alle geantwortet haben (oder das Zeitlimit abgelaufen ist).
   **Punkte und Joker** (alles wird vom Server berechnet):
   * richtige Antwort: 100 Punkte minus Antwortsekunden, mindestens 10; falsch oder zu spät: 0,
   * **Serienbonus:** ab der 2. richtigen Antwort in Folge +10, dann +20 … bis höchstens +50; eine falsche Antwort
     oder ein Zeitablauf setzt die Serie zurück,
   * **Joker 50:50** (einmal pro Partie): blendet zwei falsche Antworten der aktuellen Frage aus,
   * **Joker „Doppelte Punkte“** (einmal pro Partie): die Punkte der Runde inklusive Serienbonus zählen doppelt –
     aber nur bei richtiger Antwort; bei falscher Antwort ist der Joker verbraucht,
   * Joker gehen nur **vor** der eigenen Antwort und können kombiniert werden.

   **Anzeige im Spiel:**
   * **Countdown:** Unter der Frage zeigt ein Balken die **verbleibende Zeit** („14 s“); er wechselt von grün über
     gelb zu rot, bei 0 steht „Zeit abgelaufen“. Der Server beendet die Runde unabhängig davon selbst.
   * **Bonuspunkte:** Eine Zeile über den Antworten zeigt die Bonuspunkte der laufenden Partie und, ob gerade mehrere
     Antworten hintereinander richtig waren („Gerade 2 richtig hintereinander – die nächste richtige Antwort gibt
     +20 Bonus“). Nach dem Spielende steht dort die Summe der Bonuspunkte der Partie.
   * **Sound:** Kurze Effekte für richtige und falsche Antwort, ein Ticken in den letzten 5 Sekunden und ein Jingle
     zum Spielende. Die Töne werden im Browser erzeugt (Web Audio API, `static/js/sound.js`), es werden keine
     Audiodateien benötigt. Der Knopf „Ton an/aus“ neben der Zeitanzeige schaltet sie stumm; die Einstellung
     bleibt im Browser gespeichert.
6. **Statistiken:** Nach der letzten Runde erscheint das Raum-Ranking. Auf der Startseite stehen die globale
   **Highscore-Liste** (Top 10) und **„Meine Statistik“** (gespielt, gewonnen, verloren, Siegquote, beste Punktzahl, längste Serie, letzte Partien mit Platz, Serie und Jokern).
   Der Sieger einer Partie ist, wer die höchste Punktzahl hat.
7. **Profil:** Klick auf den eigenen Namen oben rechts → `/profile`: Profilbild hochladen (PNG/JPG/WebP, max. 1 MB;
   ohne Bild erscheint ein Standard-Männchen), Namensfarbe wählen (der Benutzername selbst ist unveränderlich),
   Passwort ändern (mind. 8 Zeichen), vollständige Spielhistorie ansehen und das Konto endgültig löschen
   (mit Rückfrage und Passwort-Bestätigung; während einer laufenden Partie nicht möglich).
8. **Logout:** „Abmelden“ oben rechts (automatischer Logout nach 5 Minuten Inaktivität).

**Verbindungsabbruch:** Schließt ein Spieler mitten im Spiel den Tab, wird er aus Lobby und Partie entfernt, die
anderen spielen weiter. Bleibt nur ein Spieler übrig, endet die Partie und wird gewertet. Beim Schließen oder
Neuladen während einer laufenden Partie warnt der Browser.

## Tests

`./mvnw test` führt alle Tests aus; sie brauchen weder Datenbank noch laufenden Server.

| Testklasse | Was geprüft wird |
|---|---|
| `ActiveGameStateTest` | Antwort nur einmal pro Spieler und Runde, Rundenende, Zeitablauf, ausgeschiedene Spieler, Punkteformel, **Nebenläufigkeit** (16 Threads senden gleichzeitig dieselbe Antwort – genau eine zählt), Serie und Joker |
| `SerieUndJokerTest` | Bonus-Tabelle und Deckelung bei +50, Serie bricht bei falscher Antwort und Zeitablauf ab, Serien der Spieler sind unabhängig, beste Serie, „Doppelte Punkte“ inkl. Bonus und bei falscher Antwort, Joker nur in der eigenen Runde, Spielernamen ohne Beachtung der Groß-/Kleinschreibung, Antworten nach Spielende |
| `PlayerDtoTest` | Das an den Client gesendete `PlayerDto` enthält weder Passwort noch E-Mail |
| `DemoApplicationTests` | Der Spring-Kontext startet |

## Architektur in Kürze

```
Browser (Thymeleaf + main.js / quiz-room.js / profile.js / stats.js)
   │  REST  /api/users, /api/lobbies, /api/game, /api/profile, /api/stats   (JSON)
   │  STOMP /ws  →  /app/lobby/{code}, /app/game/{code}/move
   │               ←  /topic/lobby/{code}, /topic/game/{code}
Spring Boot
   controller/  ViewController, UserController, LobbyController, GameController, GameSocketController,
                ProfileController, StatsController
   service/     GameService (Logik), ActiveGameState (laufende Partie im RAM),
                ProfileService, StatistikService
   security/    WebSecurityConfig (Formular-Login, BCrypt, CSRF), JwtUtil
   config/      DataSeeder, FragenKatalog, WebSocketConfig, PresenceEvents (Verbindungsabbrüche)
   model/ repository/ dto/
MySQL (Spieler, Lobbys, Fragen, Profilbilder, Spielergebnisse)  –  H2 im Profil "h2"
```

REST-Endpunkte (Auswahl): `POST /api/users/register|login|logout|heartbeat`, `GET /api/lobbies`,
`POST /api/lobbies/create|join|leave`, `GET /api/game/highscores`, `GET /api/game/questions`,
`GET /api/stats/me` (Statistik + Historie), Profil: `GET /api/profile/me`, `PUT /color`, `PUT /password`,
`POST|DELETE /avatar`, `DELETE /api/profile` (Konto löschen); öffentlich: `GET /api/profile/avatar/{username}`,
`GET /api/profile/styles`.

### Zuständigkeit der Controller und DTOs

* `UserController` (`/api/users`): Registrierung, Login (JWT), Logout, Heartbeat.
* `LobbyController` (`/api/lobbies`): Lobbys anlegen, auflisten, beitreten, verlassen.
* `GameController` (`/api/game`): Spielstatus, Fragen, Highscores, Bilder zu Fragen.
* `StatsController` (`/api/stats`): persönliche Statistik und Spielhistorie.
* `ProfileController` (`/api/profile`): Profilbild (Upload/Abruf), Namensfarbe, Passwort, Konto löschen.
* `ViewController`: liefert nur die Thymeleaf-Seiten. `POST /process_signup` ist der Formular-Weg der Webseite
  (leitet auf eine Seite weiter), `POST /api/users/register` ist dieselbe Registrierung als JSON-Schnittstelle
  (liefert ein `PlayerDto`). Beide rufen `GameService.registerPlayer(...)` auf; die Logik gibt es nur einmal.
* An den Client werden nur DTOs gesendet (`PlayerDto`, `LobbySummaryDto`, `StatistikDto`, …), nie die
  Entität `Player` – so gelangen weder Passwort-Hash noch E-Mail-Adresse nach außen.

### Nebenläufigkeit und Race Conditions

* **Lobby (Datenbank):** Beitreten, Verlassen und Spielstart sperren die Lobby-Zeile mit `SELECT … FOR UPDATE`
  (`LobbyRepository.findByLobbyCodeForUpdate`, Isolation `READ_COMMITTED`). Zwei gleichzeitige Beitritte können
  nicht beide den letzten freien Platz belegen; ein zweiter Spielstart scheitert am Status `IN_GAME`.
  Zusätzlich schützt `@Version` an der Lobby vor veralteten Änderungen.
* **Spielverlauf (RAM):** `ActiveGameState` ist per `synchronized` geschützt. Eine Antwort wird atomar geprüft und
  eingetragen (keine Doppelwertung), „Nächste Runde“ schaltet bei gleichzeitigen Klicks genau einmal weiter,
  das Spielende wird genau einmal gewertet. Unit-Tests: `ActiveGameStateTest` (inkl. 16 parallele Threads).
* **Joker und Serie:** Einsatz und Wertung laufen atomar im synchronisierten Spielzustand; ein Joker kann nicht doppelt
  eingesetzt werden, auch nicht durch gleichzeitige Anfragen. Fehlgeschlagene Joker werden nicht verbraucht.
* **Server-Timer:** Ein `ScheduledExecutorService` beendet jede Runde nach Ablauf des Zeitlimits.
* **Sicherheit:** Der Absender von Spielzügen und Lobby-Beitritten kommt aus der angemeldeten Session, nicht aus
  der Nachricht. CSRF-Schutz ist aktiv (ausgenommen nur Register/Login der REST-API mit JWT).

## Bekannte Einschränkungen

* Laufende Partien liegen im Arbeitsspeicher; ein Neustart des Servers beendet sie.
* Die Fragenliste (`GET /api/game/questions`) enthält auch die richtigen Antworten, weil der Client daraus das
  Feedback erzeugt. Die Wertung (Punkte, Zeit) erfolgt trotzdem ausschließlich auf dem Server.
* Eine Partie benötigt mindestens 2 Spieler; die Spieler-Zahl pro Lobby ist auf 2–8 begrenzt.
