package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.bukkit.World;
import org.bukkit.entity.AnimalTamer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.jetbrains.annotations.NotNull;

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

    public static boolean isValidId(@NotNull UUID entityId, @NotNull World world) {
        Entity e = world.getEntity(entityId);
        return e != null && isValid(e);
    }
}

