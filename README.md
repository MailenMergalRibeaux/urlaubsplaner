# Urlaubsplaner (Spring Boot, Java 21)

[![CI](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/ci.yml/badge.svg)](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/ci.yml)
[![Docker](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/docker.yml/badge.svg)](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/docker.yml)
[![Release](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/release.yml/badge.svg)](https://github.com/MailenMergalRibeaux/urlaubsplaner/actions/workflows/release.yml)

Lokales Grundgeruest fuer eine Urlaubsplaner-API mit Spring Boot, JPA, Security und PostgreSQL.

---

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
  - Spring Boot 3.5.0 (Web, Data JPA, Validation, Security)
  - springdoc-openapi (Swagger UI)  
    `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.17`
- **Datenbanken:**
  - H2 (In-Memory, Default für lokale Entwicklung und Tests)
  - PostgreSQL (für produktionsnähere Setups und Docker)
- **Build-Tool:** Gradle (Kotlin DSL)
- **Sonstiges:**
  - Lombok (nur im main-Code als compileOnly/annotationProcessor)
  - Spring Boot DevTools (Entwicklerkomfort)
  - GitHub Actions (CI/CD)
  - Docker & Docker Compose
  - Explizites Versions-Pinning für `commons-lang3` (3.20.0, Mitigation CVE-2025-48924)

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

- **`AuthController` (`/api/auth/...`)**
  - `POST /api/auth/login`
    - Authentifiziert per E-Mail + Passwort über den `AuthenticationManager`.
    - Bei Erfolg wird das `Mitarbeiter`‑Profil (ohne Passwort) als `MitarbeiterResponse` zurückgegeben.
    - Bei falschen Credentials wird eine `BadCredentialsException` mit der Meldung „Ungueltige Anmeldedaten“ geworfen.
  - `POST /api/auth/register`
    - Registrierung einer neuen `FUEHRUNGSKRAFT` auf Basis eines gültigen Einladungscodes.
    - Ein Einladungs-Code ist Pflicht; ohne oder mit leerem Code wird `AccessDeniedException` („Registrierung als Führungskraft ist nur mit Einladungscode möglich.“) geworfen.
    - Die eigentliche Registrierung läuft über `FuehrungskraftService.registriereFuehrungskraftMitEinladung(...)` und ist so implementiert, dass Einladung und Registrierung in einem konsistenten Schritt erfolgen.
  - `POST /api/auth/change-password`
    - Ändert das Passwort des *aktuell angemeldeten* Benutzers.
    - Die E-Mail wird aus dem `Authentication`‑Principal gelesen (`UserDetails.getUsername()`), dann delegiert der Controller an `MitarbeiterService.aenderePasswort(...)`.
    - Liefert anschließend das aktualisierte `MitarbeiterResponse` des angemeldeten Nutzers zurück.
- 
- **`MitarbeiterController` (`/api/mitarbeiter/...`)**

  Verwaltet Mitarbeitende (CRUD) und bietet Filterung nach Vorgesetztem.

  - `POST /api/mitarbeiter`
    - Legt einen neuen Mitarbeiter an.
    - Request-Body: `MitarbeiterRequest` (inkl. ID, Name, E-Mail, Bundesland, Rolle, Passwort etc.).
    - Antwort: `201 Created` mit `MitarbeiterResponse`.
    - Delegiert an `MitarbeiterService.anlegen(...)`.

  - `GET /api/mitarbeiter`
    - Liefert eine Liste aller Mitarbeitenden.
    - Optionaler Query-Parameter:
      - `vorgesetzterMitarbeiterId` → filtert die Mitarbeitenden, deren `vorgesetzter` dieser Mitarbeiter ist.
    - Wenn `vorgesetzterMitarbeiterId` gesetzt ist, wird `MitarbeiterService.findByVorgesetzter(...)` aufgerufen, sonst `MitarbeiterService.findAll()`.

  - `GET /api/mitarbeiter/{id}`
    - Liefert einen einzelnen Mitarbeiter anhand seiner ID.
    - Antwort: `200 OK` mit `MitarbeiterResponse`.
    - Bei unbekannter ID wird eine passende Domain-Exception (z. B. `MitarbeiterNotFoundException`) geworfen, die vom `GlobalExceptionHandler` gemappt wird.

  - `PUT /api/mitarbeiter/{id}`
    - Aktualisiert einen bestehenden Mitarbeiter.
    - Request-Body: `MitarbeiterRequest`.
    - Antwort: `200 OK` mit aktualisiertem `MitarbeiterResponse`.
    - Delegiert an `MitarbeiterService.aktualisieren(id, request)`.

  - `DELETE /api/mitarbeiter/{id}`
    - Löscht einen Mitarbeiter anhand seiner ID.
    - Antwort: `204 No Content` bei Erfolg.
    - Delegiert an `MitarbeiterService.loeschen(id)`.

- **`UrlaubsAntragController` (`/api/urlaubsantraege/...`)**

  Verwaltet Urlaubsanträge (CRUD + Statuswechsel) und bietet Filtermöglichkeiten.

  - `POST /api/urlaubsantraege`
    - Legt einen neuen Urlaubsantrag an.
    - Request-Body: `UrlaubsAntragRequest` (z. B. Mitarbeiter-ID, Zeitraum, Urlaubsart).
    - Antwort: `201 Created` mit `UrlaubsAntragResponse`.
    - Delegiert an `UrlaubsAntragService.erstellen(...)`, der u. a. Zeitraum und verfügbare Urlaubstage prüft und bei Verstößen fachliche Exceptions wirft (z. B. `NichtGenugUrlaubstageException`, `UngueltigerZeitraumException`).

  - `GET /api/urlaubsantraege`
    - Liefert eine Liste von Urlaubsanträgen.
    - Optionale Query-Parameter:
      - `mitarbeiterId` → filtert nach Anträgen eines bestimmten Mitarbeiters (`UrlaubsAntragService.findByMitarbeiter(...)`).
      - `status` → filtert nach Status (`AntragStatus`, z. B. `BEANTRAGT`, `GENEHMIGT`, `ABGELEHNT`) via `UrlaubsAntragService.findByStatus(...)`.
    - Ohne Parameter wird `UrlaubsAntragService.findAll()` aufgerufen.

  - `GET /api/urlaubsantraege/{id}`
    - Liefert einen einzelnen Urlaubsantrag anhand seiner ID (`Long`).
    - Antwort: `200 OK` mit `UrlaubsAntragResponse`.
    - Bei unbekannter ID wird eine passende Domain-Exception (z. B. `UrlaubsAntragNotFoundException`) geworfen, die vom `GlobalExceptionHandler` gemappt wird.

  - `PUT /api/urlaubsantraege/{id}`
    - Aktualisiert einen bestehenden Urlaubsantrag vollständig.
    - Request-Body: `UrlaubsAntragRequest`.
    - Antwort: `200 OK` mit aktualisiertem `UrlaubsAntragResponse`.
    - Delegiert an `UrlaubsAntragService.aktualisieren(id, request)`.

  - `PATCH /api/urlaubsantraege/{id}/status`
    - Aktualisiert nur den Status eines Urlaubsantrags (z. B. von `BEANTRAGT` zu `GENEHMIGT` oder `ABGELEHNT`).
    - Request-Body: `StatusUpdateRequest` (enthält den Ziel-Status).
    - Antwort: `200 OK` mit `UrlaubsAntragResponse` im neuen Status.
    - Delegiert an `UrlaubsAntragService.statusAktualisieren(id, request)`, wo die fachliche Statuslogik liegt (z. B. erlaubte Übergänge, Anpassung des Urlaubskontos).

  - `DELETE /api/urlaubsantraege/{id}`
    - Löscht einen Urlaubsantrag anhand seiner ID.
    - Antwort: `204 No Content` bei Erfolg.
    - Delegiert an `UrlaubsAntragService.loeschen(id)`.

- **`UrlaubskontoController` (`/api/urlaubskonten/...`)**

  Verwaltet Urlaubskonten (Jahresurlaubs-Kontingente) pro Mitarbeiter.

  - `POST /api/urlaubskonten`
    - Legt ein neues Urlaubskonto an (typischerweise für ein bestimmtes Jahr).
    - Request-Body: `UrlaubskontoRequest` (z. B. Mitarbeiter-ID, Jahr, Gesamttage).
    - Antwort: `201 Created` mit `UrlaubskontoResponse`.
    - Delegiert an `UrlaubskontoService.anlegen(...)`.

  - `GET /api/urlaubskonten`
    - Liefert alle Urlaubskonten eines bestimmten Mitarbeiters.
    - Pflicht-Query-Parameter:
      - `mitarbeiterId` → ID des Mitarbeiters.
    - Antwort: Liste von `UrlaubskontoResponse`.
    - Delegiert an `UrlaubskontoService.findByMitarbeiter(mitarbeiterId)`.

  - `GET /api/urlaubskonten/{mitarbeiterId}/{jahr}`
    - Liefert das Urlaubskonto eines bestimmten Mitarbeiters für ein bestimmtes Jahr.
    - Pfadvariablen:
      - `mitarbeiterId` (String)
      - `jahr` (int)
    - Antwort: `200 OK` mit `UrlaubskontoResponse`.
    - Delegiert an `UrlaubskontoService.findByMitarbeiterUndJahr(mitarbeiterId, jahr)`.

  - `PATCH /api/urlaubskonten/{mitarbeiterId}/{jahr}/gesamttage`
    - Aktualisiert die Gesamtanzahl der Urlaubstage für ein bestimmtes Urlaubskonto (z. B. wenn der Jahresurlaub angepasst wird).
    - Pfadvariablen:
      - `mitarbeiterId` (String)
      - `jahr` (int)
    - Query-Parameter:
      - `gesamtTage` (int) → neue Gesamtanzahl der Urlaubstage.
    - Antwort: `200 OK` mit aktualisiertem `UrlaubskontoResponse`.
    - Delegiert an `UrlaubskontoService.gesamtTageAktualisieren(mitarbeiterId, jahr, gesamtTage)`.

- **`FeiertagController` (`/api/feiertage/...`)**

  Verwaltet öffentliche Feiertage und stellt Abfragen nach Zeitraum und Bundesland bereit.

  - `POST /api/feiertage`
    - Legt einen neuen Feiertag an.
    - Request-Body: `FeiertagRequest` (z. B. Datum, Name, optionales `Bundesland`).
    - Antwort: `201 Created` mit `FeiertagResponse`.
    - Delegiert an `FeiertagService.anlegen(...)`.

  - `GET /api/feiertage`
    - Liefert alle gespeicherten Feiertage (bundesweit + bundeslandspezifisch).
    - Antwort: Liste von `FeiertagResponse`.
    - Delegiert an `FeiertagService.findAll()`.

  - `GET /api/feiertage/zeitraum-bundesland`
    - Liefert Feiertage in einem gegebenen Zeitraum **und** für ein bestimmtes Bundesland.
    - Query-Parameter:
      - `von` – Startdatum (ISO-Format `yyyy-MM-dd`, z. B. `2026-01-01`)
      - `bis` – Enddatum (ISO-Format `yyyy-MM-dd`)
      - `bundesland` – Enum `Bundesland` (z. B. `NW`, `BY`, …)
    - Antwort: Liste von `FeiertagResponse`.
    - Delegiert an `FeiertagService.findByZeitraumUndBundesland(von, bis, bundesland)`.

  - `GET /api/feiertage/zeitraum`
    - Liefert Feiertage in einem gegebenen Zeitraum, **unabhängig vom Bundesland** (typisch bundesweite Feiertage oder alle).
    - Query-Parameter:
      - `von` – Startdatum (ISO)
      - `bis` – Enddatum (ISO)
    - Antwort: Liste von `FeiertagResponse`.
    - Delegiert an `FeiertagService.findByZeitraum(von, bis)`.

  - `DELETE /api/feiertage/{id}`
    - Löscht einen Feiertag anhand seiner ID (`Long`).
    - Antwort: `204 No Content` bei Erfolg.
    - Delegiert an `FeiertagService.loeschen(id)`.

- **`FuehrungskraftController` (`/api/fuehrungskraft/...`)**

  Stellt Funktionen bereit, mit denen bestehende Führungskräfte neue Führungskräfte per Einladungscode anlegen können.

  - `GET /api/fuehrungskraft/einladungen`
    - Liefert alle **offenen Einladungscodes** für Führungskräfte.
    - Nur für Nutzer mit Rolle `FUEHRUNGSKRAFT` erlaubt (`@PreAuthorize("hasRole('FUEHRUNGSKRAFT')")`).
    - Antwort: Liste von `FuehrungskraftEinladungResponse`.
    - Delegiert an `FuehrungskraftService.getOffeneEinladungen()`.

  - `POST /api/fuehrungskraft/invite`
    - Erzeugt eine neue Einladung für eine Führungskraft.
    - Die aufrufende Person wird aus dem `Authentication`‑Objekt ermittelt (`UserDetails.getUsername()` → E-Mail).
    - Der aufrufende Mitarbeiter wird über `MitarbeiterService.findByEmail(...)` geladen.
    - Es wird geprüft, dass `rolle == FUEHRUNGSKRAFT`. Falls nicht, wird eine `AccessDeniedException` mit der Meldung  
      „Nur Führungskräfte können andere Führungskräfte erzeugen.“ geworfen.
    - Bei Erfolg wird über `FuehrungskraftService.createEinladung(einladender.id())` eine neue Einladung erzeugt.
    - Antwort: `InviteCodeResponse` mit dem generierten Einladungs-Code.

- **`HealthController` (`/api/health`)**

  Stellt einen einfachen Health-Endpoint bereit, um den Status der Anwendung abzufragen.

  - `GET /api/health`
    - Antwort: `HealthResponse` mit Basisinformationen zum Systemzustand (z. B. Status, Service-Name, Timestamp).
    - Delegiert an `HealthService.getHealth()`.
    - Typischerweise ohne Authentifizierung erreichbar, um einfache Liveness-/Readiness-Checks (z. B. durch Docker, Kubernetes oder Monitoring) zu ermöglichen.

Charakteristika:

- Nutzt DTOs aus `com.mmr.dto` (Request/Response-Objekte).
- Führt nur leichte Validierung durch (z. B. Bean Validation).
- Delegiert Geschäftslogik konsequent an Services.

**Service (Geschaeftslogik)**  
Kapselt die zentrale Geschäftslogik:

- **MitarbeiterService**
  - Anlegen und Verwalten von Mitarbeitenden.
  - Sicherstellen der korrekten Rolle (z. B. Mitarbeiter vs. Führungskraft).
  - Setzen des Flags `passwortAenderungErforderlich` bei Initialpasswörtern.
- **UrlaubsAntragService**
  - Validierung von Anträgen (Zeiträume, Plausibilität).
  - Prüfung der Verfügbarkeit im Urlaubskonto.
  - Statuswechsel (z. B. von BEANTRAGT zu GENEHMIGT/ABGELEHNT).
  - Werfen fachlicher Exceptions (z. B. `NichtGenugUrlaubstageException`, `UngueltigerZeitraumException`).
- **UrlaubskontoService**
  - Verwaltung der Urlaubskonten.
  - Anpassung der verfügbaren Urlaubstage bei genehmigten/abgelehnten Anträgen.
- **FeiertagService**
  - Verwaltung von `OeffentlicherFeiertag`.
  - Grundlage für Berechnungen über Arbeitstage vs. Feiertage.
- **FuehrungskraftService**
  - Verwaltung von Einladungscodes (gültig, abgelaufen, bereits genutzt).
  - Bereitstellen der Einladungs-API für Führungskräfte (Einladungen anlegen, offene Einladungen einsehen).
  - Steuerung, wann / wie sich neue Führungskräfte registrieren dürfen (z. B. Einladungslogik für `/api/fuehrungskraft/register`).
- **MitarbeiterUserDetailsService**
  - Adapter zwischen Mitarbeiter-Domäne und Spring Security (`UserDetailsService`).
  - Übersetzt Rollen (`Rolle`) in Spring-Security-Authorities.
- **HealthService**
  - Liefert Metadaten zum Systemstatus für `HealthController`.

**Repository (Datenzugriff)**  
Zugriff auf die Datenbank (typischerweise via Spring Data JPA):

- `MitarbeiterRepository`
- `UrlaubsAntragRepository`
- `UrlaubskontoRepository`
- `OeffentlicherFeiertagRepository`
- `FuehrungskraftEinladungRepository`

**Domain (Entitaeten, Enums)**  
Modelliert die Domäne (`Mitarbeiter`, `Urlaubskonto`, `UrlaubsAntrag`, `OeffentlicherFeiertag`, `FuehrungskraftEinladung` und zugehörige Enums).

**Konfigurations- & Infrastruktur-Schicht (`com.mmr.config`)**

- **SecurityConfig**
  - Konfiguration von Spring Security (HTTP Basic, Endpoint-Schutz, Rollen).
  - Konfiguriert, welche Pfade anonym erreichbar sind (z. B. `/api/health`, Login, Register, Swagger).
- **GlobalExceptionHandler**
  - Fängt Exceptions (inkl. fachliche Exceptions wie `NichtGenugUrlaubstageException`) ab.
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
  Geschäftslogik, z. B. Passwortwechsel, Rollen-/Rechteprüfung, Verwaltung von Mitarbeiter- und Führungskraftkonten, Einladungslogik, Validierung von Urlaubszeiträumen und Urlaubstagen.

- `com.mmr.repository`  
  Spring-Data-Repositories für Mitarbeitende, Urlaubskonten, Urlaubsanträge, Feiertage und Einladungen.

- `com.mmr.domain`  
  Domänenobjekte (Entitäten) und Enums wie `Mitarbeiter`, `Urlaubskonto`, `UrlaubsAntrag`,
  `Rolle`, `AntragStatus`, `Urlaubsart`, `Bundesland`, `OeffentlicherFeiertag`, `FuehrungskraftEinladung`.

- `com.mmr.dto`  
  Request- und Response-DTOs für die REST-API (z. B. Login, Mitarbeiter, Urlaubsantrag, Urlaubskonto, Auth-Responses).

---

## Konfiguration & Profile

Lokale DB-Defaults (`src/main/resources/application.yml`):

- URL: `jdbc:postgresql://localhost:5432/urlaubsplaner`
- Benutzer: `postgres`
- Passwort: `postgres`
- Zeitzone: `Europe/Berlin`

Profile:

- `default`: nutzt PostgreSQL-Defaults aus `application.yml`.
- `postgresql`: nutzt `application-postgresql.yml` (idempotente Seeds aus `data-postgresql.sql`).
- `docker`: nutzt `application-docker.yml` (für Docker Compose).
- `test`: nutzt `application-test.yml` H2 In-Memory DB mit Testdaten aus `data-test.sql`.

Beispiel Start mit PostgreSQL-Profil:

```bash
./gradlew bootRun --args='--spring.profiles.active=postgresql'
```

## Docker & Docker Compose

Die Dateien `Dockerfile`, `docker-compose.yml` und `.dockerignore` sind fuer den Container-Start enthalten.

### Services in docker-compose.yml

- **db**
  - Image: `postgres:16-alpine`
  - DB-Name: `urlaubsplaner`
  - User/Passwort: `postgres` / `postgres`
  - Port-Mapping: `55432:5432` (Host: 55432 → Container: 5432)
  - Persistente Daten im Volume `postgres_data`
  - Healthcheck via `pg_isready -U postgres -d urlaubsplaner`

- **app**
  - Baut aus dem lokalen Projekt (`build.context: .`, `Dockerfile`).
  - Wartet auf gesunden `db`‑Service (`depends_on` mit `service_healthy`).
  - Aktives Spring-Profil: `docker`
  - Environment:
    - `DB_URL=jdbc:postgresql://db:5432/urlaubsplaner`
    - `DB_USERNAME=postgres`
    - `DB_PASSWORD=postgres`
    - `SERVER_PORT=8080`
    - `APP_FUEHRUNGSKRAFT_PASSWORD` (Bootstrap-Passwort, siehe unten)
    - `APP_FUEHRUNGSKRAFT_INVITE_CODE` (Self-Registration-Code)
  - Port-Mapping: `58080:8080` (Host: 58080 → Container: 8080)

- **swagger-ui**
  - Image: `swaggerapi/swagger-ui:v5.17.14`
  - Zeigt die OpenAPI-Spezifikation der `app` an.
  - Environment:
    - `URL=http://localhost:58080/v3/api-docs`
      - Wichtig: Das ist die URL, die der **Browser** aufruft (Host-Port).
  - Port-Mapping: `58081:8080` (Host: 58081 → Container: 8080)

### Environment-Variablen im Docker-Setup

Im `app`-Service sind folgende Variablen relevant:

- `SPRING_PROFILES_ACTIVE=docker`
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`  
  → werden vom `docker`‑Profil genutzt, um auf den `db`‑Container zuzugreifen.
- `SERVER_PORT=8080`  
  → interner Port im App-Container (Host-Port ist 58080).
- `APP_FUEHRUNGSKRAFT_PASSWORD`  
  → Passwort fuer die initiale Fuehrungskraft (Bootstrap).  
  → In `docker-compose.yml` aktuell mit Default: `Initial1234`.
- `APP_FUEHRUNGSKRAFT_INVITE_CODE`  
  → Invite-Code fuer Self-Registration von Fuehrungskraeften.  
  → In `docker-compose.yml` aktuell mit Default: `CHANGE-ME-INVITE-2026`.

**Hinweis:**  
In Produktion sollten `APP_FUEHRUNGSKRAFT_PASSWORD` und `APP_FUEHRUNGSKRAFT_INVITE_CODE`
**nicht** hart im Compose-File stehen, sondern z. B. aus einer `.env`‑Datei oder einem
Secret-Store kommen.

Beispiel `.env`:

```env
APP_FUEHRUNGSKRAFT_PASSWORD=EinSicheresPasswort2026!
APP_FUEHRUNGSKRAFT_INVITE_CODE=RANDOM-LANGER-INVITE-CODE
```
