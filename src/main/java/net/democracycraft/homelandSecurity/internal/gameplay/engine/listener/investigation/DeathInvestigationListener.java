package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.FightParticipants;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.FightRouting;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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

        // Silent: every zombie, cow and armor stand on the server dies through here, and none of
        // them is an investigation. Only what becomes a case is worth a line.
        if (!FightParticipants.isValid(victimEntity)) {
            return;
        }

        UUID victimId = victimEntity.getUniqueId();

        FightDto fight = FightRouting.closeOrCreateFallbackFight(fightManager, victimId);

        if (fight.getDamageManager().getDamagesByType(AttackerAttackDto.class).isEmpty()) {
            return;
        }

        CompletableFuture<MurderInvestigation> investigationFuture = null;
        TimestampDto timeOfDeath = TimestampDto.now();
        Location location = victimEntity.getLocation();

        try {
            if (victimEntity instanceof Player player) {
                investigationFuture = plugin.getClueCollector().createInvestigation(
                        player,
                        location,
                        timeOfDeath,
                        fight
                );
            } else if (victimEntity instanceof Tameable tameable) {
                investigationFuture = plugin.getClueCollector().createInvestigation(
                        tameable,
                        location,
                        timeOfDeath,
                        fight
                );
            }
        } catch (Exception e) {
            plugin.getComponentLogger().error(
                    Component.text()
                            .append(Component.text("Failed to create investigation: ", NamedTextColor.RED))
                            .append(Component.text(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName(), NamedTextColor.YELLOW))
                            .build(),
                    e
            );
            return;
        }

        if (investigationFuture == null) {
            plugin.getComponentLogger().warn(
                    Component.text("Investigation future is null!", NamedTextColor.RED)
            );
            return;
        }

        investigationFuture
                .thenAccept(investigation -> {
                    if (investigation == null) {
                        // The stage that refused already said why (evidenceless fight, factory
                        // failure); this line only marks that the death ended without a case.
                        plugin.getComponentLogger().error(
                                Component.text("No investigation was opened for the death of " + victimId
                                        + " - see the error above for the cause.", NamedTextColor.RED)
                        );
                        return;
                    }

                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        var crimeScene = plugin.getCrimeSceneManager().activateScene(investigation);

                        Corpse<?> corpse = investigation.getVictim().getCorpse();
                        if (corpse instanceof PlayerCorpse) {
                            for (Player player : location.getWorld().getPlayers()) {
                                corpse.spawn(player);
                            }
                        }

                        // Only the killer's private view of the scene is player-conditional.
                        if (killer instanceof Player killerPlayer) {
                            crimeScene.showBorders(killerPlayer);
                            crimeScene.showCluesDisplay(killerPlayer);
                        }

                        // The one line a death is worth: everything the case was built from, so a
                        // report of "the weapon is missing" can be checked without trace logging.
                        // The title goes in as a Component, keeping the colours the config gave it.
                        StyledLog.entry("Investigations", "Opened a case")
                                .field("case", investigation.getTitle())
                                .field("id", investigation.getUniqueIdentifier())
                                .field("victim", victimEntity.getUniqueId())
                                .field("killer", killer != null ? killer.getName() : null)
                                .field("attacks", fight.getAttacks().size())
                                .field("clues", investigation.getClues().size())
                                .info(plugin.getComponentLogger());

                        plugin.getInvestigationManager().addInvestigation(investigation, true);
                    });
                })
                .exceptionally(throwable -> {
                    plugin.getComponentLogger().error(
                            Component.text()
                                    .append(Component.text("Failed to process investigation async: ", NamedTextColor.RED))
                                    .append(Component.text(throwable.getMessage() != null ? throwable.getMessage() : throwable.getClass().getSimpleName(), NamedTextColor.YELLOW))
                                    .build(),
                            throwable
                    );
                    return null;
                });
    }
}