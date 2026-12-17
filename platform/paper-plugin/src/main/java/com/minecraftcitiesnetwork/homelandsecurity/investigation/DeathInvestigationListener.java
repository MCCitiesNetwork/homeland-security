package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelManager;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyTargetingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.OwnDeathTargetResolver;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CrimeScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.KillCredit;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.KillingBlows;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.WhoAnswers;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueCollector;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightOverNotices;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightRecorder;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightLimits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightParticipants;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightRouting;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PlayerKilledEvent;
import com.minecraftcitiesnetwork.homelandsecurity.scene.DeathSiteGround;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Responsible for creating and registering murder investigations when a supported entity dies.
 */
public final class DeathInvestigationListener implements Listener {

    private final @NotNull Supplier<FightManager> fightManager;
    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<FightLimits> fightLimits;
    private final @NotNull Supplier<ClueCollector> clueCollector;
    private final @NotNull Supplier<FightRecorder> fightRecorder;
    private final @NotNull Supplier<FightOverNotices> fightOverNotices;
    private final @NotNull Supplier<CrimeScope> crimeScope;
    private final @NotNull Supplier<DuelManager> duelManager;
    private final @NotNull Supplier<CrimeSceneManager> crimeSceneManager;
    private final @NotNull Supplier<InvestigationManager> investigationManager;
    private final @NotNull Supplier<OwnDeathTargetResolver> ownDeathTargetResolver;
    private final @NotNull Supplier<EmergencyTargetingSettings> emergencyTargetingConfig;

    /**
     * Read through on every case rather than held: {@code /hs reload} swaps the config instance, and
     * a rule captured at boot would go on deciding who gets arrested by the old numbers.
     */
    private final @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig;

    private final @NotNull EventPublisher events = EventPublisher.bukkit();

    public DeathInvestigationListener(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<FightManager> fightManager,
            @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig, @NotNull Supplier<ClueCollector> clueCollector,
            @NotNull Supplier<FightRecorder> fightRecorder, @NotNull Supplier<FightOverNotices> fightOverNotices,
            @NotNull Supplier<CrimeScope> crimeScope, @NotNull Supplier<DuelManager> duelManager,
            @NotNull Supplier<CrimeSceneManager> crimeSceneManager, @NotNull Supplier<InvestigationManager> investigationManager,
            @NotNull Supplier<OwnDeathTargetResolver> ownDeathTargetResolver, @NotNull Supplier<EmergencyTargetingSettings> emergencyTargetingConfig) {
        this.fightManager = fightManager;
        this.plugin = plugin;
        this.logger = logger;
        this.clueCollector = clueCollector;
        this.fightRecorder = fightRecorder;
        this.fightOverNotices = fightOverNotices;
        this.crimeScope = crimeScope;
        this.duelManager = duelManager;
        this.crimeSceneManager = crimeSceneManager;
        this.investigationManager = investigationManager;
        this.ownDeathTargetResolver = ownDeathTargetResolver;
        this.emergencyTargetingConfig = emergencyTargetingConfig;
        this.lifecycleConfig = investigationLifecycleConfig;
        this.fightLimits = FightLimits.supplier(lifecycleConfig);
    }

    /**
     * Whether pet deaths open new investigations. Same fail-open stance as the world list while
     * the config is still loading.
     */
    private boolean isPetMurdersEnabled() {
        try {
            return clueCollector.get().clueCollectorConfig().isPetMurdersEnabled();
        } catch (IllegalStateException configNotLoaded) {
            return true;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(@NotNull EntityDeathEvent event) {
        LivingEntity victimEntity = event.getEntity();

        // Silent: every zombie, cow and armor stand on the server dies through here, and none of
        // them is an investigation. Only what becomes a case is worth a line.
        if (!FightParticipants.isValid(victimEntity)) {
            return;
        }

        // Whatever this player set going before now - a burn, an arrow, lit TNT - lands from here on
        // for the life that ended. Noted before anything else, for every death of a player.
        if (victimEntity instanceof Player) {
            // A pet has nobody to read to, so only a player's death tells the fight over.
            UUID deceased = victimEntity.getUniqueId();
            Location where = victimEntity.getLocation();
            fightOverNotices.get().died(deceased, fightRecorder.get().died(deceased),
                    survivor -> FightOverNotices.warns(crimeScope.get().judge(deceased, deceased, survivor, where),
                            duelManager.get().endsOnDeath(), () -> crimeScope.get().judgeOnceTheDuelEnds(deceased, where)));
        }

        // Silent too, where killing is not a crime at all: a world that makes no cases, a victim who
        // consented, a duel, a region with murder cases switched off - CrimeScope says why each is
        // exempt. Checked before any fight bookkeeping so the death leaves no trace here.
        // Asked about whoever answers for the killer, and whose side the victim is on, by the one
        // rule for it: a duellist's wolf kills for the duellist, and killing a duellist's wolf is
        // part of the duel too.
        // The hit they died to, as the recorder saw it on this tick. Read once: it says who answers
        // where the death itself cannot, and whether anything was written for it at all.
        Optional<FightRecorder.LastHit> lastHit = fightRecorder.get()
                .lastHitOn(victimEntity.getUniqueId());
        Optional<UUID> killer = killerOf(event, lastHit);
        UUID victimSide = WhoAnswers.forVictim(victimEntity);
        // A blow recorded as lawful is no crime to die of. Asked afresh, a landing after a duel ran
        // out mid-fall was a crime here and nobody's in the fight.
        boolean lawfulBlow = lastHit.map(hit -> hit.lawfulness().isLawful()).orElse(false);
        boolean crime = !lawfulBlow && killer
                .map(answering -> crimeScope.get().isCrime(victimEntity.getUniqueId(), victimSide, answering, victimEntity.getLocation()))
                .orElseGet(() -> crimeScope.get().isCrimeWithNoKiller(victimEntity.getUniqueId(), victimEntity.getLocation()));

        // Only a death knows that a duel ended in one, so the duel is told here: after the question,
        // which asks whether the two were duelling, and of every death, whoever is to answer for it.
        killer.ifPresentOrElse(
                answering -> duelManager.get().playerDied(victimEntity.getUniqueId(), answering),
                () -> duelManager.get().playerDied(victimEntity.getUniqueId()));

        if (!crime) {
            markTheBlowInTheOpenFight(victimEntity.getUniqueId());
            return;
        }

        // The same player on both sides is their own business, and no murder: their own arrow, their
        // own TNT or grenade, their own pet put down, their pet turning on them. None of it enters
        // the fight either, so this is the belt over those suspenders.
        if (killer.filter(victimSide::equals).isPresent()) {
            return;
        }

        // The pet-murders switch gates creation only: with it off, no new pet case opens, while
        // the ones that already exist keep loading and running untouched.
        if (victimEntity instanceof Tameable && !isPetMurdersEnabled()) {
            return;
        }

        judge(new CaseDeath(victimEntity, killer, petOf(victimEntity)),
                lastHit.filter(FightRecorder.LastHit::written).isEmpty());
    }

    /**
     * What a death that may open a case carries from the moment of the death to the case.
     *
     * @param killer whoever answers for the killing, or nobody
     * @param pet    the owner and name of a pet that died, copied off the entity while it is still in
     *               the world: by the time the case is opened it has been removed, and only what was
     *               copied out of it is still true
     */
    private record CaseDeath(@NotNull LivingEntity victimEntity, @NotNull Optional<UUID> killer, @NotNull Optional<PetOwner> pet) {
    }

    /** Who to tell that their pet was killed, and what it was called. */
    private record PetOwner(@NotNull UUID ownerId, @NotNull Component petName) {
    }

    private static @NotNull Optional<PetOwner> petOf(@NotNull LivingEntity victimEntity) {
        if (!(victimEntity instanceof Tameable tameable)) {
            return Optional.empty();
        }
        return Optional.ofNullable(tameable.getOwnerUniqueId()).map(owner -> new PetOwner(owner, victimEntity.name()));
    }

    /**
     * A death that is no crime. The fight outlives it, so the blow is still marked in it: blame and
     * self-defence read their next death from there, not from the hits of this life. And the dead
     * player starts afresh with everybody, so the next blow on them is told as a first blow.
     */
    private void markTheBlowInTheOpenFight(@NotNull UUID victimId) {
        FightRouting.afterDeathThatOpensNoCase(fightManager.get(), fightLimits, victimId,
                AttributionRules.from(lifecycleConfig), TimestampDto.now());
    }

    /**
     * Settles the killing blow of a death that is a crime, announces the killing, and opens a case
     * when the rule names somebody for it.
     *
     * @param nothingWritten whether the recorder wrote no hit on the victim this tick
     */
    private void judge(@NotNull CaseDeath death, boolean nothingWritten) {
        LivingEntity victimEntity = death.victimEntity();
        UUID victimId = victimEntity.getUniqueId();

        // A death follows the damage that caused it on the same tick. One with nothing written this
        // tick was dealt by something that fired no damage event, and the last hit on record is not
        // what killed them: stamped, it made a killer of whoever had hit them last. So the recorder
        // writes the blow, as nobody's, before the fight is closed, and that is what gets stamped.
        if (nothingWritten) {
            fightRecorder.get().recordUnattributedDeath(victimEntity);
        }

        FightDto fight = FightRouting.closeOrCreateFallbackFight(fightManager.get(), fightLimits, victimId);

        // Which hit killed them is settled here, because here is the only place that knows they
        // died at all. Before the gate below, so a case is judged on a killing blow rather than on
        // a guess made while the damage was still resolving.
        var rule = AttributionRules.from(lifecycleConfig);

        // One reading of the clock for both: the moment the case records as the death is the moment
        // the killing blow is measured against.
        TimestampDto timeOfDeath = TimestampDto.now();

        KillingBlows.stamp(fight, victimId, rule, timeOfDeath);

        // The case takes this fight as its record. Everybody else in it fights on.
        FightRouting.carryOn(fightManager.get(), fight, victimId, rule);

        // Who the rule names. A blow struck inside a duel, or on somebody who had consented, is in
        // the fight and is nobody's to answer for, so a duellist beaten down by the other and
        // finished by a zombie names nobody, with no check for it here.
        Set<UUID> named = CaseAttribution.resolvePerpetratorIds(fight, victimId, rule);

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
        if (named.isEmpty()) {
            return;
        }

        openCase(death, fight, timeOfDeath);
    }

    /** Builds the case off the main thread, then puts it in play on the main thread. */
    private void openCase(@NotNull CaseDeath death, @NotNull FightDto fight, @NotNull TimestampDto timeOfDeath) {
        LivingEntity victimEntity = death.victimEntity();
        CompletableFuture<MurderInvestigation> investigationFuture = null;
        Location location = crimeSceneLocation(victimEntity);

        try {
            if (victimEntity instanceof Player player) {
                investigationFuture = clueCollector.get().createInvestigation(
                        player,
                        location,
                        timeOfDeath,
                        fight
                );
            } else if (victimEntity instanceof Tameable tameable) {
                investigationFuture = clueCollector.get().createInvestigation(
                        tameable,
                        location,
                        timeOfDeath,
                        fight
                );
            }
        } catch (Exception e) {
            StyledLog.error(logger, "Investigations", "Failed to create investigation", e);
            return;
        }

        if (investigationFuture == null) {
            StyledLog.warn(logger, "Investigations", "Investigation future is null!");
            return;
        }

        investigationFuture
                .thenAccept(investigation -> {
                    if (investigation == null) {
                        // The stage that refused already said why (evidenceless fight, factory
                        // failure); this line only marks that the death ended without a case.
                        StyledLog.error(logger, "Investigations", "No investigation was opened for the death of "
                                + victimEntity.getUniqueId() + " - see the error above for the cause.");
                        return;
                    }

                    plugin.getServer().getScheduler().runTask(plugin, () -> putInPlay(investigation, death, fight, location));
                })
                .exceptionally(throwable -> {
                    StyledLog.error(logger, "Investigations", "Failed to process investigation async", throwable);
                    return null;
                });
    }

    /** The case just built: its scene, its body shown to everyone there, the line in the log, the manager, and who is told. */
    private void putInPlay(@NotNull MurderInvestigation investigation, @NotNull CaseDeath death, @NotNull FightDto fight,
                           @NotNull Location location) {
        UUID victimId = death.victimEntity().getUniqueId();
        var crimeScene = crimeSceneManager.get().activateScene(investigation);

        // Every corpse kind, not only players: pet corpses are spawned hidden by
        // default and would otherwise stay invisible to everyone already standing
        // there until they left and re-entered the scene.
        Corpse<?> corpse = investigation.victim().corpse();
        for (Player player : location.getWorld().getPlayers()) {
            corpse.spawn(player);
        }

        // Only the killer's private view of the scene is player-conditional.
        death.killer().map(plugin.getServer()::getPlayer).ifPresent(killerPlayer -> {
            crimeScene.showBorders(killerPlayer);
            crimeScene.showCluesDisplay(killerPlayer);
        });

        // The one line a death is worth: everything the case was built from, so a
        // report of "the weapon is missing" can be checked without trace logging.
        // The title goes in as a Component, keeping the colours the config gave it.
        StyledLog.Entry opened = StyledLog.entry("Investigations", "Opened a case")
                .field("case", investigation.title())
                .field("id", investigation.uniqueIdentifier())
                .field("victim", victimId);
        death.killer().ifPresentOrElse(answering -> opened.field("killer", answering), () -> opened.field("killer"));
        opened.field("attacks", fight.attacks().size())
                .field("clues", investigation.clues().size())
                .info(logger);

        investigationManager.get().addInvestigation(investigation, true);

        offerSelfReport(victimId, investigation.uniqueIdentifier());
        death.pet().ifPresent(pet -> notifyPetOwner(pet.ownerId(), pet.petName(), location));
    }

    /**
     * The killing, with everyone it counts for: whoever the case would name, by the rule it names
     * them by. Only players who are still here, because a kill is counted against a player.
     * <p>
     * Where the fight holds no killing blow at all, the server's own killer stands, as it always did.
     */
    private @NotNull PlayerKilledEvent killed(@NotNull Player victim, @NotNull FightDto fight, @NotNull AttributionRule rule) {
        Server server = plugin.getServer();
        Optional<KillCredit.Credit> read = KillCredit.read(fight, victim.getUniqueId(), rule);
        if (read.isEmpty()) {
            Player killer = victim.getKiller();
            return killer == null
                    ? new PlayerKilledEvent(victim, List.of(), fight, rule)
                    : new PlayerKilledEvent(victim, killer, List.of(killer), fight, rule);
        }

        KillCredit.Credit credit = read.get();
        List<Player> killers = credit.killers().stream()
                .map(server::getPlayer)
                .filter(Objects::nonNull)
                .toList();
        return credit.killer().map(server::getPlayer)
                .map(killer -> new PlayerKilledEvent(victim, killer, killers, fight, rule))
                .orElseGet(() -> new PlayerKilledEvent(victim, killers, fight, rule));
    }

    /**
     * Who answers for the killing, or nothing when nobody does.
     * <p>
     * Whoever answers for the hit the recorder saw on this tick, which is what they died to: the
     * answer it stored is the one everything else reads. Where it saw none, whoever the death
     * itself names, by the same rule ({@link WhoAnswers#forCause}).
     * <p>
     * The death alone cannot say. A fall has no causing entity, and neither has a gun's killing,
     * which arrives as generic damage because the gun set their health. Read off the damage alone,
     * two duellists were not duelling as far as such a death could tell, and it opened a murder case.
     */
    private static @NotNull Optional<UUID> killerOf(@NotNull EntityDeathEvent event,
                                                    @NotNull Optional<FightRecorder.LastHit> lastHit) {
        // A hit the recorder saw has its answer, and "nobody" is one: it is not asked again.
        return lastHit.isPresent()
                ? lastHit.flatMap(FightRecorder.LastHit::answeringAttacker)
                : WhoAnswers.forCause(event.getDamageSource());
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
                    .debug(logger);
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
        ownDeathTargetResolver.get().caseOpened(victimId, investigationId);

        Player victim = plugin.getServer().getPlayer(victimId);
        if (victim == null) {
            return;
        }

        long window = TimeUnit.SECONDS.toMillis(
                emergencyTargetingConfig.get().selfReportWindowSeconds());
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
     * @param ownerUniqueIdentifier the pet's owner
     * @param petName               the pet's name as it read in the world
     * @param location              where it died
     */
    private void notifyPetOwner(@NotNull UUID ownerUniqueIdentifier, @NotNull Component petName, @NotNull Location location) {
        Player owner = plugin.getServer().getPlayer(ownerUniqueIdentifier);
        if (owner == null) {
            return;
        }

        Messages.send(owner, MessageKeys.INVESTIGATION_PET_KILLED,
                Messages.markup("pet", petName),
                Messages.value("x", String.valueOf(location.getBlockX())),
                Messages.value("y", String.valueOf(location.getBlockY())),
                Messages.value("z", String.valueOf(location.getBlockZ())));
    }
}