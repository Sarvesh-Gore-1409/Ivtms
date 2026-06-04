package com.ivtms.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Aligns the {@code applications} table with the JPA entity, which maps
 * {@code Application.type} to column {@code application_type}.
 * Legacy databases may still have a NOT NULL {@code type} column, which causes
 * inserts to fail with "Field 'type' doesn't have a default value".
 */
@Component
@Order(0)
public class ApplicationsSchemaMigration implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ApplicationsSchemaMigration.class);

    private final JdbcTemplate jdbcTemplate;

    public ApplicationsSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        if (!tableExists("applications")) {
            return;
        }

        boolean hasType = columnExists("applications", "type");
        boolean hasApplicationType = columnExists("applications", "application_type");

        try {
            if (hasType && hasApplicationType) {
                jdbcTemplate.execute("""
                        UPDATE applications
                        SET application_type = type
                        WHERE (application_type IS NULL OR application_type = '')
                          AND type IS NOT NULL AND type <> ''
                        """);
                jdbcTemplate.execute("ALTER TABLE applications DROP COLUMN type");
                log.info("Removed legacy applications.type column (data preserved in application_type)");
            } else if (hasType) {
                jdbcTemplate.execute(
                        "ALTER TABLE applications CHANGE COLUMN type application_type VARCHAR(255) NOT NULL");
                log.info("Renamed applications.type to application_type");
            }
        } catch (Exception e) {
            log.error("Failed to migrate applications table schema: {}", e.getMessage(), e);
        }
    }

    private boolean tableExists(String table) {
        Integer count = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*) FROM information_schema.TABLES
                        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?
                        """,
                Integer.class,
                table);
        return count != null && count > 0;
    }

    private boolean columnExists(String table, String column) {
        Integer count = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*) FROM information_schema.COLUMNS
                        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?
                        """,
                Integer.class,
                table,
                column);
        return count != null && count > 0;
    }
}
