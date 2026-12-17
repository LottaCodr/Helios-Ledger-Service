package com.helios.ledger.application.port.out;

/** Outbound port: how the application learns who is calling (HTTP token, message header, ...). */
public interface PrincipalProvider {

    PrincipalContext current();
}
