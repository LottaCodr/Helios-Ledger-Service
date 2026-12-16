package com.helios.ledger.adapter.in.web.dto;

/** Amounts cross the wire as integer minor units plus an ISO-4217 code. */
public record MoneyDto(long amountMinor, String currency) {
}
