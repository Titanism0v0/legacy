package com.overseas.purchase.config;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.assertThat;

class LegacyPrivateAssetCleanupScriptTest {

    @Test
    void cleanupSqlIsScopedAuditableAndReversible() throws Exception {
        String sql = read("database/legacy_private_assets_cleanup_20260717.sql");
        String rollback = read("database/legacy_private_assets_cleanup_20260717_rollback.sql");

        assertThat(sql)
                .contains("KYC_PAYMENT_QR", "PAYMENT_PROOF", "START TRANSACTION", "cleanup_batch_id")
                .contains("JSON_REMOVE", "relative_path", "manual COMMIT")
                .doesNotContain("DELETE FROM `upload_asset`")
                .doesNotContain("UPDATE `upload_asset` SET `deleted` = 1;");
        assertThat(rollback)
                .contains("cleanup_batch_id", "relative_path", "kyc_files", "payment_proof", "qr_code_url")
                .contains("START TRANSACTION", "manual COMMIT");
    }

    @Test
    void quarantineAndRestoreScriptsRequireExplicitSafeRootsAndManifest() throws Exception {
        String quarantinePs = read("scripts/quarantine-legacy-private-assets.ps1");
        String restorePs = read("scripts/restore-quarantined-private-assets.ps1");
        String quarantineSh = read("deploy/scripts/quarantine-legacy-private-assets.sh");
        String restoreSh = read("deploy/scripts/restore-quarantined-private-assets.sh");

        assertPowerShellSafety(quarantinePs);
        assertPowerShellSafety(restorePs);
        assertShellSafety(quarantineSh);
        assertShellSafety(restoreSh);
        assertThat(quarantinePs).contains("Move-Item", "7 days");
        assertThat(restorePs).contains("Move-Item");
        assertThat(quarantineSh).contains("mv --", "7 days");
        assertThat(restoreSh).contains("mv --");
    }

    private void assertPowerShellSafety(String script) {
        assertThat(script)
                .contains("[Parameter(Mandatory = $true)]", "$Manifest", "$UploadRoot", "$QuarantineRoot", "$BatchId")
                .contains("relative_path", "sha256", "Contains('..')");
    }

    private void assertShellSafety(String script) {
        assertThat(script)
                .contains("--manifest", "--upload-root", "--quarantine-root", "--batch-id")
                .contains("relative_path", "sha256", "*'..'*");
    }

    private String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }
}
