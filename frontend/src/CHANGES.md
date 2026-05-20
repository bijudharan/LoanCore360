# Delinquency & Collections NPA Module — Frontend Implementation Notes

**Date:** 2026-05-06  
**Module integrated:** `delinquency-collection-npa-service` (Spring Boot, port 8087)  
**Author:** Implementation via Claude Code

---

## What this module does (backend summary)

The `delinquency-collection-npa-service` manages Non-Performing Asset (NPA) tracking and collections workflow. It exposes three REST endpoints under `/api/collections/**`, all requiring `ROLE_COLLECTIONS`:

| Method | Endpoint | Purpose |
|--------|----------|---------|
| `POST` | `/api/collections/sync-status/{loanId}?dpd={dpd}` | Assigns a delinquency bucket to a loan based on Days Past Due |
| `POST` | `/api/collections/actions` | Records a collection action (CALL, VISIT, EMAIL, NOTICE) |
| `GET`  | `/api/collections/history/{loanId}` | Retrieves all collection actions for a loan (404 if none) |

**Bucket logic (backend):**
- DPD 0–30 → bucket `0-30`, status `ACTIVE`
- DPD 31–60 → bucket `31-60`, status `ACTIVE`
- DPD 61–90 → bucket `61-90`, status `ACTIVE`
- DPD > 90 → bucket `90+`, status `NPA`

---

## Files changed

### 1. `src/api/collectionsApi.js` — **Updated**

**What changed:** The file previously used placeholder endpoints that did not match the actual backend. Three backend-aligned methods were added/replaced:

| Old method | New/updated method | Notes |
|---|---|---|
| `recordAction(loanAccountId, data)` → `POST /collections/:id/actions` | `recordAction(data)` → `POST /collections/actions` | Flat body `{ loanAccountId, actionType, notes }`; backend sets `actionDate` automatically |
| `getActions(loanAccountId)` → `GET /collections/:id/actions` | `getHistory(loanId)` → `GET /collections/history/:loanId` | Renamed to match backend; returns 404 if no history |
| *(did not exist)* | `syncStatus(loanId, dpd)` → `POST /collections/sync-status/:loanId?dpd=` | New method for DPD sync feature |

Display-only methods (`getDelinquencyRecords`, `getOverdueAccounts`) are kept unchanged — they have no backend counterpart and are used only for the dashboard/overdue list views in mock mode.

---

### 2. `src/api/mockDB.js` — **Updated**

**What changed:** Seed data extended to provide realistic multi-bucket data for the Collections UI.

- **`loanAccounts`** — added 3 more loan accounts (IDs 2, 3, 4) for Priya Sharma, Acme Corp Ltd, and a second Rajesh Kumar loan (NPA).
- **`delinquency`** — expanded from 1 record to 4, one per bucket:
  - `delinquencyId: 1` — LN20250001, Rajesh Kumar, 15 DPD, `0-30`, status `ACTIVE`
  - `delinquencyId: 2` — LN20250002, Priya Sharma, 45 DPD, `31-60`, status `ACTIVE`
  - `delinquencyId: 3` — LN20250003, Acme Corp Ltd, 72 DPD, `61-90`, status `ACTIVE`
  - `delinquencyId: 4` — LN20240004, Rajesh Kumar, 120 DPD, `90+`, status `NPA`
- **`collectionActions`** — seeded with 3 sample actions (CALL, EMAIL, NOTICE) across loans 2, 3, 4.
- **`_counters`** — updated: `loanAccounts: 5`, `delinquency: 5`, `collectionActions: 4`.
- **Status values** corrected from `'Active'` to `'ACTIVE'`/`'NPA'` to match backend enum casing.

> **Note for real backend:** Clear/reset the mock DB (`window.resetMockDB()` in browser console) before switching to a live backend so stale localStorage data does not interfere.

---

### 3. `src/api/mockHandler.js` — **Updated**

**What changed:** Three new mock handlers added inside the `COLLECTIONS` section (placed before the legacy handlers so they take priority):

#### `POST /collections/sync-status/:loanId?dpd=`
- Reads `dpd` from query params.
- Applies the same bucket-assignment logic as the backend service.
- Finds existing delinquency record for the loan and updates it, or creates a new record if none exists.
- Returns `{ loanId, dpd, currentBucket, accountStatus, message }` — matching `DelinquencyResponseDTO`.

#### `POST /collections/actions`
- Flat endpoint — reads `{ loanAccountId, actionType, notes }` from body.
- Auto-assigns `actionDate = new Date().toISOString()` (mirrors backend behaviour).
- Also updates `lastActionDate` on the related delinquency record.
- Returns a success string, matching the backend's plain-string response.

#### `GET /collections/history/:loanId`
- Filters `collectionActions` by `loanAccountId`.
- Returns `404` with message `"No collection history found for Loan ID: {id}"` when empty — matching `ResourceNotFoundException` behaviour in the backend.

---

### 4. `src/pages/collections/OverdueAccounts.jsx` — **Updated**

**What changed:**

- **Action type values** changed from `'Call'` / `'Visit'` / `'Email'` / `'Notice'` to `'CALL'` / `'VISIT'` / `'EMAIL'` / `'NOTICE'` — matching the `ActionType` enum defined in the backend.
- **`recordAction` call** updated from `recordAction(selected.loanAccountId, { ...formData, actionDate })` to `recordAction({ loanAccountId: ..., actionType: ..., notes: ... })` — using the new flat-body API signature and removing the manually set `actionDate` (backend sets this automatically).

---

### 5. `src/pages/collections/ActionLog.jsx` — **Rewritten**

**What changed:** Significant update to align with the backend history endpoint.

- API call changed from `collectionsApi.getActions(loanAccountId)` to `collectionsApi.getHistory(loanId)`.
- `searched` state flag added so "No actions recorded" empty state only shows after a search is performed (previously showed on initial render).
- `ACTION_LABEL` map added to display human-readable labels (`CALL` → `"Phone Call"`, etc.) while the underlying values remain uppercase enums.
- 404 response from backend is now handled gracefully (treated as "no history", not an error toast).
- Column "By" (officer name) removed — this field is not part of the backend `CollectionAction` entity.
- Added `onKeyDown` Enter support on the input field for UX convenience.

---

### 6. `src/pages/collections/SyncStatus.jsx` — **New file**

**What changed:** New page created at `src/pages/collections/SyncStatus.jsx`.

This page exposes the backend's core `sync-status` endpoint which had no UI before. Collections officers can:
1. Enter a Loan Account ID and the current Days Past Due value.
2. Submit the form — calls `POST /api/collections/sync-status/{loanId}?dpd={dpd}`.
3. See the result card: assigned bucket, severity label, account status, and the confirmation message from the backend.

The result card is colour-coded by bucket severity (amber → orange → red → dark red).

---

### 7. `src/App.jsx` — **Updated**

**What changed:**
- Imported `SyncStatus` from `./pages/collections/SyncStatus`.
- Added route `<Route path="sync-status" element={<SyncStatus />} />` inside the `/collections/*` protected route block.

---

### 8. `src/components/layout/Sidebar.jsx` — **Updated**

**What changed:** Added one menu entry to the `COLLECTIONS` role menu:

```js
{ path: '/collections/sync-status', label: 'Sync DPD Status', icon: '🔄' }
```

The Collections sidebar now has 5 items: Dashboard, Overdue Accounts, Buckets, Action Log, Sync DPD Status.

---

## How to test in mock mode

Login as the Collections Officer:
- **Email:** `collections@bank.com`
- **Password:** `collections123`

| Feature | Where | Steps |
|---|---|---|
| View overdue accounts by bucket | Overdue Accounts | Filter dropdown |
| Record a collection action | Overdue Accounts | Click "Record Action" on any row |
| View action history for a loan | Action Log | Enter Loan ID (try `2`, `3`, or `4`) → Load History |
| Sync DPD / update bucket | Sync DPD Status | Enter Loan ID + DPD → Sync Status |

---

## Integration notes for real backend

When switching from mock to live backend (`REACT_APP_USE_MOCK=false`):

1. Set `REACT_APP_API_BASE_URL` to point to the API Gateway (the backend runs on port 8087 but is exposed via the gateway).
2. The gateway injects `X-User-Id`, `X-Role`, `X-Username` headers — the backend's `GatewayHeaderFilter` picks these up for role enforcement. The frontend's JWT token is forwarded via the existing `Authorization` header interceptor in `axiosClient.js`.
3. The `getOverdueAccounts()` and `getDelinquencyRecords()` methods in `collectionsApi.js` have **no backend counterpart** in this service. For the dashboard and overdue list to work with a real backend, you will need to either: (a) add those endpoints to the backend, or (b) source delinquency records from a separate reporting/query service.
4. `getHistory` returns a `404` when no history exists for a loan — the frontend handles this gracefully (shows empty state rather than error toast).
