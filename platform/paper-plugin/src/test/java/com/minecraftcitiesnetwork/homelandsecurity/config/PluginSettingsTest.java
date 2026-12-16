package com.minecraftcitiesnetwork.homelandsecurity.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import org.assertj.core.api.Assertions;


/** What config.yml's values read as. */
class PluginSettingsTest {

    @Test
    @DisplayName("the audit's report is the plain file name config.yml gives; a blank is the built-in one")
    void theReportIsThePlainFileNameGiven() {
        Assertions.assertThat(new PluginSettings.AuditSettings("audit-2026.tsv").reportFileName()).isEqualTo("audit-2026.tsv");
        Assertions.assertThat(new PluginSettings.AuditSettings(" ").reportFileName())
                .isEqualTo(PluginSettings.AuditSettings.DEFAULT_REPORT_FILE);
        Assertions.assertThat(new PluginSettings.AuditSettings("").reportFileName())
                .isEqualTo(PluginSettings.AuditSettings.DEFAULT_REPORT_FILE);
        Assertions.assertThat(new PluginSettings.AuditSettings("").reportFileIsPlain()).isTrue();
    }

    @Test
    @DisplayName("a report-file that would leave the plugin's folder is refused, and the built-in name written instead")
    void aNameThatLeavesThePluginsFolderIsRefused() {
        for (String refused : new String[]{"../server.properties", "reports/audit.tsv", "reports\\audit.tsv", "..", ".",
                Path.of("/tmp/audit.tsv").toAbsolutePath().toString(), "/audit.tsv",
                "C:audit.tsv", "audit.tsv:stream", "NUL", "nul.tsv", "COM1", "audit.tsv.", "audit report.tsv", ".hidden"}) {
            PluginSettings.AuditSettings audit = new PluginSettings.AuditSettings(refused);
            Assertions.assertThat(audit.reportFileIsPlain()).as(refused).isFalse();
            Assertions.assertThat(audit.reportFileName()).as(refused).isEqualTo(PluginSettings.AuditSettings.DEFAULT_REPORT_FILE);
        }
    }
}
