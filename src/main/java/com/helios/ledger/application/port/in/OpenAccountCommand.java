package com.helios.ledger.application.port.in;

import java.util.Currency;

public record OpenAccountCommand(String ownerReference, Currency currency) {
}
