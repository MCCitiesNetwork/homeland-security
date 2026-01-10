package net.democracycraft.homelandSecurity.api.gameplay.roles.victim;

import java.util.UUID;

public interface PetMurderVictim extends MurderVictim {

    UUID getOwnerUniqueIdentifier();

}
