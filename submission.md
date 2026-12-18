# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:** Trần Ngọc Linh
- **Lớp:** KS24 (HN-KS24-CNTT4)
- **Link repository GitHub:** https://github.com/binlinh06/HN-KS24-CNTT4_AIDD_Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17 (Eclipse Temurin 17.0.21.1+2 cho Gradle toolchain; hệ thống OpenJDK 21.0.11), Node.js v22.18.0, npm 11.5.2

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):

```text
- Quy ước dự án cho agent (cụ thể, kiểm chứng được): AGENTS.md
- Tài liệu đặc tả nghiệp vụ (gồm trường hợp biên, phạm vi không làm và quy tắc tự quyết mục 4.3): docs/specification.md
- Kế hoạch triển khai chia bước, mỗi bước kèm cách kiểm chứng và mốc commit: docs/implementation-plan.md

Quyết định cho trường hợp "gia hạn khi khu đã hết chỗ" (mục 4.3):
- Tệp: docs/specification.md
- Mục: "5. Quy tắc nghiệp vụ tự quyết (Mục 4.3) — Gia hạn khi khu đã hết chỗ"
- Tóm tắt quyết định: Từ chối gia hạn và trả về HTTP 409 Conflict ({"error": "The zone has no free seat on at least one requested extension day"}) khi có ít nhất một ngày được thêm mới trong khoảng [oldEndDate + 1, newEndDate] mà số đơn giữ chỗ (RESERVED/ACTIVE) khác đơn hiện tại đạt >= seatCount của khu; không cập nhật đơn và không ghi lịch sử gia hạn.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `bui`, tìm có dấu cách ở đầu, loại khu sai, check-in chưa tới ngày, check-in đơn không tồn tại).

> Thực thi trên CSDL nạp mới từ `deskhub-booking/database/init.sql` và Backend chạy bằng `.\gradlew.bat bootRun` (`TODAY = 2026-12-15`).

```shell
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" http://localhost:8080/api/health
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/bookings?q=bui"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/bookings?q=%20%20Ly%20"
(curl.exe -s "http://localhost:8080/api/bookings?q=%20%20%20" | ConvertFrom-Json).bookings.Count
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/bookings?q=bui&status=ACTIVE"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/bookings?zoneType=QUIET&status=ACTIVE"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/bookings?zoneType=QUIET&status=RESERVED&q=%20ly"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/bookings?zoneType=VIP"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/1/checkin
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/4/checkin
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/21/checkin
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/1/checkin
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/999/checkin
```

```text
=== Health ===
{"today":"2026-12-15","ok":true}
HTTP_STATUS:200

=== Search lowercase q=bui ===
{"bookings":[{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":22,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Bui Thanh Mai","startDate":"2026-11-16","endDate":"2026-11-18","bookingFee":300000,"deposit":200000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-11-18"}]}
HTTP_STATUS:200

=== Search with spaces q=%20%20Ly%20 ===
{"bookings":[{"id":11,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-16","endDate":"2026-12-19","bookingFee":720000,"deposit":500000,"status":"RESERVED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":12,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-20","endDate":"2026-12-31","bookingFee":2160000,"deposit":500000,"status":"CANCELLED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}]}
HTTP_STATUS:200

=== Search spaces only q=%20%20%20 (count) ===
HTTP_STATUS:200 count=22

=== Search + status q=bui&status=ACTIVE ===
{"bookings":[{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}]}
HTTP_STATUS:200

=== Filter zoneType=QUIET&status=ACTIVE ===
{"bookings":[{"id":6,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Hoang Duc Anh","startDate":"2026-12-01","endDate":"2026-12-10","bookingFee":1800000,"deposit":500000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}]}
HTTP_STATUS:200

=== Filter zoneType=QUIET&status=RESERVED&q=%20ly ===
{"bookings":[{"id":11,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-16","endDate":"2026-12-19","bookingFee":720000,"deposit":500000,"status":"RESERVED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}]}
HTTP_STATUS:200

=== Filter invalid zoneType=VIP ===
{"error":"Invalid zoneType filter"}
HTTP_STATUS:400

=== Check-in #1 (RESERVED, in period) ===
{"booking":{"id":1,"zone":{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},"customerName":"Nguyen Minh Anh","startDate":"2026-12-15","endDate":"2026-12-19","bookingFee":600000,"deposit":300000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}
HTTP_STATUS:200

=== Check-in #4 (before startDate) ===
{"error":"Check-in is only allowed within the booking period"}
HTTP_STATUS:409

=== Check-in #21 (after endDate) ===
{"error":"Check-in is only allowed within the booking period"}
HTTP_STATUS:409

=== Check-in #1 again (already ACTIVE) ===
{"error":"Only RESERVED bookings can be checked in"}
HTTP_STATUS:409

=== Check-in #999 (not found) ===
{"error":"Booking not found"}
HTTP_STATUS:404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

> Thực thi trên CSDL nạp lại mới từ `deskhub-booking/database/init.sql` (dừng Backend → chạy `init.sql` → bật lại Backend bằng `.\gradlew.bat bootRun`).

```shell
# 1. Thêm 1-5 ngày (#8 kết thúc đúng TODAY 2026-12-15, thêm 3 ngày)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/8/extend -H "Content-Type: application/json" -d '{\"extraDays\":3}'

# 2. Thêm từ 6 ngày (#10 Open Hall B 100.000/ngày, thêm 8 ngày -> 710.000) & kiểm tra giá ngày khu giữ nguyên
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/10/extend -H "Content-Type: application/json" -d '{\"extraDays\":8}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" http://localhost:8080/api/zones

# 3-4. Hạn mức 20 ngày của Nguyen Minh Anh (#1: 5 ngày + #7: 10 ngày): +6 ngày (21 -> 409), +5 ngày (20 -> 200)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{\"extraDays\":6}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{\"extraDays\":5}'

# 5. Khách có đơn đã huỷ: Ly Hoang Yen (#11: 4 ngày, #12 CANCELLED: 12 ngày): +8 ngày -> 12 <= 20 (200)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/11/extend -H "Content-Type: application/json" -d '{\"extraDays\":8}'

# 6. Gia hạn lần 4 (#9 đã gia hạn 3 lần -> 409)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/9/extend -H "Content-Type: application/json" -d '{\"extraDays\":1}'

# 7. Số ngày thêm sai (số thập phân, chuỗi, 0, 11, thiếu) -> 400
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/2/extend -H "Content-Type: application/json" -d '{\"extraDays\":2.5}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/2/extend -H "Content-Type: application/json" -d '{\"extraDays\":\"3\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/2/extend -H "Content-Type: application/json" -d '{\"extraDays\":0}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/2/extend -H "Content-Type: application/json" -d '{\"extraDays\":11}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/2/extend -H "Content-Type: application/json" -d '{}'

# 8-10. Đơn quá hạn (#5), không tồn tại (#999), COMPLETED (#13), CANCELLED (#12)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/5/extend -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/999/extend -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/13/extend -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/12/extend -H "Content-Type: application/json" -d '{\"extraDays\":2}'

# 11-12. Xem lịch sử qua API và kiểm tra trực tiếp bảng booking_extensions trong MySQL
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" http://localhost:8080/api/bookings/10
mysql -u root -p -e "USE deskhub_db; SELECT * FROM booking_extensions ORDER BY id ASC;"
```

```text
=== 1. Extend 1-5 days (#8 ends TODAY +3d) ===
{"history":[{"id":1,"bookingId":8,"previousEndDate":"2026-12-15","newEndDate":"2026-12-18","extraDays":3,"fee":450000,"extendedAt":"2026-12-15"}],"booking":{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-18","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":1,"extensionFee":450000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"fee":450000}
HTTP_STATUS:200

=== 2. Extend >=6 days (#10 +8d, 710k) ===
{"history":[{"id":2,"bookingId":10,"previousEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedAt":"2026-12-15"}],"booking":{"id":10,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Ngo Bao Chau","startDate":"2026-12-14","endDate":"2026-12-28","bookingFee":700000,"deposit":200000,"status":"ACTIVE","extensionCount":1,"extensionFee":710000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"fee":710000}
HTTP_STATUS:200

=== 2b. Verify Zone #2 dailyRate unchanged ===
{"zones":[{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},{"id":5,"name":"Private Booth 1","zoneType":"PRIVATE","seatCount":1,"dailyRate":300000,"deposit":800000},{"id":6,"name":"Private Booth 2","zoneType":"PRIVATE","seatCount":1,"dailyRate":250000,"deposit":600000}]}
HTTP_STATUS:200

=== 3. Exceed 20-day cap (#1 +6d -> 21d -> 409) ===
{"error":"Customer cannot hold more than 20 days across active bookings"}
HTTP_STATUS:409

=== 4. Exact 20-day cap (#1 +5d -> 20d -> 200) ===
{"history":[{"id":3,"bookingId":1,"previousEndDate":"2026-12-19","newEndDate":"2026-12-24","extraDays":5,"fee":600000,"extendedAt":"2026-12-15"}],"booking":{"id":1,"zone":{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},"customerName":"Nguyen Minh Anh","startDate":"2026-12-15","endDate":"2026-12-24","bookingFee":600000,"deposit":300000,"status":"RESERVED","extensionCount":1,"extensionFee":600000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"fee":600000}
HTTP_STATUS:200

=== 5. Customer with CANCELLED (#11 +8d -> 200) ===
{"history":[{"id":4,"bookingId":11,"previousEndDate":"2026-12-19","newEndDate":"2026-12-27","extraDays":8,"fee":1278000,"extendedAt":"2026-12-15"}],"booking":{"id":11,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-16","endDate":"2026-12-27","bookingFee":720000,"deposit":500000,"status":"RESERVED","extensionCount":1,"extensionFee":1278000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"fee":1278000}
HTTP_STATUS:200

=== 6. 4th extension blocked (#9 +1d -> 409) ===
{"error":"Maximum extension limit (3) has been reached"}
HTTP_STATUS:409

=== 7a. Invalid extraDays float 2.5 -> 400 ===
{"error":"extraDays must be an integer between 1 and 10"}
HTTP_STATUS:400

=== 7b. Invalid extraDays string '3' -> 400 ===
{"error":"extraDays must be an integer between 1 and 10"}
HTTP_STATUS:400

=== 7c. Invalid extraDays 0 -> 400 ===
{"error":"extraDays must be an integer between 1 and 10"}
HTTP_STATUS:400

=== 7d. Invalid extraDays 11 -> 400 ===
{"error":"extraDays must be an integer between 1 and 10"}
HTTP_STATUS:400

=== 7e. Invalid extraDays missing {} -> 400 ===
{"error":"extraDays must be an integer between 1 and 10"}
HTTP_STATUS:400

=== 8. Overdue booking (#5 endDate 12-14 -> 409) ===
{"error":"Overdue booking cannot be extended; please check out instead"}
HTTP_STATUS:409

=== 9. Non-existent booking (#999 -> 404) ===
{"error":"Booking not found"}
HTTP_STATUS:404

=== 10a. Completed booking (#13 -> 409) ===
{"error":"Only RESERVED or ACTIVE bookings can be extended"}
HTTP_STATUS:409

=== 10b. Cancelled booking (#12 -> 409) ===
{"error":"Only RESERVED or ACTIVE bookings can be extended"}
HTTP_STATUS:409

=== 11. View history API GET /api/bookings/10 ===
{"booking":{"id":10,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Ngo Bao Chau","startDate":"2026-12-14","endDate":"2026-12-28","bookingFee":700000,"deposit":200000,"status":"ACTIVE","extensionCount":1,"extensionFee":710000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"history":[{"id":2,"bookingId":10,"previousEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedAt":"2026-12-15"}]}
HTTP_STATUS:200

=== 12. Verify MySQL booking_extensions table ===
id	booking_id	extended_at	extra_days	fee	new_end_date	previous_end_date
1	8	2026-12-15	3	450000	2026-12-18	2026-12-15
2	10	2026-12-15	8	710000	2026-12-28	2026-12-20
3	1	2026-12-15	5	600000	2026-12-24	2026-12-19
4	11	2026-12-15	8	1278000	2026-12-27	2026-12-19
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

> Thực thi trên CSDL nạp lại mới từ `deskhub-booking/database/init.sql`, Backend chạy bằng `.\gradlew.bat bootRun`. Kèm kiểm thử regression tạo đơn (`POST /api/bookings`) và kiểm thử giao diện React end-to-end trên trình duyệt (tải lại trang dữ liệu vẫn còn, 0 lỗi đỏ Console).

```shell
# 1. Quá hạn 1 ngày (#5), trả thẻ -> phí quá hạn 100.000, hoàn cọc 100.000
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/5/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":true}'

# 2. Quá hạn 5 ngày chạm trần 3 ngày (#6), mất thẻ -> quá hạn 540.000, phí thẻ 200.000, thu thêm 240.000
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/6/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":false}'

# 3. Đúng hạn (#8), mất thẻ -> quá hạn 0, phí thẻ 200.000, hoàn cọc 200.000
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/8/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":false}'

# 4. Trả sớm (#10), trả thẻ -> quá hạn 0, không hoàn tiền ngày chưa ngồi, hoàn cọc 200.000
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/10/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":true}'

# 5. Ca lỗi đầu vào / trạng thái / không tồn tại
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/3/checkout -H "Content-Type: application/json" -d '{}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/3/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":\"abc\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/3/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":\"true\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/1/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":true}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/999/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":true}'

# 6. Chặn check-in / gia hạn / trả chỗ sau khi đơn đã COMPLETED (#5)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/5/checkin
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/5/extend -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/5/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":true}'

# 7. Quy tắc tự quyết – gia hạn khi khu hết chỗ (#3 Private Booth 1, 1 chỗ; #4 giữ 12-18..12-22)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/3/extend -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings/3/extend -H "Content-Type: application/json" -d '{\"extraDays\":1}'

# 8. Báo cáo tháng theo loại khu (hợp lệ, tháng trống, sai tham số)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-11"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-01"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-13"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-1"

# 9. Regression tạo đơn (chặn khu hết chỗ & tạo đơn hợp lệ)
'{"zoneId":5,"customerName":"Test Full","startDate":"2026-12-18","endDate":"2026-12-19"}' | curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings -H "Content-Type: application/json" --data-binary "@-"
'{"zoneId":1,"customerName":"Test Valid","startDate":"2026-12-20","endDate":"2026-12-21"}' | curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST http://localhost:8080/api/bookings -H "Content-Type: application/json" --data-binary "@-"
```

```text
=== 1. Checkout #5 (1d overdue, cardReturned=true -> refund 100k) ===
{"booking":{"id":5,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Vo Lan Chi","startDate":"2026-12-08","endDate":"2026-12-14","bookingFee":700000,"deposit":200000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":100000,"cardFee":0,"refundAmount":100000,"extraCharge":0,"checkoutDate":"2026-12-15"}}
HTTP_STATUS:200

=== 2. Checkout #6 (5d overdue capped 3d, cardReturned=false -> extraCharge 240k) ===
{"booking":{"id":6,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Hoang Duc Anh","startDate":"2026-12-01","endDate":"2026-12-10","bookingFee":1800000,"deposit":500000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":540000,"cardFee":200000,"refundAmount":0,"extraCharge":240000,"checkoutDate":"2026-12-15"}}
HTTP_STATUS:200

=== 3. Checkout #8 (on time, cardReturned=false -> cardFee 200k, refund 200k) ===
{"booking":{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":200000,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-12-15"}}
HTTP_STATUS:200

=== 4. Checkout #10 (early checkout, cardReturned=true -> refund 200k) ===
{"booking":{"id":10,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Ngo Bao Chau","startDate":"2026-12-14","endDate":"2026-12-20","bookingFee":700000,"deposit":200000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-12-15"}}
HTTP_STATUS:200

=== 5a. Checkout missing cardReturned -> 400 ===
{"error":"cardReturned is required and must be a boolean"}
HTTP_STATUS:400

=== 5b. Checkout invalid cardReturned 'abc' -> 400 ===
{"error":"cardReturned is required and must be a boolean"}
HTTP_STATUS:400

=== 5c. Checkout invalid cardReturned 'true' string -> 400 ===
{"error":"cardReturned is required and must be a boolean"}
HTTP_STATUS:400

=== 5d. Checkout non-ACTIVE #1 (RESERVED) -> 409 ===
{"error":"Only ACTIVE bookings can be checked out"}
HTTP_STATUS:409

=== 5e. Checkout non-existent #999 -> 404 ===
{"error":"Booking not found"}
HTTP_STATUS:404

=== 6a. Post-COMPLETED check-in #5 -> 409 ===
{"error":"Only RESERVED bookings can be checked in"}
HTTP_STATUS:409

=== 6b. Post-COMPLETED extend #5 -> 409 ===
{"error":"Only RESERVED or ACTIVE bookings can be extended"}
HTTP_STATUS:409

=== 6c. Post-COMPLETED checkout #5 -> 409 ===
{"error":"Only ACTIVE bookings can be checked out"}
HTTP_STATUS:409

=== 7a. Custom rule: full zone extend #3 +2d (hits #4 on 12-18) -> 409 ===
{"error":"The zone has no free seat on at least one requested extension day"}
HTTP_STATUS:409

=== 7b. Custom rule: free day extend #3 +1d (12-17) -> 200 ===
{"booking":{"id":3,"zone":{"id":5,"name":"Private Booth 1","zoneType":"PRIVATE","seatCount":1,"dailyRate":300000,"deposit":800000},"customerName":"Pham Gia Huy","startDate":"2026-12-10","endDate":"2026-12-17","bookingFee":2100000,"deposit":800000,"status":"ACTIVE","extensionCount":1,"extensionFee":300000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"history":[{"id":1,"bookingId":3,"previousEndDate":"2026-12-16","newEndDate":"2026-12-17","extraDays":1,"fee":300000,"extendedAt":"2026-12-15"}],"fee":300000}
HTTP_STATUS:200

=== 8a. Monthly report 2026-11 ===
{"month":"2026-11","groups":[{"zoneType":"OPEN","bookingCount":2,"revenue":1340000},{"zoneType":"QUIET","bookingCount":1,"revenue":750000},{"zoneType":"PRIVATE","bookingCount":1,"revenue":2100000}],"totalBookings":4,"totalRevenue":4190000}
HTTP_STATUS:200

=== 8b. Monthly report empty month 2026-01 ===
{"month":"2026-01","groups":[{"zoneType":"OPEN","bookingCount":0,"revenue":0},{"zoneType":"QUIET","bookingCount":0,"revenue":0},{"zoneType":"PRIVATE","bookingCount":0,"revenue":0}],"totalBookings":0,"totalRevenue":0}
HTTP_STATUS:200

=== 8c. Monthly report invalid 2026-13 -> 400 ===
{"error":"month is not a valid calendar month"}
HTTP_STATUS:400

=== 8d. Monthly report missing month -> 400 ===
{"error":"month must be in YYYY-MM format"}
HTTP_STATUS:400

=== 8e. Monthly report bad format 2026-1 -> 400 ===
{"error":"month must be in YYYY-MM format"}
HTTP_STATUS:400

=== 9a. Regression: create booking in full zone #5 (12-18..12-19) -> 409 ===
{"error":"The zone has no free seat on at least one day of this period"}
HTTP_STATUS:409

=== 9b. Regression: create valid booking in zone #1 -> 201 ===
{"booking":{"id":23,"zone":{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},"customerName":"Test Valid","startDate":"2026-12-20","endDate":"2026-12-21","bookingFee":240000,"deposit":300000,"status":"RESERVED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}
HTTP_STATUS:201

=== Kiểm thử giao diện React (http://localhost:5173) ===
- Nạp trang với init.sql gốc: hiển thị đúng ngày hệ thống 2026-12-15 và 22 đơn.
- Tìm "  bui  " ra #8, #22; lọc zoneType=QUIET + status=ACTIVE ra #6, #8; bấm Check-in đơn #1 đổi sang "Đang ngồi".
- Gia hạn đơn #10 thêm 8 ngày -> phí 710.000 VND, hết kỳ 2026-12-28, hiển thị bảng lịch sử.
- Trả chỗ đơn #6 (Mất thẻ) -> quá hạn 540.000 VND, phí thẻ 200.000 VND, thu thêm 240.000 VND, trạng thái "Đã trả chỗ".
- Báo cáo tháng 2026-11 hiển thị đúng OPEN (2 / 1.340.000 VND), QUIET (1 / 750.000 VND), PRIVATE (1 / 2.100.000 VND), Tổng (4 / 4.190.000 VND).
- Tải lại trang (F5): trạng thái #1, #10, #6 và lịch sử gia hạn đơn #10 đọc từ MySQL vẫn còn nguyên; tạo đơn mới #23 thành công; 0 lỗi JS/API trên Console.
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
| --- | --- | --- | --- |
| 1 | `BookingService.calculateExtensionFee` (dòng 215–218): `zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` được gọi bên trong `@Transactional extendBooking`. | `zone` là JPA managed entity thuộc transaction hiện tại nên gọi `zone.setDailyRate(...)` khi `extraDays > 5` sẽ ghi đè trực tiếp cột `daily_rate` của khu xuống 70% trong MySQL, vi phạm quy tắc mục 4.2 ("Gia hạn không được làm thay đổi giá ngày của khu"). **VD trên `init.sql`:** Gia hạn đơn `#10` (Open Hall B, khu `#2`, `daily_rate = 100.000`) thêm `8` ngày: lần này vẫn tính `710.000`, nhưng sau khi commit, giá ngày của Open Hall B bị sửa vĩnh viễn thành `70.000`. Mọi đơn tạo mới hoặc gia hạn sau ở Open Hall B đều bị tính sai (VD tạo đơn 2 ngày chỉ tính `140.000` thay vì `200.000`; lần gia hạn `>= 6` ngày tiếp theo lại giảm tiếp xuống `49.000`). | Không gọi `zone.setDailyRate(...)`. Dùng biến cục bộ tính giá giảm 70% (hoặc truyền `int dailyRate` thay vì đối tượng `Zone`): `int discountedRate = (int) Math.round(zone.getDailyRate() * 0.7); fee += discountedRate * (extraDays - FULL_PRICE_EXTRA_DAYS);`. |
| 2 | `BookingRepository` (dòng 141) và `BookingService.heldDaysOfOtherBookings` (dòng 298): `bookingRepository.findByCustomerNameAndStatusNot(booking.getCustomerName(), BookingStatus.COMPLETED)`. | Truy vấn chỉ loại trừ trạng thái `COMPLETED` mà **không loại trừ `CANCELLED`**, khiến các đơn đã huỷ bị cộng nhầm vào tổng hạn mức 20 ngày giữ chỗ của khách — vi phạm mục 3 & 4.2 (chỉ cộng đơn `RESERVED` và `ACTIVE`; đơn `CANCELLED`, `COMPLETED` không cộng). **VD trên `init.sql`:** Khách `Ly Hoang Yen` có đơn `#11` (`RESERVED`, `4` ngày) và đơn `#12` (`CANCELLED`, `12` ngày). Khi gia hạn `#11` thêm `8` ngày, đúng nghiệp vụ tổng giữ chỗ là `4 + 8 = 12 <= 20` nên phải **thành công (200)**; nhưng vì cộng cả đơn `#12` (`12` ngày), kể cả không cộng đúp `#11` thì tổng đã là `12 + 12 = 24 > 20`, dẫn đến từ chối sai bằng `409 Conflict`. | Thay `findByCustomerNameAndStatusNot(..., BookingStatus.COMPLETED)` bằng `findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES)` với `ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)`. |
| 3 | `BookingService.heldDaysOfOtherBookings` (dòng 297–301) kết hợp dòng 321: không lọc bỏ chính `booking` đang gia hạn trong stream rồi lại cộng thêm `lengthOf(booking.getStartDate(), newEndDate)`. | Số ngày gốc của chính đơn đang gia hạn bị **tính hai lần** vào hạn mức 20 ngày (1 lần trong `heldDaysOfOtherBookings`, 1 lần trong `lengthOf(booking.getStartDate(), newEndDate)`), làm vượt quá 20 ngày oan và chặn sai `409 Conflict` nhiều đơn hợp lệ. **VD trên `init.sql`:** Khách `Nguyen Minh Anh` có đơn `#1` (`RESERVED`, `5` ngày) và đơn `#7` (`RESERVED`, `10` ngày). Khi gia hạn `#1` thêm `5` ngày, đúng quy tắc tổng là `(5 + 5) + 10 = 20 <= 20` nên phải **được phép (200)**; nhưng mã lỗi tính `heldDaysOfOtherBookings(#1) = 5 + 10 = 15`, cộng thêm `10` thành `25 > 20` → trả sai `409 Conflict` (tương tự, đơn `#10` của `Ngo Bao Chau` `7` ngày thêm `8` ngày thực tế `15 <= 20`, nhưng mã lỗi tính `7 + 15 = 22 > 20` → bị chặn sai `409`). | Thêm bộ lọc loại trừ chính đơn đang gia hạn trong `heldDaysOfOtherBookings`: `.filter(other -> !other.getId().equals(booking.getId()))` (kết hợp cùng `findByCustomerNameAndStatusIn(..., ACTIVE_STATUSES)` ở lỗi 2). |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
=== git log --oneline ===
55682c3 feat(4.3): add booking checkout, deposit settlement, and monthly report
ece7e9b feat(4.2): add booking extension, tiered fee calculation, and MySQL history
25d228e feat(4.1): fix search, add zoneType filter and booking check-in
84048d1 docs: add project conventions, specification, and implementation plan
03fbba1 chore: add unmodified starter-kit baseline

=== git diff --stat 03fbba1 HEAD ===
 AGENTS.md                                          |  83 +++++
 .../com/deskhub/controller/BookingController.java  |  36 ++-
 .../com/deskhub/controller/ReportController.java   |  23 ++
 .../com/deskhub/dto/CheckoutBookingRequest.java    |  19 ++
 .../java/com/deskhub/dto/ExtendBookingRequest.java |  19 ++
 .../com/deskhub/dto/MonthlyReportResponse.java     |  29 ++
 .../java/com/deskhub/dto/ZoneTypeReportItem.java   |  21 ++
 .../deskhub/exception/GlobalExceptionHandler.java  |   7 +
 .../java/com/deskhub/model/BookingExtension.java   |  51 +++
 .../repository/BookingExtensionRepository.java     |   9 +
 .../com/deskhub/repository/BookingRepository.java  |   4 +
 .../java/com/deskhub/service/BookingService.java   | 223 ++++++++++++-
 deskhub-booking/frontend/src/App.jsx               | 349 ++++++++++++++++++++-
 deskhub-booking/frontend/src/api/bookingsApi.js    |  42 ++-
 deskhub-booking/frontend/src/styles.css            |  49 +++
 docs/implementation-plan.md                        | 103 ++++++
 docs/specification.md                              | 256 +++++++++++++++
 17 files changed, 1304 insertions(+), 19 deletions(-)
(Commit cuối bổ sung duy nhất tệp submission.md này.)

=== git status ===
On branch main
nothing to commit, working tree clean

=== npm run build (trong deskhub-booking/frontend/) ===
> deskhub-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-BwuHcqYJ.css    1.59 kB │ gzip:  0.69 kB
dist/assets/index-DzFgPeWH.js   153.78 kB │ gzip: 49.23 kB
✓ built in 2.54s

Nhận xét phạm vi sửa:
Không có tệp nào bị sửa ngoài phạm vi yêu cầu. Các tệp bảo vệ (sample-agent.diff, deskhub-booking/database/init.sql, deskhub-booking/.env.example, cấu hình Gradle/Vite gốc) giữ nguyên 100%, và các tệp bí mật/build (.env, backend/build/, backend/.gradle/, frontend/node_modules/, frontend/dist/) đều bị bỏ qua bởi .gitignore và không xuất hiện trong lịch sử Git.
```
