# Signal Dispatch

**A portfolio-ready notification dispatch engine** built around a Spring Boot API. It demonstrates how a small, stable application core can support multiple delivery channels through dependency injection and a shared sender contract.

> Every included sender runs in demo mode. A successful result means the dispatch preview was prepared and stored; it does not mean an email, text, Slack message, or WhatsApp message was delivered.

## Product preview

The desktop app includes an analytics dashboard, notification composer, channel controls, searchable history, and an interactive SOLID architecture walkthrough.

![Signal Dispatch dashboard](screenshots/dashboard-demo.png)

## Highlights

- **Extensible dispatch core:** `NotificationService` routes through `NotificationSenderRegistry` and has no channel-specific branches.
- **Four working demo channels:** Email, SMS, Slack, and WhatsApp. Each uses the same sender contract and can be enabled, paused, or configured to fail for testing.
- **Durable local state:** H2 stores sample history and channel controls. A PostgreSQL Docker profile is included for a production-style setup.
- **Useful API:** dispatch, history, analytics, channel controls, health, and an OpenAPI 3 document.
- **Application boundary:** the desktop workspace uses a limited local API connection, keeping dispatch behavior in the backend.
- **Showcase UI:** responsive dashboard charts, readable contrast, animated screen changes and metric counts, history search, and a visual walkthrough of the extension point.

## Stack

| Area | Technology |
| --- | --- |
| API and domain | Java 21, Spring Boot 3.5, Spring Web, Validation, Spring Data JPA |
| Demo database | H2 file database; PostgreSQL-ready configuration |
| Tests | JUnit 5, Mockito, Spring Boot Test, MockMvc |

## Run locally

### Prerequisites

- Java 21
- Maven 3.9+
- Node.js 20
- npm

### 1. Start the API

From the `backend` directory:

```bash
mvn spring-boot:run
```

The API listens on `http://localhost:8080`. On a fresh H2 database, the app seeds a sample week with 1,248 demo attempts. H2 files are stored in `backend/data/` and ignored by Git.

### 2. Start the desktop app

In a second terminal, from the `desktop` directory:

```bash
npm install
npm run start:desktop
```

The desktop workspace starts with the API at `http://127.0.0.1:8080` by default. Set `NOTIFICATION_API_URL` before launch to use another backend URL.

For a browser preview, run `npm run dev` instead. Requests are routed to the local backend.

For Windows PowerShell, `npm.cmd install` and `npm.cmd run start:desktop` work when script execution policy blocks `npm.ps1`.

### Production-style desktop build

```bash
cd desktop
npm install
npm run build
npm run desktop
```

`npm run build` prepares the desktop app files in `desktop/dist/`.


## Run with PostgreSQL

From the project root:

```bash
docker compose up --build
```

This starts PostgreSQL and the backend. The desktop app can then use its normal development command. Local compose credentials are demo-only; replace them before using this configuration anywhere shared.

## Verify

```bash
cd backend
mvn test
```

```bash
cd desktop
npm install
npm run build
```

The backend suite covers sender behavior, registry lookup, service persistence and failures, the REST API, validation, channel controls, OpenAPI output, and the Open/Closed Principle extension test.

## API overview

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `GET` | `/api/health` | Backend health |
| `POST` | `/api/notifications/send` | Create a demo dispatch attempt |
| `GET` | `/api/notifications` | List history; accepts `q`, `channel`, and `status` filters |
| `GET` | `/api/notifications/{id}` | Read one history record |
| `GET` | `/api/notifications/stats` | Dashboard metrics and seven-day activity |
| `GET` | `/api/notifications/channels` | Registered channel status |
| `PUT` | `/api/notifications/channels/{channel}/config` | Change enabled and simulated-failure controls |
| `GET` | `/v3/api-docs` | OpenAPI 3.0.3 JSON document |

The `POST` body uses a channel (`EMAIL`, `SMS`, `SLACK`, or `WHATSAPP`), a recipient, a message, and an optional subject. Email requires a subject; email addresses and phone recipients are validated for the corresponding channels.

## Add a channel

1. Add the new enum value to `NotificationChannel`.
2. Implement `NotificationSender` in the infrastructure sender package.
3. Register it as a Spring component and return its channel from `getChannel()`.
4. Add provider configuration and desktop presentation if the channel should be manageable from the app.

`NotificationSenderRegistry` discovers sender components from Spring. `NotificationService` remains unchanged. The automated OCP test adds a Push sender to a registry and dispatches through the existing service.

## Project map

```text
backend/     Spring Boot API, application ports, demo senders, H2 persistence, and tests
desktop/     Desktop workspace, dashboard, notification composer, history, and charts
docs/        Architecture, SOLID decisions, and endpoint reference
screenshots/ Portfolio preview image
```

## Demo behavior

- A `SUCCESS` result means the demo sender prepared a preview.
- A simulated provider timeout creates a `FAILED` history record.
- Disabling a channel blocks new requests with HTTP `409 Conflict`.
- No provider credentials are collected or transmitted.
- Sample analytics are created only when history is empty. Clear the H2 data directory to reseed the demo dataset.

