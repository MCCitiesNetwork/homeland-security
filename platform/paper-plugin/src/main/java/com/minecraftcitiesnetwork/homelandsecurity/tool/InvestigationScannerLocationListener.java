package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.scanner.InvestigationScanner;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerToolMainMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public final class InvestigationScannerLocationListener implements Listener {

    private final @NotNull ToolHost plugin;

    public InvestigationScannerLocationListener(
            @NotNull ToolHost plugin
    ) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerInteract(@NotNull PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        if (event.getClickedBlock() == null) return;

        Player player = event.getPlayer();
        Location clicked = event.getClickedBlock().getLocation();

        if (!plugin.investigationScannerLocations().contains(clicked)) return;

        event.setCancelled(true);

        // The scanner tool can be missing when its config failed to load; a click must not throw.
        var scannerTool = plugin.toolRegistry().getToolsOfType(InvestigationScanner.class).stream().findFirst();
        if (scannerTool.isEmpty()) {
            Messages.send(player, MessageKeys.SCANNER_UNAVAILABLE);
            return;
        }

        MenuNavigator.openRoot(player, new InvestigationScannerToolMainMenu(
                scannerTool.get(),
                Map.of("%player%", player.getName()),
                plugin.investigationManager(),
                plugin,
                player
        ));
    }
}