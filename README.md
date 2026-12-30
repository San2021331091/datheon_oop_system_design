# Datheon — OOP & System Design

Four Java projects built for the Datheon OOP / system-design internship tasks.
Each task lives in its own folder with its own README, run instructions and
documentation.

| Task | Project | What it is | Stack |
| --- | --- | --- | --- |
| [Task 1](task1/finora/) | **Finora** | Desktop core-banking demo — accounts, payments, beneficiaries, bill pay, cards, savings goals, loans, ledger, alerts and BCrypt admin login | Java 21, JavaFX, Spring Boot (non-web), Spring Data JPA, Flyway, hosted Prisma Postgres |
| [Task 2](task2/notification-dispatch-engine/) | **Signal Dispatch** | Notification dispatch engine — Email / SMS / Slack / WhatsApp demo senders behind one extensible contract (Open/Closed, SOLID) | Java 21, Spring Boot REST API, Electron + React desktop, H2 |
| [Task 3](task3/) | **Order Management Pipeline** | Order pipeline demonstrating Singleton, Factory (Credit Card / UPI / PayPal / Crypto payment handlers) and Observer patterns | Java 21, Spring Boot (non-web), JavaFX, Spring Data JPA, H2 |
| [Task 4](task4/smart-parking-system/) | **Smart Parking Lot Management System** | Multi-floor parking — automatic slot allocation, tickets, dynamic pricing, payment/receipt on exit, dashboard and reports | Java 21, JavaFX, Spring Boot (non-web), Spring Data JPA, PostgreSQL |

> Demo / simulation software: fictional data only, no real payment rails and
> no real message delivery.

## 📸 Image Gallery

### Task 1 — Finora (Banking App)

![Finora dashboard reference](task1/finora/src/main/resources/images/reference.png)

![Finora logo](task1/finora/src/main/resources/images/logo.png)

Full details: [task1/finora/README.md](task1/finora/README.md)

### Task 2 — Signal Dispatch (Notification Dispatch Engine)

![Signal Dispatch dashboard](task2/notification-dispatch-engine/screenshots/dashboard-demo.png)

Full details: [task2/notification-dispatch-engine/README.md](task2/notification-dispatch-engine/README.md)

### Task 3 — Order Management Pipeline

No app screenshot yet for this task.

Full details: [task3/README.md](task3/README.md)

### Task 4 — Smart Parking Lot Management System

![Smart Parking dashboard banner](task4/smart-parking-system/parking-desktop/src/main/resources/images/dashboard-banner.jpg)

![Parking lot](task4/smart-parking-system/parking-desktop/src/main/resources/images/parking-lot.jpg)

![Parking exit](task4/smart-parking-system/parking-desktop/src/main/resources/images/exit.jpg)

![Smart Parking login background](task4/smart-parking-system/parking-desktop/src/main/resources/images/login-background.png)

![Compact car](task4/smart-parking-system/parking-desktop/src/main/resources/images/vehicles/compact-car.jpg)

![SUV](task4/smart-parking-system/parking-desktop/src/main/resources/images/vehicles/suv.jpg)

![Motorcycle](task4/smart-parking-system/parking-desktop/src/main/resources/images/vehicles/motorcycle.jpg)

![EV charging](task4/smart-parking-system/parking-desktop/src/main/resources/images/vehicles/ev-charging.jpg)

#### UML Class Diagram — Smart Parking

![Smart Parking UML class diagram](task4/smart-parking-system/docs/uml-class-diagram.png)

Full details: [task4/smart-parking-system/README.md](task4/smart-parking-system/README.md)
— architecture, class / sequence / ER diagrams and API documentation are in
[task4/smart-parking-system/docs/](task4/smart-parking-system/docs/), together
with the presentation video `smart-parking-presentation.mp4`.

## Repository layout

```text
datheon_oop_system_design/
├── README.md                        <- this file
├── task1/
│   └── finora/                      Finora banking app
├── task2/
│   └── notification-dispatch-engine/  Signal Dispatch
├── task3/                           Order Management Pipeline
└── task4/
    └── smart-parking-system/        Smart Parking Lot Management System
```

## Running a project

Open the task folder and follow its README — each project documents its own
setup (JDK 21, database connection and launcher). Secrets such as database
connection strings stay in each project's local `.env` file and are never
committed.
