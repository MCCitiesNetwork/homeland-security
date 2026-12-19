package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.WhoAnswers;
import org.bukkit.World;
import org.bukkit.entity.AnimalTamer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * Participant rules for the fights/investigation engine.
 */
public final class FightParticipants {

    private FightParticipants() {}

    public static boolean isValid(@NotNull Entity entity) {
        if (!(entity instanceof LivingEntity)) return false;
        if (entity instanceof Player) return true;
        if (entity instanceof Tameable tameable) {
            AnimalTamer owner = tameable.getOwner();
            return owner != null;
        }
        return false;
    }

    /**
     * Whose side somebody a shot reached is on, as {@link WhoAnswers#forVictim}, or empty for what no
     * fight follows: a cow, a zombie, an armour stand.
     */
    public static @NotNull Optional<UUID> sideOf(@NotNull Entity entity) {
        return isValid(entity) ? Optional.of(WhoAnswers.forVictim(entity)) : Optional.empty();
    }

    public static boolean isValidId(@NotNull UUID entityId, @NotNull World world) {
        Entity e = world.getEntity(entityId);
        return e != null && isValid(e);
    }
}

