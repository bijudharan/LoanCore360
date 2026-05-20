# LoanCore360

> **A microservices-based Core Banking Loan Management System** — built to manage the full life of a retail or corporate loan, from application and credit appraisal through disbursement, EMI servicing, delinquency tracking, and account closure.

---

## Overview

LoanCore360 is a working implementation of a bank's loans suite. It covers the 10 functional modules a modern retail bank needs:

1. **Identity & Access Management** — JWT auth, six RBAC roles, audit trail
2. **Customer & Loan Application Management** — KYC, document upload, lifecycle state machine
3. **Loan Product & Parameter Configuration** — products, interest rules, charge rules
4. **Credit Appraisal & Approval Workflow** — credit scoring, approve/reject/return
5. **Loan Account Creation & Disbursement** — loan numbers, staged disbursement, GL posting
6. **Loan Servicing — Interest Accrual & Repayments** — EMI schedules, repayments, accruals
7. **Delinquency, Collections & NPA Management** — DPD buckets, NPA flagging, cross-loan propagation
8. **GL Posting & Internal Ledger** — DEBIT/CREDIT entries for every financial movement
9. **Loan Analytics & Reporting** — Portfolio, PAR, NPA, disbursement KPIs
10. **Notifications & Alerts** — in-app notifications for status changes, payments, security events

Built end-to-end as **12 independent services + 1 React frontend**, each with its own MySQL schema, coordinated through Eureka service discovery and a Spring Cloud Gateway.

---

## Tech Stack

### Backend

- **Java 21** (Spring Boot 4.0.3)
- **Spring Cloud 2025.1.1** — Eureka, Gateway, OpenFeign, LoadBalancer, Resilience4j Circuit Breaker
- **Spring Security** + **JJWT 0.12.6** — JWT issuing, validation, RBAC
- **Spring Data JPA / Hibernate 7** — ORM, repositories
- **MySQL 8** — one schema per service (database-per-service pattern)
- **Lombok** — boilerplate reduction
- **springdoc-openapi 2.8** — Swagger UI per service

### Frontend

- **React 18** + **React Router 6**
- **Axios** with interceptors (JWT attach, error toast, response unwrap)
- **React Context API** for auth state
- **Lucide React** for icons
- **React Toastify** for user-facing notifications
- **Plain CSS** (global stylesheet, no CSS-in-JS)

### Infrastructure

- **Eureka Server** — service registry (port 8761)
- **Spring Cloud Gateway** — JWT validation, header injection, routing (port 8888)

---

## Architecture at a Glance

```
                    Browser (React, port 3000)
                              │
                  All HTTP traffic to one URL
                              │
                              ▼
                ┌─────────────────────────────┐
                │  API Gateway — port 8888    │
                │   • Validates JWT           │
                │   • Sets X-User-Id, X-Role  │
                │   • Routes via Eureka       │
                └─────────────────────────────┘
                              │
                              ▼
                ┌─────────────────────────────┐
                │  Eureka Server — port 8761  │
                │   (service registry)        │
                └─────────────────────────────┘
                              │
   ┌──────────────────────────┴────────────────────────────┐
   │                                                       │
   │   Microservices (each has its own MySQL schema)       │
   │                                                       │
   │   • identity-service                                  │
   │   • loan-app-mngmt-service                            │
   │   • product-service                                   │
   │   • appraisal-service                                 │
   │   • loan-account-and-disburse-service                 │
   │   • loan-servicing-service                            │
   │   • delinquency-collection-npa-service                │
   │   • gl-ledger-service                                 │
   │   • loancore360-analytics                             │
   │   • notification-service                              │
   │                                                       │
   │   ↑↓  Services also call each other via OpenFeign     │
   │                                                       │
   └───────────────────────────────────────────────────────┘
```

**Key architectural patterns:**

- **Database per Service** — no shared schema, no foreign keys across service boundaries
- **API Gateway** — single entry point, JWT validated once at the edge
- **Service Discovery** — Eureka tells the gateway where each service is, supports horizontal scale
- **Declarative HTTP Clients** — OpenFeign makes inter-service calls look like local Java methods
- **Defense in Depth** — JWT is validated at the gateway AND re-parsed by each service for service-to-service traffic
- **Circuit Breakers** — Resilience4j protects services from cascade failures
- **Stateless services** — no session affinity; any instance can serve any request

---

## Roles

The system has **six RBAC roles**, each with its own React dashboard:

| Role | What they do | Lands at |
|---|---|---|
| `CUSTOMER` | Applies for loans, uploads documents, tracks status, views EMI schedule, views payment history | `/customer/dashboard` |
| `BRANCH_OFFICER` | Captures applications, verifies KYC, manages documents, can request more info from customer | `/branch/dashboard` |
| `APPROVER` (Credit Approver) | Reviews credit appraisals, approves / rejects / returns applications | `/approver/dashboard` |
| `OPERATIONS` (Operations Officer) | Processes disbursements, records repayments, triggers interest accruals, views GL ledger | `/operations/dashboard` |
| `COLLECTIONS` (Collections Officer) | Tracks overdue accounts, contacts customers, logs collection actions, runs DPD sync | `/collections/dashboard` |
| `ADMIN` (Bank Admin) | Manages users + roles, configures products, interest rules, charges, views audit logs and bank-wide reports | `/admin/dashboard` |

Only `CUSTOMER` can self-register at `/register`. **Staff users are provisioned by an existing admin** via the Users & Roles page — matching how real banks bootstrap staff identities.

---

## Quick Start

### Prerequisites

- **Java 21** (JDK)
- **Maven 3.9+**
- **Node.js 18+** with npm
- **MySQL 8** running locally on port 3306
- **An IDE that can run multiple Spring Boot apps** (IntelliJ IDEA recommended)

### 1. Set environment variables

All services share three secrets via environment variables. The cleanest way on Windows is **System Environment Variables** so every IntelliJ Run Configuration inherits the same values:

```powershell
setx JWT_SECRET "loancore360-shared-dev-secret-key-must-be-at-least-256-bits-long"
setx DB_USERNAME "root"
setx DB_PASSWORD "your-mysql-password"
```

> **Important:** `JWT_SECRET` must be identical for every service. The token issued by `identity-service` is verified by every other service. Mismatched values produce a 403 on every inter-service Feign call.

After running `setx`, **close and reopen IntelliJ** (the JVM environment is captured at process start).

### 2. Create the databases

MySQL auto-creates schemas on first connect because every service uses `createDatabaseIfNotExist=true` in its JDBC URL. But you can seed initial data:

```bash
mysql -u root -p < seed-data.sql
```

This loads pre-baked users (one per role: `admin1`, `branch1`, `approver1`, `ops1`, `collect1`, `cust1` — all with a known dev password) and sample loan products. **Login as `admin1` first** to create real production-style users via the UI.

### 3. Start the services (in this order)

| # | Service | Port | Why this order |
|---|---|---|---|
| 1 | `eureka-server` | 8761 | Service registry must be up first |
| 2 | `identity-service` | 8081 | JWT issuer, AuditLog sink |
| 3 | `api-gateway` | 8888 | Routes traffic |
| 4 | `notification-service` | dynamic | Other services notify via Feign |
| 5 | `product-service` | dynamic | Needed by loan-app-mngmt |
| 6 | All remaining services in any order | dynamic | — |

Each service is a standard `mvn spring-boot:run` or "Run" in IntelliJ. Wait for Eureka to show the service `UP` (~30–45 seconds per service).

### 4. Start the frontend

```bash
cd frontend
npm install      # one-time
npm start        # http://localhost:3000
```

### 5. Log in

Pick any seeded user (e.g. `admin1` / `password`) at `http://localhost:3000/login`. You'll be routed to the matching dashboard.

---

## The Complete Loan Lifecycle

A realistic end-to-end happy path:

```
1.  CUSTOMER registers at /register
2.  CUSTOMER completes their bank profile on /customer/dashboard
        (DOB, income, KYC fields, Aadhaar, PAN)
3.  CUSTOMER applies for a loan at /customer/apply
        (status = DRAFT)
4.  CUSTOMER uploads required documents at /customer/documents
5.  BRANCH_OFFICER reviews on /branch/applications
        (verifies KYC, can request more info)
6.  CUSTOMER submits → application moves to SUBMITTED
        → loan-app-mngmt-service auto-triggers appraisal-service via Feign
        → status moves to UNDER_REVIEW
7.  APPROVER opens /approver/appraisal
        Submits credit score, decision (APPROVE / REJECT / RETURN)
        On APPROVE:
          • appraisal-service writes ApprovalStage
          • loan-account-and-disburse-service auto-creates LoanAccount
          • Customer receives notification
8.  OPERATIONS goes to /operations/disbursements
        Records disbursement (NEFT / RTGS / CHEQUE)
          • EMI schedule auto-generated on loan-servicing-service
          • GL DEBIT entry posted via Feign
          • Customer notified
9.  CUSTOMER pays EMIs over time (/customer/repayments shows schedule)
        OPERATIONS records each repayment on /operations/repayments
          • GL CREDIT entry posted
10. If customer misses a payment:
        End-of-day sweep POST /api/collections/sync-all
          • DPD recalculated for every active loan
          • Buckets assigned: 0-30, 31-60, 61-90, 90+
          • At DPD >= 90, LoanAccount.status = NPA
          • NPA propagates to all other ACTIVE loans of the same customer
11. COLLECTIONS officer works /collections/overdue
        Logs CALL / SMS / VISIT / EMAIL actions
        Sends in-app notifications via the Notify modal
12. Customer pays off → LoanAccount.status = CLOSED
        DelinquencyRecord auto-resolved
```

---

## Inter-Service Communication

Most calls are user-facing (browser → gateway → service). But services also call each other for cross-service workflows:

```
loan-app-mngmt-service
  ├── → appraisal-service       (trigger appraisal on submit)
  ├── → product-service         (validate product, fetch eligible products)
  ├── → loan-account-...        (create LoanAccount on approval)
  └── → notification-service    (notify customer of status changes)

loan-account-and-disburse-service
  ├── → gl-ledger-service       (post DEBIT on disbursement)
  ├── → loan-servicing-service  (generate EMI schedule, query outstanding)
  ├── → loan-app-mngmt-service  (resolve customer userId for notifications)
  └── → notification-service    (notify customer on disbursement)

delinquency-collection-npa-service
  ├── → loan-account-...        (list all accounts, flip status to NPA)
  ├── → loan-servicing-service  (read EMI schedule for DPD calc)
  ├── → loan-app-mngmt-service  (resolve customer for outreach)
  └── → notification-service    (notify customer on bucket change)

identity-service
  └── → notification-service    (ACCOUNT_SECURITY on admin password reset)

loancore360-analytics
  ├── → loan-account-...        (portfolio KPIs)
  ├── → delinquency-...         (PAR, NPA metrics)
  └── → loan-servicing-service  (collection efficiency)
```

All inter-service calls use **OpenFeign** — declarative HTTP clients. The Feign interceptor on each service forwards the original caller's JWT, so downstream services validate identity end-to-end.

---

## Security Model

### Authentication

- **JWT (HS256)** issued by `identity-service` on `/auth/login`
- Token payload: `{ sub: username, userId, role, iat, exp }`
- Stored client-side in `localStorage`
- Attached automatically to every outgoing request by the axios interceptor

### Authorization — two layers

1. **Gateway layer** — every request through port 8888 is JWT-validated. Public paths (`/auth/login`, `/auth/register`, `/auth/logout`, `/actuator/**`) bypass validation. All others require a valid token. Gateway injects `X-User-Id`, `X-Role`, `X-Username` headers.

2. **Service layer** — each service has a `GatewayHeaderFilter` that re-parses the JWT for inter-service Feign calls (which don't go through the gateway). Both layers must agree on `JWT_SECRET`.

### Method-level security

Critical endpoints are double-gated with `@PreAuthorize`:

```java
@PostMapping("/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public UserResponse adminCreateUser(@Valid @RequestBody UserRegistrationRequest request) { ... }
```

So even a misconfigured gateway can't open an admin endpoint to a regular user.

### Password storage

- **bcrypt** (Spring Security `BCryptPasswordEncoder`)
- Plaintext password never logged, never stored in audit, never transmitted in notifications

### Audit trail — staff only

`audit_log` records actions by the five staff roles only (`BRANCH_OFFICER`, `APPROVER`, `OPERATIONS`, `COLLECTIONS`, `ADMIN`). Customer activity is **not** audited — the customer's loan journey is already captured by the application / loan / repayment tables, and auditing every customer page-submit would balloon the audit table with low-signal rows. This is enforced in defense-in-depth: each service's `AuditAspect` short-circuits on `role == CUSTOMER`, AND `AuditLogService` has the same guard at the persistence layer.

---

## API Documentation

Each service exposes Swagger UI on its own port:

```
http://localhost:8081/swagger-ui.html       (identity-service)
http://localhost:<service-port>/swagger-ui.html
```

(Service ports are dynamic; find them via Eureka at `http://localhost:8761`.)

---

## Repository Layout

```
LoanCore360/
├── backend/                                 Spring Boot microservices
│   ├── eureka-server/
│   ├── api-gateway/
│   ├── identity-service/
│   ├── loan-app-mngmt-service/
│   ├── product-service/
│   ├── appraisal-service/
│   ├── loan-account-and-disburse-service/
│   ├── loan-servicing-service/
│   ├── delinquency-collection-npa-service/
│   ├── gl-ledger-service/
│   ├── loancore360-analytics/
│   └── notification-service/
├── frontend/                                React 18 SPA
│   ├── public/
│   ├── src/
│   │   ├── api/                             axios wrappers per service
│   │   ├── components/common/               Modal, Loader, Badge, StatCard, …
│   │   ├── components/layout/               Sidebar, Topbar
│   │   ├── context/AuthContext.jsx          auth state + customer-id auto-resolve
│   │   ├── pages/                           one folder per role + auth + common
│   │   ├── routes/ProtectedRoute.jsx        route-level role gate
│   │   ├── routes/RequireCustomerProfile   block customer pages until profile set
│   │   ├── utils/constants.js               roles, status enums, service ids
│   │   └── utils/helpers.js                 currency formatting, date formatting
│   └── package.json
├── seed-data.sql                            Initial users + products for local dev
└── uploads/                                 Document file storage (Phase-1 disk)
```

---

## Configuration Reference

Each service reads from `application.properties` plus three environment variables:

| Env var | Purpose | Required |
|---|---|---|
| `JWT_SECRET` | Symmetric HMAC key for signing/verifying JWTs. **Must be identical across all services.** | Yes |
| `DB_USERNAME` | MySQL user (`root` for local dev) | Yes |
| `DB_PASSWORD` | MySQL password | Yes |

Other settings live in each service's `application.properties`:

```
spring.application.name=<service-id>
server.port=<port>
spring.datasource.url=jdbc:mysql://localhost:3306/${DB_NAME}?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true
spring.jpa.hibernate.ddl-auto=update
eureka.client.service-url.defaultZone=http://localhost:8761/eureka/
jwt.secret=${JWT_SECRET}
jwt.expiration=86400000
```

---

## Common Operations

### Reset the local environment

```sql
-- Drop everything and reseed
DROP DATABASE IF EXISTS identity_service_db;
DROP DATABASE IF EXISTS loan_app_mngmt_db;
DROP DATABASE IF EXISTS product_db;
DROP DATABASE IF EXISTS appraisal_db;
DROP DATABASE IF EXISTS loan_account_db;
DROP DATABASE IF EXISTS loan_servicing_db;
DROP DATABASE IF EXISTS delinquency_db;
DROP DATABASE IF EXISTS gl_ledger_db;
DROP DATABASE IF EXISTS notification_db;
-- Restart services — schemas auto-created — then:
SOURCE seed-data.sql;
```

### Trigger end-of-day delinquency sweep

```
POST http://localhost:8888/delinquency-collection-npa-service/api/collections/sync-all
Authorization: Bearer <ADMIN or COLLECTIONS JWT>
```

This recalculates DPD for every active loan, flips NPAs at DPD ≥ 90, propagates NPA to all other loans of the same customer, and auto-resolves fully-repaid records.

### Add a new staff user (as Admin)

UI: `/admin/users` → Create User form (any role) → fill username/email/phone/initial-password/role → Submit.

API:
```
POST http://localhost:8888/identity-service/auth/admin/users
Authorization: Bearer <ADMIN JWT>
{
  "username": "branch2",
  "email": "branch2@bank.example",
  "phone": "+91...",
  "password": "TempPass123",
  "role": "BRANCH_OFFICER"
}
```

### Reset another user's password (as Admin)

UI: `/admin/users` → click "Reset Password" on the row → new password + confirm.

API:
```
POST http://localhost:8888/identity-service/auth/admin/users/{userId}/password
Authorization: Bearer <ADMIN JWT>
{ "newPassword": "NewTempPass456" }
```

The affected user receives an `ACCOUNT_SECURITY` notification automatically (unless the admin is resetting their own password — no point notifying yourself).

---

## Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| 403 on every inter-service call, but user-facing calls work | `JWT_SECRET` differs across services | Align env var, or `setx JWT_SECRET "..."` system-wide, restart IntelliJ |
| `Data truncated for column 'category'` on notification insert | Hibernate enum column predates a new enum value | `ALTER TABLE notifications MODIFY COLUMN category VARCHAR(50)` |
| `Cannot delete or update a parent row: foreign key constraint fails` on manual SQL | Direct SQL bypasses JPA cascade | Delete child rows first (loan_document → loan_application), or use the DELETE API endpoint |
| Submit button works but status stuck at SUBMITTED | Appraisal service can't be reached or JWT mismatch | Check eureka health page, check `JWT_SECRET` env var consistency |
| Disburse button always disabled on a partial-tranche loan | Working as designed — prior tranche has unpaid EMIs | Customer must complete EMIs for prior tranche; backend enforces it too |
| Login redirect loops back to /login immediately | JWT decoded but expired, or `JWT_SECRET` was rotated | Clear localStorage, log in fresh |
| `Connection refused: localhost:8761` | Eureka isn't running yet | Start eureka-server FIRST, wait for it, then start others |

---

## Production Roadmap (Phase 2)

Items deliberately out of scope for Phase 1 but architected to drop in cleanly:

- **Real CBS integration** — current GL is internal-only; replace `gl-ledger-service` calls with a CBS adapter for Finacle / Temenos
- **External credit bureau** — fetch CIBIL / Equifax scores in `appraisal-service`
- **Email + SMS** — current notifications are in-app only; add SMS gateway + email service
- **Kafka events** — replace synchronous Feign calls with async event-driven flows for high-volume paths (delinquency sweep, NPA propagation)
- **Server-side pagination** — admin Users page is client-side pagination; the UI plumbing is already shaped for `GET /admin/users?search=&role=&page=&size=`
- **Flyway / Liquibase** — replace Hibernate `ddl-auto=update` with versioned migration scripts (the `ACCOUNT_SECURITY` enum-column issue would never have hit production with proper migrations)
- **Maker-checker for high-privilege actions** — banks require two-person sign-off on admin-level changes; the audit trail is in place to support this
- **LDAP / Active Directory SSO** — replace local password auth with corporate identity provider
- **WebSocket / SSE push** — bell-icon notifications currently rely on page refresh

---

## License

Internal training / portfolio project. Not for production deployment without the Phase-2 hardening above.

---

## Maintainer Notes

This system is intentionally designed as **teachable architecture** — every microservices pattern is present at small scale: service discovery, an API gateway, distributed JWT auth, declarative HTTP clients, circuit breakers, schema-per-service, eventual consistency through Feign + transactional outbox patterns (for `afterCommit` notifications), defense-in-depth security, and role-based UI.

The companion **`Guide.md`** document (on the project owner's desktop) is a deeper reference with:
- A complete module-by-module mapping (design spec ↔ implementation)
- A 20-question interview prep section
- A full session-change log of every recent fix
- A React-from-beginner-to-advanced guide tied to specific files in this repo

For interview / presentation prep, read `Guide.md` end-to-end.
