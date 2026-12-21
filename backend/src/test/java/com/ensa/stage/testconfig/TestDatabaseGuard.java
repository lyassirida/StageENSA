package com.ensa.stage.testconfig;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Early startup guard (test classpath only) that refuses to boot any automated test
 * context unless spring.datasource.url targets the dedicated 'stage_ensa_test' database.
 * Runs during EnvironmentPostProcessor phase — strictly BEFORE DataSource/Hibernate init.
 */
public class TestDatabaseGuard implements EnvironmentPostProcessor {

    public static final String REQUIRED_TEST_DB = "stage_ensa_test";
    private static final Pattern JDBC_DB_PATTERN = Pattern.compile("^jdbc:mysql://[^/]+/([^?;]+)(?:[?;].*)?$", Pattern.CASE_INSENSITIVE);

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String url = environment.getProperty("spring.datasource.url");
        assertTestDatabaseUrl(url);

        String uploadDir = environment.getProperty("app.storage.upload-dir", "./target/test-uploads");
        String normalizedUpload = uploadDir.replace('\\', '/').toLowerCase();
        if (!normalizedUpload.contains("target/test-uploads")) {
            throw new IllegalStateException(
                    "REFUSED: Automated test upload directory must be isolated under target/test-uploads, but was: " + uploadDir);
        }
    }

    public static void assertTestDatabaseUrl(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            throw new IllegalStateException(
                    "REFUSED: spring.datasource.url is missing for tests. Expected dedicated database '" + REQUIRED_TEST_DB + "'.");
        }
        Matcher matcher = JDBC_DB_PATTERN.matcher(jdbcUrl.trim());
        if (!matcher.matches()) {
            throw new IllegalStateException(
                    "REFUSED: Unsupported or invalid test JDBC URL format. Tests must target '" + REQUIRED_TEST_DB + "'.");
        }
        String dbName = matcher.group(1);
        if (!REQUIRED_TEST_DB.equals(dbName)) {
            throw new IllegalStateException(
                    "REFUSED: Automated tests must connect strictly to database '" + REQUIRED_TEST_DB
                            + "', not '" + dbName + "'. Never run tests against stage_ensa.");
        }
    }
}
