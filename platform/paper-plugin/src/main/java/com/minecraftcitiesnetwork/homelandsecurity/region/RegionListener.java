package com.minecraftcitiesnetwork.homelandsecurity.region;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailMineBlockBreakEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.jail.mine.JailMineConfig;
import com.minecraftcitiesnetwork.homelandsecurity.text.ComponentUtil;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.world.WorldLoadEvent;
import java.util.List;
import org.jetbrains.annotations.NotNull;

public final class RegionListener implements Listener {

    private final @NotNull Supplier<PoliceRegionManager> policeRegionManagerSupplier;
    private final @NotNull Supplier<JailingManager> jailingManager;
    private final @NotNull Supplier<JailMineConfig> jailMineConfig;
    public RegionListener(@NotNull Supplier<PoliceRegionManager> policeRegionManagerSupplier, @NotNull Supplier<JailingManager> jailingManager,
            @NotNull Supplier<JailMineConfig> jailMineConfig) {
        this.policeRegionManagerSupplier = policeRegionManagerSupplier;
        this.jailingManager = jailingManager;
        this.jailMineConfig = jailMineConfig;
    }

    @EventHandler
    public void onPlayerEnterRegion(@NotNull PlayerEnterRegionEvent event) {
        var player = event.player();
        var region = event.region();

        var policeRegionManager = policeRegionManagerSupplier.get();


        if(policeRegionManager.isPoliceRegion(region)){
            checkFugitive(player);

            policeRegionManager
                    .getTypeForRegion(region)
                    .ifPresent(type -> {
                        // Only solitary announces itself. Walking into a jail, a processing room or
                        // any other police region is not news to the player standing in it.
                        if (type == PoliceFlagType.SOLITARY_CONFINEMENT) {
                            Messages.send(player, MessageKeys.JAIL_SOLITARY_WELCOME,
                                    Messages.markup("face", ComponentUtil.faceSlot(player)));
                        }
                    });

            if(jailingManager.get().fugitiveManager().isFugitive(player)){

                Messages.send(player, MessageKeys.JAIL_FUGITIVE_STILL_WANTED,
                        Messages.markup("face", ComponentUtil.faceSlot(player)));

            }
        }
    }

    @EventHandler
    public void onPlayerExitRegion(@NotNull PlayerExitRegionEvent event){
        checkFugitive(event.player());
    }

    @EventHandler
    public void onWorldLoad(@NotNull WorldLoadEvent event) {
        // Worlds loaded after startup were invisible to the region indexes until a manual reload.
        policeRegionManagerSupplier.get().loadAllWorlds();
    }

    private void checkFugitive(@NotNull Player player) {
        // Always scan, never short-circuit: for an existing fugitive the scan is what keeps the
        // time-as-fugitive ledger ticking on region transitions. The marked-as-fugitive message is
        // not sent from here: stepping outside only starts the grace countdown, and the manager
        // messages at the moment the flag actually lands.
        jailingManager.get().fugitiveManager().scanFugitive(player);
    }

    /**
     * Re-fires jail-mine breaks as {@link JailMineBlockBreakEvent} so consumers (the plugin's own
     * sentence-reduction listener, or external plugins) own the logic. Cancelling the custom event
     * cancels the underlying Bukkit break as well: the block stays, nothing is awarded.
     * <p>
     * Unless {@code drop-items} is enabled, the break yields no items and no experience: the mine
     * pays in time off the sentence, and a stint inside is not a resource run.
     */
    public void onBlockBreakInJailMine(@NotNull Region region, @NotNull Player player, @NotNull BlockBreakEvent event) {
        JailMineBlockBreakEvent mineEvent = new JailMineBlockBreakEvent(player, region, event.getBlock());
        mineEvent.callEvent();

        if (mineEvent.isCancelled()) {
            event.setCancelled(true);
            return;
        }

        // Every break in the mine, not just a prisoner's on a credited block: an unlisted block or
        // an unjailed digger would otherwise be the way out of the rule.
        if (!jailMineDropsItems()) {
            event.setDropItems(false);
            event.setExpToDrop(0);
        }
    }

    /**
     * Whether jail-mine breaks keep their drops. A config that is missing or not loaded yet keeps
     * the loot suppressed, matching the shipped default.
     */
    private boolean jailMineDropsItems() {
        try {
            JailMineConfig config = jailMineConfig.get();
            return config.isDropItems();
        } catch (IllegalStateException notLoaded) {
            return false;
        }
    }

    @EventHandler
    public void onBlockBreakInRegion(@NotNull BlockBreakEvent event){
        var block = event.getBlock();

        var player = event.getPlayer();

        // One custom event per broken block: overlapping mine regions must not double-credit,
        // and coordinates only match within the block's world.
        policeRegionManagerSupplier.get()
                .allPoliceRegions()
                .getOrDefault(PoliceFlagType.JAIL_MINE, List.of())
                .stream()
                .filter(region -> region.worldUniqueIdentifier().equals(block.getWorld().getUID()))
                .filter(region ->
                        region
                                .worldGuardRegion()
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
