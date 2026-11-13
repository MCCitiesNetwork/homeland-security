package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin.AdminTool.MINIGAMES;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin.AdminTool.RELOAD;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin.AdminTool.SCANNERS;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin.AdminTool.SHOTS;
import static org.assertj.core.api.Assertions.assertThat;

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
        assertThat(AdminTool.allowed(Set.of(ADMIN_TOOLS)::contains)).containsExactly(MINIGAMES, SHOTS);
    }

    @Test
    @DisplayName("Scanners needs admin.tools and admin.scanner.manage together, as the command does")
    void scannersNeedBoth() {
        assertThat(AdminTool.allowed(Set.of(ADMIN_TOOLS, SCANNER_MANAGE)::contains))
                .containsExactly(SCANNERS, MINIGAMES, SHOTS);
        assertThat(AdminTool.allowed(Set.of(SCANNER_MANAGE)::contains)).isEmpty();
    }

    @Test
    @DisplayName("Reload needs only homelandsecurity.reload, as /hs reload does")
    void reloadNeedsItsOwnNode() {
        assertThat(AdminTool.allowed(Set.of(RELOAD_NODE)::contains)).containsExactly(RELOAD);
        assertThat(AdminTool.allowed(Set.of(ADMIN_TOOLS)::contains)).doesNotContain(RELOAD);
    }

    @Test
    @DisplayName("every node gives every tool, Reload last")
    void everything() {
        assertThat(AdminTool.allowed(Set.of(ADMIN_TOOLS, SCANNER_MANAGE, RELOAD_NODE)::contains))
                .containsExactly(SCANNERS, MINIGAMES, SHOTS, RELOAD);
    }

    @Test
    @DisplayName("no permissions give no tools")
    void nothing() {
        assertThat(AdminTool.allowed(_ -> false)).isEmpty();
    }
}
