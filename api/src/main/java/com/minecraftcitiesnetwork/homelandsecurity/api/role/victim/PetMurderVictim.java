package com.minecraftcitiesnetwork.homelandsecurity.api.role.victim;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface PetMurderVictim extends MurderVictim {

    @NotNull UUID ownerUniqueIdentifier();

}
