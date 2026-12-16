package com.minecraftcitiesnetwork.homelandsecurity.admin;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import org.assertj.core.api.Assertions;


/**
 * Which buttons Admin Tools shows for which permissions, and in what order.
 */
class AdminToolTest {

    private static final String ADMIN_TOOLS = "homelandsecurity.admin.tools";
    private static final String SCANNER_MANAGE = "homelandsecurity.admin.scanner.manage";
    private static final String RELOAD_NODE = "homelandsecurity.reload";

    @Test
    @DisplayName("admin.tools alone gives Minigames and Missed Shots")
    void adminToolsAlone() {
        Assertions.assertThat(AdminTool.allowed(Set.of(ADMIN_TOOLS)::contains)).containsExactly(AdminTool.MINIGAMES, AdminTool.SHOTS);
    }

    @Test
    @DisplayName("Scanners needs admin.tools and admin.scanner.manage together, as the command does")
    void scannersNeedBoth() {
        Assertions.assertThat(AdminTool.allowed(Set.of(ADMIN_TOOLS, SCANNER_MANAGE)::contains))
                .containsExactly(AdminTool.SCANNERS, AdminTool.MINIGAMES, AdminTool.SHOTS);
        Assertions.assertThat(AdminTool.allowed(Set.of(SCANNER_MANAGE)::contains)).isEmpty();
    }

    @Test
    @DisplayName("Reload needs only homelandsecurity.reload, as /hs reload does")
    void reloadNeedsItsOwnNode() {
        Assertions.assertThat(AdminTool.allowed(Set.of(RELOAD_NODE)::contains)).containsExactly(AdminTool.RELOAD);
        Assertions.assertThat(AdminTool.allowed(Set.of(ADMIN_TOOLS)::contains)).doesNotContain(AdminTool.RELOAD);
    }

    @Test
    @DisplayName("every node gives every tool, Reload last")
    void everything() {
        Assertions.assertThat(AdminTool.allowed(Set.of(ADMIN_TOOLS, SCANNER_MANAGE, RELOAD_NODE)::contains))
                .containsExactly(AdminTool.SCANNERS, AdminTool.MINIGAMES, AdminTool.SHOTS, AdminTool.RELOAD);
    }

    @Test
    @DisplayName("no permissions give no tools")
    void nothing() {
        Assertions.assertThat(AdminTool.allowed(_ -> false)).isEmpty();
    }
}
