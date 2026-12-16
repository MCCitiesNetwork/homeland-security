package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Who set off a respawn anchor or a bed that blew up, for the tick it happens on.
 * <p>
 * The server names nobody for that blast: its damage has no entity behind it. But it blows up on
 * the very tick the player clicks it, so the click is noted here with its block, and the recorder
 * asks whose the blast was when its damage arrives from that block. Nothing is kept past the tick,
 * and nothing is stored on the block.
 */
public final class SetOffBlasts {

    /** The damage type of a bed or respawn anchor blowing up, as the server names it. */
    static final @NotNull String DAMAGE_TYPE = "bad_respawn_point";

    /** A blast is centred on the block that blew up; a click further off than this was another block's. */
    private static final double SAME_BLOCK = 1.5D;

    private final @NotNull LongSupplier currentTick;
    private final @NotNull Function<DamageSource, String> damageTypeOf;
    private final @NotNull List<Click> clicks = new ArrayList<>(1);
    private long clickedTick = Long.MIN_VALUE;

    /** One click on a bed or an anchor: who, and the block's centre. */
    private record Click(@NotNull UUID player, double x, double y, double z) {

        boolean isAt(@NotNull Location from) {
            return Math.abs(x - from.getX()) <= SAME_BLOCK && Math.abs(y - from.getY()) <= SAME_BLOCK
                    && Math.abs(z - from.getZ()) <= SAME_BLOCK;
        }
    }

    /**
     * @param damageTypeOf a damage's type as the server names it, such as {@code bad_respawn_point}.
     *                     The server gives it as {@link #damageTypeOf}; a test hands its own, since a
     *                     damage type cannot be built without a server
     */
    public SetOffBlasts(@NotNull LongSupplier currentTick, @NotNull Function<DamageSource, String> damageTypeOf) {
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
        this.damageTypeOf = Objects.requireNonNull(damageTypeOf, "damageTypeOf");
    }

    /** A damage's type as the server names it. */
    public static @NotNull String damageTypeOf(@NotNull DamageSource source) {
        return source.getDamageType().getKey().getKey();
    }

    /**
     * A player has just clicked a bed or a respawn anchor, at this block. Most clicks blow nothing
     * up, and several players may click on one tick, so each is kept with its block.
     */
    void clicked(@NotNull UUID player, int blockX, int blockY, int blockZ) {
        long tick = currentTick.getAsLong();
        if (tick != clickedTick) {
            clicks.clear();
            clickedTick = tick;
        }
        clicks.add(new Click(Objects.requireNonNull(player, "player"), blockX + 0.5D, blockY + 0.5D, blockZ + 0.5D));
    }

    /** Whether anybody clicked one this tick: the cheap question, asked before any damage is read. */
    public boolean clickedThisTick() {
        return clickedTick == currentTick.getAsLong();
    }

    /**
     * Whose blast some damage was, read off the damage itself. The tick is asked first: nearly all
     * damage with no entity behind it is a fall or a burn, and nobody clicked anything.
     * <p>
     * A blast the server gives no place for is nobody's, even when only one player clicked a bed or
     * an anchor this tick: nothing says it was that block that blew up.
     */
    public @NotNull Optional<UUID> blastOf(@NotNull DamageSource source) {
        if (!clickedThisTick()) {
            return Optional.empty();
        }
        Location from = source.getDamageLocation();
        return from == null ? Optional.empty() : by(damageTypeOf.apply(source), from);
    }

    /**
     * Whose blast some damage came from, or empty when it is no such blast or nobody clicked the
     * block it came from this tick.
     *
     * @param damageType the damage's type, as the server names it
     * @param from       where the damage came from, which for a blast is the block that blew up
     */
    public @NotNull Optional<UUID> by(@NotNull String damageType, @NotNull Location from) {
        if (!DAMAGE_TYPE.equals(damageType) || !clickedThisTick()) {
            return Optional.empty();
        }
        return clicks.stream().filter(click -> click.isAt(from)).findFirst().map(Click::player);
    }
}
