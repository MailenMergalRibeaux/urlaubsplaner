# Urlaubsplaner (Spring Boot, Java 21)

[![CI](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/ci.yml/badge.svg)](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/ci.yml)
[![Docker](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/docker.yml/badge.svg)](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/docker.yml)
[![Release](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/release.yml/badge.svg)](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/release.yml)

Lokales Grundgeruest fuer eine Urlaubsplaner-API mit Spring Boot, JPA, Security und PostgreSQL.

## Überblick

Die Urlaubsplaner-API ist ein monolithischer Backend-Dienst, der die Kernprozesse einer
Urlaubsverwaltung abbildet:

- Verwaltung von Mitarbeitenden und Rollen
- Verwaltung von Urlaubskonten und verfügbaren Urlaubstagen
- Anlegen und Bearbeiten von Urlaubsanträgen mit Statuswechseln
- Verwaltung von bundesweiten und bundeslandspezifischen Feiertagen
- Sicherer Zugriff über Spring Security (HTTP Basic, Rollenmodell)

Die API ist bewusst „backend-first“ gedacht und kann von beliebigen Frontends oder Integrationen genutzt werden.

---

## Tech-Stack

- **Sprache:** Java 21
- **Frameworks:**
    - Spring Boot 3.3.5 (Web, Data JPA, Validation, Security)
    - springdoc-openapi (Swagger UI) `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.6.0`
- **Datenbanken:**
    - PostgreSQL (fuer lokale Entwicklung und produktionsnaehere Setups)
    - H2 (In-Memory, als Runtime-Option und fuer Tests)
- **Build-Tool:** Gradle (Kotlin DSL)
- **Sonstiges:**
    - Lombok (Produktiv- und Test-Code)
    - Spring Boot DevTools (Entwicklerkomfort)
    - GitHub Actions (CI/CD)
    - Docker & Docker Compose

---

## Domänenmodell

Zentrale Domänenobjekte (Paket `com.mmr.domain`):

- **Mitarbeiter**
    - Repräsentiert eine Person mit Stammdaten (ID, Name, E-Mail, Bundesland).
    - Ist gleichzeitig Security-Subjekt (Login per E-Mail + Passwort).
    - Kann genau eine Rolle haben (`MITARBEITER` oder `FUEHRUNGSKRAFT`).

- **Urlaubskonto**
    - Hält den verfügbaren Urlaub eines Mitarbeiters (z. B. Jahresurlaub).
    - Wird bei Genehmigung/Änderung von Urlaubsanträgen angepasst.

- **UrlaubsAntrag**
    - Enthält Zeitraum (von/bis), Urlaubsart, Status und Referenz auf Mitarbeiter.
    - Status ist über `AntragStatus` modelliert (z. B. BEANTRAGT, GENEHMIGT, ABGELEHNT).
    - Im Service wird u. a. geprüft:
        - Ist der Zeitraum gültig (von ≤ bis)?
        - Sind genügend Urlaubstage vorhanden?
        - Überschneidet sich der Antrag mit bestehenden Anträgen?

- **OeffentlicherFeiertag**
    - Feiertag mit Datum, Name und optionaler Zuordnung zu einem `Bundesland`.
    - Grundlage zur korrekten Berechnung von Urlaubstagen (Werktagsbetrachtung).

- **FuehrungskraftEinladung**
    - Einladungs-/Invite-Mechanismus für neue Führungskräfte.
    - Verhindert, dass sich beliebige Personen als Führungskraft registrieren.

Zentrale Enums:

- `Rolle` – Rollen- und Berechtigungsmodell (z. B. MITARBEITER, FUEHRUNGSKRAFT).
- `AntragStatus` – Statusmaschine für Urlaubsanträge.
- `Urlaubsart` – z. B. regulärer Urlaub, Sonderurlaub.
- `Bundesland` – regionale Einordnung für Feiertagslogik.

---

## Architektur

Die Anwendung ist ein monolithischer Spring-Boot-Service mit klassischer Schichtenarchitektur.  
Sie stellt eine REST-API fuer einen Urlaubsplaner bereit, der Mitarbeitende, Urlaubskonten,
Urlaubsantraege und Feiertage verwaltet.

### Schichtenmodell

**Controller (REST-API)**

    REST-API für alle fachlichen Hauptbereiche:

- AuthController – Login, Registrierung von Führungskräften, Passwortänderung.
- MitarbeiterController – CRUD für Mitarbeitende, Verwaltung von Stammdaten.
- UrlaubsAntragController – Anlegen, Lesen, Statusänderung von Urlaubsanträgen.
- UrlaubskontoController – Zugriff auf Urlaubskonten.
- FeiertagController – Verwaltung von Feiertagen.
- HealthController – Health Check der Anwendung.

Charakteristika:

- Nutzt DTOs aus com.mmr.dto (Request/Response-Objekte).
- Führt nur leichte Validierung durch (z. B. Bean Validation).
- Delegiert Geschäftslogik konsequent an Services.

**Service (Geschaeftslogik)**

    Kapselt die zentrale Geschäftslogik:

- **MitarbeiterService**
  - Anlegen und Verwalten von Mitarbeitenden. 
  - Sicherstellen der korrekten Rolle (z. B. Mitarbeiter vs. Führungskraft). 
  - Setzen des Flags passwortAenderungErforderlich bei Initialpasswörtern.
- **UrlaubsAntragService**
  - Validierung von Anträgen (Zeiträume, Plausibilität). 
  - Prüfung der Verfügbarkeit im Urlaubskonto. 
  - Statuswechsel (z. B. von BEANTRAGT zu GENEHMIGT/ABGELEHNT). 
  - Werfen fachlicher Exceptions (z. B. NichtGenugUrlaubstageException, UngueltigerZeitraumException).
- **UrlaubskontoService**
  - Verwaltung der Urlaubskonten. 
  - Anpassung der verfügbaren Urlaubstage bei genehmigten/abgelehnten Anträgen.
- **FeiertagService**
  - Verwaltung von OeffentlicherFeiertag. 
  - Grundlage für Berechnungen über Arbeitstage vs. Feiertage.
- **FuehrungskraftEinladungService**
  - Verwaltung von Einladungscodes (gültig, abgelaufen, bereits genutzt). 
  - Steuerung, wann / wie sich neue Führungskräfte registrieren dürfen.
- **MitarbeiterUserDetailsService**
  - Adapter zwischen Mitarbeiter-Domäne und Spring Security (UserDetailsService). 
  - Übersetzt Rollen (Rolle) in Spring-Security-Authorities.
- **HealthService**
  - Liefert Metadaten zum Systemstatus für HealthController.

**Repository (Datenzugriff)**

    Zugriff auf die Datenbank (typischerweise via Spring Data JPA):

- MitarbeiterRepository
- UrlaubsAntragRepository
- UrlaubskontoRepository
- OeffentlicherFeiertagRepository
- FuehrungskraftEinladungRepository

**Domain (Entitaeten, Enums)**

**Konfigurations- & Infrastruktur-Schicht (com.mmr.config)**

- **SecurityConfig**
  - Konfiguration von Spring Security (HTTP Basic, Endpoint-Schutz, Rollen).
  - Konfiguriert, welche Pfade anonym erreichbar sind (z. B. /api/health, Login, Register, Swagger).
- **GlobalExceptionHandler**
  - Fängt Exceptions (inkl. fachliche Exceptions wie NichtGenugUrlaubstageException) ab.
  - Mappt sie auf konsistente HTTP-Response-Codes und Fehlermeldungen.
- **FuehrungskraftInitializer**
  - Bootstrap-Logik: legt eine initiale Führungskraft an, wenn
  - die Mitarbeiter-Tabelle leer ist und
  - ein Passwort per Property/Umgebungsvariable gesetzt ist.

---

## Paketstruktur

- `com.mmr.config`  
  Security-Konfiguration, globales Exception-Handling, Initialisierung der Bootstrap-Führungskraft.

- `com.mmr.controller`  
  REST-Controller für Authentifizierung, Mitarbeitende, Urlaubsanträge, Urlaubskonten, Feiertage und Health-Check.

- `com.mmr.service`  
  Geschäftslogik, z. B. Passwortwechsel, Rollen-/Rechteprüfung, Validierung von Urlaubszeiträumen und Urlaubstagen.

- `com.mmr.repository`  
  Spring-Data-Repositories für Mitarbeitende, Urlaubskonten, Urlaubsanträge, Feiertage und Einladungen.

- `com.mmr.domain`  
  Domänenobjekte (Entitäten) und Enums wie `Mitarbeiter`, `Urlaubskonto`, `UrlaubsAntrag`,
  `Rolle`, `AntragStatus`, `Urlaubsart`, `Bundesland`, `OeffentlicherFeiertag`, `FuehrungskraftEinladung`.

- `com.mmr.dto`  
  Request- und Response-DTOs für die REST-API (z. B. Login, Mitarbeiter, Urlaubsantrag, Urlaubskonto, Auth-Responses).

---

## Konfiguration & Profile

Lokale DB-Defaults (`src/main/resources/application.yml`)

- URL: `jdbc:postgresql://localhost:5432/urlaubsplaner`
- Benutzer: `postgres`
- Passwort: `postgres`
- Zeitzone: `Europe/Berlin`

Profile:

- Default: nutzt PostgreSQL-Defaults aus application.yml.
- postgresql: nutzt application-postgresql.yml (idempotente Seeds aus data-postgresql.sql).
- docker: nutzt application-docker.yml (für Docker Compose).

Beispiel Start mit PostgreSQL-Profil:
```bash
  ./gradlew bootRun --args='--spring.profiles.active=postgresql'
```

## Starten & Ports

Lokaler Start:

```bash
./gradlew bootRun
```
- API: http://localhost:8081

Docker Compose (App + PostgreSQL):

```bash
docker compose up --build
```
- API: http://localhost:58080
- Swagger UI: http://localhost:58081
- PostgreSQL: localhost:55432 (Container-Port 5432)
- Health Check: http://localhost:58080/api/health
- OpenAPI-JSON: http://localhost:58080/v3/api-docs

## Erster Endpoint

- `GET /api/health` liefert den Status der Anwendung.

Beispielantwort:

```json
{
  "status": "UP",
  "service": "urlaubsplaner",
  "timestamp": "2026-05-12T23:00:00+02:00"
}
```

## Authentifizierung und Rollen

Alle Endpoints ausser `GET /api/health`, `POST /api/auth/login`, `POST /api/auth/register`
und der Swagger/OpenAPI-Pfade erfordern eine Anmeldung.

- Anmeldung erfolgt ueber **HTTP Basic** mit **E-Mail + Passwort**.
- Passwoerter sind in der `mitarbeiter`-Tabelle als BCrypt-Hash abgelegt.
- Es existiert **kein statischer Default-Benutzer** in der Konfiguration.

### Rollen

| Rolle            | Bedeutung                                                                  |
| ---------------- | -------------------------------------------------------------------------- |
| `MITARBEITER`    | Darf eigene Antraege stellen und lesende Endpoints aufrufen.               |
| `FUEHRUNGSKRAFT` | Darf zusaetzlich Mitarbeiter anlegen, aktualisieren und loeschen.          |

### Login

`POST /api/auth/login` prueft Credentials und liefert das Profil zurueck.

```bash
curl -X POST http://localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"alex@example.com","passwort":"Geheim1234"}'
```

Antwort bei Erfolg: `200` mit `MitarbeiterResponse` (ohne Passwort/Hash).
Bei falschem Passwort oder unbekannter E-Mail: `401`.

Fuer Folge-Requests muss der Client den Basic-Auth-Header mitsenden, z.B.
`curl -u 'alex@example.com:Geheim1234' http://localhost:8081/api/urlaubsantraege`.

### Registrierung von Fuehrungskraeften

`POST /api/auth/register` legt einen neuen `FUEHRUNGSKRAFT`-Account an.
Der Endpoint ist anonym erreichbar, erwartet aber einen **Invite-Code** im Body.
Der Server vergleicht ihn gegen die Property `app.fuehrungskraft.invite-code`
(Env-Variable `APP_FUEHRUNGSKRAFT_INVITE_CODE`).

Ohne konfigurierten Code ist die Registrierung deaktiviert (`403`).

```bash
curl -X POST http://localhost:8081/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "id":"FK-100","vorname":"Alex","nachname":"Anon",
    "email":"alex@example.com","passwort":"Geheim1234",
    "bundesland":"NW","inviteCode":"<dein-invite-code>"
  }'
```

### Offene Einladungscodes abrufen

`GET /api/fuehrungskraft-einladungen/offen`

- Nur für angemeldete Nutzer mit Rolle `FUEHRUNGSKRAFT`.
- Liefert alle Einladungscodes, die:
  - noch nicht eingelöst (`eingeloest = false`) und
  - noch nicht abgelaufen (`gueltigBis > jetzt`) sind.

#### Einladungscode (Sicherheit & Gültigkeit)

- Einladungscodes sind **5-stellig** und bestehen aus Großbuchstaben und Ziffern
  (ohne leicht verwechselbare Zeichen wie `0/O` oder `1/I`).
- Jeder Einladungscode ist ab Erstellungszeitpunkt **24 Stunden gültig**.
- Abgelaufene oder bereits eingelöste Codes führen zu einer 4xx-Fehlermeldung:
  - unbekannter Code → `EinladungUngueltigException`
  - bereits verwendeter Code → `EinladungVerwendetException`
  - Code abgelaufen → `EinladungAbgelaufenException`
  
Die Rolle wird serverseitig hartkodiert auf `FUEHRUNGSKRAFT` gesetzt — der Aufrufer kann sie nicht über das Request-Body steuern.

### Mitarbeiter anlegen

`POST /api/mitarbeiter` legt einen Account mit Rolle `MITARBEITER` an. Es ist erforderlich:

- **Authentifizierung als `FUEHRUNGSKRAFT`** (sonst `403`).
- **Rolle im Request = `MITARBEITER`** (anderer Wert -> `400`; Fuehrungskraefte registrieren sich ueber `/api/auth/register`).
- Mindestpasswortlaenge **8 Zeichen**.

```bash
curl -u 'alex@example.com:Geheim1234' \
  -H "Content-Type: application/json" \
  -X POST http://localhost:8081/api/mitarbeiter \
  -d '{
    "id":"MA-100","vorname":"Mira","nachname":"Mit",
    "email":"mira@example.com","passwort":"Mira12345",
    "rolle":"MITARBEITER","bundesland":"NW"
  }'
```

Das vergebene Passwort gilt als **Initial-Passwort**: die Response enthaelt `"passwortAenderungErforderlich": true` und der MA kann **keine** anderen Endpoints aufrufen, bis er ueber `/api/auth/change-password` (siehe unten) ein neues Passwort gesetzt hat. Dieses Verhalten greift auch, wenn eine FK das Passwort eines bestehenden MA ueber `PUT /api/mitarbeiter/{id}` zuruecksetzt.

### Passwortwechsel (Initial-Passwort aendern)

`POST /api/auth/change-password` ersetzt das Passwort des aktuell angemeldeten Benutzers und loescht das Flag `passwortAenderungErforderlich`.

```bash
curl -u 'carl@example.com:InitMA1234' \
  -H "Content-Type: application/json" \
  -X POST http://localhost:8081/api/auth/change-password \
  -d '{"altesPasswort":"InitMA1234","neuesPasswort":"CarlNeu2026"}'
```

Reaktionen:

| Status | Bedingung                                                              |
| ------ | ---------------------------------------------------------------------- |
| `200`  | Erfolg; Response enthaelt das Profil mit `passwortAenderungErforderlich: false`. |
| `400`  | Altes Passwort falsch ODER neues Passwort identisch zum alten ODER kuerzer als 8 Zeichen. |
| `401`  | Nicht angemeldet.                                                      |

Solange das Flag gesetzt ist, gilt:

- Konto wird intern auf eine spezielle Rolle `PASSWORT_AENDERUNG_ERFORDERLICH` reduziert.
- Alle Endpoints **ausser** `POST /api/auth/change-password`, `POST /api/auth/login`, `POST /api/auth/register`, `GET /api/health` und Swagger liefern `403`.
- Self-registrierte Fuehrungskraefte und die initiale Bootstrap-Fuehrungskraft sind hiervon **nicht** betroffen (Passwort selbst gewaehlt).

### Initiale Fuehrungskraft (Bootstrap)

Damit die App in einer leeren DB nutzbar ist, legt der `FuehrungskraftInitializer` beim Start eine
initiale Fuehrungskraft an — aber **nur**, wenn die Tabelle leer ist *und* ein Passwort konfiguriert ist:

| Property                          | Env-Variable                       | Default                  |
| --------------------------------- | ---------------------------------- | ------------------------ |
| `app.fuehrungskraft.id`           | `APP_FUEHRUNGSKRAFT_ID`            | `FK-001`                 |
| `app.fuehrungskraft.email`        | `APP_FUEHRUNGSKRAFT_EMAIL`         | `fuehrungskraft@local`   |
| `app.fuehrungskraft.password`     | `APP_FUEHRUNGSKRAFT_PASSWORD`      | *(leer = kein Bootstrap)* |
| `app.fuehrungskraft.invite-code`  | `APP_FUEHRUNGSKRAFT_INVITE_CODE`   | *(leer = Register aus)*  |

Empfohlener Start (lokal):

```bash
export APP_FUEHRUNGSKRAFT_PASSWORD="<sicheres-passwort>"
export APP_FUEHRUNGSKRAFT_INVITE_CODE="<langer-zufallsstring>"
./gradlew bootRun
```

In PowerShell:

```powershell
$env:APP_FUEHRUNGSKRAFT_PASSWORD = "<sicheres-passwort>"
$env:APP_FUEHRUNGSKRAFT_INVITE_CODE = "<langer-zufallsstring>"
.\gradlew bootRun
```

## Feiertags-Seed 2026

- In `src/main/resources/data.sql` sind bundesweite gesetzliche Feiertage fuer 2026 hinterlegt.
- Diese Daten werden beim App-Start automatisch eingespielt (`spring.sql.init.mode=always`).

## PostgreSQL-Seed (idempotent)

- Fuer produktionsnaehere Setups gibt es `src/main/resources/data-postgresql.sql`.
- Das Script nutzt `ON CONFLICT (id) DO UPDATE` und ist damit idempotent.
- Enthalten sind bundesweite und bundeslandspezifische Feiertage fuer 2026.
- Aktivierung ueber Profil `postgresql` (siehe `src/main/resources/application-postgresql.yml`).

Start mit PostgreSQL-Profil:

```bash
./gradlew bootRun --args='--spring.profiles.active=postgresql'
```

## Tests & Qualitätssicherung

```bash
./gradlew test
```
- Integrationstests unter src/test/java/com/mmr/controller decken die wichtigsten REST-Endpunkte ab.
- Testreports:
  - XML: build/test-results/test 
  - HTML: build/reports/tests/test/index.html

## Docker Compose (App + PostgreSQL)

Die Dateien `Dockerfile`, `docker-compose.yml` und `.dockerignore` sind fuer den Container-Start enthalten.

Starten:

```bash
docker compose up --build
```

Stoppen (inkl. Netzwerk, ohne Datenverlust im Volume):

```bash
docker compose down
```

Neu starten mit leerer DB (Volume loeschen):

```bash
docker compose down -v
docker compose up --build
```

Die API ist danach unter `http://localhost:58080` erreichbar.

Die Swagger UI ist unter `http://localhost:58081` erreichbar.

Direkt zum OpenAPI-JSON: `http://localhost:58080/v3/api-docs`.

PostgreSQL ist von Host-Seite unter `localhost:55432` erreichbar (Container-Port bleibt `5432`).

## Docker Compose Override (Dev)

`docker-compose.override.yml` wird von `docker compose` automatisch mitgeladen.

Aktuell setzt es zusaetzlich fuer die App:

- `SPRING_JPA_SHOW_SQL=true`
- `LOGGING_LEVEL_ORG_HIBERNATE_SQL=DEBUG`
- `LOGGING_LEVEL_ORG_HIBERNATE_ORM_JDBC_BIND=TRACE`

## Docker Task-Skript

Fuer wiederkehrende Befehle gibt es `scripts/compose.sh`.

```bash
./scripts/compose.sh up
./scripts/compose.sh up-db
./scripts/compose.sh logs
./scripts/compose.sh logs-app
./scripts/compose.sh logs-db
./scripts/compose.sh status
./scripts/compose.sh health
./scripts/compose.sh open
./scripts/compose.sh swagger
./scripts/compose.sh swagger-docs
./scripts/compose.sh restart app
./scripts/compose.sh restart db
./scripts/compose.sh down
./scripts/compose.sh reset
```

Hilfe anzeigen:

```bash
./scripts/compose.sh help
```

## Docker Task-Skript (PowerShell)

Alternativ kannst du dieselben Befehle nativ in PowerShell nutzen:

### Default-Ports

- Lokaler Start (`bootRun`): `http://localhost:8081`
- Docker Compose:
    - API: `http://localhost:58080`
    - Swagger UI: `http://localhost:58081`
    - PostgreSQL: `localhost:55432` (Container-Port `5432`)

```powershell
.\scripts\compose.ps1 up
.\scripts\compose.ps1 up-db
.\scripts\compose.ps1 logs
.\scripts\compose.ps1 logs-app
.\scripts\compose.ps1 logs-db
.\scripts\compose.ps1 status
.\scripts\compose.ps1 health
.\scripts\compose.ps1 open
.\scripts\compose.ps1 swagger
.\scripts\compose.ps1 swagger-docs
.\scripts\compose.ps1 restart app
.\scripts\compose.ps1 restart db
.\scripts\compose.ps1 down
.\scripts\compose.ps1 reset
```

Konfiguration pruefen:

```powershell
.\scripts\compose.ps1 config
```

## CI/CD (GitHub Actions)

Drei Workflows sind unter `.github/workflows/` definiert:

| Workflow | Trigger | Aufgabe |
|---|---|---|
| `ci.yml` | Push/PR auf `main`, `develop`, `feature/**` | Build + Tests + Artefakte |
| `docker.yml` | Push auf `main`/`develop` nach CI | Docker-Image → GHCR |
| `release.yml` | Tag `v*.*.*` | Release-Image + GitHub Release |

### Erster Release

```bash
git tag v1.0.0
git push origin v1.0.0
```

Das Docker-Image wird danach unter folgendem Namen verfuegbar sein:

```
ghcr.io/MailenMergalRibeaux/urlaubsplaner:v1.0.0
ghcr.io/MailenMergalRibeaux/urlaubsplaner:latest
```

### GitHub-Pakete sichtbar machen

Das Image wird automatisch als Package am Repository veroeffentlicht.  
Sichtbarkeit: **Settings → Packages → Change visibility → Public**.

> Ersetze `YOUR_ORG` in `README.md` und den Badges durch deinen GitHub-Nutzernamen oder deine Organisation.

=======
# urlaubsplaner
