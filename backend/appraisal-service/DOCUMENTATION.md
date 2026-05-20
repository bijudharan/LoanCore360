# Module 2.4 — Credit Appraisal & Approval Workflow

## Module Description

The Credit Appraisal & Approval Workflow Module serves as the system's decision gate,
responsible for evaluating the creditworthiness of a loan application and recording a
formal approval outcome before any loan account can be created or disbursed.

It automates risk classification by computing a `RiskLevel` (LOW / MEDIUM / HIGH)
from the analyst's score at response time, keeping the database free of derived data.
The module enforces a duplicate appraisal guard to ensure each application is evaluated
exactly once. It implements a multi-stage approval workflow with an upsert strategy,
allowing an approver to revise a `Pending` or `SentBack` decision without creating
duplicate records, while permanently locking `Approved` or `Rejected` decisions against
modification. Ultimately, it transitions a reviewed application into a formally approved
state, ready for loan account creation in Module 2.5.

---

## 1. Architectural Component Breakdown

| Package | Technical Purpose | Implementation Detail |
|---|---|---|
| `config` | Inversion of Control (IoC) Configuration | Defines Bean definitions for Spring Security filter chain and OpenAPI documentation, managed by the Spring IoC container. |
| `enums` | Enumerated Type Definitions | Centralizes static, immutable domain values (`Decision`, `RiskLevel`). Ensures type safety and prevents hard-coded string literal comparisons throughout the business logic. |
| `Controller` | REST API Endpoints / Request Mapping | Acts as the entry point for the application. Handles HTTP request de-serialization and maps incoming URI paths to specific service methods via `@RestController`. |
| `dto` | Data Transfer Objects | Implements the Data Transfer Pattern. Decoupled from the database schema to prevent internal entity leaking and to enforce a clean API response contract. |
| `entity` | Object-Relational Mapping (ORM) | Java representations of the database schema. Annotated with JPA/Hibernate to manage state persistence and enforce column-level constraints via Jakarta Bean Validation. |
| `exception` | AOP-based Global Error Interception | Uses `@RestControllerAdvice` (Aspect-Oriented Programming) to intercept runtime exceptions and transform them into standardized JSON error responses. |
| `repository` | Data Access Layer (DAL) | Provides an abstraction over SQL. Extends `JpaRepository` to perform CRUD operations and custom derived queries without requiring boilerplate JDBC code. |
| `Service` | Business Logic Layer (BLL) | Contains the core domain logic and coordinates transactions. Responsible for risk scoring, duplicate detection, approval upsert logic, and decision finalization enforcement. |
| `security` | Stateless JWT Authentication | Implements a per-request `OncePerRequestFilter` that extracts and validates the Bearer token using a shared HMAC secret, then populates the `SecurityContext`. |

---

## 2. The Execution Pipeline (System Flow)

### Appraisal Submission Flow

1. **Ingress:** `AppraisalController` receives a `POST /appraisal/submit` request. The
   request body is de-serialized into a `CreditAppraisal` entity and validated by
   Jakarta Bean Validation (`@Valid`).

2. **Service Invocation:** The controller delegates to `CreditAppraisalService.submitAppraisal()`.

3. **Duplicate Check:** The `CreditAppraisalRepository` is queried via
   `findByApplicationId()`. If a record already exists, a `DuplicateAppraisalException`
   is thrown immediately — fail-fast on duplicate submissions.

4. **Exception Triggering:** The `GlobalExceptionHandler` intercepts
   `DuplicateAppraisalException` and returns an HTTP `409 Conflict` response with a
   standardized JSON error body.

5. **State Persistence:** `appraisedDate` is set to `LocalDate.now()` and the
   `CreditAppraisal` entity is persisted via the repository.

6. **Egress:** A `AppraisalResponse` DTO is returned, including the computed
   `RiskLevel` derived from the score — not stored in the database.

---

### Approval Decision Flow

1. **Ingress:** `ApprovalController` receives a `POST /approval/decide` request.
   The body is de-serialized into an `ApprovalStage` entity and validated.

2. **Service Invocation:** The controller delegates to `ApprovalStageService.recordDecision()`.

3. **Upsert Evaluation:** The `ApprovalStageRepository` is queried via
   `findByApplicationIdAndStageName()` to check if a stage record already exists for
   the given `applicationId` + `stageName` combination.

4. **Decision Guard:** If the existing record's decision is `Approved` or `Rejected`,
   an `InvalidDecisionException` is thrown — finalized decisions are immutable.

5. **State Persistence:**
   - If the stage exists with `Pending` or `SentBack` → the existing record is updated
     in place (upsert), preventing duplicate rows.
   - If no stage exists → a new `ApprovalStage` entity is created and persisted.
   - `decisionDate` is set to `LocalDateTime.now()` in both cases.

6. **Egress:** An `ApprovalResponse` DTO is returned, confirming the recorded decision
   and stage metadata.

---

## 3. Database Tables

Both tables live in the shared `loancore360` MySQL database alongside all other modules.
The schema uses `BIGINT UNSIGNED` PKs, explicit foreign keys, and named indexes throughout.

### CreditAppraisal

```sql
CREATE TABLE IF NOT EXISTS `CreditAppraisal` (
  `AppraisalID` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `ApplicationID` BIGINT UNSIGNED NOT NULL,
  `AnalystID`     BIGINT UNSIGNED NOT NULL,
  `Score`         INT NOT NULL,
  `Remarks`       VARCHAR(500) NULL,
  `AppraisedDate` DATE NOT NULL,
  PRIMARY KEY (`AppraisalID`),
  KEY `ix_appraisal_app`    (`ApplicationID`),
  KEY `ix_appraisal_analyst`(`AnalystID`),
  CONSTRAINT `fk_appraisal_application`
    FOREIGN KEY (`ApplicationID`) REFERENCES `LoanApplication`(`ApplicationID`)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_appraisal_analyst`
    FOREIGN KEY (`AnalystID`) REFERENCES `User`(`UserID`)
    ON DELETE RESTRICT ON UPDATE CASCADE
);
```

| Column | Type | Notes |
|---|---|---|
| AppraisalID | BIGINT UNSIGNED PK | Auto-generated |
| ApplicationID | BIGINT UNSIGNED | FK → LoanApplication; one appraisal per application enforced in service layer |
| AnalystID | BIGINT UNSIGNED | FK → User; the analyst who submitted the score |
| Score | INT | 0–100; drives RiskLevel computation |
| Remarks | VARCHAR(500) | Optional analyst notes |
| AppraisedDate | DATE | Set to `LocalDate.now()` on submission |

### ApprovalStage

```sql
CREATE TABLE IF NOT EXISTS `ApprovalStage` (
  `StageID`       BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `ApplicationID` BIGINT UNSIGNED NOT NULL,
  `ApproverID`    BIGINT UNSIGNED NOT NULL,
  `StageName`     VARCHAR(50) NOT NULL,
  `Decision`      ENUM('Pending','Approved','Rejected','SentBack') NOT NULL DEFAULT 'Pending',
  `DecisionDate`  DATETIME NULL,
  `Notes`         VARCHAR(500) NULL,
  PRIMARY KEY (`StageID`),
  UNIQUE KEY `uq_approvalstage_app_stagename` (`ApplicationID`, `StageName`),
  KEY `ix_approvalstage_app`     (`ApplicationID`),
  KEY `ix_approvalstage_approver`(`ApproverID`),
  CONSTRAINT `fk_approvalstage_application`
    FOREIGN KEY (`ApplicationID`) REFERENCES `LoanApplication`(`ApplicationID`)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_approvalstage_approver`
    FOREIGN KEY (`ApproverID`) REFERENCES `User`(`UserID`)
    ON DELETE RESTRICT ON UPDATE CASCADE
);
```

| Column | Type | Notes |
|---|---|---|
| StageID | BIGINT UNSIGNED PK | Auto-generated |
| ApplicationID | BIGINT UNSIGNED | FK → LoanApplication |
| ApproverID | BIGINT UNSIGNED | FK → User |
| StageName | VARCHAR(50) | e.g., "BranchReview", "CreditApproval" |
| Decision | ENUM | Pending / Approved / Rejected / SentBack; default Pending |
| DecisionDate | DATETIME | Set to `LocalDateTime.now()` when decision is recorded |
| Notes | VARCHAR(500) | Optional approver comments |

**Key constraint:** `UNIQUE KEY uq_approvalstage_app_stagename (ApplicationID, StageName)` —
the database itself enforces that only one record per stage name per application can exist,
which backs the upsert logic in the service layer.

### Cross-Module FK Dependencies

| FK Constraint | References | Owner Module |
|---|---|---|
| `fk_appraisal_application` | `LoanApplication.ApplicationID` | Module 2.2 |
| `fk_appraisal_analyst` | `User.UserID` | Module 2.1 |
| `fk_approvalstage_application` | `LoanApplication.ApplicationID` | Module 2.2 |
| `fk_approvalstage_approver` | `User.UserID` | Module 2.1 |

---

## 4. API Endpoints

### POST `/appraisal/submit`
Submit a credit appraisal for a loan application.

**Request Body:**
```json
{
  "applicationId": 101,
  "analystId": 5,
  "score": 72,
  "remarks": "Stable income, moderate debt ratio"
}
```

**Response (201 Created):**
```json
{
  "appraisalId": 1,
  "applicationId": 101,
  "analystId": 5,
  "score": 72,
  "remarks": "Stable income, moderate debt ratio",
  "appraisedDate": "2025-07-10",
  "riskLevel": "MEDIUM"
}
```

| Status | Condition |
|---|---|
| 201 Created | Appraisal submitted successfully |
| 409 Conflict | Appraisal already exists for this `applicationId` |
| 400 Bad Request | Validation failure (score out of range, missing fields) |

---

### GET `/appraisal/{applicationId}`
Fetch the appraisal result for a loan application.

**Response (200 OK):** Same structure as above.

| Status | Condition |
|---|---|
| 200 OK | Appraisal found |
| 404 Not Found | No appraisal exists for the given `applicationId` |

---

### POST `/approval/decide`
Record an approver's decision for a specific stage of a loan application.

**Request Body:**
```json
{
  "applicationId": 101,
  "approverId": 8,
  "stageName": "CreditApproval",
  "decision": "Approved",
  "notes": "All documents verified, score acceptable"
}
```

**Response (201 Created):**
```json
{
  "stageId": 3,
  "applicationId": 101,
  "approverId": 8,
  "stageName": "CreditApproval",
  "decision": "Approved",
  "decisionDate": "2025-07-10T14:30:00",
  "notes": "All documents verified, score acceptable"
}
```

| Status | Condition |
|---|---|
| 201 Created | Decision recorded successfully |
| 400 Bad Request | Attempting to change a finalized (Approved/Rejected) decision |
| 400 Bad Request | Validation failure (missing required fields) |

---

### GET `/approval/{applicationId}`
Fetch all approval stages for a loan application.

**Response (200 OK):**
```json
[
  {
    "stageId": 2,
    "applicationId": 101,
    "stageName": "BranchReview",
    "decision": "Approved",
    "decisionDate": "2025-07-09T10:00:00",
    "notes": "Documents complete"
  },
  {
    "stageId": 3,
    "applicationId": 101,
    "stageName": "CreditApproval",
    "decision": "Approved",
    "decisionDate": "2025-07-10T14:30:00",
    "notes": "Score acceptable"
  }
]
```

---

## 5. Security

JWT authentication is implemented via a custom `JwtAuthenticationFilter` extending
`OncePerRequestFilter`, ensuring the filter runs exactly once per request.

**Flow:**
1. Request arrives with `Authorization: Bearer <token>` header.
2. Filter extracts the token and delegates to `JwtService.extractUsername()` for
   HMAC signature verification using the shared secret.
3. On success, a `UsernamePasswordAuthenticationToken` is constructed and set
   into the `SecurityContextHolder`.
4. On failure (`ExpiredJwtException`, `MalformedJwtException`, `SignatureException`),
   the `SecurityContext` is cleared and Spring Security handles the `401/403`.

**Route Permissions (`SecurityConfig`):**

| Route | Access |
|---|---|
| `/swagger-ui/**`, `/v3/api-docs/**` | Public |
| `/appraisal/**` | Public (dev mode — `permitAll()`) |
| `/approval/**` | Public (dev mode — `permitAll()`) |
| All others | Authenticated |

> Note: `/appraisal/**` and `/approval/**` are `permitAll()` for development.
> These must be restricted to `ROLE_APPROVER` / `ROLE_ANALYST` before production.

---

## 6. Error Response Format

All exceptions are intercepted by `GlobalExceptionHandler` (`@RestControllerAdvice`)
and returned as a consistent JSON structure:

```json
{
  "timestamp": "2025-07-10T14:30:00",
  "status": 409,
  "error": "Conflict",
  "message": "Appraisal already exists for applicationId: 101"
}
```

| Exception | HTTP Status |
|---|---|
| `AppraisalNotFoundException` | 404 Not Found |
| `DuplicateAppraisalException` | 409 Conflict |
| `InvalidDecisionException` | 400 Bad Request |
| `MethodArgumentNotValidException` | 400 Bad Request |
| Any other `Exception` | 500 Internal Server Error |

---

## 7. Key Design Decisions

| Decision | Reason |
|---|---|
| `RiskLevel` computed, not stored | Avoids stale data; threshold changes require no DB migration |
| Upsert on `ApprovalStage` | Supports `SentBack` → resubmit flow without creating duplicate rows |
| Finalized decision guard | Prevents accidental overwrite of `Approved` / `Rejected` decisions |
| Stateless JWT | No session state; each service independently validates tokens using the shared HMAC secret |
| `ddl-auto=none` | Production-safe; schema is managed explicitly via SQL script, not auto-generated by Hibernate |
| Separate DTO from Entity | API response shape is decoupled from the database model; `RiskLevel` can be included in the response without a schema column |
| `PhysicalNamingStrategyStandardImpl` | Prevents Hibernate from converting `ApplicationID` → `application_id`; preserves exact column names from the schema |
