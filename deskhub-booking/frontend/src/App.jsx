import { useEffect, useState } from "react";
import {
  checkInBooking,
  createBooking,
  extendBooking,
  fetchBookingDetail,
  fetchBookings,
  fetchHealth,
  fetchZones,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  zoneId: "1",
  customerName: "",
  startDate: "2026-12-20",
  endDate: "2026-12-21",
};

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  ACTIVE: "Đang ngồi",
  COMPLETED: "Đã trả chỗ",
  CANCELLED: "Đã huỷ",
};

const ZONE_TYPE_LABELS = {
  OPEN: "OPEN (Khu mở)",
  QUIET: "QUIET (Khu yên tĩnh)",
  PRIVATE: "PRIVATE (Phòng riêng)",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [zones, setZones] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", zoneType: "", q: "" });
  const [banner, setBanner] = useState(null);
  const [extendTarget, setExtendTarget] = useState(null);
  const [extraDaysInput, setExtraDaysInput] = useState("1");
  const [historyPanel, setHistoryPanel] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchZones()
      .then((data) => {
        setZones(data.zones);
        if (data.zones.length > 0) {
          setForm((prev) => ({ ...prev, zoneId: String(data.zones[0].id) }));
        }
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, zoneId: Number(form.zoneId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm((prev) => ({ ...INITIAL_FORM, zoneId: prev.zoneId }));
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCheckIn(bookingId) {
    try {
      const data = await checkInBooking(bookingId);
      setBanner({ type: "ok", text: `Đã check-in đơn #${data.booking.id} (${data.booking.customerName})` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openExtendForm(booking) {
    setExtendTarget(booking);
    setExtraDaysInput("1");
  }

  async function handleExtendSubmit(event) {
    event.preventDefault();
    if (!extendTarget) return;
    const parsedDays = Number(extraDaysInput);
    try {
      const data = await extendBooking(extendTarget.id, parsedDays);
      setBanner({
        type: "ok",
        text: `Đã gia hạn đơn #${data.booking.id} thêm ${parsedDays} ngày (phí: ${money(data.fee)}, hết kỳ mới: ${data.booking.endDate})`,
      });
      setExtendTarget(null);
      setHistoryPanel({ booking: data.booking, history: data.history });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(bookingId) {
    try {
      const data = await fetchBookingDetail(bookingId);
      setHistoryPanel({ booking: data.booking, history: data.history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  return (
    <div>
      <h1>DeskHub</h1>
      <div className="meta">Quản lý thuê chỗ ngồi co-working · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê chỗ</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.zoneId} onChange={(e) => setForm({ ...form, zoneId: e.target.value })}>
            {zones.map((zone) => (
              <option key={zone.id} value={zone.id}>
                {zone.name} ({money(zone.dailyRate)}/ngày, {zone.seatCount} chỗ)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <label>
            Từ ngày <input type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </label>
          <label>
            Đến ngày <input type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      {extendTarget && (
        <div className="card panel-highlight">
          <h3>
            Gia hạn đơn #{extendTarget.id} — {extendTarget.customerName} ({extendTarget.zone?.name})
          </h3>
          <div className="meta">
            Kỳ hiện tại: {extendTarget.startDate} → {extendTarget.endDate} · Đã gia hạn: {extendTarget.extensionCount}/3 lần
          </div>
          <form className="inline-form" onSubmit={handleExtendSubmit}>
            <label>
              Số ngày thêm (1–10):{" "}
              <input
                type="number"
                min="1"
                max="10"
                step="1"
                value={extraDaysInput}
                onChange={(e) => setExtraDaysInput(e.target.value)}
              />
            </label>
            <button type="submit">Xác nhận gia hạn</button>
            <button type="button" className="secondary" onClick={() => setExtendTarget(null)}>
              Huỷ
            </button>
          </form>
        </div>
      )}

      {historyPanel && (
        <div className="card">
          <div className="panel-header">
            <h3>
              Lịch sử gia hạn đơn #{historyPanel.booking.id} — {historyPanel.booking.customerName}
            </h3>
            <button type="button" className="secondary" onClick={() => setHistoryPanel(null)}>
              Đóng
            </button>
          </div>
          <div className="meta">
            Số lần gia hạn hiện tại: {historyPanel.booking.extensionCount} · Tổng phí gia hạn:{" "}
            {money(historyPanel.booking.extensionFee)}
          </div>
          {historyPanel.history.length === 0 ? (
            <p className="empty-note">Chưa có bản ghi gia hạn nào trong cơ sở dữ liệu cho đơn này.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Hết kỳ cũ</th>
                  <th>Hết kỳ mới</th>
                  <th>Số ngày thêm</th>
                  <th>Phí gia hạn</th>
                  <th>Ngày gia hạn</th>
                </tr>
              </thead>
              <tbody>
                {historyPanel.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.previousEndDate}</td>
                    <td>{item.newEndDate}</td>
                    <td>+{item.extraDays} ngày</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.extendedAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <div className="filter-row">
          <select aria-label="Lọc trạng thái" value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select aria-label="Lọc loại khu" value={filters.zoneType} onChange={(e) => changeFilter("zoneType", e.target.value)}>
            <option value="">Tất cả loại khu</option>
            {Object.entries(ZONE_TYPE_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <input placeholder="Tìm tên khách" value={filters.q} onChange={(e) => changeFilter("q", e.target.value)} />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Khu</th>
              <th>Khách</th>
              <th>Thời gian</th>
              <th>Tiền thuê</th>
              <th>Cọc</th>
              <th>Trạng thái</th>
              <th>Hành động</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>
                  {booking.zone?.name}{" "}
                  <span className="badge">{booking.zone?.zoneType}</span>
                </td>
                <td>{booking.customerName}</td>
                <td>
                  {booking.startDate} → {booking.endDate}
                  {booking.extensionCount > 0 && (
                    <div className="sub-info">Gia hạn: {booking.extensionCount} lần</div>
                  )}
                </td>
                <td>
                  {money(booking.bookingFee + booking.extensionFee)}
                  {booking.extensionFee > 0 && (
                    <div className="sub-info">
                      (Gốc {money(booking.bookingFee)} + GH {money(booking.extensionFee)})
                    </div>
                  )}
                </td>
                <td>{money(booking.deposit)}</td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td>
                  <div className="actions">
                    {booking.status === "RESERVED" && (
                      <button type="button" onClick={() => handleCheckIn(booking.id)}>
                        Check-in
                      </button>
                    )}
                    {(booking.status === "RESERVED" || booking.status === "ACTIVE") && (
                      <button type="button" onClick={() => openExtendForm(booking)}>
                        Gia hạn
                      </button>
                    )}
                    <button type="button" className="secondary" onClick={() => handleViewHistory(booking.id)}>
                      Lịch sử
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
