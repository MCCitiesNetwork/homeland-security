package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.DamageManager;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public interface FightDto extends Dto {

    @NotNull TimestampDto getFightStart();

    @NotNull TimestampDto getFightEnd();

    @NotNull Collection<AttackDto> getAttacks();

    /**
     * @return manager for efficient typed damage queries (class/superclass/interface).
     */
    @NotNull DamageManager getDamageManager();

    @NotNull Collection<UUID> getInvolvedPlayers();

    @NotNull UUID getFightUniqueIdentifier();

    // getPlaceHolders() and getPlaceholders(page, totalPages) lived here and were deleted.
    //
    // They built %involved_players% from getInvolvedPlayers() and %attack_count% from every hit in
    // the fight - the exact thing that named bystanders as parties to a murder and was fixed out of
    // MurderInvestigationImp. Nothing called them, so they were not doing harm; they were a loaded
    // trap, because the next screen to use one would have reintroduced the bug in full.
    //
    // A fight cannot answer "who was involved in this" on its own. It holds every hit between
    // everyone drawn into it, so the question only has an answer once you name the death being
    // described. CaseAttribution.caseParticipantIds(fight, victim) and
    // attacksInvolving(fight, victim) are that answer.
}
