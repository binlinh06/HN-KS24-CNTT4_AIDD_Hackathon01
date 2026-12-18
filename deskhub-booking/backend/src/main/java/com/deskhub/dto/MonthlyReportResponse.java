package com.deskhub.dto;

import java.util.List;

public class MonthlyReportResponse {
  private final String month;
  private final List<ZoneTypeReportItem> groups;
  private final int totalBookings;
  private final long totalRevenue;

  public MonthlyReportResponse(
      String month,
      List<ZoneTypeReportItem> groups,
      int totalBookings,
      long totalRevenue) {
    this.month = month;
    this.groups = groups;
    this.totalBookings = totalBookings;
    this.totalRevenue = totalRevenue;
  }

  public String getMonth() { return month; }

  public List<ZoneTypeReportItem> getGroups() { return groups; }

  public int getTotalBookings() { return totalBookings; }

  public long getTotalRevenue() { return totalRevenue; }
}
