package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

public interface FightDto extends Dto {

    @NotNull TimestampDto fightStart();

    @NotNull TimestampDto fightEnd();

    @NotNull Collection<AttackDto> attacks();

    /**
     * @return manager for efficient typed damage queries (class/superclass/interface).
     */
    @NotNull DamageManager damageManager();

    @NotNull Collection<UUID> involvedPlayers();

    @NotNull UUID fightUniqueIdentifier();

    /**
     * Who was told they may step in, and against whom. Empty for a fight that told nobody, and for
     * every fight recorded before the notices were kept.
     */
    @NotNull Collection<StepInNotice> stepInNotices();

    // getPlaceHolders() and placeholders(page, totalPages) lived here and were deleted.
    //
    // They built %involved_players% from involvedPlayers() and %attack_count% from every hit in
    // the fight - the exact thing that named bystanders as parties to a murder and was fixed out of
    // MurderInvestigationImp. Nothing called them, so they were not doing harm; they were a loaded
    // trap, because the next screen to use one would have reintroduced the bug in full.
    //
    // A fight cannot answer "who was involved in this" on its own. It holds every hit between
    // everyone drawn into it, so the question only has an answer once you name the death being
    // described. CaseAttribution.caseParticipantIds(fight, victim) and
    // attacksInvolving(fight, victim) are that answer.
}
