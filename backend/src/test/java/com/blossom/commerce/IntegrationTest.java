package com.blossom.commerce;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

/**
 * Full-context integration test against an isolated in-memory H2 database.
 * {@link TestPropertySource} outranks any local .env file, so tests never touch a real database.
 * Each test runs in a transaction that is rolled back.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = {
        "DB_URL=jdbc:h2:mem:blossom-test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "DB_USERNAME=sa",
        "DB_PASSWORD=",
        "APP_CURRENCY=USD",
        "APP_CURRENCY_DECIMALS=",
        "app.seed.enabled=false",
        "spring.h2.console.enabled=false"
})
public @interface IntegrationTest {
}
