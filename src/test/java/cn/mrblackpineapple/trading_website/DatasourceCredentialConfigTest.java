package cn.mrblackpineapple.trading_website;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatasourceCredentialConfigTest {

    private static final Path LOCAL_FILE = Path.of("application-local.properties");

    @AfterEach
    void cleanup() throws Exception {
        Files.deleteIfExists(LOCAL_FILE);
        System.clearProperty("DB_USERNAME");
        System.clearProperty("DB_PASSWORD");
    }

    @Test
    void trackedConfigUsesPlaceholdersForDatasourceCredentials() throws Exception {
        assertCredentialPlaceholders(Path.of("src/main/resources/application.properties"));
        assertCredentialPlaceholders(Path.of("src/main/resources/application.properties.example"));
    }

    @Test
    void localOverrideFileSuppliesDatasourceCredentials() throws Exception {
        Files.writeString(LOCAL_FILE, """
                spring.datasource.username=local-config-user
                spring.datasource.password=local-config-secret
                """);
        try (ConfigurableApplicationContext context = boot()) {
            assertEquals("local-config-user", context.getEnvironment().getProperty("spring.datasource.username"));
            assertEquals("local-config-secret", context.getEnvironment().getProperty("spring.datasource.password"));
        }
    }

    @Test
    void dbUsernamePropertySuppliesDatasourceCredentials() throws Exception {
        System.setProperty("DB_USERNAME", "env-config-user");
        System.setProperty("DB_PASSWORD", "env-config-secret");
        try (ConfigurableApplicationContext context = boot()) {
            assertEquals("env-config-user", context.getEnvironment().getProperty("spring.datasource.username"));
            assertEquals("env-config-secret", context.getEnvironment().getProperty("spring.datasource.password"));
        }
    }

    private static ConfigurableApplicationContext boot() {
        return new SpringApplicationBuilder(ConfigProbe.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "spring.autoconfigure.exclude="
                                + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                                + "org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration,"
                                + "org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration"
                )
                .run();
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class ConfigProbe {
    }

    private static void assertCredentialPlaceholders(Path path) throws Exception {
        List<String> lines = Files.readAllLines(path);
        boolean sawUser = false;
        boolean sawPassword = false;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("spring.datasource.username=")) {
                sawUser = true;
                assertPlaceholder(trimmed);
            }
            if (trimmed.startsWith("spring.datasource.password=")) {
                sawPassword = true;
                assertPlaceholder(trimmed);
            }
        }
        assertTrue(sawUser, path + " must define spring.datasource.username as a placeholder");
        assertTrue(sawPassword, path + " must define spring.datasource.password as a placeholder");
    }

    private static void assertPlaceholder(String assignment) {
        String value = assignment.substring(assignment.indexOf('=') + 1).trim();
        assertTrue(value.startsWith("${") && value.endsWith("}") && !value.contains(" "), assignment);
    }
}
