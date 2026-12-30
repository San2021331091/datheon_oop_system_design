<p align="center">
  <img src="parking-desktop/src/main/resources/images/logo-128.png" alt="Smart Parking logo" width="96" height="96">
</p>

<h1 align="center">Smart Parking Lot Management System</h1>

<p align="center">
  A multi-floor smart parking system built as a JavaFX desktop application —
  automatic slot allocation, tickets, dynamic pricing, simulated payment on
  exit, and occupancy / revenue reports.
</p>

Spring Boot runs in **non-web mode** inside the same process as the JavaFX UI:
no web server, no port, no REST calls from the screens. The controllers call
the application services directly (the same wiring as the Task 1 Finora
banking app). The `parking-api` REST module is kept in the repository per the
specification, but it is **inactive** — the desktop app does not start it.

Vehicle categories: **Motorcycle**, **Compact Car**, **Large SUV**, and
**Electric Vehicle (EV)**. Slot categories: Motorcycle, Compact, Large, and
EV Charging. The default seed layout is 3 floors, 110 slots.

## 📸 Image Gallery

Real screenshots of the app (1280×720), taken after the responsive-layout and
logo update. Demo data is shown.

### Dashboard — live availability, revenue and ticket activity
![Dashboard](docs/screenshots/dashboard.png)

### Vehicle Entry — park a vehicle and issue a ticket
![Vehicle Entry](docs/screenshots/vehicle-entry.png)

### Vehicle Exit — check the fee, pay and drive out
![Vehicle Exit](docs/screenshots/vehicle-exit.png)

### Parking Floors — floor-wise slot map with live status
![Parking Floors](docs/screenshots/parking-floors.png)

### Ticket History — searchable, filterable ticket list
![Ticket History](docs/screenshots/ticket-history.png)

### Pricing Management — hourly rates and dynamic multipliers
![Pricing Management](docs/screenshots/pricing-management.png)

### Reports — revenue, occupancy and vehicle statistics
![Reports](docs/screenshots/reports.png)

### Settings — lot name, currency, allocation strategy, theme
![Settings](docs/screenshots/settings.png)

## Features

- **Vehicle entry** — validates the registration number (3–32 characters,
  letters/digits/hyphens, stored upper-case), rejects a vehicle that already
  has an active ticket, finds a compatible available slot with the configured
  allocation strategy, occupies it, and issues a ticket
  (`PKG-YYYY-000001` style) with the entry timestamp and a snapshot of the
  hourly rate.
- **Vehicle exit** — finds the active ticket by ticket number or registration
  number, shows a fee estimate first, calculates the final fee, records the
  payment, completes the ticket, releases the slot, and returns a receipt.
  Exit is idempotent: repeating the same `idempotencyKey` returns the original
  receipt instead of charging twice.
- **Allocation strategies** — `NEAREST` (lowest floor, then slot number),
  `BEST_FIT` (tightest-fitting slot type first, so big slots stay free for big
  vehicles), and `LOAD_BALANCED` (least-occupied floor first). The default is
  configurable in Settings and can be overridden per entry.
- **Dynamic pricing** — per-vehicle-type hourly rate with peak-hour (×1.5)
  and weekend (×1.25) multipliers, editable from the Pricing screen.
  Duration is billed in ceiling hours (minimum 1 hour), and the hourly rate is
  snapshotted onto the ticket at entry.
- **Floors & slots** — floor-wise occupancy, slot grid with status
  (Available / Occupied / Reserved / Out of Service), and taking a slot out of
  service (an occupied slot cannot be taken out of service).
- **Tickets** — active ticket list and searchable, filterable, paginated
  ticket history (search text, vehicle type, status, date range).
- **Reports** — revenue (daily / weekly / monthly), occupancy/utilization,
  and per-vehicle-type statistics, with CSV export.
- **Settings** — lot name/address, currency (default `BDT`), default
  allocation strategy, and theme.
- **Concurrency safety** — the chosen slot row is pessimistically locked and
  re-checked inside the entry transaction (with retries), optimistic locking
  (`@Version`) guards updates, and partial unique indexes enforce one active
  ticket per vehicle and per slot, so the same slot can never be handed to
  two vehicles.
- **Responsive UI** — all 8 screens were verified with no horizontal
  overflow at 920×600, 1100×690, 1280×720 and 1440×900.

Default hourly rates (BDT): Motorcycle 20, Compact Car 50, Large SUV 80,
Electric Vehicle 70 — each with peak ×1.5 and weekend ×1.25 by default.

Slot compatibility: Motorcycle → Motorcycle/Compact/Large,
Compact Car → Compact/Large, Large SUV → Large only,
Electric Vehicle → EV Charging only.

## Tech Stack

| Component | Technology |
|---|---|
| Language | Java 21 |
| Desktop UI | JavaFX 21.0.10 (Controls + FXML + CSS) |
| Backend | Spring Boot 3.5.9, non-web mode (`WebApplicationType.NONE`, same process as the UI) |
| API | REST module (`parking-api`) kept in the repo per spec, but inactive |
| Persistence | Spring Data JPA / Hibernate |
| Database | PostgreSQL (Prisma Postgres, reused from Task 1 Finora) with embedded H2 fallback |
| Migrations | Flyway |
| Build | Maven (wrapper included, Maven 3.9.11) |
| Testing | JUnit 5 + Mockito (Spring Boot Test), Testcontainers 1.21.4 |
| Time zone | `Asia/Dhaka` (application clock) |

## Architecture

Maven multi-module project, package root `com.parking`, layered with
dependency inversion (application services depend on ports; infrastructure
implements them):

```text
parking-desktop         JavaFX UI; controllers are Spring beans and call the
      |                 application services directly (background threads, the
      |                 FX thread never blocks). No web server, no port.
      v
parking-api             REST controllers + OpenAPI (kept per spec, inactive:
      |                 the desktop app does not depend on or start it)
      v
parking-application     Use-case services (entry/exit, pricing, reports, ...)
      |                 DTOs and persistence ports (interfaces)
      v
parking-infrastructure  JPA entities, Spring Data repositories, port adapters,
      |                 Flyway migrations, database selection, demo seed
      v
parking-domain          Pure domain model: Vehicle hierarchy, ParkingLot/Floor/
                        Slot/Ticket/Payment, enums, exceptions, allocation and
                        pricing strategies, factories, Money value object
```

### UML Class Diagram

![UML class diagram](docs/uml-class-diagram.png)

Business logic lives in the application/domain layers, never in JavaFX
controllers. See [docs/architecture.md](docs/architecture.md),
[docs/class-diagram.md](docs/class-diagram.md),
[docs/sequence-diagram.md](docs/sequence-diagram.md),
[docs/er-diagram.md](docs/er-diagram.md), and
[docs/api-documentation.md](docs/api-documentation.md).

## Project Structure

```text
smart-parking-system/
├── parking-domain/          Pure OOP domain model + strategies + factories
├── parking-application/     Use-case services, DTOs, persistence ports
├── parking-infrastructure/  JPA entities, repositories, Flyway, seed data
├── parking-api/             REST module (inactive, kept per spec)
├── parking-desktop/         JavaFX app (FXML, CSS, images, controllers)
├── docs/
│   ├── screenshots/         App screenshots used in the gallery above
│   ├── architecture.md      Architecture notes
│   ├── class-diagram.md     Class diagram
│   ├── er-diagram.md        ER diagram
│   ├── sequence-diagram.md  Sequence diagrams
│   ├── api-documentation.md Inactive REST API reference
│   └── image-credits.md     Photo credits (Pexels)
├── pom.xml                  Parent Maven build (5 modules)
├── mvnw / mvnw.cmd          Maven wrapper
└── Start-SmartParking.cmd.txt  Windows launcher (rename to .cmd)
```

## Database

**By default this app reuses the Task 1 Finora Prisma Postgres database.**
On startup it looks for a `DATABASE_URL`, in this order:

1. `DATABASE_URL` environment variable
2. The file named by the `PARKING_ENV_FILE` environment variable
3. `./.env` in the working directory
4. `../../task1/finora/.env` relative to the working directory
   (the Finora project's `.env`, when run from this project folder)
5. If none of the above yields a PostgreSQL URL: an **embedded H2** file
   database at `./data/smart-parking` (offline fallback, zero setup)

When a PostgreSQL URL is found, all parking tables are created by Flyway in
their **own `smart_parking` schema** inside that database, so they can never
collide with Finora's tables. Finora's data is not read or modified. If the
URL host is Prisma's pooled host, the app automatically switches to the
direct twin host, because transaction pooling breaks JDBC metadata and Flyway
migrations. SSL is required, and internet access is required whenever the
Prisma Postgres database is used.

> **Never share, commit, or paste the `.env` file or its `DATABASE_URL`
> value.** It contains the database password. The app never logs or displays
> it, and no secret values are stored in this repository. `.env` and `data/`
> are already in `.gitignore`; see `.env.example` for the variable names only.

Note the H2 fallback is only used when no `.env`/`DATABASE_URL` is found at
all. If a `.env` is found but the database is unreachable (e.g. no internet),
startup fails rather than silently switching databases — fix the connection
or remove/rename the `.env` to run fully offline on H2.

## Running the App

Prerequisites: **JDK 21** (JavaFX and Maven come through the build; the Maven
wrapper downloads Maven 3.9.11 on first use, so the first build needs
internet).

On Windows, from the project root:

```powershell
cd E:\datheon_oop_system_design\task4\smart-parking-system
.\mvnw.cmd install -DskipTests
.\mvnw.cmd -pl parking-desktop javafx:run
```

If the wrapper file arrived as `mvnw.cmd.txt`, rename it to `mvnw.cmd` first
(remove the `.txt`). Spring starts in non-web mode (no server, no port) and
the JavaFX window opens.

### Windows launcher

`Start-SmartParking.cmd.txt` in the project root is a ready-made launcher.
Because some sync tools block writing `.cmd` files directly, it is delivered
with a `.txt` suffix: **rename it to `Start-SmartParking.cmd`** (remove the
`.txt`), then double-click it. It points `PARKING_ENV_FILE` at the Task 1
Finora `.env` if that file exists, and runs the desktop app with the Maven
wrapper.

## Tests

```powershell
.\mvnw.cmd test
```

Latest verified run: **131 tests total — 130 passed, 1 skipped**. The skipped
test is the Testcontainers PostgreSQL integration test, which needs a running
Docker; without Docker it is skipped and the rest of the suite still runs.

## Image Credits

Photographs are bundled locally (the app never hotlinks and works offline)
and come from [Pexels](https://www.pexels.com) under the
[Pexels License](https://www.pexels.com/license/). Full attribution:
[docs/image-credits.md](docs/image-credits.md). The logo
(`parking-desktop/src/main/resources/images/logo*.png`) is original artwork
generated locally for this project.

## Known Limitations

- **Payment is simulated.** `CASH`/`CARD`/`DIGITAL_WALLET` payments always
  succeed for a valid amount; no real payment gateway is integrated, and
  refunds are not implemented (the `REFUNDED` status exists in the model only).
- **No login.** It is a single-lot, single-desktop local app with no
  authentication — not a multi-user server.
- **Demo seed data.** The lot, floors, slots, and rates are seed/demo values
  created on first run; there is no admin UI for adding floors/slots.
- **Database/internet.** With the Finora `.env` present, startup requires
  internet access to Prisma Postgres and fails if it is unreachable (no
  automatic fallback to H2 in that case).
- **Testcontainers needs Docker** for the PostgreSQL integration test
  (skipped when Docker is unavailable).
- Peak/weekend pricing is judged by exit time for the whole stay, not split
  hour-by-hour across peak/off-peak or weekday/weekend boundaries.
- Ticket cancellation exists in the domain model but has no API/UI flow.
