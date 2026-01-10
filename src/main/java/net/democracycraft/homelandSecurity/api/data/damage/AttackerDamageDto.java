package net.democracycraft.homelandSecurity.api.data.damage;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A damage record caused by a specific attacker entity (identified by UUID).
 * <p>
 * This is a specialization of {@link EntityDamageDto} that also exposes the attacker identifier.
 */
public interface AttackerDamageDto extends EntityDamageDto {

    /**
     * @return the unique identifier of the attacker responsible for the damage.
     */
    @NotNull UUID getAttackerUniqueIdentifier();

}
