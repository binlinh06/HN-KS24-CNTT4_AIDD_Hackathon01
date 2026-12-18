package com.deskhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class ExtendBookingRequest {
  private JsonNode extraDays;

  /** Returns the integer extraDays when present as a JSON integral number, otherwise null. */
  public Integer getExtraDays() {
    if (extraDays == null || !extraDays.isIntegralNumber() || !extraDays.canConvertToInt()) {
      return null;
    }
    return extraDays.intValue();
  }

  public void setExtraDays(JsonNode extraDays) {
    this.extraDays = extraDays;
  }
}
