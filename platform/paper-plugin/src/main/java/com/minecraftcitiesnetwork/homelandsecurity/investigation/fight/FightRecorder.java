package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.HazardBlame;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.LastingHarm;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.HazardRules;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.WhoAnswers;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.ItemBytes;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The fight recorder: turns the damage somebody took into an {@link AttackDto} and routes it into
 * the fight system.
 * <p>
 * The only place an attack is written. {@link DamageRecordListener} reads each damage event and
 * hands its values here; the death, and the listener that sees pulls and blasts, call it too. A
 * weapon plugin that knows more about a hit than the Bukkit event carries - which item really fired
 * it, from where, how far - says so through the {@link WeaponHitContext}, and the recorder asks it
 * before it builds the record. Do not add a second recording path from a weapon plugin's own event:
 * that writes two attacks per bullet.
 * <p>
 * It is also what tells {@link HazardBlame} of each hit, in the same call that writes it to the
 * fight, so the two cannot come to hold different hits. A hazard that then hurts the victim is
 * written as the hit of whoever put them in it.
 */
public final class FightRecorder {

    private final @NotNull FightManager fightManager;
    private final @NotNull Supplier<FightLimits> fightLimits;
    private final @NotNull FirstExchangeObserver firstExchanges;
    private final @NotNull ProjectileShots projectileShots;
    private final @NotNull WeaponHitContext weaponHits;
    private final @NotNull LongSupplier currentTick;
    private final @NotNull HazardBlame hazardBlame;

    /** The last hit seen for each victim this tick: who answers for it, and whether it was written. */
    private final @NotNull ThisTick<LastHit> lastHits;

    /**
     * @param answeringAttacker who answers for it, or empty for nobody
     * @param written           false for a hit with the same player on both sides, which is written
     *                          nowhere and is still what the victim died to
     * @param lawfulness        why it was no crime as it was recorded, or that it was one. A death
     *                          by it is judged the same, whatever has changed since: a landing takes it
     *                          from the knock
     */
    public record LastHit(@NotNull Optional<UUID> answeringAttacker, boolean written, @NotNull Lawfulness lawfulness) {
    }

    private final @NotNull Function<DamageSource, Optional<Hazard>> hazards;
    private final @NotNull LawfulHits lawful;
    private final @NotNull JudgedHits judgedHits;
    private final @NotNull LastingHarm lastingHarm;
    private final @NotNull Function<DamageSource, Optional<LastingHarm.Kind>> lastingKinds;

    /** Whose blast some damage came from, when a player set off a bed or a respawn anchor this tick. */
    private final @NotNull Function<DamageSource, Optional<UUID>> setOffBy;

    /** When each player last died, which says which of their lives a hit belongs to. */
    private final @NotNull PlayerLives lives;

    /** Read through on every hit, never held: {@code /hs reload} swaps the config instance. */
    private final @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig;

    /**
     * @param hazards which hazard dealt some damage, or empty for damage that is not one;
     *                {@code Hazards::of} in production. Taken rather than called because reading a
     *                damage type takes a running server
     * @param lawful  whether a hit is no crime as it lands; {@code CrimeScope} in production
     * @param judgedHits told of each hit somebody answers for, once it is judged; the duels in
     *                   production, since a hit from outside a duel ends it
     */
    public FightRecorder(@NotNull FightManager fightManager,
                         @NotNull FirstExchangeObserver firstExchanges,
                         @NotNull ProjectileShots projectileShots,
                         @NotNull WeaponHitContext weaponHits,
                         @NotNull LongSupplier currentTick,
                         @NotNull HazardBlame hazardBlame,
                         @NotNull Function<DamageSource, Optional<Hazard>> hazards,
                         @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig,
                         @NotNull LawfulHits lawful,
                         @NotNull JudgedHits judgedHits,
                         @NotNull LastingHarm lastingHarm,
                         @NotNull Function<DamageSource, Optional<LastingHarm.Kind>> lastingKinds,
                         @NotNull Function<DamageSource, Optional<UUID>> setOffBy,
                         @NotNull PlayerLives lives) {
        this.setOffBy = Objects.requireNonNull(setOffBy, "setOffBy");
        this.lives = Objects.requireNonNull(lives, "lives");
        this.lawful = Objects.requireNonNull(lawful, "lawful");
        this.judgedHits = Objects.requireNonNull(judgedHits, "judgedHits");
        this.lastingHarm = Objects.requireNonNull(lastingHarm, "lastingHarm");
        this.lastingKinds = Objects.requireNonNull(lastingKinds, "lastingKinds");
        this.hazardBlame = Objects.requireNonNull(hazardBlame, "hazardBlame");
        this.hazards = Objects.requireNonNull(hazards, "hazards");
        this.lifecycleConfig = Objects.requireNonNull(lifecycleConfig, "lifecycleConfig");
        this.fightLimits = FightLimits.supplier(lifecycleConfig);
        this.fightManager = Objects.requireNonNull(fightManager, "fightManager");
        this.firstExchanges = Objects.requireNonNull(firstExchanges, "firstExchanges");
        this.projectileShots = Objects.requireNonNull(projectileShots, "projectileShots");
        this.weaponHits = Objects.requireNonNull(weaponHits, "weaponHits");
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
        this.lastHits = new ThisTick<>(currentTick);
    }

    /**
     * Records damage nobody dealt as an entity - a fall, lava, a burn, a blast with no entity behind
     * it - that nothing cancelled.
     *
     * @param finalDamage what the damage event will take off them, before their health caps it
     * @return who the harm is charged to, and so who the kill goes to if it kills them: the player
     *         who set the blast off, lit the burn or knocked them into the hazard, or the victim's
     *         own side for harm of their own doing. Empty for harm nobody answers for, and for harm
     *         not recorded at all: nothing taken, or a victim no fight follows
     */
    public @NotNull Optional<UUID> recordHarm(@NotNull LivingEntity victimEntity, @NotNull DamageSource source, double finalDamage) {
        if (!FightParticipants.isValid(victimEntity)) {
            return Optional.empty();
        }

        boolean hit = finalDamage > 0.0;
        if (!hit) return Optional.empty();

        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(victimEntity.getLocation());
        UUID victimId = victimEntity.getUniqueId();
        boolean lethal = false; // not knowable here; the death stamps it - see KillingBlows

        // A bed or a respawn anchor somebody set off beside them. The blast has no entity behind
        // it, so it is written as TNT they lit is: nobody's blow, which they answer for.
        Optional<UUID> blaster = setOffBy.apply(source);
        if (blaster.isPresent()) {
            AttackDto blast = EntityAttackDto.of(timestamp, victimId, location, true, taken(finalDamage, victimEntity), lethal,
                    CaseAttribution.SET_OFF_RESPAWN_POINT);
            if (describe(blast, blaster, victimEntity)) {
                write(blast);
                // What it throws them into is the blaster's, as for TNT, and no longer whoever hit them before.
                movedBy(blast, ItemBytes.none());
            }
            return blaster;
        }

        // A burn somebody lit, a fall after a fishing rod launched them, lava they were knocked into:
        // the damage has no attacker of its own, and written as nobody's it left the death with
        // nobody to name.
        Optional<Charged> charged = chargedWith(victimEntity, source);
        AttackDto dto = charged.<AttackDto>map(by -> HazardAttackDto.of(timestamp, by.attacker(), victimId, location,
                        taken(finalDamage, victimEntity), lethal, by.hazard(), by.causeBytes()))
                .orElseGet(() -> AnonymousAttackDto.of(timestamp, victimId, location, true, taken(finalDamage, victimEntity), lethal));
        // It is as lawful as what began it was: a duel that ran out while they fell or burned does
        // not make a crime of the landing or the burn. And of the life it was begun in: a burn lit
        // before whoever lit it died is of the life that ended.
        int attackerLife = charged.map(Charged::attackerLife).orElse(0);
        Optional<UUID> chargedTo = charged.map(Charged::attacker);
        if (describe(dto, chargedTo, victimEntity, charged.map(Charged::lawfulness), attackerLife)) {
            write(dto);
        }
        return chargedTo;
    }

    /**
     * Who damage with no attacker of its own is charged to, and as what.
     *
     * @param causeBytes what they did it with, as an attack stores a weapon
     * @param lawfulness why what began it was no crime as it happened, or that it was one
     * @param hazard     what the attack is recorded as
     * @param attackerLife which life of the attacker it is of: the knock's, or the life the burn or the
     *                   poison was begun in
     */
    private record Charged(@NotNull UUID attacker, byte @NotNull [] causeBytes, @NotNull Lawfulness lawfulness, @NotNull Hazard hazard,
                           int attackerLife) {
    }

    /**
     * Whose doing this damage is, by the two rules for it, or nobody's.
     * <p>
     * Harm somebody applied is asked first - a burn, withering, poison - and belongs to them for as
     * long as it lasts. Then the hazard rule, which counts a few seconds from a hit: right for lava
     * somebody was knocked into, and what left the tail of a long burn to nobody.
     * <p>
     * Lava and a fire set them alight, and that burn outlasts the hazard rule's few seconds: lava
     * leaves fifteen. So a hazard that lights them, charged to somebody, hands the burn to
     * {@code LastingHarm} as theirs, for as long as the fire it lit.
     */
    private @NotNull Optional<Charged> chargedWith(@NotNull LivingEntity victim, @NotNull DamageSource source) {
        UUID victimId = victim.getUniqueId();
        long tick = currentTick.getAsLong();
        // Nearly everybody hurt this way has had nothing applied to them, so the damage is not read.
        Optional<LastingHarm.Kind> lasting = lastingHarm.follows(victimId) ? lastingKinds.apply(source) : Optional.empty();
        Optional<Charged> applied = lasting.flatMap(kind -> lastingHarm.charge(victimId, kind, tick)
                .map(by -> new Charged(by.attacker(), by.causeBytes(), by.lawfulness(), kind.hazard(),
                        by.attackerLife().orElseGet(() -> lives.lifeBegun(by.attacker(), by.appliedTick(), tick)))));
        if (applied.isPresent()) {
            return applied;
        }
        return hazards.apply(source).flatMap(hazard -> chargedWith(victim, source, hazard, tick));
    }

    /** Whose doing a hazard that hurt them is, by the hazard rule. */
    private @NotNull Optional<Charged> chargedWith(@NotNull LivingEntity victim, @NotNull DamageSource source,
                                                   @NotNull Hazard hazard, long tick) {
        UUID victimId = victim.getUniqueId();
        // Where they are, for the rule to tell a hazard they were knocked into from one they went
        // to themselves.
        Location at = victim.getLocation();
        hazardBlame.seenAt(victimId, at.getX(), at.getZ());
        Optional<HazardBlame.Contact> knocked = hazardBlame.charge(victimId, hazard, tick, HazardRules.from(lifecycleConfig));
        if (knocked.isPresent() && lights(hazard, source) && victim.getFireTicks() > 0) {
            HazardBlame.Contact by = knocked.get();
            // Of the knock's life, though it burns from now.
            lastingHarm.appliedInLife(victimId, LastingHarm.Kind.BURN, by.attacker(), by.causeBytes(), by.attackerLife(), tick,
                    victim.getFireTicks(), by.lawfulness());
        }
        // Of the life the hit that moved them is of: an arrow loosed, TNT lit before its author died.
        return knocked.map(by -> new Charged(by.attacker(), by.causeBytes(), by.lawfulness(), hazard, by.attackerLife()));
    }

    /**
     * Whether this hazard sets them alight. Not the burn itself: that is a fire already lit, and
     * charging one tick of it to somebody is no reason to hand them the rest.
     */
    private boolean lights(@NotNull Hazard hazard, @NotNull DamageSource source) {
        return (hazard == Hazard.LAVA || hazard == Hazard.FIRE)
                && lastingKinds.apply(source).filter(LastingHarm.Kind.BURN::equals).isEmpty();
    }

    /**
     * Records a hit an entity dealt that nothing cancelled: a blow, a bite, a shot, a blast.
     *
     * @param carried     what the hit carried, before armour, a shield or anything else took from it
     * @param finalDamage what the damage event will take off them, before their health caps it
     * @param thorns      whether the damage is Thorns, which hurts whoever struck its wearer
     */
    public void recordHit(@NotNull LivingEntity victimEntity, @NotNull Entity damager, @NotNull DamageSource source,
                          double carried, double finalDamage, boolean thorns) {
        if (!FightParticipants.isValid(victimEntity)) return;

        if (damager instanceof Projectile projectile) {
            handleProjectileDamage(victimEntity, projectile, source, carried, finalDamage);
            return;
        }

        buildNonProjectileDamageDto(victimEntity, damager, finalDamage, thorns).ifPresent(dto -> {
            // Thorns is nobody's. Its wearer did nothing: whoever struck them hurt themselves on it.
            // Answered by the wearer, somebody attacked while wearing it was charged with the murder of
            // their attacker, and the first prick read as the wearer opening the fight.
            Optional<UUID> answering = thorns ? Optional.empty() : WhoAnswers.forDamage(source, damager);
            int attackerLife = attackerLife(answering, damager);
            // A swing that reached them and took nothing off them: a shield held up, Resistance.
            if (!dto.wasHit()) {
                writeHarmlessHit(dto, answering, victimEntity, attackerLife, !stoppedByShield(victimEntity, carried));
                return;
            }
            // Their own TNT, their own pet turning on them: the same player on both sides.
            if (!describe(dto, answering, victimEntity, Optional.empty(), attackerLife)) {
                return;
            }
            write(dto);
            // Thorns moves nobody the hazard rule should hear of: taken as a move by nobody, it wiped
            // out the knock that really sent them.
            if (!thorns) {
                movedBy(dto, causeOf(dto));
            }
        });
    }

    /**
     * Which life of whoever answers for a hit its harm was begun in ({@link PlayerLives#lifeBegun}).
     * Lit TNT, a cloud and a falling block were begun when they were set going ({@link HarmBegun}),
     * a blade as it lands. A pet's bite has no moment it was begun: it is of the life that just ended
     * while its owner is dead as it bites, and of the life being lived once they are back - they can
     * call it off, and somebody whose wolf is fighting is fighting. An owner who is offline has not
     * died. A hit nobody answers for holds 0, which nothing reads.
     */
    private int attackerLife(@NotNull Optional<UUID> answering, @NotNull Entity dealtBy) {
        if (answering.isEmpty()) {
            return 0;
        }
        UUID by = answering.get();
        long now = currentTick.getAsLong();
        if (dealtBy instanceof Tameable pet && !by.equals(pet.getUniqueId())) {
            return pet.getOwner() instanceof Player owner && owner.isDead() ? lives.lifeWhileDead(by) : lives.lifeBegun(by, now, now);
        }
        return lives.lifeBegun(by, HarmBegun.at(dealtBy, now), now);
    }

    /**
     * Which life of whoever's side a hit is on it lands on. A pet struck while its owner is dead is
     * struck for the life that just ended, as it bites for it. Otherwise it is the life they are in
     * now, or the one that ended on this tick for a hit written after their death on it.
     */
    private int victimSideLife(@NotNull LivingEntity victim, @NotNull UUID answeringVictim) {
        boolean aPetWhoseOwnerIsDead = !answeringVictim.equals(victim.getUniqueId())
                && victim instanceof Tameable pet && pet.getOwner() instanceof Player owner && owner.isDead();
        return aPetWhoseOwnerIsDead ? lives.lifeWhileDead(answeringVictim) : lives.lifeStruck(answeringVictim, currentTick.getAsLong());
    }

    /**
     * A player died: harm they began before now, landing from here on, is of the life that ended.
     * Every open fight they are in is told as well, whether or not it holds the blow - their own TNT,
     * a death somewhere else - so it never takes harm of the life that ended as of the present one.
     *
     * @return the players they had an exchange going with in any open fight, read before the fights
     *         forget them; a fight quiet for longer than the inactivity window is over, and is left
     *         out, since only routing takes it out of the registry
     */
    public @NotNull Set<UUID> died(@NotNull UUID player) {
        lives.died(player, currentTick.getAsLong());
        int ended = lives.life(player) - 1;
        long now = TimestampDto.now().toEpochMilliUtc();
        List<FightDtoImp> theirs = fightManager.fights().stream()
                .filter(FightDtoImp.class::isInstance)
                .map(FightDtoImp.class::cast)
                .filter(fight -> fight.presentLifeOf(player).isPresent() || fight.involvedPlayers().contains(player))
                .toList();
        long realNow = System.currentTimeMillis();
        long window = fightLimits.get().inactivityWindowMillis();
        Set<UUID> fought = theirs.stream()
                .filter(fight -> realNow - fight.lastActivityAtEpochMs() <= window)
                .flatMap(fight -> fight.exchangedWith(player).stream())
                .collect(Collectors.toUnmodifiableSet());
        theirs.forEach(fight -> fight.lifeEnded(player, ended, now));
        return fought;
    }

    /** What a hit was dealt with, for the hazard rule to keep: the weapon, or nothing. */
    private static byte @NotNull [] causeOf(@NotNull AttackDto dto) {
        return dto instanceof WeaponAttackDto weaponAttack ? weaponAttack.weaponBytes() : ItemBytes.none();
    }

    /**
     * Tells the hazard rule of a hit that landed. What it knocks them into is the doing of whoever
     * answers for it: the player who dealt it, the owner of the pet, whoever lit the TNT. A hit
     * nobody answers for - a creature's, a trap's - moved them too, so what follows is not the
     * doing of the player who hit them before it.
     */
    private void movedBy(@NotNull AttackDto dto, byte @NotNull [] causeBytes) {
        dto.answeringAttacker().ifPresentOrElse(
                answering -> hazardBlame.contact(dto.victimUniqueIdentifier(), answering, causeBytes, currentTick.getAsLong(),
                        dto.lawfulness(), dto.attackerLife().orElse(0)),
                () -> hazardBlame.interrupted(dto.victimUniqueIdentifier()));
    }

    private void handleProjectileDamage(@NotNull LivingEntity victimEntity,
                                        @NotNull Projectile projectile,
                                        @NotNull DamageSource source,
                                        double carried, double finalDamage) {
        // Empty for a shot somebody has deflected since: it is theirs, and read as one never tracked.
        Optional<ProjectileShots.ShotMeta> shotMeta = projectileShots.getShotMeta(projectile.getUniqueId());
        // Whoever fired it, as it was fired, a player's or a tamed pet's: asked of the server now, a
        // shooter who has logged out since is nobody, and their arrow was written with no shooter, no
        // bow and no arrow. The guard below reads it before the check that a shooter
        // the world no longer holds is nobody's, so a gone player's snowball is still written, as nobody's.
        Optional<UUID> tracked = shotMeta.flatMap(ProjectileShots.ShotMeta::attackerId);
        Optional<UUID> firedBy = tracked.or(() -> ProjectileShots.shooterOf(projectile)
                .filter(FightParticipants::isValid).map(Entity::getUniqueId));

        // A snowball, an egg: it landed and dealt nothing. Not a hit, but not nothing either - see
        // recordHarmlessHit. Only a participant's is kept, and what puts nobody off a ledge is dropped.
        boolean harmless = finalDamage <= 0.0;
        if (harmless && !(firedBy.isPresent() && HazardRules.from(lifecycleConfig).enabled())) return;
        // A skeleton's arrow: nobody's shot, written as a dispenser's is, so a death it causes
        // is not laid on the last player to have hit them.
        Optional<UUID> attackerId = tracked.or(() -> firedBy.filter(id -> FightParticipants.isValidId(id, victimEntity.getWorld())));

        Fired fired = Fired.of(shotMeta, projectile, victimEntity);
        // Of the life it was fired in: an arrow loosed before its archer died lands for the life
        // that ended. A shot not tracked is as old as the projectile is.
        long firedTick = shotMeta.map(ProjectileShots.ShotMeta::firedTick)
                .orElseGet(() -> HarmBegun.at(projectile, currentTick.getAsLong()));
        // Who answers, from the same source as the shooter: the server first, and where it names
        // nobody - its archer has logged out - whoever answered for the shot as it was fired. Asked
        // of the server alone, the arrow named its archer and blamed nobody, so no case opened.
        Optional<UUID> answering = WhoAnswers.forDamage(source, projectile)
                .or(() -> shotMeta.flatMap(ProjectileShots.ShotMeta::answering));
        int attackerLife = answering.map(by -> lives.lifeBegun(by, firedTick, currentTick.getAsLong())).orElse(0);

        // A potion or a rocket reaches several players at once, and each reads the shot.
        if (!ProjectileShots.hurtsAfterLanding(projectile)) {
            projectileShots.consumeShotMeta(projectile.getUniqueId());
        }

        if (harmless) {
            // The shooter is not known when their shot was never tracked and they have left the
            // victim's world: then it is nobody's, written as a dispenser's is.
            writeHarmlessHit(shot(attackerId, victimEntity, false, 0.0D, fired), answering, victimEntity, attackerLife,
                    !stoppedByShield(victimEntity, carried));
            return;
        }

        AttackDto dto = shot(attackerId, victimEntity, true, taken(finalDamage, victimEntity), fired);
        if (describe(dto, answering, victimEntity, Optional.empty(), attackerLife)) {
            write(dto);
            movedBy(dto, fired.weaponBytes());
        }
    }

    /** A shot as stored: the shooter's, or nobody's when no shooter is known. */
    private static @NotNull AttackDto shot(@NotNull Optional<UUID> attackerId, @NotNull LivingEntity victimEntity,
                                           boolean hit, double damage, @NotNull Fired fired) {
        boolean lethal = false; // not knowable here; the death stamps it - see KillingBlows
        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(victimEntity.getLocation());
        UUID victimId = victimEntity.getUniqueId();
        return attackerId.<AttackDto>map(attacker -> ProjectileAttackDto.of(timestamp, attacker, victimId, location, hit, damage,
                        lethal, fired.weaponBytes(), fired.projectileBytes(), fired.distance(), fired.yaw(), fired.pitch()))
                .orElseGet(() -> AnonymousProjectileAttackDto.of(timestamp, victimId, location, hit, damage,
                        lethal, fired.weaponBytes(), fired.projectileBytes(), fired.distance(), fired.yaw(), fired.pitch()));
    }

    /**
     * How a shot was fired: with what, from how far and at what angle. Read off the tracked shot, and
     * where none was tracked off the projectile as it lands.
     */
    private record Fired(byte @NotNull [] weaponBytes, byte @NotNull [] projectileBytes,
                         double distance, double yaw, double pitch) {

        static @NotNull Fired of(@NotNull Optional<ProjectileShots.ShotMeta> shotMeta, @NotNull Projectile projectile,
                                 @NotNull LivingEntity victimEntity) {
            byte[] weaponBytes = shotMeta.map(ProjectileShots.ShotMeta::weaponBytes).orElseGet(ItemBytes::none);
            byte[] projectileBytes = shotMeta.map(ProjectileShots.ShotMeta::projectileBytes)
                    .orElseGet(() -> ProjectileShots.resolveProjectileItemStack(projectile)
                            .map(ItemBytes::of).orElseGet(ItemBytes::none));
            double distance = shotMeta.map(meta -> safeDistance(meta.origin(), victimEntity.getLocation())).orElse(0.0);
            double yaw = shotMeta.map(meta -> (double) meta.yaw()).orElse((double) projectile.getLocation().getYaw());
            double pitch = shotMeta.map(meta -> (double) meta.pitch()).orElse((double) projectile.getLocation().getPitch());
            return new Fired(weaponBytes, projectileBytes, distance, yaw, pitch);
        }
    }

    /**
     * Records a hit by a player that landed and dealt no damage: a snowball, an egg, the pull of a
     * fishing rod, the blast of a wind charge. They move somebody without hurting them, which is
     * how somebody is put off a ledge.
     * <p>
     * Filed the way a missed shot is, as not having hit. So it is never a share of the damage and
     * never the killing blow, and it still counts as having started something: self-defence reads
     * who struck first off the order of the records, and without this one the first record between
     * a fisher and their victim was the victim hitting back on the way down.
     * <p>
     * Here, and called by the listener that sees the pull and the blast, so that there stays one
     * place an attack is written and one place the hazard rule is told of it.
     */
    void recordHarmlessHit(@NotNull AttackDto hit, @NotNull Optional<UUID> answeringAttacker, @NotNull LivingEntity victim) {
        recordHarmlessHit(hit, answeringAttacker, victim, currentTick.getAsLong());
    }

    /**
     * As the shorter form, for a hit whose harm may have been begun before its answerer died: a
     * shot, a wind charge's blast.
     *
     * @param begunTick when it was begun: thrown, or fired
     */
    void recordHarmlessHit(@NotNull AttackDto hit, @NotNull Optional<UUID> answeringAttacker, @NotNull LivingEntity victim,
                           long begunTick) {
        long now = currentTick.getAsLong();
        writeHarmlessHit(hit, answeringAttacker, victim, answeringAttacker.map(by -> lives.lifeBegun(by, begunTick, now)).orElse(0),
                true);
    }

    /**
     * Writes a hit that dealt nothing, and tells the hazard rule of it when it moved them.
     *
     * @param moved false for a swing or a shot a shield stopped: the shield knocks the attacker back,
     *              or turns the arrow aside, and leaves the blocker where they stood, so what they step
     *              into next is not the attacker's doing. Armour or Resistance that soaked a blow still
     *              lets it knock them back
     */
    private void writeHarmlessHit(@NotNull AttackDto hit, @NotNull Optional<UUID> answeringAttacker, @NotNull LivingEntity victim,
                                  int attackerLife, boolean moved) {
        if (!describe(hit, answeringAttacker, victim, Optional.empty(), attackerLife)) {
            return;
        }
        FightRouting.recordDamage(fightManager, fightLimits, hit, firstExchanges, lives::life);
        if (moved) {
            movedBy(hit, causeOf(hit));
        }
    }

    /**
     * Whether a blow that took nothing off them was stopped by a shield, and so moved them nowhere:
     * a swing, or an arrow. Asked only of a blow that dealt nothing, so a shield raised while the
     * blow came from behind, which dealt its damage, never reaches it. A blow that carried no damage
     * had nothing for a shield to stop: a snowball knocks them back whether one is raised or not.
     *
     * @param carried what the blow carried, before armour, a shield or anything else took from it
     */
    private static boolean stoppedByShield(@NotNull LivingEntity victim, double carried) {
        return carried > 0.0 && victim instanceof HumanEntity human && human.isBlocking();
    }

    /** Writes a hit that landed, and notes it for the death that may follow on the same tick. */
    private void write(@NotNull AttackDto dto) {
        FightRouting.recordDamage(fightManager, fightLimits, dto, firstExchanges, lives::life);
        lastHits.note(dto.victimUniqueIdentifier(), new LastHit(dto.answeringAttacker(), true, dto.lawfulness()));
    }

    /**
     * The last hit seen for this victim on this tick, if there was one. Asked by the death, once: a
     * death follows the damage that caused it on the same tick, so this is what they died to. It
     * says who answers for it - the one answer for a gun, whose death carries no attacker, and for a
     * hazard somebody put them in the way of - and whether it was written. Empty when the death was
     * dealt by something that fired no damage event: a plugin setting health to zero.
     */
    public @NotNull Optional<LastHit> lastHitOn(@NotNull UUID victim) {
        return lastHits.take(victim);
    }

    /**
     * Writes the blow of a death nothing was recorded for, as nobody's. Called by the death before
     * it closes the fight, so that this stays the one place an attack is written: stamped without
     * it, the last hit on record made a killer of whoever had hit them last.
     */
    public void recordUnattributedDeath(@NotNull LivingEntity victim) {
        AttackDto blow = AnonymousAttackDto.of(TimestampDto.now(), victim.getUniqueId(),
                LocationDto.of(victim.getLocation()), true, 0.0D, false);
        if (describe(blow, Optional.empty(), victim)) {
            write(blow);
        }
    }

    /**
     * Says of a hit, as it is recorded, the three things only this moment knows: who answers for
     * it, whose side the victim is on, and whether it was lawful. A pet can die or change hands
     * afterwards and a duel can end, so they are kept on the attack and never worked out again.
     *
     * @param answeringAttacker who answers for the hit, from {@link WhoAnswers}, or empty for nobody
     * @return false when the same player is on both sides - hitting themselves, their own grenade or
     *         TNT, their own pet, their pet turning on them. That is their own business, and the hit
     *         is written nowhere. This is the one place that is decided
     */
    private boolean describe(@NotNull AttackDto dto, @NotNull Optional<UUID> answeringAttacker, @NotNull LivingEntity victim) {
        return describe(dto, answeringAttacker, victim, Optional.empty(),
                answeringAttacker.map(by -> lives.lifeBegun(by, currentTick.getAsLong(), currentTick.getAsLong())).orElse(0));
    }

    /**
     * @param knownLawfulness why it was lawful or that it was a crime, where that was settled earlier: a hazard takes it
     *                    from the hit that sent them into it. Empty to ask now
     * @param attackerLife which life of whoever answers for it its harm was begun in; every hit
     *                    written says it and the victim side's, so only a hit stored before lives
     *                    were kept is not recorded
     */
    private boolean describe(@NotNull AttackDto dto, @NotNull Optional<UUID> answeringAttacker, @NotNull LivingEntity victim,
                             @NotNull Optional<Lawfulness> knownLawfulness, int attackerLife) {
        UUID answeringVictim = WhoAnswers.forVictim(victim);
        if (answeringAttacker.filter(answeringVictim::equals).isPresent()) {
            // Noted, though not written: it is still what they died to if they die now. And their
            // own doing from here on, whatever it knocks them into.
            lastHits.note(victim.getUniqueId(), new LastHit(Optional.of(answeringVictim), false, Lawfulness.CRIME));
            hazardBlame.interrupted(victim.getUniqueId());
            return false;
        }
        if (dto instanceof RecordedAttack recorded) {
            Lawfulness lawfulness = knownLawfulness.orElseGet(() -> answeringAttacker
                    .map(attacker -> lawful.lawfulness(victim.getUniqueId(), answeringVictim, attacker, victim.getLocation()))
                    .orElse(Lawfulness.CRIME));
            answeringAttacker.ifPresentOrElse(
                    attacker -> recorded.answers(attacker, answeringVictim, lawfulness),
                    () -> recorded.answeredByNobody(answeringVictim, lawfulness));
            recorded.inLives(attackerLife, victimSideLife(victim, answeringVictim));
            // Told once the hit has its answer, so a duel this hit ends was still standing when it
            // was judged. Not of a hit that takes an earlier lawful answer - the landing after a
            // knock inside a duel - which is that knock again and nothing new.
            if (!(lawfulness.isLawful() && knownLawfulness.isPresent())) {
                answeringAttacker.ifPresent(attacker -> judgedHits.judged(attacker, answeringVictim, lawfulness.isLawful()));
            }
        }
        return true;
    }

    private static double safeDistance(@NotNull LocationDto origin, @NotNull Location current) {
        try {
            return origin.asBukkitLocation().map(originBukkitLocation -> originBukkitLocation.distance(current)).orElse(0.0);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    /**
     * What a hit took off its victim: its damage, or the health they had left when that was less.
     * <p>
     * The damage of a blow says how hard it was, not how much harm it did. A fall of thirty blocks
     * onto somebody with one heart left is thirty damage and one heart of harm. Written as thirty,
     * it swelled what a fair share is measured against, and whoever had beaten them down to that
     * heart was no longer named.
     * <p>
     * A damage event fires before the damage lands, so a living victim has health above zero. A victim
     * already at zero, which another plugin can leave, has nothing left to take, and the blow is
     * written as it was dealt.
     */
    static double taken(double finalDamage, @NotNull LivingEntity victim) {
        double healthLeft = victim.getHealth();
        return healthLeft > 0.0D ? Math.min(finalDamage, healthLeft) : finalDamage;
    }

    /**
     * The hit an entity dealt, or empty when there is nothing to write: it took nothing off them and
     * nobody swung it.
     * <p>
     * A player's or a pet's blow that reached somebody and took nothing off them - a shield held
     * up, Resistance, armour that soaked it all - comes back as one that did not land. It is never
     * a share or a killing blow, and it is what lets self-defence see who started it: written
     * nowhere, somebody who blocked a blow and then killed their attacker read as the one who
     * struck first. Built here with every other hit, so it has the weapon a weapon plugin
     * reported and goes through the one path a hit that dealt nothing goes through.
     */
    private @NotNull Optional<AttackDto> buildNonProjectileDamageDto(@NotNull LivingEntity victimEntity,
                                                                     @NotNull Entity damager,
                                                                     double finalDamage,
                                                                     boolean thornsCause) {
        boolean landed = finalDamage > 0.0;
        double harm = landed ? taken(finalDamage, victimEntity) : 0.0D;

        // Thorns hurts whoever struck its wearer, and the wearer swung nothing. Written as a swing,
        // the case showed a blow with whatever the wearer held, and laid that at the scene.
        boolean byParticipant = damager instanceof LivingEntity living && FightParticipants.isValid(living);
        boolean thorns = byParticipant && thornsCause;
        if (byParticipant && !thorns && damager instanceof LivingEntity attacker) {
            return Optional.of(swing(attacker, victimEntity, landed, harm));
        }

        // Nobody swung what follows, so one that took nothing off them is nothing to write.
        if (!landed) {
            return Optional.empty();
        }
        // A creature is nobody's attacker, and its hit is written as nobody's. Written nowhere, a
        // death it caused was laid on the last player to have hit them. Never lethal here; the death
        // stamps that - see KillingBlows.
        return Optional.of(EntityAttackDto.of(TimestampDto.now(), victimEntity.getUniqueId(),
                LocationDto.of(victimEntity.getLocation()), true, harm, false,
                thorns ? CaseAttribution.THORNS : damager.getType().name()));
    }

    /**
     * A participant's blow, with the item that dealt it. A weapon plugin that reported this hit knows
     * the item that really dealt it - the hand it was fired from, before any swap - and for a shot,
     * where it was fired from. Otherwise it is what they hold in their main hand.
     * <p>
     * Not logged: this runs on every hit landed anywhere on the server. What the weapon became is
     * reported once, when the death turns the fight into an investigation.
     */
    private @NotNull AttackDto swing(@NotNull LivingEntity attacker, @NotNull LivingEntity victim, boolean landed, double harm) {
        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(victim.getLocation());
        UUID attackerId = attacker.getUniqueId();
        UUID victimId = victim.getUniqueId();
        return weaponHits.consume(attackerId, victimId, currentTick.getAsLong())
                .<AttackDto>map(reported -> reported.projectile()
                        // No projectile bytes: a bullet is not an item. Empty is what the mapper and
                        // the menus already tolerate.
                        ? ProjectileAttackDto.of(timestamp, attackerId, victimId, location, landed, harm, false,
                                reported.weaponBytes(), ItemBytes.none(), reported.distance(), reported.yaw(), reported.pitch())
                        : WeaponAttackDto.of(timestamp, attackerId, victimId, location, landed, harm, false,
                                reported.weaponBytes()))
                .orElseGet(() -> WeaponAttackDto.of(timestamp, attackerId, victimId, location, landed, harm, false,
                        heldBy(attacker)));
    }

    /** What they hold in their main hand, as an attack stores a weapon. */
    private static byte @NotNull [] heldBy(@NotNull LivingEntity attacker) {
        return attacker.getEquipment() == null ? ItemBytes.none() : ItemBytes.of(attacker.getEquipment().getItemInMainHand());
    }
}
