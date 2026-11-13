package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin.ShotsMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Missed Shots, opened from Admin Tools: the counters {@code /hs admin shots} shows. Refresh reads
 * them again.
 */
public class ShotsMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;

    private ShotsMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /** Opens Missed Shots on top of Admin Tools. */
    static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin) {
        MenuNavigator.open(viewer, new ShotsMenu(plugin, viewer));
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    private @NotNull ScreenText<ShotsMenuSettings> text() {
        return new ScreenText<>(plugin.getShotsMenuConfig(), Map.of());
    }

    /** Only Admin Tools opens it, for a viewer who may use the tool. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return AdminTool.SHOTS.permitted(player::hasPermission);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ShotsMenu(plugin, viewer);
    }

    @Override
    public @NotNull Component subject() {
        return text().title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        ScreenText<ShotsMenuSettings> text = text();
        ShotsMenuSettings settings = text.settings();
        DialogStyle current = plugin.getDialogStyle();
        ShotIntentPipeline pipeline = plugin.getShotIntentPipeline();

        Component counters = Component.join(JoinConfiguration.newlines(), List.of(
                text.text(settings.firearmsMiniMessage(),
                        Map.of("%plugin%", plugin.getFirearmIntegration().pluginName())),
                text.text(settings.judgedMiniMessage(),
                        Map.of("%count%", String.valueOf(pipeline.evaluated()))),
                text.text(settings.droppedMiniMessage(), Map.of(
                        "%cooldown%", String.valueOf(pipeline.droppedCooldown()),
                        "%cap%", String.valueOf(pipeline.droppedTickCap()),
                        "%queue%", String.valueOf(pipeline.droppedQueueFull()))),
                text.text(settings.inFlightMiniMessage(), Map.of(
                        "%queued%", String.valueOf(pipeline.queued()),
                        "%guns%", String.valueOf(plugin.getFirearmIntegration().shotsInFlight()),
                        "%hits%", String.valueOf(plugin.getPendingWeaponHits().size())))));

        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, counters)),
                List.of(),
                List.of(MenuDialogs.button(current, ButtonRole.ACTION, text.text(settings.refreshLabel()), null,
                        (player, _) -> MenuNavigator.refresh(player))),
                MenuDialogs.backExit(current, viewer));
    }
}
