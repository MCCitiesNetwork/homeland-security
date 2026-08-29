package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import com.google.common.base.Optional;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.MagnifiedGlass;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.MagnifiedGlassConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.Collections;

public class MagnifiedGlassImp extends ItemToolImp<MagnifiedGlassConfig,PlayerInteractEvent> implements MagnifiedGlass {

    private MagnifiedGlassRunnable runnable = null;

    public MagnifiedGlassImp(
            @NotNull HomelandSecurity plugin) {
        super(
                plugin.getMagnifiedGlassConfig(),
                plugin.getMagnifiedGlassConfig().getItemStack(),
                PlayerInteractEvent.class,
                plugin
        );
    }


    @Override
    public Optional<BukkitRunnable> getRunnable() {
        return Optional.fromNullable(runnable);
    }

    @Override
    public void activate(@NonNull Player parameter, @NonNull PlayerInteractEvent event) {
        // check if player had the magnified glass in hand
        ItemStack itemInHand = parameter.getInventory().getItemInMainHand();
        if (itemInHand.isEmpty()) {
            return;
        }

        if(itemInHand.getPersistentDataContainer().has(getNamespaceKey())){
            // start the runnable to check for clues
            runnable = new MagnifiedGlassRunnable(parameter, itemInHand, plugin);
            runnable.runTaskTimer(plugin, 0L, 10L); 
        }
    }


    private static class MagnifiedGlassRunnable extends BukkitRunnable {

        private final Player player;

        private final ItemStack trackedItem;

        private Collection<CrimeScene<?>> foundScenes = Collections.emptyList();

        private final HomelandSecurity plugin;


        public MagnifiedGlassRunnable(
                @NotNull Player player,
                @NotNull ItemStack trackedItem,
                @NotNull HomelandSecurity plugin
        ) {
            this.player = player;
            this.trackedItem = trackedItem;
            this.plugin = plugin;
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
                        foundScenes = plugin.getCrimeSceneManager().getScenesHere(player.getLocation());
                    }

                    for (CrimeScene<?> foundScene : foundScenes) {

                        var minigame = plugin.getMinigameManager().getMinigameByPlayer(player);

                        if(minigame == null){
                            continue;
                        }

                        if(minigame instanceof MurderClueCaptureMinigame clueSearchMinigame){
                           boolean isSameInvestigation = clueSearchMinigame.getInvestigation().getUniqueIdentifier().equals(foundScene.getInvestigation().getUniqueIdentifier());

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
