package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import java.util.function.Supplier;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.FightParticipants;
import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerKilledEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRule;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRules;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.Hazards;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.KillCredit;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.KillingBlows;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.FightRouting;
import net.democracycraft.homelandSecurity.internal.gameplay.scene.DeathSiteGround;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Responsible for creating and registering murder investigations when a supported entity dies.
 */
public class DeathInvestigationListener implements Listener {

    private final FightManager fightManager;
    private final HomelandSecurity plugin;

    /**
     * Read through on every case rather than held: {@code /hs reload} swaps the config instance, and
     * a rule captured at boot would go on deciding who gets arrested by the old numbers.
     */
    private final Supplier<InvestigationLifecycleConfig> lifecycleConfig;

    private final EventPublisher events = EventPublisher.bukkit();

    public DeathInvestigationListener(@NotNull HomelandSecurity plugin) {
        this.fightManager = plugin.getFightManager();
        this.plugin = plugin;
        this.lifecycleConfig = plugin::getInvestigationLifecycleConfig;
    }

    /**
     * Whether pet deaths open new investigations. Same fail-open stance as the world list while
     * the config is still loading.
     */
    private boolean isPetMurdersEnabled() {
        try {
            return plugin.getClueCollector().getClueCollectorConfig().isPetMurdersEnabled();
        } catch (IllegalStateException configNotLoaded) {
            return true;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(@NotNull EntityDeathEvent event) {
        LivingEntity victimEntity = event.getEntity();
        Entity killer = killerOf(event);

        // Silent: every zombie, cow and armor stand on the server dies through here, and none of
        // them is an investigation. Only what becomes a case is worth a line.
        if (!FightParticipants.isValid(victimEntity)) {
            return;
        }

        // Silent too, where killing is not a crime at all: a world that makes no cases, a victim who
        // consented, a duel, a region with murder cases switched off - CrimeScope says why each is
        // exempt. Checked before any fight bookkeeping so the death leaves no trace here.
        UUID killerId = killer != null ? killer.getUniqueId() : null;
        if (!plugin.getCrimeScope().isCrime(victimEntity.getUniqueId(), killerId, victimEntity.getLocation())) {
            // Only a death knows whether a duel ended in one, so the duel is told here, after the question.
            plugin.getDuelManager().playerDied(victimEntity.getUniqueId(), killerId);
            return;
        }

        // A death at your own hand is not a murder: your own arrow, your own TNT, whatever the
        // method - no case. Self-damage never enters the fight either, so this guard is the
        // belt over those suspenders: even an attributed suicide leaves no trace here.
        if (killer != null && killer.getUniqueId().equals(victimEntity.getUniqueId())) {
            return;
        }

        // An owner putting down their own pet is their business, not a murder: no case, and
        // checked before the fight is consumed so the death leaves no trace here either.
        if (victimEntity instanceof Tameable tameable
                && killer != null
                && killer.getUniqueId().equals(tameable.getOwnerUniqueId())) {
            return;
        }

        // The pet-murders switch gates creation only: with it off, no new pet case opens, while
        // the ones that already exist keep loading and running untouched.
        if (victimEntity instanceof Tameable && !isPetMurdersEnabled()) {
            return;
        }

        UUID victimId = victimEntity.getUniqueId();

        // Read off the entity now, not from the task that sends the message: by then the pet has
        // been removed from the world and only what was copied out of it is still true.
        UUID petOwnerId = victimEntity instanceof Tameable tameable ? tameable.getOwnerUniqueId() : null;
        Component petName = petOwnerId != null ? victimEntity.name() : null;

        FightDto fight = FightRouting.closeOrCreateFallbackFight(fightManager, victimId);

        // Which hit killed them is settled here, because here is the only place that knows they
        // died at all. Before the gate below, so a case is judged on a killing blow rather than on
        // a guess made while the damage was still resolving.
        var rule = AttributionRules.from(lifecycleConfig);

        // One reading of the clock for both: the moment the case records as the death is the moment
        // the killing blow is measured against.
        TimestampDto timeOfDeath = TimestampDto.now();
        KillingBlows.stamp(fight, victimId, rule, timeOfDeath);

        // Announced straight after the killing blow is marked, for whatever judges the killing - the
        // kill limit counts from it. Before the gate below, so a kill that opens no case still counts.
        // Who it counts for is named once here, so no listener picks its own.
        if (victimEntity instanceof Player victimPlayer) {
            events.publish(killed(victimPlayer, fight, rule));
        }

        // A case opens exactly when blame can name somebody for it. Asked as its own question - is
        // there a player hit anywhere in the fight - it opened murder cases for a player who fell
        // off a cliff next to somebody else's brawl, and for one punched twenty minutes earlier in a
        // brawl still going on around them. Asked twice in two different shapes, it opened cases
        // blame then declined to name anyone for, which can never be solved. So it is asked once,
        // here, of the rule that will have to answer for it.
        if (CaseAttribution.resolvePerpetratorIds(fight, victimId, rule).isEmpty()) {
            return;
        }

        CompletableFuture<MurderInvestigation> investigationFuture = null;
        Location location = crimeSceneLocation(victimEntity);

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
            StyledLog.error(plugin.getComponentLogger(),
                    Component.text()
                            .append(Component.text("Failed to create investigation: ", NamedTextColor.RED))
                            .append(Component.text(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName(), NamedTextColor.YELLOW))
                            .build(),
                    e
            );
            return;
        }

        if (investigationFuture == null) {
            StyledLog.warn(plugin.getComponentLogger(),
                    Component.text("Investigation future is null!", NamedTextColor.RED)
            );
            return;
        }

        investigationFuture
                .thenAccept(investigation -> {
                    if (investigation == null) {
                        // The stage that refused already said why (evidenceless fight, factory
                        // failure); this line only marks that the death ended without a case.
                        StyledLog.error(plugin.getComponentLogger(),
                                Component.text("No investigation was opened for the death of " + victimId
                                        + " - see the error above for the cause.", NamedTextColor.RED)
                        );
                        return;
                    }

                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        var crimeScene = plugin.getCrimeSceneManager().activateScene(investigation);

                        // Every corpse kind, not only players: pet corpses are spawned hidden by
                        // default and would otherwise stay invisible to everyone already standing
                        // there until they left and re-entered the scene.
                        Corpse<?> corpse = investigation.getVictim().getCorpse();
                        for (Player player : location.getWorld().getPlayers()) {
                            corpse.spawn(player);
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

                        offerSelfReport(victimId, investigation.getUniqueIdentifier());
                        notifyPetOwner(petOwnerId, petName, location);
                    });
                })
                .exceptionally(throwable -> {
                    StyledLog.error(plugin.getComponentLogger(),
                            Component.text()
                                    .append(Component.text("Failed to process investigation async: ", NamedTextColor.RED))
                                    .append(Component.text(throwable.getMessage() != null ? throwable.getMessage() : throwable.getClass().getSimpleName(), NamedTextColor.YELLOW))
                                    .build(),
                            throwable
                    );
                    return null;
                });
    }

    /**
     * The killing, with everyone it counts for: whoever the case would name, by the rule it names
     * them by. Only players who are still here, because a kill is counted against a player.
     * <p>
     * Where the record cannot say - nothing in it killed them, or a block of TNT did - the server's
     * own killer stands, as it always did.
     */
    private @NotNull PlayerKilledEvent killed(@NotNull Player victim, @NotNull FightDto fight, @NotNull AttributionRule rule) {
        Server server = plugin.getServer();
        Optional<KillCredit.Credit> read = KillCredit.read(fight, victim.getUniqueId(), rule, this::playerBehind);
        if (read.isEmpty()) {
            Player killer = victim.getKiller();
            return new PlayerKilledEvent(victim, killer, killer == null ? List.of() : List.of(killer), fight, rule);
        }

        KillCredit.Credit credit = read.get();
        List<Player> killers = credit.killers().stream()
                .map(server::getPlayer)
                .filter(Objects::nonNull)
                .toList();
        Player killer = credit.killer() == null ? null : server.getPlayer(credit.killer());
        return new PlayerKilledEvent(victim, killer, killers, fight, rule);
    }

    /**
     * The player who answers for an attacker: themselves, or the owner of the pet that did it. A
     * pet's hits are recorded under the pet, and the kill has always been its owner's.
     */
    private @Nullable UUID playerBehind(@NotNull UUID attacker) {
        Server server = plugin.getServer();
        if (server.getPlayer(attacker) == null && server.getEntity(attacker) instanceof Tameable pet) {
            return pet.getOwnerUniqueId();
        }
        return attacker;
    }

    /**
     * Who killed them: whoever dealt the blow, or whoever put them in the way of the hazard that
     * did.
     * <p>
     * A fall has no causing entity, so read off the damage alone a player launched to their death
     * had no killer here. Two players in a duel were then not duelling as far as this death could
     * tell, and one launching the other off a cliff opened a murder case.
     * <p>
     * Asked of the charge the recorder made for the damage that killed them, so this names whoever
     * the fight's record of it names. Null when nobody did, and when whoever did has logged out.
     */
    private @Nullable Entity killerOf(@NotNull EntityDeathEvent event) {
        Entity causing = event.getDamageSource().getCausingEntity();
        if (causing != null) {
            return causing;
        }
        Hazard hazard = Hazards.of(event.getDamageSource());
        if (hazard == null) {
            return null;
        }
        return plugin.getHazardBlame()
                .chargedOn(event.getEntity().getUniqueId(), hazard, Bukkit.getCurrentTick())
                .map(plugin.getServer()::getPlayer)
                .orElse(null);
    }

    /**
     * Where the case is anchored: the ground under the body, not the point in space the victim
     * happened to occupy when they died.
     * <p>
     * One location becomes the corpse's resting place and the crime scene's centre at once, and the
     * scene lays its clues in a narrow Y band around that centre. A victim killed mid-jump, mid-fall
     * or floating in an ocean centred the scene where no clue could be buried, and the case opened
     * with no clues at all - the "sometimes there is nothing to search" reports. {@link
     * DeathSiteGround} settles it onto the floor first, so corpse, centre and clue band agree.
     * <p>
     * Nothing is lost by moving it. Every attack in the fight carries its own recorded position, so
     * where the blows actually landed - the height included - is still on file for the case.
     */
    private @NotNull Location crimeSceneLocation(@NotNull LivingEntity victimEntity) {
        Location deathLocation = victimEntity.getLocation();
        Optional<Location> grounded = DeathSiteGround.settle(
                deathLocation, DeathSiteGround.probeOf(victimEntity.getWorld()));

        if (grounded.isEmpty()) {
            // The void, or a column that cannot be read at all. Nothing here is worth failing a case
            // over, so the raw spot stands; said at debug because it is a curiosity rather than
            // something an admin can act on, and the case that follows is the visible half of it.
            StyledLog.entry("Investigations", "No ground under a death spot - anchoring the case where the body fell")
                    .field("victim", victimEntity.getUniqueId())
                    .field("world", deathLocation.getWorld().getName())
                    .field("x", deathLocation.getBlockX())
                    .field("y", deathLocation.getBlockY())
                    .field("z", deathLocation.getBlockZ())
                    .debug(plugin.getComponentLogger());
            return deathLocation;
        }

        return grounded.get();
    }

    /**
     * Hands the victim their own case, so they can report it from the respawn point instead of
     * needing somebody to walk past their body.
     * <p>
     * Said here rather than on respawn because the case is built asynchronously and a fast respawn
     * beats it: the line waits in chat, which survives the death screen.
     */
    private void offerSelfReport(@NotNull UUID victimId, @NotNull UUID investigationId) {
        plugin.getOwnDeathTargetResolver().caseOpened(victimId, investigationId);

        Player victim = plugin.getServer().getPlayer(victimId);
        if (victim == null) {
            return;
        }

        long window = TimeUnit.SECONDS.toMillis(
                plugin.getEmergencyTargetingConfig().selfReportWindowSeconds());
        Messages.send(victim, MessageKeys.EMERGENCY_SELF_REPORT_AVAILABLE,
                Messages.value("window", DurationUtil.format(window)));
    }

    /**
     * Tells a pet's owner that their pet was murdered, and where the body is.
     * <p>
     * A pet has no death screen and no respawn, so without this the owner learns nothing: they
     * come back to an empty spot and a case only the police can see. Said once the case exists, so
     * the body it points them at is really there to be reported over.
     * <p>
     * Nothing is stored for an owner who is offline. The line is a pointer to a scene that will
     * have been walked over long before they log in, and the case stands without them.
     *
     * @param ownerUniqueIdentifier the pet's owner, or null when the victim was not a pet
     * @param petName               the pet's name as it read in the world
     * @param location              where it died
     */
    private void notifyPetOwner(@Nullable UUID ownerUniqueIdentifier, @Nullable Component petName, @NotNull Location location) {
        if (ownerUniqueIdentifier == null) {
            return;
        }

        Player owner = plugin.getServer().getPlayer(ownerUniqueIdentifier);
        if (owner == null) {
            return;
        }

        Messages.send(owner, MessageKeys.INVESTIGATION_PET_KILLED,
                Messages.markup("pet", petName != null ? petName : Component.text("pet")),
                Messages.value("x", String.valueOf(location.getBlockX())),
                Messages.value("y", String.valueOf(location.getBlockY())),
                Messages.value("z", String.valueOf(location.getBlockZ())));
    }
}