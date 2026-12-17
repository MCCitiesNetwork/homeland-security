package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.StoredItems;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CrimeScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.WeaponLabels;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Tells two players the moment they first come to blows: the attacker that they started a fight,
 * the target that they may now defend themselves - and, since both usually want to know what they
 * are up against, how. Players nearby are told they may defend the target.
 * <p>
 * Silent where killing the target would not be a crime ({@link CrimeScope}). Telling somebody they
 * may defend themselves there, or step in for somebody else, suggests a crime nobody is committing.
 */
public final class FightStartNotifications implements FirstExchangeObserver {

    /** Used while the lifecycle config is not loaded yet; the value the shipped file carries. */
    private static final double DEFAULT_DEFEND_OTHERS_RADIUS_BLOCKS = 32.0D;

    private final @NotNull Server server;
    private final @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig;
    private final @NotNull PlayerLives lives;

    /**
     * @param lifecycleConfig read through on every fight: {@code /hs reload} swaps the instance
     * @param lives           which life each bystander is in as they are told, which the notice keeps
     */
    public FightStartNotifications(
            @NotNull Server server,
            @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig,
            @NotNull PlayerLives lives) {
        this.server = Objects.requireNonNull(server, "server");
        this.lifecycleConfig = Objects.requireNonNull(lifecycleConfig, "lifecycleConfig");
        this.lives = Objects.requireNonNull(lives, "lives");
    }

    /**
     * Silent for whichever of the two is not online to hear it - a fight is still recorded either
     * way, this is only the heads-up.
     * <p>
     * The two told are whoever answers on each side: the owner of a pet that bit, whoever lit the
     * TNT. A pet is named as its owner's, since a pet has no name of its own to look up.
     */
    @Override
    public void onFirstExchange(@NotNull AttackDto opening, @NotNull FightDto fight) {
        // Nobody answers for it, so nobody started anything.
        opening.answeringAttacker().ifPresent(attackerId -> onFirstExchange(opening, fight, attackerId));
    }

    private void onFirstExchange(@NotNull AttackDto opening, @NotNull FightDto fight, @NotNull UUID attackerId) {
        UUID victimId = opening.answeringVictim();
        // A hit recorded in a world that has since unloaded has nobody left near it to tell.
        Optional<Location> where = opening.location().asBukkitLocation();

        // Silent for a blow that opens nothing, a duel's: a duellist's wolf biting the other duellist
        // is the duel. Silent too in a place that makes no case: the blow opens the exchange for
        // judgement, but nothing there is a crime, so a promise there would tell nothing true. A blow
        // on somebody who consented is told like any other: they may still defend themselves.
        UUID struck = opening.victimUniqueIdentifier();
        if (where.isEmpty() || !tells(opening)) {
            return;
        }

        // Who was there: the pet, where the attacker's side or the victim's is one. Lit TNT has
        // nobody there but its lighter.
        UUID dealtBy = opening instanceof AttackerAttackDto attackerAttack
                ? attackerAttack.attackerUniqueIdentifier()
                : attackerId;
        boolean byPet = !dealtBy.equals(attackerId);
        String attackerLabel = label(dealtBy, attackerId);
        String victimLabel = label(struck, victimId);

        // A shot with no shooter written on it still names the bow it came from, kept with it.
        Optional<String> weapon = opening instanceof WeaponAttackDto weaponAttack
                ? WeaponLabels.name(weaponAttack.itemStack())
                : opening instanceof AnonymousProjectileAttackDto shot
                ? WeaponLabels.name(StoredItems.read(shot.weaponBytes()))
                : Optional.empty();
        Optional<String> distance = distanceOf(opening).map(blocks -> String.format(Locale.ROOT, "%.1f", blocks));
        How how = how(opening, byPet, weapon);

        TagResolver weaponValue = Messages.value("weapon", weapon.orElse(""));
        TagResolver distanceValue = Messages.value("distance", distance.orElse(""));

        // A nearby player stepping in for somebody they were told they may defend started nothing: they
        // are told so, the attacker they struck is not told they may defend themselves, and nobody is
        // told they may defend the attacker.
        Optional<UUID> defended = SelfDefenceResolver.defendedByOpening(fight, AttributionRules.from(lifecycleConfig));
        if (defended.isPresent()) {
            TagResolver defendedName = Messages.value("victim", PlayerNames.displayName(defended.get()));
            Player stepper = server.getPlayer(attackerId);
            if (stepper != null) {
                Messages.send(stepper, MessageKeys.FIGHT_STEPPED_IN, Messages.value("player", victimLabel), defendedName);
            }
            Player attacked = struck.equals(victimId) ? server.getPlayer(victimId) : null;
            if (attacked != null) {
                Messages.send(attacked, MessageKeys.FIGHT_STEPPED_IN_AGAINST, Messages.value("player", attackerLabel), defendedName);
            }
            return;
        }

        Player attacker = server.getPlayer(attackerId);
        if (attacker != null) {
            Messages.send(attacker, how.attackerKey,
                    Messages.value("player", victimLabel), Messages.value("pet", petName(dealtBy)),
                    weaponValue, distanceValue);
        }

        // Only a player is told they may defend themselves, and only a player has anybody near to
        // step in for them: a pet has nobody to read a name to.
        Player victim = struck.equals(victimId) ? server.getPlayer(victimId) : null;
        if (victim != null) {
            // Told they may defend themselves only where their striking the attacker dead now would be
            // judged so: an exchange they opened in a life that has ended, still going, is not undone.
            boolean mayDefend = SelfDefenceResolver.mayDefendThemselves(fight, dealtBy, AttributionRules.from(lifecycleConfig));
            Messages.send(victim, mayDefend ? how.victimKey : MessageKeys.FIGHT_STARTED_VICTIM_NO_PROMISE,
                    Messages.value("player", attackerLabel), weaponValue, distanceValue);
            notifyBystanders(opening, dealtBy, attackerId, attackerLabel, victim, where.orElseThrow(), fight);
        }
    }

    /** How far away a shot was fired from, or empty for anything but a shot. */
    static @NotNull Optional<Double> distanceOf(@NotNull AttackDto opening) {
        return opening instanceof ProjectileAttackDto shot ? Optional.of(shot.distanceFromTarget())
                : opening instanceof AnonymousProjectileAttackDto shot ? Optional.of(shot.distanceFromTarget())
                : Optional.empty();
    }

    /**
     * How an opening blow was dealt, which picks the line each side is told.
     *
     * @param byPet  whether a pet dealt it for its owner
     * @param weapon the name of what it was dealt with, or empty for nothing known
     */
    static @NotNull How how(@NotNull AttackDto opening, boolean byPet, @NotNull Optional<String> weapon) {
        boolean shot = distanceOf(opening).isPresent();
        return byPet ? How.PET
                : CaseAttribution.isExplosion(opening) ? How.EXPLOSIVE
                // A shot with no shooter written on it is a shot, not something dealt through
                // something else: CaseAttribution.isIndirect says no to it.
                : CaseAttribution.isIndirect(opening) ? How.INDIRECT
                // Harm that lasts - a poison, a burn - or a hazard they were put in the way of. It
                // has no weapon to name, and read as unarmed it said "using your bare hands".
                : opening instanceof HazardAttackDto ? How.INDIRECT
                // A shot with nothing known of what fired it names no weapon.
                : shot && weapon.isEmpty() ? How.INDIRECT
                : shot ? How.SHOT
                : weapon.isPresent() ? How.WEAPON
                : How.UNARMED;
    }

    /** How a fight was started, and the line each side is told for it. */
    enum How {
        WEAPON(MessageKeys.FIGHT_ATTACKER_STARTED, MessageKeys.FIGHT_STARTED_VICTIM),
        SHOT(MessageKeys.FIGHT_ATTACKER_STARTED_SHOT, MessageKeys.FIGHT_STARTED_VICTIM_SHOT),
        UNARMED(MessageKeys.FIGHT_ATTACKER_STARTED_UNARMED, MessageKeys.FIGHT_STARTED_VICTIM_UNARMED),
        PET(MessageKeys.FIGHT_STARTED_ATTACKER_PET, MessageKeys.FIGHT_STARTED_VICTIM_PET),
        EXPLOSIVE(MessageKeys.FIGHT_STARTED_ATTACKER_EXPLOSIVE, MessageKeys.FIGHT_STARTED_VICTIM_EXPLOSIVE),
        INDIRECT(MessageKeys.FIGHT_STARTED_ATTACKER_INDIRECT, MessageKeys.FIGHT_STARTED_VICTIM_INDIRECT);

        private final @NotNull String attackerKey;
        private final @NotNull String victimKey;

        How(@NotNull String attackerKey, @NotNull String victimKey) {
            this.attackerKey = attackerKey;
            this.victimKey = victimKey;
        }
    }

    /**
     * How one side of an attack is named: the player, or a pet as its owner's.
     *
     * @param there     who was there, a player or a pet
     * @param answering who answers for them, which is the same player or the pet's owner
     */
    private @NotNull String label(@NotNull UUID there, @NotNull UUID answering) {
        String owner = PlayerNames.displayName(answering);
        if (there.equals(answering)) {
            return owner;
        }
        return PlainTextComponentSerializer.plainText().serialize(Messages.withoutPrefix(
                MessageKeys.FIGHT_PET_LABEL, Messages.value("owner", owner), Messages.value("pet", petName(there))));
    }

    /** What a pet is called: its own name, or its kind. Blank for one no longer in the world. */
    private @NotNull String petName(@NotNull UUID petId) {
        Entity pet = server.getEntity(petId);
        return pet == null ? "" : pet.getName();
    }

    /**
     * Tells the players near an attack that they may defend its target. Who is told is
     * {@link SelfDefenceResolver#mayStepIn}'s call, beside the rule that keeps the promise.
     *
     * @param dealtBy   who a bystander would be stepping in against: the player, the pet that bit,
     *                  or whoever lit the TNT. The notice names them, so killing an attacking wolf
     *                  is covered and killing its owner is not
     * @param answering who answers for the attack, who is no bystander to it
     */
    private void notifyBystanders(
            @NotNull AttackDto opening,
            @NotNull UUID dealtBy,
            @NotNull UUID answering,
            @NotNull String attackerLabel,
            @NotNull Player victim,
            @NotNull Location where,
            @NotNull FightDto fight) {
        // Read once for everybody in the world, not once for each of them.
        double radius = defendOthersRadiusBlocks();
        if (where.getWorld() == null || radius <= 0) {
            return;
        }
        where.getWorld().getPlayers().forEach(bystander ->
                tellIfNear(opening, dealtBy, answering, attackerLabel, victim, where, fight, bystander, radius));
    }

    /**
     * Tells one player near an attack that they may defend its target, when they may, and keeps the
     * notice with the fight: stepping in is defence only for somebody who was told. It names the life
     * of each of the three it was told in, off the blow and the bystander's own life now, so it proves
     * a step-in of that life of the bystander, for that life of the target, and of no other.
     *
     * @param radius how near they must be, in blocks, read once for all of them
     */
    private void tellIfNear(
            @NotNull AttackDto blow,
            @NotNull UUID dealtBy,
            @NotNull UUID answering,
            @NotNull String attackerLabel,
            @NotNull Player victim,
            @NotNull Location where,
            @NotNull FightDto fight,
            @NotNull Player bystander,
            double radius) {
        UUID bystanderId = bystander.getUniqueId();
        if (radius <= 0
                || bystanderId.equals(dealtBy)
                || bystanderId.equals(answering)
                || bystanderId.equals(victim.getUniqueId())
                || bystander.getGameMode() == GameMode.SPECTATOR
                || Positions.of(bystander).distanceSquared(where) > radius * radius
                || !SelfDefenceResolver.mayStepIn(fight, dealtBy, victim.getUniqueId(), bystanderId,
                        lives.life(bystanderId), AttributionRules.from(lifecycleConfig))) {
            return;
        }

        Messages.send(bystander, MessageKeys.FIGHT_DEFEND_OTHERS, Messages.value("attacker", attackerLabel),
                Messages.value("victim", PlayerNames.displayName(victim.getUniqueId())));

        if (fight instanceof FightDtoImp recorded) {
            Optional<StepInNotice.Lives> told = HitLives.isRecorded(blow)
                    ? Optional.of(new StepInNotice.Lives(blow.attackerLife().getAsInt(), blow.victimSideLife().getAsInt(),
                            lives.life(bystanderId)))
                    : Optional.empty();
            recorded.addStepInNotice(new StepInNotice(dealtBy, victim.getUniqueId(), bystanderId, System.currentTimeMillis(), told));
        }
    }

    /** Whether a blow is told of: one that opens an exchange, anywhere but a place that makes no case. */
    static boolean tells(@NotNull AttackDto blow) {
        return blow.lawfulness() != Lawfulness.PLACE && Openers.BY_REASON.opens(blow);
    }

    /**
     * A blow of an exchange already going: whoever was told of it in a life that has since ended -
     * they died and came back - and is near it again is told afresh, in the life they are in now. The
     * notice of the life that ended proves only a step-in of that life, so without a telling of their
     * own a returned bystander stepping in would be defending nobody.
     */
    @Override
    public void onBlow(@NotNull AttackDto blow, @NotNull FightDto fight) {
        Optional<Location> where = blow.location().asBukkitLocation();
        Optional<UUID> attacker = blow.answeringAttacker();
        UUID victimId = blow.answeringVictim();
        Player victim = server.getPlayer(victimId);
        if (where.isEmpty() || attacker.isEmpty() || victim == null || !tells(blow) || !HitLives.isRecorded(blow)
                || !blow.victimUniqueIdentifier().equals(victimId)) {
            return;
        }
        UUID dealtBy = blow instanceof AttackerAttackDto attackerAttack ? attackerAttack.attackerUniqueIdentifier() : attacker.get();
        String attackerLabel = label(dealtBy, attacker.get());
        double radius = defendOthersRadiusBlocks();
        returnedBystanders(blow, dealtBy, fight).stream()
                .map(server::getPlayer)
                .filter(Objects::nonNull)
                .forEach(bystander -> tellIfNear(blow, dealtBy, attacker.get(), attackerLabel, victim, where.get(), fight, bystander, radius));
    }

    /**
     * Who was told of this exchange - this life of the attacker on this life of the target - in a
     * life of theirs that has ended, and has not been told of it in the life they are in now.
     */
    private @NotNull List<UUID> returnedBystanders(@NotNull AttackDto blow, @NotNull UUID dealtBy, @NotNull FightDto fight) {
        int attackerLife = blow.attackerLife().getAsInt();
        int victimLife = blow.victimSideLife().getAsInt();
        // A live fight finds them by the exchange, with no scan of every notice on every blow.
        List<StepInNotice> ofThisExchange = fight instanceof FightDtoImp live
                ? live.noticesOf(dealtBy, attackerLife, blow.answeringVictim(), victimLife)
                : fight.stepInNotices().stream()
                .filter(notice -> notice.attacker().equals(dealtBy) && notice.victim().equals(blow.answeringVictim()))
                .filter(notice -> notice.lives().filter(told -> told.attackerLife() == attackerLife && told.victimLife() == victimLife)
                        .isPresent())
                .toList();
        return ofThisExchange.stream()
                .map(StepInNotice::bystander)
                .distinct()
                .filter(bystander -> ofThisExchange.stream().noneMatch(notice -> notice.bystander().equals(bystander)
                        && notice.lives().filter(told -> told.bystanderLife() == lives.life(bystander)).isPresent()))
                .toList();
    }

    private double defendOthersRadiusBlocks() {
        try {
            return lifecycleConfig.get().defendOthersNoticeRadiusBlocks();
        } catch (IllegalStateException notLoadedYet) {
            return DEFAULT_DEFEND_OTHERS_RADIUS_BLOCKS;
        }
    }
}
