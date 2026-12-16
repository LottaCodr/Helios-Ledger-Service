package com.helios.ledger.adapter.in.web.dto;

import com.helios.ledger.adapter.in.web.validation.ValidCurrency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Wire format of an account opening request. Separate from the domain on purpose. */
public record OpenAccountRequest(
        @NotBlank @Size(max = 128) String ownerReference,
        @NotBlank
        @Pattern(regexp = "[A-Z]{3}", message = "must be a three-letter upper-case code, e.g. NGN")
        @ValidCurrency String currency) {
}
