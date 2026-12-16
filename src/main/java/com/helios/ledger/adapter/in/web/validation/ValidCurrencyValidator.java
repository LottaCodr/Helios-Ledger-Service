package com.helios.ledger.adapter.in.web.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Currency;
import java.util.Set;
import java.util.stream.Collectors;

class ValidCurrencyValidator implements ConstraintValidator<ValidCurrency, String> {

    private static final Set<String> KNOWN_CODES = Currency.getAvailableCurrencies().stream()
            .map(Currency::getCurrencyCode)
            .collect(Collectors.toUnmodifiableSet());

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // null and blank are the business of @NotBlank; a validator only judges its own concern.
        return value == null || KNOWN_CODES.contains(value);
    }
}
