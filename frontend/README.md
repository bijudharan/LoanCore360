# LoanCore360 - Frontend (React)

A complete web-based **Core Banking Loan Management System** frontend built with React, integrated with the LoanCore360 Spring Boot microservices backend through the API Gateway.

## Features

LoanCore360 covers the complete lifecycle of retail and corporate loans:

- **Loan Origination** — Application capture, document upload, KYC
- **Credit Appraisal** — Risk scoring, approval workflow
- **Disbursement** — Loan account creation and fund transfer
- **Loan Servicing** — EMI scheduling, interest accrual, repayments
- **Collections** — Delinquency tracking, bucket movement, recovery actions
- **Reporting** — Portfolio, NPA, PAR, disbursement and overdue analytics
- **Admin** — Product configuration, interest rules, charges, user provisioning, audit logs

## User Roles (6 dashboards)

1. **Customer** — Apply for loans, view applications, make repayments
2. **Branch Officer** — Manage customers, create applications, upload/verify documents
3. **Credit Approver** — Review applications, score credit, approve/reject
4. **Operations** — Create loan accounts, disburse, generate EMI schedule, post accruals
5. **Collections** — Sync delinquency, view buckets, record recovery actions
6. **Admin** — Configure products, interest rules, charges, view reports & audit logs

## Tech Stack

- React 18 + JavaScript (JSX)
- React Router DOM v6
- Axios for REST calls (with JWT injection + ApiResponse unwrapping)
- React Toastify for notifications
- Plain CSS with CSS variables

## Installation

```bash
npm install
npm start
```

The app runs on `http://localhost:3000`.

## Configuration

The frontend talks to the **API Gateway** (Spring Cloud Gateway) at port 8888 by default.

Edit `.env` if your gateway runs elsewhere:

```
REACT_APP_API_BASE_URL=http://localhost:8888
```

The gateway routes requests to individual microservices using lower-case service IDs:

| Service                    | Gateway prefix                          |
|---------------------------|-----------------------------------------|
| Identity / Auth           | `/identity-service`                     |
| Loan App Mgmt             | `/loancore360-m22`                      |
| Product                   | `/product-service`                      |
| Appraisal & Approval      | `/appraisal-service`                    |
| Loan Account & Disburse   | `/loanaccountanddisbursement`           |
| Loan Servicing            | `/loan-servicing-service`               |
| Collections / Delinquency | `/delinquency-collections-npamodule`    |
| GL Ledger                 | `/gl-ledger-service`                    |
| Analytics & Reports       | `/loancore360-analytics`                |
| Notifications             | `/notification`                         |

These prefixes live in `src/utils/constants.js` (`SERVICE` map).

## Authentication Flow

1. `POST /identity-service/auth/login` returns `{ token, username, role }`.
2. The token is stored in `localStorage` and attached to every request as `Authorization: Bearer <token>`.
3. The `userId` is decoded from the JWT `userId` claim.
4. For **CUSTOMER** users, the frontend tries to resolve a `customerId` by looking up the customer record via `/customers/contact/{username}`. If the lookup fails, the user is prompted to set up their customer profile on first visit.

## Project Structure

```
frontend/
├── public/
│   └── index.html
├── src/
│   ├── api/
│   │   ├── axiosClient.js          (gateway baseURL + interceptors)
│   │   ├── authApi.js
│   │   ├── userApi.js              (users + audit log)
│   │   ├── customerApi.js
│   │   ├── applicationApi.js       (+ documentApi)
│   │   ├── productApi.js           (+ interestRuleApi, chargeRuleApi)
│   │   ├── appraisalApi.js         (appraisal + approval)
│   │   ├── loanAccountApi.js       (+ disbursementApi)
│   │   ├── repaymentApi.js         (+ scheduleApi, accrualApi)
│   │   ├── collectionsApi.js
│   │   ├── ledgerApi.js
│   │   ├── analyticsApi.js         (+ reportsApi)
│   │   └── notificationApi.js
│   ├── components/
│   │   ├── common/                 (Loader, Modal, Badge, StatCard, EmptyState, CustomerSetup)
│   │   └── layout/                 (Sidebar, Topbar, MainLayout)
│   ├── context/
│   │   └── AuthContext.jsx
│   ├── pages/
│   │   ├── auth/                   (Login, Register, Unauthorized)
│   │   ├── customer/               (Dashboard, ApplyLoan, MyApplications, MyLoans, Repayments)
│   │   ├── branch/                 (Dashboard, Customers, Applications, NewApplication, Documents)
│   │   ├── approver/               (Dashboard, PendingApprovals, CreditAppraisal, DecisionHistory)
│   │   ├── operations/             (Dashboard, LoanAccounts, Disbursements, OpsRepayments, InterestAccrual)
│   │   ├── collections/            (Dashboard, OverdueAccounts, Buckets, ActionLog)
│   │   └── admin/                  (Dashboard, Products, InterestRules, Charges, Users, Reports, AuditLogs)
│   ├── routes/
│   │   └── ProtectedRoute.jsx
│   ├── styles/
│   │   └── global.css
│   ├── utils/
│   │   ├── constants.js
│   │   ├── helpers.js
│   │   └── jwt.js
│   ├── App.jsx
│   └── index.jsx
├── .env
└── package.json
```

## Backend Prerequisites

Before running the frontend, start the backend:
1. **Eureka** server (`8761`)
2. **API Gateway** (`8888`)
3. The 10 microservices

Make sure these env variables are set on the backend (each service uses `${VAR}` at startup): `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`.

## Role Strings

```
CUSTOMER, BRANCH_OFFICER, APPROVER, OPERATIONS, COLLECTIONS, ADMIN
```

## License

Built for the LoanCore360 banking project.
