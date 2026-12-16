package com.minecraftcitiesnetwork.homelandsecurity.api.role;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface Attacker extends CrimeRole {

    @NotNull List<AttackDto> attacks();

}
