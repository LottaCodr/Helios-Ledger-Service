package com.helios.ledger.support;

import com.helios.ledger.application.port.out.PrincipalContext;
import com.helios.ledger.application.port.out.PrincipalProvider;

public class FixedPrincipalProvider implements PrincipalProvider {

    private final PrincipalContext context;

    public FixedPrincipalProvider(String tenantId) {
        this(new PrincipalContext(tenantId, "test-user"));
    }

    public FixedPrincipalProvider(PrincipalContext context) {
        this.context = context;
    }

    @Override
    public PrincipalContext current() {
        return context;
    }
}
