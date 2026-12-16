package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.item.MagnifiedGlass;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ItemToolImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;

public class MagnifiedGlassImp extends ItemToolImp<MagnifiedGlassConfig,PlayerInteractEvent> implements MagnifiedGlass {

    private @Nullable MagnifiedGlassRunnable runnable = null;

    public MagnifiedGlassImp(
            @NotNull ToolHost plugin) {
        super(
                plugin.magnifiedGlassConfig(),
                plugin.magnifiedGlassConfig().itemStack(),
                PlayerInteractEvent.class,
                plugin
        );
    }


    @Override
    public @NotNull Optional<BukkitRunnable> runnable() {
        return Optional.ofNullable(runnable);
    }

    @Override
    public void activate(@NotNull Player parameter, @NotNull PlayerInteractEvent event) {
        // check if player had the magnified glass in hand
        ItemStack itemInHand = parameter.getInventory().getItemInMainHand();
        if (itemInHand.isEmpty()) {
            return;
        }

        if(itemInHand.getPersistentDataContainer().has(namespaceKey())){
            // start the runnable to check for clues
            runnable = new MagnifiedGlassRunnable(parameter, itemInHand, plugin::crimeSceneManager, plugin::minigameManager);
            runnable.runTaskTimer(plugin.plugin(), 0L, 10L);
        }
    }


    private static class MagnifiedGlassRunnable extends BukkitRunnable {

        private final @NotNull Player player;

        private final @NotNull ItemStack trackedItem;

        private @NotNull Collection<CrimeScene<?>> foundScenes = Collections.emptyList();

        private final @NotNull Supplier<CrimeSceneManager> crimeSceneManager;
        private final @NotNull Supplier<MinigameManager> minigameManager;


        public MagnifiedGlassRunnable(
                @NotNull Player player,
                @NotNull ItemStack trackedItem,
                @NotNull Supplier<CrimeSceneManager> crimeSceneManager, @NotNull Supplier<MinigameManager> minigameManager
        ) {
            this.player = player;
            this.trackedItem = trackedItem;
            this.crimeSceneManager = crimeSceneManager;
            this.minigameManager = minigameManager;
        }

        @Override
        public void run() {
            // check if still using

            boolean keepRunning = true;

            if(player.hasActiveItem()){
                if(player.getActiveItem().equals(trackedItem)){
                    if(foundScenes.isEmpty()){
                        // scan for scenes only once for runnable, once the player stops using the item, the runnable will stop
                        // and the memory will be freed
                        foundScenes = crimeSceneManager.get().getScenesHere(Positions.of(player));
                    }

                    for (CrimeScene<?> foundScene : foundScenes) {

                        var minigame = minigameManager.get().getMinigameByPlayer(player);

                        if(minigame.isEmpty()){
                            continue;
                        }

                        if(minigame.orElseThrow() instanceof MurderClueCaptureMinigame clueSearchMinigame){
                           boolean isSameInvestigation = clueSearchMinigame.investigation().uniqueIdentifier()
                                   .equals(foundScene.investigation().uniqueIdentifier());

                            if(isSameInvestigation){
                                foundScene.showCluesHints(player); // player is in minigame
                            }
                        }
                    }

                }else{
                    keepRunning = false;
                }

            } else {
                keepRunning = false;
            }


            if(!keepRunning){
                // stop the runnable if player is no longer using the item
                this.cancel();
            }

        }
    }
}
