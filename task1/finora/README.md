# Finora

**Secure. Smart. Reliable.**

Finora is a Java 21 desktop banking demo for fictional data, with a **green gradient**
(emerald → teal) JavaFX theme. JavaFX loads FXML views, Spring Boot runs with `WebApplicationType.NONE`, and Spring Data JPA uses JDBC to access **Prisma Postgres** (hosted PostgreSQL) — no Docker or local database install needed. The desktop process starts one Spring context. There is no HTTP listener, REST layer or embedded web server.

The feature set was upgraded after researching real banking apps — bKash, Nagad,
Citytouch (City Bank), BRAC Bank Astha, NexusPay (Dutch-Bangla Bank), Revolut, Monzo
and Chase. See [docs/banking-app-research.md](docs/banking-app-research.md) for the
comparison table and sources.

![Finora desktop dashboard with fictional BDT balances](src/main/resources/images/reference.png)

## Run on Windows

Finora's database is **Prisma Postgres** (hosted). You need a JDK 21 and an
internet connection. Docker is **not** required.

### 1. Create the Prisma Postgres database

1. Open [console.prisma.io](https://console.prisma.io) and sign in.
2. Create a **separate database for Finora** (recommended). If your plan only
   allows the database you already have, Finora can share it — set
   `FINORA_DB_SCHEMA=finora` in `.env` and Finora keeps its tables in that
   schema, away from the other app's tables.
3. Open the database's **Connect** tab and copy the connection strings.

### 2. Put the connection string in `.env`

In this folder (`finora`), copy `.env.example` to `.env` and paste your
strings in. **`DATABASE_URL` alone is enough** — paste the pooled string
(`pooled.db.prisma.io`) or the direct string (`db.prisma.io`) as
`DATABASE_URL`, with or without surrounding quotes. Finora is a single
desktop instance, so it converts a pooled Prisma string to its direct twin
(same credentials, host `db.prisma.io`) and uses that for the app and for
Flyway migrations; the pooled PgBouncer endpoint rejects some JDBC startup
parameters and has no session state. `DIRECT_URL` is optional and only
overrides that derivation. Do not use a `prisma://` Accelerate string —
Finora will reject it and ask for the `postgres://` string instead.

```powershell
Copy-Item .env.example .env
notepad .env
```

`.env` is gitignored. Never commit it and never paste the connection string
into chat. If `DATABASE_URL` is already in your `.env`, skip this step.

### 3. Build and run

```powershell
java -version
.\mvnw.cmd clean verify
.\mvnw.cmd javafx:run
```

Or double-click `Start-Finora.cmd` in the parent folder. The launcher checks
that `finora\.env` exists and contains `DATABASE_URL` (it never prints the
value), then starts the app. It does not start any local PostgreSQL.

On first startup against an empty Prisma database, Flyway applies all migrations
through `V5`. Demo data is **not** seeded by default; later startups reuse the same data.
To look at the tables, use the Prisma Console (or Prisma Studio) — Finora's
tables are in the `public` schema, or in `FINORA_DB_SCHEMA` if you set it.

> **About "Prisma" here:** Prisma ORM is a JavaScript/TypeScript library and
> cannot run inside this Java app. Finora uses **Prisma Postgres** (the hosted
> database) through Spring Data JPA + JDBC + Flyway. The `DATABASE_URL` /
> `DIRECT_URL` names follow the Prisma convention.

On macOS or Linux use `sh ./mvnw clean verify` and `sh ./mvnw javafx:run`.
With an installed Maven 3.9.x use `mvn clean verify` and `mvn javafx:run`.
The JAR in `target` requires dependencies. Launch through the JavaFX Maven
plugin. Always launch from this `finora` folder so `.env` is found.

### Configuration reference

| Variable | Required | Purpose |
|---|---|---|
| `DATABASE_URL` | Yes | Prisma Postgres string from the Connect tab — pooled (`pooled.db.prisma.io`) or direct (`db.prisma.io`); quotes around it are fine. A pooled string is converted to its direct twin. |
| `DIRECT_URL` | No | Direct string (`db.prisma.io`) for Flyway migrations; derived from `DATABASE_URL` when absent. |
| `FINORA_USE_POOLED` | No | `true` keeps the runtime connection on the pooled endpoint instead of the derived direct twin. Not recommended for this desktop app. |
| `FINORA_DB_SCHEMA` | No | Schema inside the database (default `public`); set when sharing one Prisma database with another app. |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | No | Offline JDBC fallback for a local PostgreSQL instead of Prisma. |
| `FINORA_SEED_DEMO` | No | Demo seeding is **off by default**. Set `true` only to seed fictional demo data into empty tables. |

Finora connects directly (not through the pooled PgBouncer endpoint), uses a
small pool (5 connections) and 30-second connection timeouts for the cloud
database. If startup fails, the dialog and console now name the real cause
category — configuration, login rejected, server unreachable, SSL, or
migration — instead of blaming the internet connection. The Settings screen
shows the provider, host, pooled/direct mode and schema — never credentials.

### Optional offline fallback (Docker)

`docker-compose.yml` is kept only as an optional offline fallback. To use it:
`docker compose up -d --wait postgres`, remove `DATABASE_URL` from `.env`,
and set the `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` values shown in
`.env.example`. Prisma Postgres remains the default.

## Explore the demo

**Admin login (BCrypt).** There is no default admin account and no default
password. On the first launch Finora shows **Create Admin Account**: choose a
username and a strong password. Only a BCrypt hash
(strength 12, `spring-security-crypto`) is stored in the `app_users` table —
never the password itself. You are then taken to the **Admin Login** screen;
every later launch starts there. Five failed login attempts lock the account
for 15 minutes. The sidebar **Logout** button returns to the login screen,
and **Settings → Admin Account** changes the password after verifying the
current one.

**Forgot password.** The login screen's **Forgot password?** link sets a new
password directly: enter the admin username, choose a new password (same
policy and live checklist), confirm, and approve the confirmation dialog.
The old password stops working, any failed-attempt lockout is cleared, and
you return to the login screen with the username prefilled. A disabled
admin cannot use this flow — another admin must enable or reset the account
in Settings. **Tradeoff, chosen deliberately for this simulation:** there
is no old-password check and no recovery code, so anyone who can open the
app on this computer can reset an admin password. The login therefore
protects against casual access, not against someone who can open the app.
Other-admin reset in Settings and deleting the `app_users` rows in the
Prisma Console remain available as alternatives.

**Password policy.** Every password that is set — first-run setup, add
admin, admin reset, change password, forgot password — must be at least 10 characters with
an uppercase letter, a lowercase letter, a digit and a special character,
must not contain the username, and the confirmation must match. The forms
show a live checklist and keep submit disabled until every rule passes.
Passwords are always masked (no show-password toggle, banking-style). The
policy is enforced in `AuthService`/`PasswordPolicy`, but only when a
password is set: an admin created under an older policy can still log in.

**Multiple admins.** A signed-in admin can add more admins in
**Settings → Admin Users**: the table lists every admin (username, role,
Active/Disabled/Locked status, created and last-login times — never a
password or hash), and the same panel adds an admin (username + password,
stored only as a BCrypt hash), enables/disables an admin, deletes an admin,
and resets another admin's password. Safety rules are enforced in
`AuthService`, not just the screen: only a signed-in, enabled admin can
manage admins; you cannot disable or delete yourself; the last enabled
admin can never be disabled or deleted; usernames are unique regardless of
case. A disabled admin cannot log in. Disabling or deleting takes effect at
that admin's next login — an already-open session on another instance is
not kicked out. If one admin forgets their password, they can use
**Forgot password?** on the login screen (see above) or another admin can
reset it in Settings. If every admin password is lost, delete the rows from
`app_users` in the Prisma Console / SQL editor and the next launch offers
first-run setup again.

![Finora first-run admin setup, green gradient](src/main/resources/images/logo.png)

The Finora logo (emerald gradient rounded square, white bank pediment and
columns) lives in `src/main/resources/images/logo.svg` with PNG renders
`logo-16.png` … `logo-512.png`; all sizes are set as the window icons
before the stage shows, so the title bar and taskbar show the Finora logo
instead of the default JavaFX icon. The main content area and sidebar
scroll vertically when a screen is taller than the window (minimum window
920 × 600, bounded by available screen space), with green-themed scrollbars.

Demo seeding is **off by default**, so a fresh database starts blank. Only when `FINORA_SEED_DEMO=true` is set explicitly does `DemoSeeder` add three fictional accounts and six months of activity through the account and ledger logic, plus demo beneficiaries, a demo card, a savings goal, a monthly electricity standing instruction and a welcome alert (each table only while empty).

**Removing demo data:** sign in as admin, open **Settings**, scroll to **Danger Zone — Remove Demo Data**, press **Remove Demo Data**, type `DELETE`, and confirm. This permanently deletes all banking data from the connected Prisma Postgres database — accounts, ledger history, cards, goals, loans, scheduled payments, beneficiaries and alerts — in one transaction, while **admin users are kept** so you stay signed in. Because seeding is off by default, the demo data does not come back on restart. This cannot be undone. (Ledger history remains append-only in normal use; only this deliberate whole-database reset clears it.)

1. On **Dashboard**, choose 3, 6 or 12 months. The chart reconstructs combined monthly closing balances from the ledger, with the current balance for this month. The table shows the last five postings and their individual account balances. **My Accounts** shows the first three accounts. **Hide balances** masks amounts on screen, like bKash/Nagad balance hide. Quick actions open account creation, Send Money, Pay Bill, Cards & Loans and Reports.
2. Use **Accounts** to search, filter by product, view rules or open an account with a fictional name. New accounts start at zero. Select an account to **Freeze**, **Unfreeze** or **Close** it: closing needs a zero balance, no active loan, no goal money and no active scheduled payment, and blocks linked cards. Frozen/closed accounts reject all postings.
3. In **Transactions**, select an account, operation and positive BDT amount. Enter a description if desired, review and confirm. For a Savings example deposit 1,200.00 using input `1200.00`, then withdraw `100`. A withdrawal of `700` would breach the 500 minimum.
4. In **Payments → Pay & Transfer**, transfer between Finora accounts (both ledger legs post atomically under one reference) or pay a saved beneficiary: another bank account, a mobile wallet, or a biller (electricity, water, gas, internet, mobile recharge, tuition, insurance, credit-card bill). Add/remove beneficiaries in the same tab; references are masked everywhere. **Payments → Scheduled Payments** creates weekly/monthly standing instructions to an account or beneficiary, with optional end date and cancellation. Due payments run only when you press **Process Due Payments Now**; a failed payment stays due with the reason shown.
5. In **Cards & Loans → Cards**, issue a demo debit card (only the last four digits exist — no card number or PIN is stored). Card lifecycle, like real banking: **Issue → Activate → Purchase / set daily limit → Freeze/Unfreeze → Block → Unblock (admin reactivation, returns to Active)**. A newly issued card is **Inactive** and cannot be used until you press **Activate Card**; action buttons enable/disable by card status (Inactive: Activate; Active: Freeze/Block; Frozen: Unfreeze/Block; Blocked: Unblock). Blocking is reversible in this admin simulation: **Unblock Card** returns the card to Active and records an alert, so purchases work again without issuing a new card. The daily limit can never exceed **25% of the linked account balance** (checked when a card is issued and when the limit is changed; the Cards screen shows the maximum for the selected account and suggests the smaller of \u09f320,000 and that cap). Existing cards keep their limit if the balance later falls \u2014 purchases are still limited by both the daily limit and the available balance. Simulated purchases respect card status, expiry, daily limit and the account policy. **Savings Goals** are DPS/Pots-style goals: create a target, add money from the linked account, withdraw it back, watch progress. **Loans** shows demo eligibility and an EMI quote before you apply; the principal is credited immediately and repayments reduce the outstanding amount until paid off.
6. **Ledger History** filters by account, type and inclusive dates, with paging (20 per page). **Reverse Selected** posts a compensating entry — history is never edited or deleted, and a transfer reverses both sides. **Export Statement (CSV)** saves the filtered statement, like Astha/Chase statement download.
7. **Reports** shows all-time deposits, withdrawals, interest and fees, current balances, a transaction-totals chart and **spending by category** (transfers, bills, cards, goals, loans). **Alerts** lists in-app notifications for money movement, cards, goals, loans and scheduled payments, with an unread count in the sidebar. **Settings** shows the active demo policies, card/loan rules, the BCrypt admin-login note, the change-password form and the **Admin Users** management panel (add / enable / disable / delete admins, reset another admin's password).
8. **Monthly interest posts automatically.** When an admin signs in, Finora posts interest and fees for every completed calendar month that has not been processed yet, oldest first, so a missed month compounds into the next. The current, incomplete month is never posted automatically, reopening the app in the same month posts nothing twice, frozen/closed accounts are skipped, and at most 24 missed months are caught up per sign-in (any remainder continues at the next sign-in). A summary message and an Alerts entry report what was posted. The **Monthly Processing** screen remains for previewing and processing the current month early for one account; the service checks the preview again before applying it, and the month is marked complete even if there is no posting.

### Demo rules

Monthly scheduled payments keep the selected day across months, using the last day of shorter months when necessary.

All amounts use `BigDecimal` in BDT and `NUMERIC(19,2)` in PostgreSQL. The entry form accepts up to two fractional digits. Domain amounts and monthly interest round to two decimals with `HALF_EVEN`. Rates are annual fractions from 0 to 1. Monthly interest uses the balance at processing time multiplied by the annual rate and divided by 12. The local system clock sets posting dates and the calendar month.

| Account | Interest | Withdrawal and fee policy |
|---|---|---|
| Savings | 4% annually | A withdrawal must leave at least ৳500. No monthly fee. |
| Checking | None | A withdrawal or the ৳25 monthly fee may use the ৳1,000 overdraft. |
| High-Yield | 6.5% annually on the entire balance when at least ৳10,000 | No overdraft or monthly fee. Falling below the threshold removes interest eligibility. |

Configure `finora.policies` in [application.yml](src/main/resources/application.yml). Values are validated on startup and stored with each new account. Existing accounts retain their original terms. If custom fees would exceed the demo funds, use a blank database with seeding disabled.

## Implementation

- **Abstraction** — [Account](src/main/java/com/finora/domain/Account.java) defines the common contract for deposits, withdrawals, interest and fees.
- **Encapsulation** — Private balances have no public setter. Domain methods validate status, amounts and the applicable withdrawal floor.
- **Inheritance** — Savings, Checking and High-Yield extend `Account`. Hibernate stores the hierarchy using one table and a discriminator.
- **Polymorphism** — [MonthlyProcessingService](src/main/java/com/finora/service/MonthlyProcessingService.java) calls `accrueInterest()` and `deductFees()` on an `Account`. Each subclass implements its own behavior.

Services wrap balance changes and immutable ledger inserts in one transaction. Transfers post both legs atomically under one reference; reversals are compensating entries linked to the original; scheduled payments each run in their own transaction so one failure cannot half-pay another. An account version guards concurrent updates. The monthly preview includes the account version and month. PostgreSQL rejects ledger updates and deletes through a trigger. Flyway `V2` adds beneficiaries, scheduled payments, cards, goals, loans, notifications and ledger reference/category/reversal columns without editing `V1`. JavaFX uses Spring-created controllers, a managed executor and background tasks. Controls update on the JavaFX thread.

### Source layout

```text
finora/
  .env.example, .gitignore, docker-compose.yml, pom.xml
  mvnw, mvnw.cmd, .mvn/wrapper/maven-wrapper.properties
  README.md
  src/main/java/com/finora/
    FinoraApplication.java
    config/        Policies, DatabaseEnvironmentPostProcessor (Prisma Postgres
                   DATABASE_URL/DIRECT_URL wiring), PostgresConnectionString,
                   DatabaseConfig
    domain/        Account, AccountStatus, AccountType, Money, TransactionType,
                   SavingsAccount, CheckingAccount, HighYieldAccount, LedgerTransaction,
                   Beneficiary, ScheduledPayment, BankCard, SavingsGoal, Loan, AppNotification,
                   AppUser, UserRole
    exception/     BankingException
    repository/    Account, Ledger, Beneficiary, ScheduledPayment, BankCard,
                   SavingsGoal, Loan, Notification, AppUser repositories
    service/       AccountService, TransactionService, PaymentService,
                   ScheduledPaymentService, CardService, GoalService, LoanService,
                   NotificationService, LedgerService, ReportService,
                   MonthlyProcessingService, DatabaseStatusService, DemoSeeder,
                   AuthService (BCrypt admin login), AdminSession
    ui/            FinoraDesktop
      controller/  ShellController, DashboardController, AccountsController,
                   TransactionsController, PaymentsController, ScheduledController,
                   CardsController, GoalsController, LoansController, AlertsController,
                   LedgerController, ReportsController, MonthlyController,
                   SettingsController, LoginController, Views
      navigation/  Page, Workspace
  src/main/resources/
    application.yml, css/finora.css (green gradient theme),
                   images/logo.svg + logo-16/32/48/64/128/256/512.png (Finora logo)
    db/migration/V1__accounts_and_ledger.sql, V2__payments_cards_goals_loans.sql,
                   V3__admin_login.sql, V4__card_activation.sql,
                   V5__preserve_monthly_payment_day.sql
    fxml/          shell, dashboard, accounts, transactions, payments, pay-transfer,
                   scheduled, products, cards, goals, loans, alerts, ledger,
                   reports, monthly, settings, login
  docs/            banking-app-research.md
  src/test/java/com/finora/
    BankingIntegrationTest, BankingUpgradeIntegrationTest, DatabaseTestSupport,
    DesktopSmokeTest, domain/AccountTest, domain/BankingProductsTest,
    service/TransactionServiceTest, service/AuthServiceTest,
    config/DatabaseConfigTest, config/StartupFailureClassifierTest
```

The header displays only the building region of the supplied Finora artwork using an ImageView viewport. The interface uses real controls and live queries. Icons use Ikonli and Bootstrap Icons.

## Testing

```powershell
.\mvnw.cmd clean verify
.\mvnw.cmd "-Dfinora.uiTest=true" clean verify
```

The second command adds an opt-in JavaFX workflow test and writes screen captures to `target/ui-*.png`. It requires a graphical session. JUnit 5 and Mockito cover domain rules (accounts, cards, goals, loans, scheduled payments, beneficiaries) and service rejection paths. Integration tests exercise Spring, Flyway V1+V2+V3+V4+V5, PostgreSQL, optimistic locking, transaction rollback, append-only history, monthly processing, report reconciliation, atomic transfers, bill payment, scheduled runs and failures, card controls, goals, loans, reversals, account status management, statement export, notifications, category spending and the admin login workflow (first-run setup with the password-policy checklist, masked password fields, wrong-password rejection, login, add-admin from Settings, logout). `AuthServiceTest` covers BCrypt hashing (hash format, never plaintext), setup-only-once, duplicate usernames, 5-attempt/15-minute lockout with an injectable clock, last-login tracking, password change, banking-grade password policy (each weak-password rule rejected; an existing weak password still logs in), and multi-admin management (add + login as the new admin, disable blocks login / enable restores it, cannot delete or disable yourself or the last enabled admin, reset another admin's password, management rejected when not signed in as an enabled admin). The JavaFX workflow also adds a second admin from Settings. The rollback test intentionally sends a NUL character to PostgreSQL. Its expected SQL error appears in the test log.

Tests normally use a disposable PostgreSQL 16 Testcontainers instance. Without a working Docker engine, database-dependent tests skip unless you supply all three environment variables `FINORA_TEST_URL` (a JDBC URL), `FINORA_TEST_USER` and `FINORA_TEST_PASSWORD`. Point them at a dedicated test database where the role can create schemas. Each Spring test context uses a fresh `test_<uuid>` schema. These schemas remain available for inspection on an external database.

### Verification

The original build on Windows with Java 21.0.10 and PostgreSQL 16.8 passed all 21 tests with no skips, including the JavaFX workflow across the original seven screens.

The current suite is **83 tests** (including admin login/multi-admin, forgot-password reset, card activation/unblock, the 25%-of-balance card daily-limit cap, demo-data removal, seeding-off-by-default, monthly payment-day preservation, page-scrolling layout guards and automatic monthly-interest catch-up on sign-in), verified on Linux with JDK 21 and PostgreSQL 16.4: 82 passing in the headless run, plus the JavaFX workflow test verified under Xvfb, which scrolls Pay & Transfer and Settings to the bottom at the 920×600 minimum window size. Every screen scrolls vertically (mouse wheel and scrollbar) when its content is taller than the window; tables scroll their own rows first and forward the wheel to the page at their limit. The upgraded build (green gradient design, Payments, Cards & Loans, Alerts) was verified on Linux with JDK 21 and PostgreSQL 16.4: all 36 tests passed with no skips. After the switch to Prisma Postgres, the suite is 56 tests — the previous 36 plus 14 `DatabaseConfigTest` and 6 `StartupFailureClassifierTest` unit tests covering pooled/direct URL parsing (including quoted `DATABASE_URL` values and rejecting `prisma://` Accelerate strings), encoded passwords, `sslmode`, schema selection, direct-twin derivation from a pooled `DATABASE_URL` (pooled runtime only with `FINORA_USE_POOLED=true`), the JDBC fallback, the missing-configuration message, and categorised startup errors (config/auth/connection/SSL/migration) — all passing against a local PostgreSQL 16.4, including the JavaFX workflow test. Live Prisma Postgres itself was not exercised from the build machine (no credentials there); the first run on Windows with your `.env` is the live check. `src/main/resources/images/reference.png` is the refreshed green-gradient dashboard. With the BCrypt admin login added, the suite became 61 tests. The current build — multi-admin management, banking-grade password policy with live checklist and always-masked fields, custom Finora logo (window/taskbar icon + login/header), scrollable responsive layout, card activation/unblock lifecycle, and queued tab loading so Goals/Loans account pickers populate — passes **68/68 tests, 0 skipped** on Linux with JDK 21 and local PostgreSQL, including the JavaFX workflow (first-run setup → login → all screens at 1100×690 → add second admin in Settings → Cards at 1280×720 → block/issue/activate card → logout) with screenshots inspected at minimum and laptop sizes. `docs/login.png` and `src/main/resources/images/reference.png` are refreshed from that run. Live Prisma Postgres and the Windows taskbar icon remain unverified until the next run on Windows.

## Limitations

Finora is an educational desktop demo (multiple admin logins, one local workspace at a time). Use only fictional names and transactions. Never enter real financial details, card numbers or PINs. The admin login stores only a BCrypt hash of the password you create on first launch (no default account, no PIN storage), but it guards only this local workspace: a desktop app connecting directly to PostgreSQL is not a safe multi-user deployment model and this is not production access control. Transfers settle only between local demo accounts; beneficiary and bill payments are recorded demo postings, not real NPSB/BEFTN/QR payments. Demo cards store only the last four digits. Demo loan eligibility and rates are illustrative, not a credit decision. Scheduled payments run only when you press **Process Due Payments Now**; monthly interest and fees are never auto-processed. The ledger contains positive amounts with a separate posting type. The Prisma Postgres database must be reachable at startup, so an internet connection is required (unless you use the optional local fallback). The recommended minimum window size is 1100 × 690.
