package com.deskhub.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "booking_extensions")
public class BookingExtension {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "booking_id", nullable = false)
  private Long bookingId;

  @Column(name = "previous_end_date", nullable = false)
  private LocalDate previousEndDate;

  @Column(name = "new_end_date", nullable = false)
  private LocalDate newEndDate;

  @Column(name = "extra_days", nullable = false)
  private int extraDays;

  @Column(nullable = false)
  private int fee;

  @Column(name = "extended_at", nullable = false)
  private LocalDate extendedAt;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public Long getBookingId() { return bookingId; }
  public void setBookingId(Long bookingId) { this.bookingId = bookingId; }

  public LocalDate getPreviousEndDate() { return previousEndDate; }
  public void setPreviousEndDate(LocalDate previousEndDate) { this.previousEndDate = previousEndDate; }

  public LocalDate getNewEndDate() { return newEndDate; }
  public void setNewEndDate(LocalDate newEndDate) { this.newEndDate = newEndDate; }

  public int getExtraDays() { return extraDays; }
  public void setExtraDays(int extraDays) { this.extraDays = extraDays; }

  public int getFee() { return fee; }
  public void setFee(int fee) { this.fee = fee; }

  public LocalDate getExtendedAt() { return extendedAt; }
  public void setExtendedAt(LocalDate extendedAt) { this.extendedAt = extendedAt; }
}
