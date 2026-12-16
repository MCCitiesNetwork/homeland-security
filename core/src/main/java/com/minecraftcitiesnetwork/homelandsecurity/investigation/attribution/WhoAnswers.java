package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import org.bukkit.damage.DamageSource;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * The one answer to "who answers for this entity".
 * <p>
 * It was asked in five places and answered five ways: the kill limit knew about arrows, pets and
 * TNT, the death knew about pets, the recorder about pets, and blame and the combat check each
 * worked a pet's owner out again from the fight. Where two of them disagreed there was a bug - a
 * duel fought with a wolf opened a case, an owner was a suspect in their own pet's death, a TNT
 * killing was counted against the kill limit and investigated by nobody.
 * <p>
 * Asked once, as a hit is recorded, with the entities there to ask, and kept on the attack
 * ({@code AttackDto.answeringAttacker}). Everything that judges a recorded hit reads the stored
 * answer. What has to act before a hit is recorded - the kill limit's block, the death's own check -
 * asks here.
 */
public final class WhoAnswers {

    private WhoAnswers() {
    }

    /**
     * The player who answers for what this entity does to somebody, or nothing when nobody does.
     * <ul>
     *   <li>A player answers for themselves.</li>
     *   <li>A projectile is its shooter's.</li>
     *   <li>A pet is its owner's.</li>
     *   <li>Lit TNT is its lighter's, and TNT it sets off inherits that. TNT set off by redstone, a
     *       pressure plate or a dispenser has no lighter, so a trap the victim triggers is nobody's.</li>
     *   <li>Lightning is whoever called it down, with a Channeling trident. The damage itself names
     *       only the bolt.</li>
     *   <li>An anvil or a dripstone is whoever made it fall, where the plugin saw them: placed in
     *       the air, or the block holding it broken. One a piston or redstone dropped is nobody's.</li>
     *   <li>A creature, and anything else, is nobody's.</li>
     * </ul>
     */
    public static @NotNull Optional<UUID> forAttacker(@NotNull Entity entity) {
        return switch (entity) {
            case Player player -> Optional.of(player.getUniqueId());
            case Projectile projectile -> projectile.getShooter() instanceof Entity shooter && shooter != projectile
                    ? forAttacker(shooter)
                    : Optional.empty();
            case TNTPrimed tnt -> Optional.ofNullable(tnt.getSource())
                    .filter(source -> source != tnt)
                    .flatMap(WhoAnswers::forAttacker);
            case Tameable pet -> Optional.ofNullable(pet.getOwnerUniqueId());
            case LightningStrike bolt -> Optional.ofNullable(bolt.getCausingPlayer()).map(Player::getUniqueId);
            case FallingBlock block -> droppedBy(block);
            default -> Optional.empty();
        };
    }

    /**
     * The mark a falling block carries when a player made it fall: their id, as text. It is on the
     * falling block itself, which is gone when it lands. Nothing is written on the anvil as it
     * stands, before or after.
     */
    public static final @NotNull NamespacedKey DROPPED_BY = HomelandSecurityNamespacedKey.of("dropped-by");

    /** Whoever made a block fall, when the plugin saw them do it. */
    private static @NotNull Optional<UUID> droppedBy(@NotNull FallingBlock block) {
        String mark = block.getPersistentDataContainer().get(DROPPED_BY, PersistentDataType.STRING);
        if (mark == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(mark));
        } catch (IllegalArgumentException notAnId) {
            return Optional.empty();
        }
    }

    /**
     * The player who answers for damage an entity dealt, or nothing when nobody does.
     * <p>
     * What the server says caused it is asked first. It knows things the entity that dealt it does
     * not say: who set off an end crystal, whose lingering potion a cloud came from. Asked of the
     * entity alone, each of those was nobody's, so a kill by one opened no case and a death by one
     * inside a duel was not the duel's. Where the server names nobody, or names something nobody
     * answers for, the entity that dealt it is asked, as it always was.
     *
     * @param source  the damage as the server describes it
     * @param damager the entity that dealt it
     */
    public static @NotNull Optional<UUID> forDamage(@NotNull DamageSource source, @NotNull Entity damager) {
        return forCause(source).or(() -> forAttacker(damager));
    }

    /**
     * The player who answers for what the server says caused some damage, or nothing when it names
     * no cause or names one nobody answers for. The first half of {@link #forDamage}, for a death,
     * which has no entity that dealt it and asks the recorder next.
     */
    public static @NotNull Optional<UUID> forCause(@NotNull DamageSource source) {
        return Optional.ofNullable(source.getCausingEntity()).flatMap(WhoAnswers::forAttacker);
    }

    /**
     * Whose side somebody who is hit is on: their own, or their owner's when they are a pet.
     * Striking somebody's wolf is striking them.
     */
    public static @NotNull UUID forVictim(@NotNull Entity entity) {
        if (entity instanceof Tameable pet && pet.getOwnerUniqueId() != null) {
            return pet.getOwnerUniqueId();
        }
        return entity.getUniqueId();
    }
}
