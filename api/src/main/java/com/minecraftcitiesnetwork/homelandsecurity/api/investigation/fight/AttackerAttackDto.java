package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A damage record caused by a specific attacker entity (identified by UUID).
 * <p>
 * This is a specialization of {@link EntityAttackDto} that also exposes the attacker identifier.
 */
public interface AttackerAttackDto extends EntityAttackDto {

    /**
     * @return the unique identifier of the attacker responsible for the damage.
     */
    @NotNull UUID attackerUniqueIdentifier();

}
