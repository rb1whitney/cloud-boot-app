package com.dataservice.test;

import com.dataservice.DataServiceSpringController;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Uses the packaged application.yml: src/test/resources otherwise replaces it entirely
public class DatabaseRequiredTest {

    private ConfigurableApplicationContext start(String... args) {
        return new SpringApplicationBuilder(DataServiceSpringController.class)
                .web(WebApplicationType.NONE)
                .properties("spring.config.location=file:target/classes/application.yml")
                .run(args);
    }

    private String failure(String... args) {
        Throwable cause = assertThrows(Exception.class, () -> start(args).close());
        StringBuilder messages = new StringBuilder();
        for (; cause != null; cause = cause.getCause()) {
            messages.append(cause.getMessage()).append('\n');
        }
        return messages.toString();
    }

    @Test
    public void withoutSettingsItStopsInsteadOfKeepingDataInMemory() {
        String messages = failure();
        assertTrue(messages.contains("DATABASE_HOST"), messages);
    }

    @Test
    public void mysqlAlsoNeedsAHost() {
        String messages = failure("--spring.profiles.active=mysql");
        assertTrue(messages.contains("DATABASE_HOST"), messages);
    }

    // Crossplane passes the whole address and no host
    @Test
    public void aFullAddressReplacesTheHost() {
        String messages = failure("--spring.datasource.url=jdbc:postgresql://127.0.0.1:1/none",
                "--spring.datasource.hikari.connection-timeout=500");
        assertTrue(messages.contains("127.0.0.1:1"), messages);
        assertFalse(messages.contains("DATABASE_HOST"), messages);
    }

    @Test
    public void theInMemoryDatabaseMustBeAskedFor() {
        try (ConfigurableApplicationContext context = start("--spring.profiles.active=h2")) {
            assertEquals("jdbc:h2:mem:bootexample;MODE=MySQL",
                    context.getEnvironment().getProperty("spring.datasource.url"));
        }
    }
}
