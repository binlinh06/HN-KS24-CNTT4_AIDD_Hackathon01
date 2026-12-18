# DeskHub Booking — Implementation & Verification Plan

Each step below is executed sequentially, verified against the live MySQL + Spring Boot + React stack, and committed before proceeding to the next step.

---

## Step 0 — Baseline, Environment & Preparation Documents
- **Goal**: Establish a clean starter-kit commit, protect `.env`, document agent rules/specification/plan.
- **Files**: `AGENTS.md`, `docs/specification.md`, `docs/implementation-plan.md`.
- **Verification**:
  - `git log --oneline` shows Commit 1 as the unmodified starter-kit baseline.
  - `git check-ignore -v deskhub-booking/.env` confirms `.env` is ignored.
  - Database `deskhub_db` loads cleanly from `database/init.sql`, and `GET /api/health` returns `{"ok":true,"today":"2026-12-15"}`.
- **Commit**: `docs: add project conventions, specification, and implementation plan`.

---

## Step 1 — Feature 4.1: Search Fix, Zone Type Filter & Check-in
- **Backend changes**:
  - `BookingService.listBookings(status, zoneType, q)`: trim `q`, match case-insensitively, treat blank `q` as unfiltered; validate `zoneType` against `ZoneType` (`400` if invalid) and filter cleanly alongside `status` and `q`.
  - `BookingService.checkInBooking(id)` & `BookingController`: `POST /api/bookings/{id}/checkin` enforcing `404` (missing), `409` (non-`RESERVED` or `TODAY` outside `[startDate, endDate]`).
- **Frontend changes**:
  - `bookingsApi.js`: add `zoneType` param to `fetchBookings` and add `checkInBooking(id)`.
  - `App.jsx`: add zone type dropdown filter and `Check-in` button on `RESERVED` rows.
- **Verification**:
  - `GET /api/bookings?q=bui` → returns `#8`, `#22`.
  - `GET /api/bookings?q=%20%20Ly` → returns `#11`, `#12`.
  - `GET /api/bookings?q=%20%20%20` → returns all 22 bookings.
  - `GET /api/bookings?zoneType=QUIET&status=ACTIVE` → returns `#6`, `#8`.
  - `GET /api/bookings?zoneType=INVALID` → `400`.
  - `POST /api/bookings/1/checkin` → `200` (`ACTIVE`).
  - `POST /api/bookings/4/checkin` (before start date) → `409`.
  - `POST /api/bookings/21/checkin` (after end date) → `409`.
  - `POST /api/bookings/1/checkin` (already `ACTIVE`) → `409`.
  - `POST /api/bookings/999/checkin` → `404`.
  - Frontend `npm run build` succeeds.
- **Commit**: `feat(4.1): fix search, add zoneType filter and booking check-in`.

---

## Step 2 — Feature 4.2: Booking Extension, Fee Formula & MySQL History
- **Backend & MySQL changes**:
  - Add entity `BookingExtension` (`booking_extensions` table) and `BookingExtensionRepository`.
  - Add `ExtendBookingRequest` using Jackson `JsonNode` for strict integer validation.
  - Implement `BookingService.extendBooking(id, extraDays)` (`@Transactional`) and `getBookingDetail(id)` + `getExtensionHistory(id)`:
    - Strict `extraDays` in `1..10` (`400`).
    - Missing booking (`404`); non-`RESERVED`/`ACTIVE` or `endDate < TODAY` or `extensionCount >= 3` (`409`).
    - Customer 20-day cap summing `RESERVED` and `ACTIVE` bookings only (excluding `CANCELLED`/`COMPLETED`, using `newEndDate` for current booking, `<= 20` allowed, `> 20` → `409`).
    - Full-zone availability check on added days `[oldEndDate + 1, newEndDate]` per custom rule (`409`).
    - Fee: days 1–5 at 100% `dailyRate`, days 6–10 at 70% `dailyRate` (rounded to integer VND, without mutating `Zone.dailyRate`).
    - Save updated booking + `BookingExtension` row; return `{ booking, fee, history }`.
  - Add endpoints `POST /api/bookings/{id}/extend`, `GET /api/bookings/{id}`, `GET /api/bookings/{id}/extensions`.
- **Frontend changes**:
  - `bookingsApi.js`: add `extendBooking(id, extraDays)` and `fetchBookingDetail(id)`.
  - `App.jsx`: add `Gia hạn` action + input UI for `RESERVED`/`ACTIVE` bookings and `Lịch sử` panel fetching persisted history from MySQL.
- **Verification**:
  - Extend `#8` (`endDate = TODAY`) by 3 days → `200`, `fee = 450000`, history recorded.
  - Extend `#10` (`100,000/day`) by 8 days → `200`, `fee = 710000`, `GET /api/zones` confirms Open Hall B `dailyRate` is still `100000`.
  - Extend `#1` by 6 days (11 + 10 = 21 > 20) → `409`; extend `#1` by 5 days (10 + 10 = 20) → `200`.
  - Extend `#11` by 8 days (ignoring `#12` `CANCELLED`) → `200`.
  - Extend `#9` (`extensionCount = 3`) → `409`.
  - Extend `#5` (`endDate = 12-14 < TODAY`) → `409`.
  - Invalid `extraDays` (`0`, `11`, `2.5`, `"3"`, missing) → `400`; `#999` → `404`.
  - `GET /api/bookings/10` returns saved history from MySQL; reload UI still shows history.
- **Commit**: `feat(4.2): add booking extension, tiered fee calculation, and MySQL history`.

---

## Step 3 — Feature 4.3: Check-out Settlement, Full-Zone Policy & Monthly Report
- **Backend changes**:
  - Add `CheckoutBookingRequest` using `JsonNode` for strict boolean validation of `cardReturned`.
  - Add `MonthlyReportResponse` and `ZoneTypeReportItem` DTOs.
  - Implement `BookingService.checkOutBooking(id, cardReturned)` (`@Transactional`) and `POST /api/bookings/{id}/checkout`.
  - Implement `BookingService.getMonthlyReport(month)` and `ReportController` (`GET /api/reports/monthly?month=YYYY-MM`).
  - Ensure `GlobalExceptionHandler` handles invalid path/type parameters cleanly with `{ "error": "..." }`.
- **Frontend changes**:
  - `bookingsApi.js`: add `checkOutBooking(id, cardReturned)` and `fetchMonthlyReport(month)`.
  - `App.jsx`: add `Trả chỗ` action (choosing returned/lost card), display checkout settlement figures, and add Monthly Report section (month selector + 3-group summary table + totals).
- **Verification**:
  - Checkout `#5` (`cardReturned=true`, 1 day overdue) → `overstayFee=100000`, `cardFee=0`, `refundAmount=100000`, `extraCharge=0`.
  - Checkout `#6` (`cardReturned=false`, 5 days overdue capped at 3) → `overstayFee=540000`, `cardFee=200000`, `refundAmount=0`, `extraCharge=240000`.
  - Checkout `#8` (`cardReturned=false`, 0 days overdue) → `overstayFee=0`, `cardFee=200000`, `refundAmount=200000`, `extraCharge=0`.
  - Invalid `cardReturned` (missing, `"abc"`, `"true"`) → `400`; `#1` (`RESERVED`) → `409`; `#999` → `404`.
  - Post-checkout check-in / extend on `#5` → `409`.
  - Full-zone custom rule: `#3` + 2 days (hits `#4` on `12-18`) → `409`; `#3` + 1 day (`12-17`) → `200`.
  - Monthly report `month=2026-11` → `OPEN` (2, `1340000`), `QUIET` (1, `750000`), `PRIVATE` (1, `2100000`), total (4, `4190000`).
  - Monthly report `month=2026-13` and missing `month` → `400`.
- **Commit**: `feat(4.3): add booking checkout, deposit settlement, and monthly report`.

---

## Step 4 — Full-Stack Integration & Regression Verification
- Reset MySQL using original `database/init.sql` (stop backend → load `init.sql` → start backend via `.\gradlew.bat bootRun`).
- Verify existing endpoints (`GET /api/zones`, `GET /api/bookings`, `POST /api/bookings` including full-zone `409` check) still work without regression.
- Verify unit/integration tests (`.\gradlew.bat test`) and frontend build (`npm run build`).
- Open the live React UI (`http://localhost:5173`) in a real browser, run end-to-end flows for 4.1, 4.2, 4.3, reload page to verify persistence from MySQL, and confirm 0 red console errors.

---

## Step 5 — Agent Diff Review (4.4), Submission Evidence & Git Push
- Analyze `sample-agent.diff` without modifying it; document all 3 business logic bugs with sample-data consequences and fixes in `submission.md` Section 5.
- Record real commands and outputs in `submission.md` Sections 1–4 and `git log`, `git diff --stat`, `git status`, `npm run build` in Section 6.
- Commit `submission.md`, verify `git status` is clean and no forbidden files (`.env`, build folders, `node_modules`, exam PDF) are tracked, and push to GitHub.
