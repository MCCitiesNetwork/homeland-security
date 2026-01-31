package net.democracycraft.homelandSecurity.api.gameplay.roles.victim;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface PetMurderVictim extends MurderVictim {

    @NotNull UUID getOwnerUniqueIdentifier();

}
