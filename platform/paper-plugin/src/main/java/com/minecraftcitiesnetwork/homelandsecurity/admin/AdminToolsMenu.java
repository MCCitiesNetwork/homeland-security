package com.minecraftcitiesnetwork.homelandsecurity.admin;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.config.PluginReload;
import com.minecraftcitiesnetwork.homelandsecurity.config.ReloadFailure;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletionException;

/**
 * Admin Tools, opened from Home: the server tools of {@code /hs admin} and {@code /hs reload}. Each
 * button needs the permission its command checks, and asks again on click.
 */
public class AdminToolsMenu implements NavigableMenu {

    private final @NotNull AdminHost plugin;
    private final @NotNull Player viewer;

    private AdminToolsMenu(@NotNull AdminHost plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /** Opens Admin Tools where {@code placement} says. */
    public static void open(@NotNull Player viewer, @NotNull AdminHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, Pending.now(new AdminToolsMenu(plugin, viewer)));
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    private @NotNull ScreenText<AdminToolsMenuSettings> text() {
        return new ScreenText<>(plugin.adminToolsMenuConfig(), Map.of());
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
    public @NotNull Dialog render(@NotNull StatusLine status) {
        ScreenText<AdminToolsMenuSettings> text = text();
        DialogStyle current = plugin.dialogStyle();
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
                                label(text, tool), viewer, player -> tool.permitted(player::hasPermission),
                                (player, _) -> open(player, tool)))
                        .toList(),
                MenuDialogs.backExit(current, viewer));
    }

    private @NotNull Component label(@NotNull ScreenText<AdminToolsMenuSettings> text, @NotNull AdminTool tool) {
        AdminToolsMenuSettings settings = text.settings();
        return switch (tool) {
            case SCANNERS -> text.text(settings.scannersLabel(), Map.of("%count%",
                    String.valueOf(plugin.investigationScannerLocations().loadedCount())));
            case MINIGAMES -> text.text(settings.minigamesLabel(), Map.of("%count%",
                    String.valueOf(plugin.minigameManager().allMinigames().size())));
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
                            ? text.text(settings.reloadedResult(), Map.of("%clues%", String.valueOf(outcome.clues())))
                            : text.text(settings.reloadedWithoutToolsStatus());
                    return Outcome.ok(line, AdminToolsMenu.class);
                })
                .exceptionally(AdminToolsMenu::reloadFailed));
    }

    /**
     * A config file that could not be read is an expected answer: it stays on this screen with the
     * first failed file and how many more the console has. Any other failure is rethrown for the
     * engine to log and show.
     */
    private static @NotNull Outcome reloadFailed(@NotNull Throwable failure) {
        Optional<ReloadFailure.Reply> status = ReloadFailure.statusLine(failure);
        if (status.isEmpty()) {
            throw new CompletionException(failure);
        }
        ReloadFailure.Reply reply = status.orElseThrow();
        TagResolver[] values = reply.values().entrySet().stream()
                .map(value -> Messages.value(value.getKey(), value.getValue()))
                .toArray(TagResolver[]::new);
        return Outcome.error(Messages.withoutPrefix(reply.key(), values), AdminToolsMenu.class);
    }
}
