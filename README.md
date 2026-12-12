# Jugend Quiz Platform – Quiz „Allein Wohnen“

Multiplayer-Quiz im Browser: Spieler registrieren sich, melden sich an, treffen sich in einer
Lobby (Spieler-Matching über einen Lobby-Code), spielen gemeinsam in Echtzeit und sehen am Ende
das Raum-Ranking sowie die globale Highscore-Liste.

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
* **Demo-Spieler** (Passwort für alle: `quiz1234`):

| Benutzername | E-Mail (Login) | Gesamtscore |
|---|---|---|
| anna | anna@quiz.com | 740 |
| ben | ben@quiz.com | 520 |
| clara | clara@quiz.com | 310 |
| david | david@quiz.com | 150 |

Die Daten gehen beim Beenden verloren und werden beim nächsten Start neu erzeugt.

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
Die Tabellen werden von Hibernate automatisch angelegt (`ddl-auto=update`); Fragen und Demo-Spieler
werden nur eingefügt, wenn die jeweilige Tabelle leer ist.

## So probiert man die Anwendung aus (Spieler-Matching braucht mind. 2 Spieler)

1. **Registrieren:** „Registrieren“ → Benutzername, E-Mail, Passwort (oder direkt mit einem Demo-Spieler einloggen).
2. **Login** mit E-Mail + Passwort, z. B. `anna@quiz.com` / `quiz1234`.
3. **Lobby erstellen:** „Lobby Code generieren“ → der 6-stellige Code erscheint (Anna ist Host).
4. **Zweiter Spieler:** in einem *privaten Fenster* (oder anderen Browser) als `ben@quiz.com` einloggen und
   die Lobby unter „Offene Lobbys“ bzw. per Code betreten.
5. **Spiel starten:** Der Host wählt eine Kategorie (oder „Profi“ = alle) und startet. Je Runde gibt es eine
   Frage mit Zeitlimit; schnell und richtig antworten bringt mehr Punkte (max. 100, min. 10).
   Die nächste Runde beginnt, sobald alle geantwortet haben.
6. **Statistiken:** Nach der letzten Runde erscheint das Raum-Ranking; die globale **Highscore-Liste**
   (Top 10) steht auf der Startseite.
7. **Profil:** Klick auf den eigenen Namen oben rechts → Profilseite (`/profile`): Profilbild hochladen
   (PNG/JPG/WebP, max. 1 MB; ohne Bild erscheint ein Standard-Männchen), Namensfarbe wählen (der Benutzername
   selbst ist unveränderlich), Passwort ändern (mind. 8 Zeichen) und das Konto endgültig löschen
   (mit Rückfrage und Passwort-Bestätigung; während einer laufenden Partie nicht möglich).
8. **Logout:** „Abmelden“ oben rechts (automatischer Logout nach 5 Minuten Inaktivität).

## Architektur in Kürze

```
Browser (Thymeleaf + main.js / quiz-room.js)
   │  REST  /api/users, /api/lobbies, /api/game        (JSON)
   │  STOMP /ws  →  /app/lobby/{code}, /app/game/{code}/move
   │               ←  /topic/lobby/{code}, /topic/game/{code}
Spring Boot
   controller/  ViewController, UserController, LobbyController, GameController, GameSocketController
   service/     GameService (Logik), ActiveGameState (laufende Partie im RAM)
   security/    WebSecurityConfig (Formular-Login, BCrypt), JwtUtil
   model/ repository/ dto/ config/ (FragenKatalog, DataSeeder, WebSocketConfig)
MySQL (Spieler, Lobbys, Fragen)  –  H2 im Profil "h2"
```

Profil-Endpunkte (`/api/profile`, nur für den angemeldeten Benutzer): `GET /me`, `PUT /color`, `PUT /password`,
`POST|DELETE /avatar`, `DELETE /` (Konto löschen); öffentlich: `GET /avatar/{username}`, `GET /styles`.

Wichtige REST-Endpunkte: `POST /api/users/register|login|logout|heartbeat`, `GET /api/lobbies`,
`POST /api/lobbies/create|join|leave`, `GET /api/game/highscores`, `GET /api/game/questions`.

## Bekannte Einschränkungen

* Laufende Partien liegen im Arbeitsspeicher; ein Neustart des Servers beendet sie.
* Lobby-Beitritt und Spielaktionen übergeben den Benutzernamen vom Client; eine strikte serverseitige
  Zuordnung zur angemeldeten Session ist noch nicht umgesetzt.
* Es gibt noch keine automatisierten Tests außer dem Spring-Kontext-Test.
