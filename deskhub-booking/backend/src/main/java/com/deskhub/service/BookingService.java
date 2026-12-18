package com.deskhub.service;

import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.dto.MonthlyReportResponse;
import com.deskhub.dto.ZoneTypeReportItem;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingExtensionRepository;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_BOOKING_DAYS = 14;
  public static final int MAX_EXTRA_DAYS = 10;
  public static final int MAX_EXTENSION_COUNT = 3;
  public static final int FULL_PRICE_EXTRA_DAYS = 5;
  public static final int MAX_CUSTOMER_HELD_DAYS = 20;
  public static final int MAX_OVERSTAY_BILLABLE_DAYS = 3;
  public static final int LOST_CARD_FEE = 200_000;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE);
  private static final List<ZoneType> REPORT_ZONE_TYPES = List.of(ZoneType.OPEN, ZoneType.QUIET, ZoneType.PRIVATE);

  private final BookingRepository bookingRepository;
  private final ZoneRepository zoneRepository;
  private final BookingExtensionRepository bookingExtensionRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      ZoneRepository zoneRepository,
      BookingExtensionRepository bookingExtensionRepository,
      @Value("${deskhub.today:2026-12-15}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.zoneRepository = zoneRepository;
    this.bookingExtensionRepository = bookingExtensionRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Number of days of a period, counting both the first and the last day. */
  public static int lengthOf(LocalDate startDate, LocalDate endDate) {
    return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
  }

  /** First 5 extra days cost 100% dailyRate; from day 6 onward each day costs 70% dailyRate (rounded to VND). */
  public static int calculateExtensionFee(int dailyRate, int extraDays) {
    int fullPriceDays = Math.min(extraDays, FULL_PRICE_EXTRA_DAYS);
    int discountedDays = Math.max(0, extraDays - FULL_PRICE_EXTRA_DAYS);
    int discountedDailyRate = (int) Math.round(dailyRate * 0.7);
    return fullPriceDays * dailyRate + discountedDays * discountedDailyRate;
  }

  public List<Zone> listZones() {
    return zoneRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String zoneTypeFilter, String keyword) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    ZoneType zoneType = null;
    if (zoneTypeFilter != null && !zoneTypeFilter.isEmpty()) {
      try {
        zoneType = ZoneType.valueOf(zoneTypeFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid zoneType filter");
      }
    }

    String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (zoneType != null) {
      final ZoneType targetZoneType = zoneType;
      bookings = bookings.stream().filter(b -> b.getZone().getZoneType() == targetZoneType).toList();
    }
    if (!normalizedKeyword.isEmpty()) {
      bookings = bookings.stream()
          .filter(b -> b.getCustomerName().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
          .toList();
    }
    return bookings;
  }

  private Booking findBookingOrThrow(Long bookingId) {
    return bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
  }

  @Transactional
  public Booking checkInBooking(Long bookingId) {
    Booking booking = findBookingOrThrow(bookingId);
    if (booking.getStatus() != BookingStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED bookings can be checked in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getStartDate()) || today.isAfter(booking.getEndDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed within the booking period");
    }
    booking.setStatus(BookingStatus.ACTIVE);
    return bookingRepository.save(booking);
  }

  /** True when on at least one day of the period every seat of the zone is held by other bookings. */
  private boolean isZoneFull(Zone zone, LocalDate start, LocalDate end, Long excludeBookingId) {
    List<Booking> holding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES).stream()
        .filter(other -> excludeBookingId == null || !other.getId().equals(excludeBookingId))
        .toList();
    for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
      final LocalDate current = day;
      long used = holding.stream()
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (used >= zone.getSeatCount()) {
        return true;
      }
    }
    return false;
  }

  public Map<String, Object> getBookingDetail(Long bookingId) {
    Booking booking = findBookingOrThrow(bookingId);
    List<BookingExtension> history = bookingExtensionRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", booking, "history", history);
  }

  public Map<String, Object> getExtensionHistory(Long bookingId) {
    findBookingOrThrow(bookingId);
    List<BookingExtension> history = bookingExtensionRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("bookingId", bookingId, "history", history);
  }

  private int heldDaysOfOtherBookings(Booking booking) {
    return bookingRepository.findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES).stream()
        .filter(other -> !other.getId().equals(booking.getId()))
        .mapToInt(other -> lengthOf(other.getStartDate(), other.getEndDate()))
        .sum();
  }

  @Transactional
  public Map<String, Object> extendBooking(Long bookingId, Integer extraDays) {
    if (extraDays == null || extraDays < 1 || extraDays > MAX_EXTRA_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer between 1 and 10");
    }
    Booking booking = findBookingOrThrow(bookingId);
    if (booking.getStatus() != BookingStatus.RESERVED && booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED or ACTIVE bookings can be extended");
    }
    LocalDate today = getToday();
    LocalDate oldEndDate = booking.getEndDate();
    if (oldEndDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Overdue booking cannot be extended; please check out instead");
    }
    if (booking.getExtensionCount() >= MAX_EXTENSION_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum extension limit (3) has been reached");
    }

    LocalDate newEndDate = oldEndDate.plusDays(extraDays);
    int totalHeldDays = heldDaysOfOtherBookings(booking) + lengthOf(booking.getStartDate(), newEndDate);
    if (totalHeldDays > MAX_CUSTOMER_HELD_DAYS) {
      throw new ApiException(HttpStatus.CONFLICT, "Customer cannot hold more than 20 days across active bookings");
    }

    Zone zone = booking.getZone();
    if (isZoneFull(zone, oldEndDate.plusDays(1), newEndDate, booking.getId())) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one requested extension day");
    }

    int fee = calculateExtensionFee(zone.getDailyRate(), extraDays);
    booking.setEndDate(newEndDate);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee(booking.getExtensionFee() + fee);
    Booking saved = bookingRepository.save(booking);

    BookingExtension extension = new BookingExtension();
    extension.setBookingId(bookingId);
    extension.setPreviousEndDate(oldEndDate);
    extension.setNewEndDate(newEndDate);
    extension.setExtraDays(extraDays);
    extension.setFee(fee);
    extension.setExtendedAt(today);
    bookingExtensionRepository.save(extension);

    List<BookingExtension> history = bookingExtensionRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", saved, "fee", fee, "history", history);
  }

  @Transactional
  public Booking checkOutBooking(Long bookingId, Boolean cardReturned) {
    if (cardReturned == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cardReturned is required and must be a boolean");
    }
    Booking booking = findBookingOrThrow(bookingId);
    if (booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only ACTIVE bookings can be checked out");
    }

    LocalDate today = getToday();
    int overdueDays = (int) Math.max(0L, ChronoUnit.DAYS.between(booking.getEndDate(), today));
    int billableOverdueDays = Math.min(overdueDays, MAX_OVERSTAY_BILLABLE_DAYS);
    int overstayFee = billableOverdueDays * booking.getZone().getDailyRate();
    int cardFee = cardReturned ? 0 : LOST_CARD_FEE;
    int totalPenalty = overstayFee + cardFee;
    int deposit = booking.getDeposit();
    int refundAmount = deposit >= totalPenalty ? deposit - totalPenalty : 0;
    int extraCharge = deposit < totalPenalty ? totalPenalty - deposit : 0;

    booking.setOverstayFee(overstayFee);
    booking.setCardFee(cardFee);
    booking.setRefundAmount(refundAmount);
    booking.setExtraCharge(extraCharge);
    booking.setStatus(BookingStatus.COMPLETED);
    booking.setCheckoutDate(today);
    return bookingRepository.save(booking);
  }

  public MonthlyReportResponse getMonthlyReport(String monthParam) {
    if (monthParam == null || !monthParam.matches("^\\d{4}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be in YYYY-MM format");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(monthParam);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month is not a valid calendar month");
    }

    Map<ZoneType, Integer> counts = new EnumMap<>(ZoneType.class);
    Map<ZoneType, Long> revenues = new EnumMap<>(ZoneType.class);
    for (ZoneType type : REPORT_ZONE_TYPES) {
      counts.put(type, 0);
      revenues.put(type, 0L);
    }

    List<Booking> completed = bookingRepository.findByStatus(BookingStatus.COMPLETED);
    for (Booking booking : completed) {
      if (booking.getCheckoutDate() == null) {
        continue;
      }
      if (!YearMonth.from(booking.getCheckoutDate()).equals(targetMonth)) {
        continue;
      }
      ZoneType type = booking.getZone().getZoneType();
      long bookingRevenue = (long) booking.getBookingFee()
          + booking.getExtensionFee()
          + booking.getOverstayFee()
          + booking.getCardFee();
      counts.put(type, counts.getOrDefault(type, 0) + 1);
      revenues.put(type, revenues.getOrDefault(type, 0L) + bookingRevenue);
    }

    List<ZoneTypeReportItem> groups = new ArrayList<>();
    int totalBookings = 0;
    long totalRevenue = 0L;
    for (ZoneType type : REPORT_ZONE_TYPES) {
      int count = counts.get(type);
      long revenue = revenues.get(type);
      groups.add(new ZoneTypeReportItem(type, count, revenue));
      totalBookings += count;
      totalRevenue += revenue;
    }
    return new MonthlyReportResponse(targetMonth.toString(), groups, totalBookings, totalRevenue);
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getZoneId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "zoneId is required");
    }
    Zone zone = zoneRepository.findById(request.getZoneId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zone not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    int days = lengthOf(startDate, endDate);
    if (days > MAX_BOOKING_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 days");
    }
    if (isZoneFull(zone, startDate, endDate, null)) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one day of this period");
    }

    Booking booking = new Booking();
    booking.setZone(zone);
    booking.setCustomerName(request.getCustomerName().trim());
    booking.setStartDate(startDate);
    booking.setEndDate(endDate);
    booking.setBookingFee(days * zone.getDailyRate());
    booking.setDeposit(zone.getDeposit());
    booking.setStatus(BookingStatus.RESERVED);
    return bookingRepository.save(booking);
  }
}
