package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Asks before one scanner is removed, then removes it as {@code /hs admin scanner remove} does for
 * that block. The player lands back on Scanners with the result at the top.
 */
public class RemoveScannerConfirmMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull AdminHost adminHost;

    private final @NotNull Location location;

    RemoveScannerConfirmMenu(@NotNull AdminHost plugin, @NotNull Location location) {
        super(plugin);
        this.adminHost = plugin;
        this.location = location;
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    @Override
    protected @NotNull ScreenText<RemoveScannerConfirmMenuSettings> text() {
        return new ScreenText<>(adminHost.removeScannerConfirmMenuConfig(),
                ScannerListMenu.placeholders(location));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new RemoveScannerConfirmMenu(adminHost, location);
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        ScreenText<RemoveScannerConfirmMenuSettings> text = text();
        return List.of(MenuDialogs.text(style, text.text(text.settings().infoMiniMessage())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        ScreenText<RemoveScannerConfirmMenuSettings> text = text();
        return text.text(text.settings().confirmLabel());
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return ScannerListMenu.mayManage(player);
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(@NotNull Player player,
                                                                @NotNull DialogResponseView response) {
        ScreenText<RemoveScannerConfirmMenuSettings> text = text();
        return adminHost.investigationScannerLocations().unregisterAsync(location).thenApply(removed ->
                removed
                        ? Outcome.ok(text.text(text.settings().removedStatus()), ScannerListMenu.class)
                        : Outcome.error(text.text(text.settings().noneThereStatus()), ScannerListMenu.class));
    }
}
