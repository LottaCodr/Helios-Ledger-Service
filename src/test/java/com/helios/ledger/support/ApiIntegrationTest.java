package com.helios.ledger.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

/**
 * Base class for API-level tests: full application context, real HTTP, real security, real database
 * (H2 running the production migrations).
 *
 * <p>Each test uses its own tenant, so tests neither see nor depend on each other's data.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class ApiIntegrationTest {

    @LocalServerPort
    protected int port;

    protected ApiClient api;
    protected String tenant;
    protected String token;

    @BeforeEach
    void initialiseApi() {
        tenant = "tenant-" + UUID.randomUUID();
        token = JwtTestTokens.fullAccess(tenant);
        api = new ApiClient(port).as(token);
    }
}
