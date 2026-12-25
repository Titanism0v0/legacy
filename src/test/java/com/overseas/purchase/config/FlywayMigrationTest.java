package com.overseas.purchase.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfoService;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlywayMigrationTest {

    private static final String JDBC_URL = System.getenv("FLYWAY_IT_JDBC_URL");
    private static final String JDBC_USER = System.getenv("FLYWAY_IT_JDBC_USER");
    private static final String JDBC_PASSWORD = System.getenv("FLYWAY_IT_JDBC_PASSWORD");

    @Test
    void migrationFilesAreNonDestructiveAndSeparatePrivateAssetsFromBaseline() throws Exception {
        String baseline = new String(Files.readAllBytes(Paths.get("src/main/resources/db/migration/V1__legacy_schema_baseline.sql")), StandardCharsets.UTF_8);
        String assetMigration = new String(Files.readAllBytes(Paths.get("src/main/resources/db/migration/V2__create_upload_asset.sql")), StandardCharsets.UTF_8);
        String governanceMigration = new String(Files.readAllBytes(Paths.get("src/main/resources/db/migration/V5__remove_legacy_qr_runtime.sql")), StandardCharsets.UTF_8);

        assertFalse(baseline.contains("DROP TABLE"));
        assertFalse(baseline.contains("upload_asset"));
        assertFalse(baseline.contains("INSERT IGNORE INTO `user`"));
        assertFalse(assetMigration.contains("DROP TABLE"));
        assertFalse(governanceMigration.contains("DROP TABLE"));
        assertFalse(governanceMigration.contains("DELETE FROM"));
        assertFalse(governanceMigration.contains("UPDATE `"));
        assertNotNull(getClass().getResource("/db/migration/V3__migrate_runtime_schema_changes.sql"));
        assertNotNull(getClass().getResource("/db/migration/V4__seed_category_tax_profiles.sql"));
        assertNotNull(getClass().getResource("/db/migration/V5__remove_legacy_qr_runtime.sql"));
    }

    @Test
    void migratesEmptyAndLegacySchemasAndRejectsBrokenMigration() throws Exception {
        Assumptions.assumeTrue(JDBC_URL != null && !JDBC_URL.trim().isEmpty(),
                "set FLYWAY_IT_JDBC_URL only for a disposable local MySQL database");

        Flyway emptyDatabase = flyway("classpath:db/migration");
        emptyDatabase.clean();
        assertEquals(5, emptyDatabase.migrate().migrationsExecuted);
        assertEquals(0, emptyDatabase.migrate().migrationsExecuted);
        assertApplied(emptyDatabase.info(), "5");
        assertGovernanceSchemaExists(emptyDatabase);

        // Simulate a legacy schema: it contains V1-V5 structures but has no Flyway
        // history and lacks the private-asset table introduced at V2.
        try (Connection connection = emptyDatabase.getConfiguration().getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE `upload_asset`");
            statement.execute("DROP TABLE `flyway_schema_history`");
        }

        Flyway legacyDatabase = flyway("classpath:db/migration");
        assertEquals(4, legacyDatabase.migrate().migrationsExecuted);
        assertApplied(legacyDatabase.info(), "5");
        assertGovernanceSchemaExists(legacyDatabase);

        legacyDatabase.clean();
        Flyway brokenMigration = flyway("classpath:db/broken-migration");
        assertThrows(FlywayException.class, brokenMigration::migrate);
    }

    private Flyway flyway(String locations) {
        return Flyway.configure()
                .dataSource(JDBC_URL, JDBC_USER == null ? "root" : JDBC_USER, JDBC_PASSWORD == null ? "" : JDBC_PASSWORD)
                .locations(locations)
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .cleanDisabled(false)
                .load();
    }

    private void assertApplied(MigrationInfoService info, String version) {
        assertNotNull(info.current());
        assertEquals(version, info.current().getVersion().getVersion());
    }

    private void assertGovernanceSchemaExists(Flyway flyway) throws Exception {
        try (Connection connection = flyway.getConfiguration().getDataSource().getConnection()) {
            assertEquals(1, schemaObjectCount(connection,
                    "SELECT COUNT(*) FROM information_schema.COLUMNS "
                            + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?",
                    "order", "buyer_hidden"));
            assertEquals(1, schemaObjectCount(connection,
                    "SELECT COUNT(*) FROM information_schema.COLUMNS "
                            + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?",
                    "order", "seller_hidden"));
            assertEquals(1, schemaObjectCount(connection,
                    "SELECT COUNT(*) FROM information_schema.COLUMNS "
                            + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?",
                    "payment_txn", "admin_remark"));
            assertEquals(1, schemaObjectCount(connection,
                    "SELECT COUNT(*) FROM information_schema.TABLES "
                            + "WHERE table_schema = DATABASE() AND table_name = ?",
                    "payment_txn_admin_audit"));
        }
    }

    private int schemaObjectCount(Connection connection, String sql, String... parameters) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setString(index + 1, parameters[index]);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }
}
