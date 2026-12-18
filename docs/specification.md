# DeskHub Booking — Technical & Functional Specification

## 1. Context & Global Rules

DeskHub operates a co-working space with 3 zone categories (`OPEN`, `QUIET`, `PRIVATE`) managed by `deskhub-booking` (Spring Boot 3 + MySQL 8 backend on port `8080`, React + Vite frontend on port `5173`).

Global invariants:
- `TODAY` is loaded from `DESKHUB_TODAY` (default `2026-12-15`) via `BookingService.getToday()`.
- Booking duration is inclusive: `days = (endDate - startDate) + 1`; `bookingFee = days * zone.dailyRate`.
- Seat-holding statuses: `RESERVED`, `ACTIVE`. Non-holding statuses: `CANCELLED`, `COMPLETED`.
- A zone is full on date `d` when the number of seat-holding bookings covering `d` (`startDate <= d <= endDate`) equals `zone.seatCount`.
- Same customer = exact equality on `customerName`.
- All VND amounts are integers rounded to the nearest đồng.
- All error responses have JSON body `{ "error": "..." }` with status `400`, `404`, or `409`.

---

## 2. Feature 4.1 — Customer Search Fix, Zone Type Filter & Check-in

### 2.1 `GET /api/bookings`
Query parameters (all optional, freely combinable):
- `status`: `RESERVED | ACTIVE | COMPLETED | CANCELLED` (empty/omitted = no filter; other value → `400`).
- `zoneType`: `OPEN | QUIET | PRIVATE` (empty/omitted = no filter; other value → `400`).
- `q`: customer name keyword.
  - Trim leading/trailing whitespace before matching.
  - If `q` is null, empty, or whitespace-only after trim → do not filter by customer name (return all matching bookings).
  - Case-insensitive substring match (`customerName.toLowerCase(Locale.ROOT).contains(trimmedLower)`).
- Ordering: ascending by `id` (`ORDER BY id ASC`).
- Response `200 OK`: `{ "bookings": [ ... ] }`.

### 2.2 `POST /api/bookings/{id}/checkin`
Transitions a booking from `RESERVED` to `ACTIVE`.
- Validations (in order):
  1. Booking `id` does not exist → `404 Not Found`.
  2. `booking.status != RESERVED` → `409 Conflict`.
  3. `TODAY < startDate` or `TODAY > endDate` → `409 Conflict`. (`TODAY == startDate` and `TODAY == endDate` are allowed.)
- Action: update `status = ACTIVE`, persist to MySQL.
- Response `200 OK`: `{ "booking": { ... } }`.

### 2.3 Frontend UI (4.1)
- Add zone type `<select>` filter (`Tất cả loại khu`, `OPEN`, `QUIET`, `PRIVATE`) alongside `status` filter and customer search input `q`.
- Display a `Check-in` action button on every `RESERVED` booking row; show clear success/error feedback in banner and refresh booking list.

### 2.4 Edge Cases (4.1)
| Case | Expected Result |
|---|---|
| `q=bui` (lowercase) | Matches `Bui Thanh Mai` (`#8`, `#22`) |
| `q=%20%20Ly%20%20` (leading/trailing spaces) | Trimmed to `ly`, matches `Ly Hoang Yen` (`#11`, `#12`) |
| `q=%20%20%20` (spaces only) | Treated as empty; returns all bookings |
| `zoneType=QUIET&status=ACTIVE` | Combined filter returns `#6`, `#8` |
| `zoneType=VIP` or `zoneType=open` | `400 Bad Request` (`Invalid zoneType filter`) |
| Check-in on `TODAY == startDate` (`#1`) | `200 OK`, status becomes `ACTIVE` |
| Check-in before `startDate` (`#4`, starts `12-18`) | `409 Conflict` |
| Check-in after `endDate` (`#21`, ended `12-13`) | `409 Conflict` |
| Check-in on `ACTIVE`/`COMPLETED`/`CANCELLED` | `409 Conflict` |
| Check-in on non-existent booking (`#999`) | `404 Not Found` |

---

## 3. Feature 4.2 — Daily Extension, Fee Calculation & MySQL History

### 3.1 Database Schema (`booking_extensions`)
Auto-created by Hibernate JPA entity `BookingExtension`:
- `id BIGINT AUTO_INCREMENT PRIMARY KEY`
- `booking_id BIGINT NOT NULL` (foreign key / reference to `bookings.id`)
- `previous_end_date DATE NOT NULL`
- `new_end_date DATE NOT NULL`
- `extra_days INT NOT NULL`
- `fee INT NOT NULL`
- `extended_at DATE NOT NULL` (`TODAY`)

### 3.2 `POST /api/bookings/{id}/extend`
Request body: `{ "extraDays": <integer 1..10> }`.

Validations (in order):
1. `extraDays` validation: request body missing, `extraDays` missing/null, non-integer (float like `2.5`, string like `"3"`, boolean), `< 1`, or `> 10` → `400 Bad Request`.
2. Booking `id` does not exist → `404 Not Found`.
3. `booking.status` is neither `RESERVED` nor `ACTIVE` (i.e., `COMPLETED` or `CANCELLED`) → `409 Conflict`.
4. `booking.endDate.isBefore(TODAY)` (already overdue) → `409 Conflict`. (`booking.endDate.equals(TODAY)` IS allowed.)
5. `booking.extensionCount >= 3` → `409 Conflict` (4th extension rejected).
6. Customer 20-day limit: compute total days across all `RESERVED` and `ACTIVE` bookings of the same exact `customerName`, using `newEndDate = oldEndDate.plusDays(extraDays)` for the current booking and excluding `CANCELLED` and `COMPLETED` bookings (and never double-counting the current booking). If `totalHeldDays > 20` → `409 Conflict`. (`totalHeldDays == 20` IS allowed.)
   - Note: The 14-day maximum applies ONLY to `POST /api/bookings`, NOT to extensions.
7. Full-zone availability on added days `[oldEndDate + 1, newEndDate]`: per our custom rule in Section 5, if any added day has `>= zone.seatCount` other seat-holding bookings → `409 Conflict`.

Fee calculation (without mutating `zone.dailyRate`):
- `fullPriceDays = Math.min(extraDays, 5)`
- `discountedDays = Math.max(0, extraDays - 5)`
- `discountedDailyRate = (int) Math.round(zone.getDailyRate() * 0.7)`
- `fee = fullPriceDays * zone.getDailyRate() + discountedDays * discountedDailyRate`

State updates (atomic `@Transactional`):
- `booking.endDate = newEndDate`
- `booking.extensionCount = booking.extensionCount + 1`
- `booking.extensionFee = booking.extensionFee + fee`
- Insert one `BookingExtension` row (`bookingId`, `previousEndDate = oldEndDate`, `newEndDate`, `extraDays`, `fee`, `extendedAt = TODAY`).

Response `200 OK`:
```json
{
  "booking": { "...updated booking..." },
  "fee": 710000,
  "history": [
    {
      "id": 1,
      "bookingId": 10,
      "previousEndDate": "2026-12-20",
      "newEndDate": "2026-12-28",
      "extraDays": 8,
      "fee": 710000,
      "extendedAt": "2026-12-15"
    }
  ]
}
```

### 3.3 `GET /api/bookings/{id}` & `GET /api/bookings/{id}/extensions`
- `GET /api/bookings/{id}` → `200 OK`: `{ "booking": { ... }, "history": [ ... ] }` (`404` if not found).
- `GET /api/bookings/{id}/extensions` → `200 OK`: `{ "bookingId": id, "history": [ ... ] }` (`404` if not found).

### 3.4 Frontend UI (4.2)
- Add `Gia hạn` button on `RESERVED` and `ACTIVE` rows opening an inline/modal form to enter `extraDays` (1–10) and submit.
- Add `Lịch sử` button on booking rows to fetch and display extension history directly from MySQL (`GET /api/bookings/{id}`) so data persists across page reloads.

### 3.5 Edge Cases (4.2)
| Case | Expected Result |
|---|---|
| `extraDays` missing, `0`, `-1`, `11`, `2.5`, `"3"`, `true` | `400 Bad Request` |
| Extend `1..5` days | `extraDays * dailyRate` (100%) |
| Extend `6..10` days (e.g., `#10` + 8 days at `100,000`) | `5 * 100,000 + 3 * 70,000 = 710,000`; `zone.dailyRate` remains `100,000` in DB |
| Booking duration after extension > 14 days (e.g., `#10` 7 + 8 = 15 days) | Allowed (`200 OK`), 14-day cap is creation-only |
| Customer total held days == 20 (`#1` 5d + `#7` 10d, extend `#1` by 5d → 20d) | Allowed (`200 OK`) |
| Customer total held days == 21 (`#1` + 6d → 21d) | `409 Conflict` |
| Customer has `CANCELLED` booking (`#11` 4d + `#12` CANCELLED 12d, extend `#11` by 8d) | Only counts `4 + 8 = 12 <= 20` → `200 OK` |
| Booking has `extensionCount == 3` (`#9`) | 4th extension → `409 Conflict` |
| Booking ends exactly `TODAY` (`#8`, `endDate = 2026-12-15`) | Allowed (`200 OK`) |
| Overdue booking (`#5`, `endDate = 2026-12-14 < TODAY`) | `409 Conflict` |
| `COMPLETED` or `CANCELLED` booking | `409 Conflict` |
| Non-existent booking (`#999`) | `404 Not Found` |

---

## 4. Feature 4.3 — Check-out, Deposit Settlement & Monthly Report

### 4.1 `POST /api/bookings/{id}/checkout`
Request body: `{ "cardReturned": true | false }`.

Validations (in order):
1. `cardReturned` validation: missing body, missing field, `null`, or non-boolean JSON value (e.g., `"abc"`, `"true"`, `1`) → `400 Bad Request`.
2. Booking `id` does not exist → `404 Not Found`.
3. `booking.status != ACTIVE` → `409 Conflict`.

Settlement calculation:
- `overdueDays = Math.max(0, (int) ChronoUnit.DAYS.between(booking.getEndDate(), today))`
  - Early checkout (`today < endDate`) has `overdueDays = 0` and no refund for unused days.
- `billableOverdueDays = Math.min(overdueDays, 3)` (capped at 3 days max).
- `overstayFee = billableOverdueDays * booking.getZone().getDailyRate()`
- `cardFee = cardReturned ? 0 : 200_000`
- `totalPenalty = overstayFee + cardFee`
- If `booking.deposit >= totalPenalty`:
  - `refundAmount = booking.deposit - totalPenalty`
  - `extraCharge = 0`
- Else (`booking.deposit < totalPenalty`):
  - `refundAmount = 0`
  - `extraCharge = totalPenalty - booking.deposit`

State updates:
- Save `overstayFee`, `cardFee`, `refundAmount`, `extraCharge`, `status = COMPLETED`, `checkoutDate = TODAY`.
- Response `200 OK`: `{ "booking": { ... } }`.
- Post-condition: `COMPLETED` bookings cannot be checked in, extended, or checked out again (`409 Conflict`).

### 4.2 `GET /api/reports/monthly?month=YYYY-MM`
Validations:
- `month` must be present, match `^\d{4}-\d{2}$`, and parse to a valid `YearMonth` (e.g., `2026-13`, `2026-00`, `2026-1`, `abc`, empty, or omitted → `400 Bad Request`).

Aggregation rules:
- Include ONLY bookings where `status == COMPLETED` and `checkoutDate != null` and `YearMonth.from(checkoutDate).equals(targetMonth)` (rental `startDate`/`endDate` are ignored).
- Revenue per booking: `bookingFee + extensionFee + overstayFee + cardFee`.
- Always return all 3 zone types in deterministic order `OPEN`, `QUIET`, `PRIVATE` (0 count & 0 revenue if a group has no matching bookings), plus `totalBookings` and `totalRevenue`.

Response `200 OK`:
```json
{
  "month": "2026-11",
  "groups": [
    { "zoneType": "OPEN", "bookingCount": 2, "revenue": 1340000 },
    { "zoneType": "QUIET", "bookingCount": 1, "revenue": 750000 },
    { "zoneType": "PRIVATE", "bookingCount": 1, "revenue": 2100000 }
  ],
  "totalBookings": 4,
  "totalRevenue": 4190000
}
```

### 4.3 Frontend UI (4.3)
- Add `Trả chỗ` button on `ACTIVE` rows allowing selection of card return status (`Đã trả thẻ` / `Mất thẻ`) before confirming checkout; show settled amounts (`overstayFee`, `cardFee`, `refundAmount`, `extraCharge`, `checkoutDate`) in the table/banner.
- Add a Monthly Report card with month picker (`YYYY-MM`, default `2026-11`) and `Xem báo cáo` button displaying all 3 zone types (`OPEN`, `QUIET`, `PRIVATE`) and totals.

### 4.4 Edge Cases (4.3)
| Case | Expected Result |
|---|---|
| On-time checkout (`#8`, `endDate = 12-15`), card returned | `overstayFee = 0`, `cardFee = 0`, `refundAmount = 400,000`, `extraCharge = 0` |
| Early checkout (`#3`, `endDate = 12-16`), card returned | `overdueDays = 0`, no partial rental refund, full deposit refunded |
| Overdue 1–3 days (`#5`, 1 day overdue, card returned) | `overstayFee = 100,000`, `cardFee = 0`, `refundAmount = 100,000`, `extraCharge = 0` |
| Overdue >= 4 days (`#6`, 5 days overdue, lost card) | Capped at 3 days: `overstayFee = 540,000`, `cardFee = 200,000`, `T = 740,000`, deposit `500,000` → `refundAmount = 0`, `extraCharge = 240,000` |
| Lost card on time (`#8`, `cardReturned = false`) | `overstayFee = 0`, `cardFee = 200,000`, `refundAmount = 200,000`, `extraCharge = 0` |
| `cardReturned` missing, `null`, `"abc"`, `"true"`, `1` | `400 Bad Request` |
| Checkout `RESERVED` / `COMPLETED` / `CANCELLED` | `409 Conflict` |
| Checkout non-existent booking | `404 Not Found` |
| After checkout (`COMPLETED`), try check-in or extend | `409 Conflict` |
| Report `month=2026-11` | `OPEN` (2, 1,340,000), `QUIET` (1, 750,000), `PRIVATE` (1, 2,100,000), Total (4, 4,190,000) |
| Report month with zero checkouts (`2026-01`) | All 3 groups present with `bookingCount: 0, revenue: 0`; totals `0` |
| Report `month` missing, `2026-13`, `2026-00`, `invalid` | `400 Bad Request` |

---

## 5. Quy tắc nghiệp vụ tự quyết (Mục 4.3) — Gia hạn khi khu đã hết chỗ

### Câu hỏi
Khi một đơn thuê (`RESERVED` hoặc `ACTIVE`) yêu cầu gia hạn thêm `extraDays` ngày (khoảng ngày mới là `[oldEndDate + 1, oldEndDate + extraDays]`), nếu có ít nhất một ngày trong khoảng ngày thêm đó mà tất cả `seatCount` chỗ của khu đã bị các đơn `RESERVED`/`ACTIVE` khác giữ kín, hệ thống nên xử lý thế nào?

### Quyết định
**Không cho phép gia hạn**: hệ thống từ chối yêu cầu với mã HTTP `409 Conflict` và thân JSON:
```json
{ "error": "The zone has no free seat on at least one requested extension day" }
```
Khi bị từ chối:
- Không thay đổi `endDate`, `extensionCount`, `extensionFee` của đơn.
- Không ghi dòng mới vào bảng `booking_extensions`.
- Không phát sinh phí gia hạn.

Chi tiết thuật toán kiểm tra:
- Chỉ duyệt các ngày được thêm mới `d` từ `oldEndDate.plusDays(1)` đến `newEndDate` (bao gồm cả hai đầu).
- Lấy danh sách các đơn `RESERVED` và `ACTIVE` cùng `zone_id` có `id != booking.id`.
- Với mỗi ngày `d`, đếm số đơn khác có `startDate <= d && endDate >= d`. Nếu số đơn này `>= zone.seatCount` thì trả về `409 Conflict`.

### Lý do
1. **Bảo đảm ràng buộc vật lý chỗ ngồi**: mỗi khu chỉ có đúng `seatCount` ghế (đặc biệt phòng riêng `Private Booth 1/2` chỉ có `1` chỗ). Cho gia hạn đè lên đơn đã đặt trước sẽ gây overbooking và xung đột trực tiếp với khách khác đã giữ chỗ hợp lệ.
2. **Nhất quán với nghiệp vụ tạo đơn sẵn có**: `POST /api/bookings` đã áp dụng đúng quy tắc từ chối bằng `409 Conflict` khi khu hết chỗ trong bất kỳ ngày nào của kỳ thuê.
3. **Minh bạch chi phí & dữ liệu**: không tự ý đổi khu cho khách hay tự đặt thêm phụ phí ngoài biểu giá đã quy định; lễ tân có thể tạo đơn mới ở khu khác còn trống nếu khách đồng ý.

### Ca kiểm (dữ liệu mẫu `init.sql`)
- Bối cảnh: Khu `#5` (`Private Booth 1`, `seatCount = 1`, giá `300.000/ngày`) có đơn `#3` (`Pham Gia Huy`, `ACTIVE`, `2026-12-10` → `2026-12-16`) và đơn `#4` (`Le Thu Ha`, `RESERVED`, `2026-12-18` → `2026-12-22`).
- **Ca chặn (`409`)**: Gọi `POST /api/bookings/3/extend` với `{"extraDays": 2}` (thêm `2026-12-17` và `2026-12-18`). Ngày `2026-12-18` đã có đơn `#4` giữ `1/1` chỗ → hệ thống trả `409 Conflict`, đơn `#3` giữ nguyên `endDate = 2026-12-16`, `extensionCount = 0`, không có bản ghi lịch sử.
- **Ca hợp lệ (`200`)**: Gọi `POST /api/bookings/3/extend` với `{"extraDays": 1}` (chỉ thêm `2026-12-17`, chưa đụng `#4`) → thành công `200 OK`, `endDate = 2026-12-17`, `fee = 300000`, `extensionCount = 1`, ghi 1 dòng lịch sử.

---

## 6. Phạm vi không làm (Out of Scope)

Các nội dung sau cố ý không nằm trong phạm vi triển khai:
- Đăng nhập, phân quyền tài khoản nhân viên/quản trị (auth/RBAC).
- Huỷ đơn (`CANCELLED`), xoá đơn, hoặc chỉnh sửa `startDate`, `zone`, `customerName` của đơn đã tạo.
- Quản lý số ghế chi tiết trong khu hoặc tự động chuyển khu khi khu hiện tại hết chỗ.
- Hoàn tiền theo ngày chưa sử dụng khi trả chỗ sớm hơn `endDate`.
- Tích hợp cổng thanh toán trực tuyến, xuất file PDF/Excel, hoặc gửi email/SMS thông báo.
- Sửa đổi `database/init.sql`, `sample-agent.diff`, hoặc thay đổi `DESKHUB_TODAY`.
