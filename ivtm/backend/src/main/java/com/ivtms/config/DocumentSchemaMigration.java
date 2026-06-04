package com.ivtms.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Startup migration that makes documents.provider column nullable.
 *
 * The legacy schema shipped with provider NOT NULL without a default, which
 * causes a SQLException whenever a Document is saved without an explicit
 * provider value (e.g., auto-generated PUC documents).
 *
 * Running ALTER TABLE here (before DataLoader) is idempotent – if the column
 * is already nullable the statement is a no-op.
 */
@Component
@Order(1)   // run after ApplicationsSchemaMigration (@Order 0)
public class DocumentSchemaMigration implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DocumentSchemaMigration.class);

    private final JdbcTemplate jdbcTemplate;

    public DocumentSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        if (!tableExists("documents")) {
            log.info("documents table does not exist yet – skipping schema migration.");
            return;
        }

        try {
            // Make provider nullable so rows can be saved without a provider value
            jdbcTemplate.execute(
                    "ALTER TABLE documents MODIFY COLUMN provider VARCHAR(255) NULL DEFAULT NULL");
            log.info("documents.provider column made nullable successfully.");
        } catch (Exception e) {
            // May fail if already nullable – that is fine
            log.debug("documents.provider migration skipped or already applied: {}", e.getMessage());
        }

        try {
            // Back-fill any existing NULL values that were somehow missed
            jdbcTemplate.execute(
                    "UPDATE documents SET provider = 'N/A' WHERE provider IS NULL OR provider = ''");
            log.info("Patched any existing NULL/empty documents.provider values.");
        } catch (Exception e) {
            log.warn("Could not back-fill documents.provider: {}", e.getMessage());
        }
    }

    private boolean tableExists(String table) {
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.TABLES "
                            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?",
                    Integer.class,
                    table);
            return count != null && count > 0;
        } catch (Exception e) {
            return false;
        }
    }
}
