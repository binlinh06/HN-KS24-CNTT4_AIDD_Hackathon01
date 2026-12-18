# DeskHub Booking — Project Conventions for AI Agents

This document defines concrete, verifiable engineering rules for working on `deskhub-booking`. Every change made by an agent must comply with all rules below before being committed.

## 1. Repository Layout & Protected Files

- `deskhub-booking/backend/`: Java 17 + Spring Boot 3.3.5 + MySQL 8 (port `8080`, run via `gradlew` / `gradlew.bat`).
- `deskhub-booking/frontend/`: React 18 + Vite 5 (port `5173`, proxies `/api` to `http://localhost:8080`).
- `deskhub-booking/database/init.sql`: Reference database reset & seed script.
- `sample-agent.diff`: Code review artifact for section 4.4.
- `submission.md`: Final submission report and real execution evidence.
- `docs/specification.md`: Detailed business rules, edge cases, out-of-scope list, and custom rule decision.
- `docs/implementation-plan.md`: Step-by-step execution and verification plan.

**Protected files (DO NOT MODIFY):**
- `sample-agent.diff`
- `deskhub-booking/database/init.sql`
- `deskhub-booking/.env.example`
- `DESKHUB_TODAY` in `deskhub-booking/.env` (must remain `2026-12-15`)

## 2. Naming & Code Structure Conventions

- All newly created files, Java classes, methods, variables, JSON fields, React components, MySQL tables, and MySQL columns MUST use meaningful English names.
- Conventions:
  - Java classes / enums / React components: `PascalCase` (e.g., `BookingExtension`, `CheckoutBookingRequest`, `MonthlyReportResponse`).
  - Java fields / methods / JSON keys / JS identifiers: `camelCase` (e.g., `extraDays`, `cardReturned`, `previousEndDate`, `overstayFee`).
  - MySQL tables and columns: `snake_case` (e.g., `booking_extensions`, `booking_id`, `previous_end_date`, `new_end_date`, `extra_days`, `extended_at`).
  - Constants: `UPPER_SNAKE_CASE` (e.g., `MAX_EXTRA_DAYS`, `LOST_CARD_FEE`, `MAX_OVERSTAY_BILLABLE_DAYS`).
- Layering in Backend:
  - `controller/`: HTTP mapping and response shaping only; no business calculations.
  - `service/`: Business rules, validation, calculations, and transaction boundaries (`@Transactional`).
  - `repository/`: Spring Data JPA queries.
  - `model/`: JPA entities and enums.
  - `dto/`: Request/response payloads and strict JSON deserialization wrappers.
- Frontend API calls MUST live in `frontend/src/api/bookingsApi.js`; UI components stay in `frontend/src/`.

## 3. Verifiable Business & Technical Invariants

1. **System Date (`TODAY`)**:
   - Always obtain current date via `BookingService.getToday()` (configured by `DESKHUB_TODAY`).
   - NEVER call `LocalDate.now()` in production business logic.
2. **Inclusive Date Span**:
   - Number of days of any booking period is `ChronoUnit.DAYS.between(startDate, endDate) + 1`.
3. **Seat-Holding Statuses**:
   - Only `RESERVED` and `ACTIVE` bookings hold seats and count toward a customer's 20-day cap.
   - `CANCELLED` and `COMPLETED` bookings NEVER hold seats and NEVER count toward the 20-day cap.
4. **Customer Matching**:
   - Exact match on `customerName` when calculating the customer 20-day held limit.
   - Search query `q` MUST trim leading/trailing whitespace and match `customerName` case-insensitively (`Locale.ROOT`); blank/whitespace-only `q` does not filter by name.
5. **Money & Immutability**:
   - All monetary values are integer VND rounded to the nearest đồng (`Math.round`).
   - NEVER mutate `Zone` entity fields (especially `zone.dailyRate`) during fee calculation.
6. **Strict Input Validation & Error Contract**:
   - Every API error MUST return JSON `{ "error": "<message>" }` via `ApiException` and `GlobalExceptionHandler`.
   - Status code semantics:
     - `400 Bad Request`: missing/malformed/out-of-range/wrong-type inputs (`zoneType`, `extraDays`, `cardReturned`, `month`).
     - `404 Not Found`: unknown booking ID or zone ID.
     - `409 Conflict`: invalid booking state or business rule violation (check-in outside period, overdue extension, >3 extensions, >20 held days, full zone on extension days, checkout non-ACTIVE, post-COMPLETED operations).
   - Use Jackson `JsonNode` for `extraDays` (accept JSON integral numbers only, reject floats like `2.5` or strings like `"3"`) and `cardReturned` (accept JSON booleans only, reject strings like `"abc"` or `"true"`, numbers, or `null`).
7. **Dataset Independence**:
   - NEVER hardcode booking IDs, zone IDs, customer names, dates, or rates from `init.sql` in backend or frontend business logic. Code must pass on any dataset with the same schema.
8. **Database Compatibility**:
   - New tables (such as `booking_extensions`) MUST be auto-created by Hibernate (`spring.jpa.hibernate.ddl-auto=update`) so the backend works immediately after running the unmodified `database/init.sql`.

## 4. Preservation of Existing Functionality

Do not regress any existing endpoints or UI flows:
- `GET /api/health`
- `GET /api/zones`
- `GET /api/bookings` (ordered by `id ASC`, filtering by `status` and `q`)
- `POST /api/bookings` (input validation, 14-day max, fee/deposit calculation, full-zone 409 check)
- React create-booking form, status filter, customer search, and booking table.

## 5. Git Hygiene & Verification Gate

- First commit must be the unmodified starter-kit baseline.
- Make incremental commits per milestone (at least 3 commits after the baseline).
- NEVER stage or commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, or `frontend/dist/`.
- Before each commit:
  1. Run backend via `.\gradlew.bat bootRun` against MySQL loaded from `database/init.sql`.
  2. Execute real API calls (`curl.exe`) testing both success and error cases for that milestone and capture exact output.
  3. Run `npm run build` in `deskhub-booking/frontend/` and confirm exit code `0`.
  4. Check `git status` and `git diff --stat` to verify scope discipline and zero ignored/secret files tracked.
