package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRule;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRules;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CrimeScope;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.SelfDefenceResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.weapon.WeaponLabels;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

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
    private final @NotNull CrimeScope crimeScope;
    private final @NotNull Supplier<InvestigationLifecycleConfig> lifecycleConfig;

    /**
     * @param lifecycleConfig read through on every fight: {@code /hs reload} swaps the instance
     */
    public FightStartNotifications(
            @NotNull Server server,
            @NotNull CrimeScope crimeScope,
            @NotNull Supplier<InvestigationLifecycleConfig> lifecycleConfig) {
        this.server = Objects.requireNonNull(server, "server");
        this.crimeScope = Objects.requireNonNull(crimeScope, "crimeScope");
        this.lifecycleConfig = Objects.requireNonNull(lifecycleConfig, "lifecycleConfig");
    }

    /**
     * Silent for whichever of the two is not online to hear it - a fight is still recorded either
     * way, this is only the heads-up.
     * <p>
     * {@code opening} is always an {@link WeaponAttackDto} in practice - {@link DamageRecordListener}
     * never records a player-on-player hit any other way, even bare-handed, where the weapon bytes are
     * just an empty hand. A shape that is not one falls back to the unarmed wording rather than
     * guessing.
     */
    @Override
    public void onFirstExchange(
            @NotNull UUID attackerId,
            @NotNull UUID victimId,
            @NotNull AttackDto opening,
            @NotNull FightDto fight) {
        // A hit recorded in a world that has since unloaded has nobody left near it to tell.
        Location where = opening.getLocation().asBukkitLocation();
        if (where == null || !crimeScope.isCrime(victimId, attackerId, where)) {
            return;
        }

        Optional<String> weapon = opening instanceof WeaponAttackDto weaponAttack
                ? WeaponLabels.name(weaponAttack.getItemStack())
                : Optional.empty();
        Optional<String> distance = opening instanceof ProjectileAttackDto shot
                ? Optional.of(String.format(Locale.ROOT, "%.1f", shot.distanceFromTarget()))
                : Optional.empty();

        TagResolver weaponValue = Messages.value("weapon", weapon.orElse(""));
        TagResolver distanceValue = Messages.value("distance", distance.orElse(""));

        Player attacker = server.getPlayer(attackerId);
        if (attacker != null) {
            Messages.send(attacker, attackerKey(weapon, distance),
                    Messages.value("player", PlayerNames.displayName(victimId)), weaponValue, distanceValue);
        }

        Player victim = server.getPlayer(victimId);
        if (victim != null) {
            Messages.send(victim, victimKey(weapon, distance),
                    Messages.value("player", PlayerNames.displayName(attackerId)), weaponValue, distanceValue);
            notifyBystanders(attackerId, victim, where, fight);
        }
    }

    /**
     * Tells the players near an attack that they may defend its target. Who is told is
     * {@link SelfDefenceResolver#mayStepIn}'s call, beside the rule that keeps the promise.
     * <p>
     * Only for a player target: a pet has nobody to read a name to.
     */
    private void notifyBystanders(
            @NotNull UUID attackerId,
            @NotNull Player victim,
            @NotNull Location where,
            @NotNull FightDto fight) {
        double radius = defendOthersRadiusBlocks();
        if (radius <= 0 || where.getWorld() == null) {
            return;
        }
        double radiusSquared = radius * radius;
        AttributionRule rule = AttributionRules.from(lifecycleConfig);

        TagResolver attackerName = Messages.value("attacker", PlayerNames.displayName(attackerId));
        TagResolver victimName = Messages.value("victim", PlayerNames.displayName(victim.getUniqueId()));

        for (Player bystander : where.getWorld().getPlayers()) {
            UUID bystanderId = bystander.getUniqueId();
            if (bystanderId.equals(attackerId)
                    || bystanderId.equals(victim.getUniqueId())
                    || bystander.getGameMode() == GameMode.SPECTATOR
                    || bystander.getLocation().distanceSquared(where) > radiusSquared
                    || !SelfDefenceResolver.mayStepIn(fight, attackerId, bystanderId, rule)) {
                continue;
            }

            Messages.send(bystander, MessageKeys.FIGHT_DEFEND_OTHERS, attackerName, victimName);
        }
    }

    /** A shot carries a distance whether or not the weapon resolved; bare hands cannot fire one. */
    private static @NotNull String attackerKey(@NotNull Optional<String> weapon, @NotNull Optional<String> distance) {
        if (distance.isPresent()) {
            return MessageKeys.FIGHT_STARTED_ATTACKER_SHOT;
        }
        return weapon.isPresent() ? MessageKeys.FIGHT_STARTED_ATTACKER : MessageKeys.FIGHT_STARTED_ATTACKER_UNARMED;
    }

    private static @NotNull String victimKey(@NotNull Optional<String> weapon, @NotNull Optional<String> distance) {
        if (distance.isPresent()) {
            return MessageKeys.FIGHT_STARTED_VICTIM_SHOT;
        }
        return weapon.isPresent() ? MessageKeys.FIGHT_STARTED_VICTIM : MessageKeys.FIGHT_STARTED_VICTIM_UNARMED;
    }

    private double defendOthersRadiusBlocks() {
        try {
            return lifecycleConfig.get().defendOthersNoticeRadiusBlocks();
        } catch (IllegalStateException notLoadedYet) {
            return DEFAULT_DEFEND_OTHERS_RADIUS_BLOCKS;
        }
    }
}
