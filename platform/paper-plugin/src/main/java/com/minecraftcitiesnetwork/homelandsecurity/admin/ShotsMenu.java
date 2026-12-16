package com.minecraftcitiesnetwork.homelandsecurity.admin;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Missed Shots, opened from Admin Tools: the counters {@code /hs admin shots} shows. Refresh reads
 * them again.
 */
public class ShotsMenu implements NavigableMenu {

    private final @NotNull AdminHost plugin;
    private final @NotNull Player viewer;

    private ShotsMenu(@NotNull AdminHost plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /** Opens Missed Shots on top of Admin Tools. */
    static void open(@NotNull Player viewer, @NotNull AdminHost plugin) {
        MenuNavigator.open(viewer, new ShotsMenu(plugin, viewer));
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    private @NotNull ScreenText<ShotsMenuSettings> text() {
        return new ScreenText<>(plugin.shotsMenuConfig(), Map.of());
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
    public @NotNull Dialog render(@NotNull StatusLine status) {
        ScreenText<ShotsMenuSettings> text = text();
        ShotsMenuSettings settings = text.settings();
        DialogStyle current = plugin.dialogStyle();
        ShotIntentPipeline pipeline = plugin.shotIntentPipeline();

        Component counters = Component.join(JoinConfiguration.newlines(), List.of(
                text.text(settings.firearmsMiniMessage(),
                        Map.of("%plugin%", plugin.firearmIntegration().pluginName())),
                text.text(settings.judgedMiniMessage(),
                        Map.of("%count%", String.valueOf(pipeline.evaluated()))),
                text.text(settings.droppedMiniMessage(), Map.of(
                        "%cooldown%", String.valueOf(pipeline.droppedCooldown()),
                        "%cap%", String.valueOf(pipeline.droppedTickCap()),
                        "%queue%", String.valueOf(pipeline.droppedQueueFull()))),
                text.text(settings.inFlightMiniMessage(), Map.of(
                        "%queued%", String.valueOf(pipeline.queued()),
                        "%guns%", String.valueOf(plugin.firearmIntegration().shotsInFlight()),
                        "%hits%", String.valueOf(plugin.pendingWeaponHits().size())))));

        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, counters)),
                List.of(),
                List.of(MenuDialogs.button(current, ButtonRole.ACTION, text.text(settings.refreshLabel()),
                        (player, _) -> MenuNavigator.refresh(player))),
                MenuDialogs.backExit(current, viewer));
    }
}
