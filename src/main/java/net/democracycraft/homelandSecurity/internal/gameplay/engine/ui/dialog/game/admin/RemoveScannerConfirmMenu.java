package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin.RemoveScannerConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Asks before one scanner is removed, then removes it as {@code /hs admin scanner remove} does for
 * that block. The player lands back on Scanners with the result at the top.
 */
public class RemoveScannerConfirmMenu extends ConfirmScreen {

    private final @NotNull Location location;

    RemoveScannerConfirmMenu(@NotNull HomelandSecurity plugin, @NotNull Location location) {
        super(plugin);
        this.location = location;
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    @Override
    protected @NotNull ScreenText<RemoveScannerConfirmMenuSettings> text() {
        return new ScreenText<>(plugin.getRemoveScannerConfirmMenuConfig(),
                ScannerListMenu.placeholders(location));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new RemoveScannerConfirmMenu(plugin, location);
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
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
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player player,
                                                                @NotNull DialogResponseView response) {
        ScreenText<RemoveScannerConfirmMenuSettings> text = text();
        return plugin.getInvestigationScannerLocations().unregisterAsync(location).thenApply(removed ->
                removed
                        ? Outcome.ok(text.text(text.settings().removedStatus()), ScannerListMenu.class)
                        : Outcome.error(text.text(text.settings().noneThereStatus()), ScannerListMenu.class));
    }
}
