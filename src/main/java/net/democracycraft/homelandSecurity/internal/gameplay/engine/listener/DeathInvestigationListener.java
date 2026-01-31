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

        if (!isSupportedVictim(victimEntity)) return;

        UUID victimId = victimEntity.getUniqueId();

        FightDto fight = FightRouting.closeOrCreateFallbackFight(fightManager, victimId);

        CompletableFuture<MurderInvestigation> investigationFuture = null;
        TimestampDto timeOfDeath = TimestampDto.now();
        Location location = victimEntity.getLocation();

        if (victimEntity instanceof Player player) {
            investigationFuture = plugin.getClueCollector().createInvestigation(
                    player,
                    location,
                    timeOfDeath,
                    fight
            );
        } else if(victimEntity instanceof Tameable tameable){
            investigationFuture = plugin.getClueCollector().createInvestigation(
                    tameable,
                    location,
                    timeOfDeath,
                    fight
            );
        }

        if (investigationFuture == null){
            return;
        }

        investigationFuture.thenAccept(investigation -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (killer instanceof Player killerPlayer) {
                investigation.getCrimeScene().showBorders(killerPlayer);
                investigation.getCrimeScene().showCluesDisplay(killerPlayer);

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
        }));
    }

    private static boolean isSupportedVictim(@NotNull LivingEntity victimEntity) {
        if (victimEntity instanceof Player) return true;
        if (victimEntity instanceof Tameable tameable) return tameable.getOwnerUniqueId() != null;
        return false;
    }
}
