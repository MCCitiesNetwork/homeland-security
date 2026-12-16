package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * The hand-off from a weapon plugin to the one place an attack is written from a damage event.
 * <p>
 * The point of this seam is that there is exactly one recording path. A weapon plugin's own damage
 * event fires just before the Bukkit one it goes on to call, so a listener that recorded from both
 * would write two attacks per bullet. Instead the integration stores what it knows here, and
 * {@link FightRecorder} asks for it when {@link DamageRecordListener} hands it the Bukkit event's
 * values. Do not record from a weapon plugin's event directly.
 */
public interface WeaponHitContext {

    /**
     * The hit stored for this pair on this tick, removed as it is read. A hit stored on an
     * earlier tick is stale - the damage event it belonged to was cancelled or never arrived -
     * and is discarded rather than attached to the next punch.
     */
    @NotNull Optional<WeaponHit> consume(@NotNull UUID attacker, @NotNull UUID victim, long tick);
}
