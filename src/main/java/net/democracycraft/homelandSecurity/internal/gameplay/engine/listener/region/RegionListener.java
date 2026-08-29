package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.region;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.jail.JailMineBlockBreakEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerEnterRegionEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerExitRegionEvent;
import net.democracycraft.homelandSecurity.internal.util.component.ComponentUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.jetbrains.annotations.NotNull;

public class RegionListener implements Listener {

    private final @NotNull HomelandSecurity plugin;
    public RegionListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerEnterRegion(@NotNull PlayerEnterRegionEvent event) {
        var player = event.getPlayer();
        var region = event.getRegion();

        var policeRegionManager = plugin.getPoliceRegionManager();


        if(policeRegionManager.isPoliceRegion(region)){
            checkFugitive(player);

            policeRegionManager
                    .getTypeForRegion(region)
                    .ifPresent(type -> {
                        // Only solitary announces itself. Walking into a jail, a processing room or
                        // any other police region is not news to the player standing in it.
                        if (type == PoliceFlagType.SOLITARY_CONFINEMENT) {
                            ComponentUtil.getPlayerFaceComponent(player)
                                    .ifPresent(headComponent ->
                                            player.sendMessage(
                                                    headComponent.color(NamedTextColor.WHITE)
                                                            .append(Component.text(" Welcome to solitary confinement!", NamedTextColor.DARK_RED)
                                                            )
                                            )
                                    );
                        }
                    });

            if(plugin.getJailingManager().getFugitiveManager().isFugitive(player)){

                ComponentUtil.getPlayerFaceComponent(player).ifPresent(
                        headComponent -> player.sendMessage(
                                headComponent
                                        .color(NamedTextColor.WHITE)
                                        .append(
                                                Component.text(" You've entered a Jail but your fugitive status has not changed", NamedTextColor.YELLOW)
                                        )
                        )
                );

            }
        }
    }

    @EventHandler
    public void onPlayerExitRegion(@NotNull PlayerExitRegionEvent event){
        checkFugitive(event.getPlayer());
    }

    @EventHandler
    public void onWorldLoad(@NotNull WorldLoadEvent event) {
        // Worlds loaded after startup were invisible to the region indexes until a manual reload.
        plugin.getPoliceRegionManager().loadAllWorlds();
    }

    private void checkFugitive(@NotNull Player player) {
        // Always scan, never short-circuit: for an existing fugitive the scan is what keeps the
        // time-as-fugitive ledger ticking on region transitions. The marked-as-fugitive message is
        // not sent from here: stepping outside only starts the grace countdown, and the manager
        // messages at the moment the flag actually lands.
        plugin.getJailingManager().getFugitiveManager().scanFugitive(player);
    }

    /**
     * Re-fires jail-mine breaks as {@link JailMineBlockBreakEvent} so consumers (the plugin's own
     * sentence-reduction listener, or external plugins) own the logic. Cancelling the custom event
     * cancels the underlying Bukkit break as well: the block stays, nothing is awarded.
     */
    public void onBlockBreakInJailMine(@NotNull Region region, @NotNull Player player, @NotNull BlockBreakEvent event) {
        JailMineBlockBreakEvent mineEvent = new JailMineBlockBreakEvent(player, region, event.getBlock());
        mineEvent.callEvent();

        if (mineEvent.isCancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockBreakInRegion(@NotNull BlockBreakEvent event){
        var block = event.getBlock();

        var player = event.getPlayer();

        // One custom event per broken block: overlapping mine regions must not double-credit,
        // and coordinates only match within the block's world.
        plugin.getPoliceRegionManager()
                .getAllPoliceRegions()
                .getOrDefault(PoliceFlagType.JAIL_MINE, java.util.List.of())
                .stream()
                .filter(region -> region.getWorldUniqueIdentifier().equals(block.getWorld().getUID()))
                .filter(region ->
                        region
                                .getWorldGuardRegion()
                                .contains(
                                        block.getX(),
                                        block.getY(),
                                        block.getZ()
                                )
                )
                .findFirst()
                .ifPresent(region -> onBlockBreakInJailMine(region, player, event));
    }


}
