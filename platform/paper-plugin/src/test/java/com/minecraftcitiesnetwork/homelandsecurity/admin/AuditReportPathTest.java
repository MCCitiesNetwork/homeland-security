package com.minecraftcitiesnetwork.homelandsecurity.admin;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

/** {@code /hs admin audit} names the file the auditor wrote, not one it assumes. */
class AuditReportPathTest {

    @Test
    void aReportUnderTheServerFolderIsNamedFromIt() {
        Path written = Path.of("").toAbsolutePath().resolve("plugins").resolve("HomelandSecurity").resolve("audit-report.tsv");

        Assertions.assertThat(AuditAdminCommand.shown(written)).isEqualTo("plugins/HomelandSecurity/audit-report.tsv");
    }

    @Test
    void aReportElsewhereIsNamedWhole() {
        Path elsewhere = Path.of("").toAbsolutePath().getRoot().resolve("srv-reports").resolve("audit.tsv");

        Assertions.assertThat(AuditAdminCommand.shown(elsewhere)).isEqualTo(elsewhere.toString().replace('\\', '/'));
    }
}
