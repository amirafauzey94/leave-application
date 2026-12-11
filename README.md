# Leave Application (MVP)

A small leave management web application. Staff apply for leave and track their balance; managers approve or reject requests from their direct reports and run the year-end carry-forward.

- **Backend:** Java 17, Spring Boot, Spring Data JPA, Flyway, Spring Security (JWT), PostgreSQL
- **Frontend:** Angular (standalone components, signals) with Angular Material
- **Database:** PostgreSQL 16 in Docker

---

## Quick start

### Prerequisites

- Java 17 and Maven
- Docker (for PostgreSQL)
- Node.js (a current LTS release supported by Angular) and npm

### 1. Start the database

From the project root:

```bash
docker compose up -d
```

This starts PostgreSQL 16 on port `5432` (database `leave_app`, user `leave_user`, password `leave_pass`). These are local demo credentials only.

### 2. Start the backend

```bash
cd backend
mvn spring-boot:run
```

The API runs on `http://localhost:8080`. On first start, Flyway creates the tables and loads the demo data automatically (migrations `V1` to `V4`).

### 3. Start the frontend

```bash
cd frontend
npm install
npm start
```

Open `http://localhost:4200` and log in with one of the demo accounts below.

### Reset the demo data

```bash
docker compose down -v
docker compose up -d
```

The next backend start recreates everything from the migrations.

---

## Demo accounts

All accounts use the password `password123`.

| Employee | Email | Role | Reports to |
|---|---|---|---|
| E001 Aisyah Rahman | aisyah.rahman@company.com | Manager | none (top of the hierarchy) |
| E002 Hafiz Ismail | hafiz.ismail@company.com | Manager | Aisyah |
| E003 Nurul Huda | nurul.huda@company.com | Staff | Hafiz |
| E004 Daniel Tan | daniel.tan@company.com | Staff | Hafiz |
| E005 Priya Nair | priya.nair@company.com | Staff | Hafiz |
| E006 Faiz Hassan | faiz.hassan@company.com | Staff | Hafiz |

The data includes sample requests in different states (Pending, Approved, Rejected, Cancelled) so the dashboards are not empty.

### Suggested walkthrough

1. **Staff applies for leave.** Log in as Faiz, open *Apply Leave*, pick a leave type and dates. The working days and the balance after approval are previewed live. Submit and confirm.
2. **Manager decides.** Log in as Hafiz (in a private window if Faiz is still open in the normal one). Open a Pending request from *Staff Leave Applications* and approve or reject it.
3. **Staff cancels.** Back as Faiz, open the request and cancel it. The days return to the balance automatically.
4. **Carry forward.** As Hafiz or Aisyah, use *Year-end Carry Forward* with *from year* 2025. Then log in as Faiz and check the 2026 Annual card: 5 days carried forward, usable only for leave starting on or before 31 March.

---

## Business rules

**Leave types and entitlement**

| Leave type | Days per year |
|---|---|
| Annual | 14 |
| Sick | 14 |
| Unpaid | unlimited |

Entitlements are per employee, per calendar year.

**Applying**

- Only **working days** are counted. Weekends and Kuala Lumpur / Selangor public holidays are excluded. A request must contain at least one working day.
- A **half day** is a single date with AM or PM and counts as 0.5 day. It is available for all leave types.
- **Pending and Approved** requests both hold the balance. Rejected and Cancelled requests do not.
- A request cannot **overlap** the employee's own Pending or Approved requests, whatever the leave type. Overlap is checked on calendar dates.
- The start date cannot be in the past. Today is allowed. There is no minimum notice period.
- A request that spans two years is deducted from the year of its **start date**.
- The balance is checked at submission. Unpaid leave is not checked because it has no limit.
- An employee with **no manager** (the top of the hierarchy) is approved automatically.

**Cancelling**

- A Pending request can be cancelled at any time.
- An Approved request can be cancelled only if its start date is **after today**.
- Rejected and Cancelled requests cannot be cancelled.

**Approving and rejecting**

- Only the employee's **direct manager** can approve or reject.
- Only **Pending** requests can be decided.
- A manager's own requests are decided by their own manager.

**Carry forward**

- Up to **5 unused Annual days** are carried into the next year. Sick leave is not carried.
- Carried days are **used first**, and they are valid only for leave starting on or before **31 March**. After that they expire.
- The process is started manually by a manager (*Year-end Carry Forward*) and creates next year's entitlements if they do not exist yet.
- It is **idempotent**: running it again sets the carried days, it does not add to them.
- Only employees who have an entitlement for the source year are processed. A future year is rejected.

---

## Design decisions

- **Balance is calculated, not stored.** The remaining days are derived from the entitlement and the Pending/Approved requests. Cancelling or rejecting a request returns the days with no extra bookkeeping, and the balance cannot drift out of sync.
- **Carry forward is stored.** Unlike the balance, the carried days are a decision made at a point in time (year end), so they are saved on the next year's entitlement when the process runs.
- **The caller's identity comes from the token.** The employee id is read from the JWT subject, never from the request body or URL, so a user cannot act as someone else.
- **Authorisation is enforced on the server.** Endpoints are protected by role, and the service layer additionally checks the reporting line (direct manager only). A request that does not belong to the caller (or their direct report) is reported as not found.
- **Concurrency.** The entitlement row is locked while a request is submitted, so two simultaneous requests cannot overspend the balance. Requests also carry a version column (optimistic locking), so two managers cannot both decide the same request.
- **Time is injected.** Services use a `Clock` bean, so rules such as "start date not in the past" and "cannot cancel once started" are tested against a fixed date.
- **Server-side paging and filtering.** Lists are paged in the database and filtered by status, leave type and text search (JPA Specifications).
- **Schema under version control.** Flyway migrations create and seed the database, and Hibernate only validates the schema. Changes to existing data are made with new migrations, never by editing an applied one.
- **Consistent errors.** A global exception handler returns 400 for business rule violations, 401 for a missing or invalid token, 403 for forbidden actions and 404 for unknown resources.

---

## API overview

All endpoints except login require `Authorization: Bearer <token>`.

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/api/auth/login` | public | Log in and receive a token |
| POST | `/api/leaves` | any user | Submit a leave request |
| GET | `/api/leaves/me` | any user | My requests (paged, filter by status, type, search) |
| GET | `/api/leaves/{id}` | owner or direct manager | One request |
| GET | `/api/leaves/preview` | any user | Working days and balance after, without saving |
| POST | `/api/leaves/{id}/cancel` | owner | Cancel a request |
| GET | `/api/leaves/balance?year=` | any user | Balances for a year (defaults to the current year) |
| GET | `/api/manager/requests` | manager | Requests from direct reports (paged, filtered) |
| POST | `/api/manager/requests/{id}/approve` | manager | Approve a Pending request |
| POST | `/api/manager/requests/{id}/reject` | manager | Reject a Pending request |
| GET | `/api/manager/summary` | manager | Pending count, approved this month, on leave today |
| POST | `/api/manager/carry-forward?fromYear=` | manager | Run the year-end carry forward |

---

## Request examples

Dates use the ISO format `yyyy-MM-dd`. Leave type codes are `ANNUAL`, `SICK` and `UNPAID`.

**Log in** (`POST /api/auth/login`)

```json
{
  "email": "faiz.hassan@company.com",
  "password": "password123"
}
```

The response contains the JWT. Send it on every other request as `Authorization: Bearer <token>`.

**Submit a leave request** (`POST /api/leaves`)

```json
{
  "leaveTypeCode": "ANNUAL",
  "startDate": "2027-11-17",
  "endDate": "2027-11-17",
  "dayPart": "AM",
  "reason": "Half day test"
}
```

- `dayPart` is optional. It can be `FULL` (the default), `AM` or `PM`. A half day (`AM` or `PM`) is meant for a single date, so use the same value for `startDate` and `endDate`.
- `reason` is required (at most 500 characters).

**Preview without saving** (`GET /api/leaves/preview`)

```
GET /api/leaves/preview?leaveType=ANNUAL&startDate=2027-03-29&endDate=2027-03-31
```

It returns the number of working days, the balance remaining after the request, and whether the balance is sufficient.

---

## Testing

```bash
cd backend
mvn test
```

There are 39 automated tests:

| Test class | Tests | What it covers |
|---|---|---|
| `LeaveRequestServiceTest` | 10 | Submitting (pending, past date, overlap, insufficient balance, unpaid, auto-approval) and cancelling (own, future approved, already started, someone else's) |
| `CarryForwardServiceTest` | 8 | 5-day cap, Sick not carried, no source entitlement, creating next-year entitlements, running twice, staff denied, future year |
| `LeaveControllerTest` | 8 | Staff endpoints: status codes, validation, token-derived identity, routing |
| `ManagerControllerTest` | 12 | Manager endpoints and role checks (200, 401, 403) |
| `LeaveappServicesApplicationTests` | 1 | The application context starts (needs the database running) |

Service tests use Mockito with a fixed clock. Controller tests use `@WebMvcTest` with the real security configuration.

In addition, the application was tested manually against a checklist of about 100 scenarios covering login, routing, the dashboards, applying, viewing and cancelling, approvals, carry forward and the API. Responsive layout and accessibility were not tested in depth.

---

## Assumptions and limitations

- **No HR Admin role.** Employees, entitlements and public holidays are loaded through the Flyway migrations. Public holidays must exist for a year before leave can be applied in it; otherwise the request is rejected.
- **Carry forward is manual.** Any manager can run it, there is no scheduler, and there is no audit trail of who ran it. It only processes employees who have an entitlement in the source year (migration `V4` adds 2025 entitlements so the process can be demonstrated).
- **A half day blocks the whole date** for overlap checks, so an AM and a PM request on the same day cannot both be submitted.
- **No rejection reason or comments** on decisions, no minimum notice period, no attachments (for example a medical certificate), and no email or in-app notifications.
- **Public holidays are Kuala Lumpur / Selangor only.**
- **The login page can still be opened while logged in.** The token is kept in the browser's local storage, which is shared between tabs; use a private window to be logged in as two users at once.
- **Local credentials only.** The database password and the default JWT secret are for local development. Set the `JWT_SECRET` environment variable (at least 32 characters) for anything else.
