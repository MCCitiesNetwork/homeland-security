package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.Victim;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface MurderInvestigationFactory {

    static @NotNull Corpse<?> requireCorpse(@NotNull Collection<Clue<?>> clues) {
        for (Clue<?> clue : clues) {
            if (clue instanceof Corpse<?> corpse) {
                return corpse;
            }
        }
        throw new IllegalStateException("No corpse clue was produced.");
    }

    @NotNull CompletableFuture<MurderInvestigation> create(
            @NotNull UUID investigationId,
            @NotNull Victim victim,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues,
            @NotNull Corpse<?> corpse
    );

    @NotNull CompletableFuture<MurderInvestigation> create(
            @NotNull UUID investigationId,
            @NotNull LivingEntity victimEntity,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues,
            @NotNull Corpse<?> corpse
    );

    @NotNull CompletableFuture<MurderInvestigation> create(
            @NotNull LivingEntity victimEntity,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues
    );
}
