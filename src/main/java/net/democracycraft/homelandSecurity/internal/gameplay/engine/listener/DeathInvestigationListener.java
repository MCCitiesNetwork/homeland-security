package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Responsible for creating and registering murder investigations when a supported entity dies.
 */
public class DeathInvestigationListener implements Listener {

    private final FightManager fightManager;

    private final HomelandSecurity plugin;

    public DeathInvestigationListener(@NotNull HomelandSecurity plugin) {
        this.fightManager = plugin.getFightManager();
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(@NotNull EntityDeathEvent event) {
        LivingEntity victimEntity = event.getEntity();

        Entity killer = event.getDamageSource().getCausingEntity();

        plugin.getLogger().info("[DeathInvestigationListener] Entity death: " + victimEntity.getType()
                + " UUID=" + victimEntity.getUniqueId()
                + " killer=" + (killer != null ? killer.getType() : "null")
                + " isPlayer=" + (victimEntity instanceof Player)
                + " isTameable=" + (victimEntity instanceof Tameable));

        if (!isSupportedVictim(victimEntity)) {
            plugin.getLogger().info("[DeathInvestigationListener] Victim not supported, skipping.");
            return;
        }

        UUID victimId = victimEntity.getUniqueId();

        FightDto fight = FightRouting.closeOrCreateFallbackFight(fightManager, victimId);
        plugin.getLogger().info("[DeathInvestigationListener] Fight resolved: " + fight.getFightUniqueIdentifier()
                + " attacks=" + fight.getAttacks().size());

        CompletableFuture<MurderInvestigation> investigationFuture = null;
        TimestampDto timeOfDeath = TimestampDto.now();
        Location location = victimEntity.getLocation();

        try {
            if (victimEntity instanceof Player player) {
                plugin.getLogger().info("[DeathInvestigationListener] Creating player investigation...");
                investigationFuture = plugin.getClueCollector().createInvestigation(
                        player,
                        location,
                        timeOfDeath,
                        fight
                );
            } else if (victimEntity instanceof Tameable tameable) {
                plugin.getLogger().info("[DeathInvestigationListener] Creating tameable investigation...");
                investigationFuture = plugin.getClueCollector().createInvestigation(
                        tameable,
                        location,
                        timeOfDeath,
                        fight
                );
            }
        } catch (Exception e) {
            plugin.getLogger().severe("[HomelandSecurity] Failed to create investigation: " + e.getMessage());
            e.printStackTrace();
            return;
        }

        if (investigationFuture == null) {
            plugin.getLogger().warning("[DeathInvestigationListener] investigationFuture is null!");
            return;
        }

        plugin.getLogger().info("[DeathInvestigationListener] Investigation future created, waiting for completion...");

        investigationFuture
                .thenAccept(investigation -> {
                    if (investigation == null) {
                        plugin.getLogger().severe("[DeathInvestigationListener] Investigation is null after completion! Something went wrong in MurderInvestigationFactory. Check previous error logs.");
                        return;
                    }

                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (killer instanceof Player killerPlayer) {
                            // Activate the crime scene via manager
                            var crimeScene = plugin.getCrimeSceneManager().activateScene(investigation);
                            crimeScene.showBorders(killerPlayer);
                            crimeScene.showCluesDisplay(killerPlayer);

                            Corpse<?> corpse = investigation.getVictim().getCorpse();

                            if(corpse instanceof PlayerCorpse){
                                for (Player player : location.getWorld().getPlayers()) {
                                    corpse.spawn(player);
                                }
                            }
                        }


                        HomelandSecurity.getInstance().getLogger().info("Created murder investigation=" + investigation.getUniqueIdentifier()
                                + " victim=" + victimEntity.getUniqueId()
                                + " fight=" + fight.getFightUniqueIdentifier()
                                + " attacks=" + fight.getAttacks().size()
                                + " clues=" + investigation.getClues().size());

                        HomelandSecurity.getInstance().getInvestigationManager().addInvestigation(investigation);
                    });
                })
        .exceptionally(throwable -> {
            plugin.getLogger().severe("[HomelandSecurity] Failed to process investigation async: " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }

    private static boolean isSupportedVictim(@NotNull LivingEntity victimEntity) {
        if (victimEntity instanceof Player) return true;
        if (victimEntity instanceof Tameable tameable) return tameable.getOwnerUniqueId() != null;
        return false;
    }
}
