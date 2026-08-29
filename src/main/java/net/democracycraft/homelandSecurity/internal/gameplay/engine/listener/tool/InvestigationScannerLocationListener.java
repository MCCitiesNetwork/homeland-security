package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner.InvestigationScannerToolMainMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class InvestigationScannerLocationListener implements Listener {

    private final HomelandSecurity plugin;

    public InvestigationScannerLocationListener(
            @NotNull HomelandSecurity plugin
    ) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerInteract(@NotNull PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        if (event.getClickedBlock() == null) return;

        Player player = event.getPlayer();
        Location clicked = event.getClickedBlock().getLocation();

        boolean isRegistered = plugin.getInvestigationScannerLocations().getLocations()
                .stream()
                .anyMatch(loc -> isSameBlock(loc, clicked));

        if (!isRegistered) return;

        event.setCancelled(true);

        // The scanner tool can be missing when its config failed to load; a click must not throw.
        var scannerTool = plugin.getToolRegistry().getToolsOfType(InvestigationScanner.class).stream().findFirst();
        if (scannerTool.isEmpty()) {
            player.sendMessage(Component.text(
                    "The investigation scanner is unavailable right now.",
                    NamedTextColor.RED));
            return;
        }

        Dialog dialog = DialogFactory.create(
                new InvestigationScannerToolMainMenu(
                        scannerTool.get(),
                        new InvestigationScannerMainMenuConfig(plugin.getInvestigationScannerMainMenuConfig(), Map.of("%player%", player.getName())),
                        plugin.getInvestigationManager(),
                        plugin
                )
        );

        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    /**
     * Compares two locations by block coordinates and world, ignoring pitch/yaw.
     */
    private boolean isSameBlock(@NotNull Location a, @NotNull Location b) {
        if (a.getWorld() == null || b.getWorld() == null) return false;
        return a.getWorld().equals(b.getWorld())
                && a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }
}