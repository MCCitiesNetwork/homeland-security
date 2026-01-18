package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.ClueCollector;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.*;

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

        List<byte[]> victimWeaponBytesList = EvidenceExtraction.resolveVictimWeaponBytesList(fight, victimId);
        Map<UUID, List<byte[]>> weaponsByAttacker = EvidenceExtraction.resolveWeaponsByAttacker(fight, victimId);
        Map<UUID, List<byte[]>> projectileBytesByShooter = EvidenceExtraction.resolveProjectileBytesByShooter(fight);

        MurderInvestigation investigation;
        TimestampDto timeOfDeath = TimestampDto.now();
        Location location = victimEntity.getLocation();

        if (victimEntity instanceof Player player) {
            investigation = ClueCollector.createInvestigation(
                    player,
                    location,
                    timeOfDeath,
                    fight,
                    victimWeaponBytesList,
                    weaponsByAttacker,
                    projectileBytesByShooter,
                    plugin
            );
        } else {
            Tameable tameable = (Tameable) victimEntity;
            investigation = ClueCollector.createInvestigation(
                    tameable,
                    location,
                    timeOfDeath,
                    fight,
                    victimWeaponBytesList,
                    weaponsByAttacker,
                    projectileBytesByShooter,
                    plugin
            );
        }

        if(killer instanceof Player killerPlayer) {
            investigation.getCrimeScene().showBorders(killerPlayer);
            investigation.getCrimeScene().showCluesDisplay(killerPlayer);


            investigation.getVictim().getCorpse().spawn(killerPlayer);
        }


        HomelandSecurity.getInstance().getLogger().info("Created murder investigation=" + investigation.getUniqueIdentifier()
                + " victim=" + victimEntity.getUniqueId()
                + " fight=" + fight.getFightUniqueIdentifier()
                + " attacks=" + fight.getAttacks().size()
                + " clues=" + investigation.getClues().size());

        HomelandSecurity.getInstance().getInvestigationManager().addInvestigation(investigation);
    }

    private static boolean isSupportedVictim(@NotNull LivingEntity victimEntity) {
        if (victimEntity instanceof Player) return true;
        if (victimEntity instanceof Tameable tameable) return tameable.getOwnerUniqueId() != null;
        return false;
    }
}
