package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.PluginReload;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin.AdminToolsMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen.Outcome;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Admin Tools, opened from Home: the server tools of {@code /hs admin} and {@code /hs reload}. Each
 * button needs the permission its command checks, and asks again on click.
 */
public class AdminToolsMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;

    private AdminToolsMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /** Opens Admin Tools where {@code placement} says. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, Pending.now(new AdminToolsMenu(plugin, viewer)));
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    private @NotNull ScreenText<AdminToolsMenuSettings> text() {
        return new ScreenText<>(plugin.getAdminToolsMenuConfig(), Map.of());
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new AdminToolsMenu(plugin, viewer);
    }

    @Override
    public @NotNull Component subject() {
        return text().title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        ScreenText<AdminToolsMenuSettings> text = text();
        DialogStyle current = plugin.getDialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(),
                List.of(),
                AdminTool.allowed(viewer::hasPermission).stream()
                        .map(tool -> MenuDialogs.button(current,
                                tool == AdminTool.RELOAD ? ButtonRole.ACTION : ButtonRole.OPEN,
                                label(text, tool), null, viewer, player -> tool.permitted(player::hasPermission),
                                (player, _) -> open(player, tool)))
                        .toList(),
                MenuDialogs.backExit(current, viewer));
    }

    private @NotNull Component label(@NotNull ScreenText<AdminToolsMenuSettings> text, @NotNull AdminTool tool) {
        AdminToolsMenuSettings settings = text.settings();
        return switch (tool) {
            case SCANNERS -> text.text(settings.scannersLabel(), Map.of("%count%",
                    String.valueOf(plugin.getInvestigationScannerLocations().getLocations().size())));
            case MINIGAMES -> text.text(settings.minigamesLabel(), Map.of("%count%",
                    String.valueOf(plugin.getMinigameManager().getAllMinigames().size())));
            case SHOTS -> text.text(settings.shotsLabel());
            case RELOAD -> text.text(settings.reloadLabel());
        };
    }

    /** The click arrives from the client: lost the admin node, the dialog closes. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.ADMIN_TOOLS.has(player);
    }

    private void open(@NotNull Player player, @NotNull AdminTool tool) {
        switch (tool) {
            case SCANNERS -> ScannerListMenu.open(player, plugin);
            case MINIGAMES -> MinigameListMenu.open(player, plugin);
            case SHOTS -> ShotsMenu.open(player, plugin);
            case RELOAD -> reloadPlugin(player);
        }
    }

    /**
     * Does what {@code /hs reload} does. Admin Tools comes back with the result once the scanner
     * locations are read again.
     */
    private void reloadPlugin(@NotNull Player player) {
        MenuNavigator.act(plugin, player, this, () -> PluginReload.run(plugin)
                .thenCompose(outcome -> outcome.scannersReloaded().thenApply(_ -> outcome))
                .thenApply(outcome -> {
                    ScreenText<AdminToolsMenuSettings> text = text();
                    AdminToolsMenuSettings settings = text.settings();
                    Component line = outcome.toolsReloaded()
                            ? text.text(settings.reloadedStatus(), Map.of("%clues%", String.valueOf(outcome.clues())))
                            : text.text(settings.reloadedWithoutToolsStatus());
                    return Outcome.ok(line, AdminToolsMenu.class);
                }));
    }
}
