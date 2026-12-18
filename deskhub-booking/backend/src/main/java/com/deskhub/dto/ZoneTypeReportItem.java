package com.deskhub.dto;

import com.deskhub.model.ZoneType;

public class ZoneTypeReportItem {
  private final ZoneType zoneType;
  private final int bookingCount;
  private final long revenue;

  public ZoneTypeReportItem(ZoneType zoneType, int bookingCount, long revenue) {
    this.zoneType = zoneType;
    this.bookingCount = bookingCount;
    this.revenue = revenue;
  }

  public ZoneType getZoneType() { return zoneType; }

  public int getBookingCount() { return bookingCount; }

  public long getRevenue() { return revenue; }
}
