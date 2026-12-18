package com.deskhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class CheckoutBookingRequest {
  private JsonNode cardReturned;

  /** Returns true or false only when cardReturned is a JSON boolean; otherwise null. */
  public Boolean getCardReturned() {
    if (cardReturned == null || !cardReturned.isBoolean()) {
      return null;
    }
    return cardReturned.booleanValue();
  }

  public void setCardReturned(JsonNode cardReturned) {
    this.cardReturned = cardReturned;
  }
}
