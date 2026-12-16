package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.CorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.MurderPerpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;

/**
 * Implementation of a {@link MurderInvestigation}.
 * <p>
 * The crime scene is not automatically created - use {@link com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager}
 * to activate scenes when needed.
 */
public class MurderInvestigationImp extends InvestigationImp<MurderVictim, MurderPerpetrator> implements MurderInvestigation {

    private final @NotNull MurderVictim victim;
    private final @NotNull Collection<MurderPerpetrator> perpetrators;
    private final @NotNull Location crimeLocation;
    private final boolean selfDefence;
    private final @NotNull Corpse<?> corpse;
    private final @NotNull FightDto fight;

    /**
     * The crime scene, managed by CrimeSceneManager. Empty when not active.
     */
    private volatile @Nullable MurderCrimeScene murderCrimeScene;

    public MurderInvestigationImp(@NotNull UUID uniqueIdentifier,
                                  @NotNull MurderVictim victim,
                                  @NotNull Collection<MurderPerpetrator> perpetrators,
                                  @NotNull Location crimeLocation,
                                  @NotNull Component title,
                                  @NotNull InvestigationStatus status,
                                  boolean selfDefence,
                                  @NotNull Collection<Clue<?>> clues,
                                  @NotNull Corpse<?> corpse,
                                  @NotNull FightDto fight) {
        this(uniqueIdentifier, victim, perpetrators, crimeLocation, title, status, selfDefence,
             clues, corpse, fight, Collections.emptyList());
    }

    public MurderInvestigationImp(@NotNull UUID uniqueIdentifier,
                                  @NotNull MurderVictim victim,
                                  @NotNull Collection<MurderPerpetrator> perpetrators,
                                  @NotNull Location crimeLocation,
                                  @NotNull Component title,
                                  @NotNull InvestigationStatus status,
                                  boolean selfDefence,
                                  @NotNull Collection<Clue<?>> clues,
                                  @NotNull Corpse<?> corpse,
                                  @NotNull FightDto fight,
                                  @NotNull Collection<DetectiveDto> detectives) {
        this(uniqueIdentifier, victim, perpetrators, crimeLocation, title, status, selfDefence,
             clues, corpse, fight, detectives, TimestampDto.now());
    }

    /** A case loaded from the database, which keeps the time it was opened. */
    public MurderInvestigationImp(@NotNull UUID uniqueIdentifier,
                                  @NotNull MurderVictim victim,
                                  @NotNull Collection<MurderPerpetrator> perpetrators,
                                  @NotNull Location crimeLocation,
                                  @NotNull Component title,
                                  @NotNull InvestigationStatus status,
                                  boolean selfDefence,
                                  @NotNull Collection<Clue<?>> clues,
                                  @NotNull Corpse<?> corpse,
                                  @NotNull FightDto fight,
                                  @NotNull Collection<DetectiveDto> detectives,
                                  @NotNull TimestampDto createdAt) {
        super(uniqueIdentifier, title, status, clues, detectives, createdAt);
        this.victim = Objects.requireNonNull(victim, "victim");
        this.perpetrators = List.copyOf(Objects.requireNonNull(perpetrators, "perpetrators"));
        this.crimeLocation = Objects.requireNonNull(crimeLocation, "crimeLocation");
        this.selfDefence = selfDefence;
        this.corpse = Objects.requireNonNull(corpse, "corpse");
        this.fight = Objects.requireNonNull(fight, "fight");
        // Crime scene is not created here - use CrimeSceneManager to activate when needed
        this.murderCrimeScene = null;
        // ensure corpse is always a clue inside this investigation's manager
        this.clueManager.addClue(this.corpse);
    }

    @Override
    public @NotNull MurderVictim victim() {
        return victim;
    }

    @Override
    public @NotNull Collection<MurderPerpetrator> perpetrators() {
        return perpetrators;
    }

    @Override
    public boolean isPerpetrator(@NotNull UUID uniqueIdentifier){
        return perpetrators
                .stream()
                .anyMatch(perp ->
                        perp.uniqueIdentifier()
                                .equals(uniqueIdentifier)
                );
    }

    @Override
    public @NotNull Location crimeLocation() {
        return crimeLocation;
    }

    @Override
    public @NotNull Collection<Clue<?>> clues() {
        return clueManager.clues();
    }

    @Override
    public boolean isClue(@NotNull Clue<?> clue) {
        return clueManager.clues().contains(clue);
    }

    @Override
    public boolean isSelfDefence() {
        return selfDefence;
    }

    @Override
    public boolean isCorpse(@NotNull Corpse<?> corpse) {
        return this.corpse.uniqueIdentifier().equals(corpse.uniqueIdentifier());
    }

    @Override
    public @NotNull Corpse<?> corpse() {
        return corpse;
    }

    @Override
    public @NotNull FightDto fight() {
        return fight;
    }

    @Override
    public @NotNull MurderInvestigationDto toDto() {
        // Base fields from superclass
        final String titlePlainText = PlainTextComponentSerializer.plainText().serialize(title());
        final String statusString = status().name();

        final List<? extends ClueDto> clueDtos = clues().stream()
                .map(Clue::toDto)
                .toList();

        final List<DetectiveDto> detectiveDtos = detectives().stream()
                .map(police -> (DetectiveDto) new DetectiveDtoImp(police.uniqueIdentifier(), police.progress()))
                .toList();

        final CorpseDto corpseDto = corpse.toDto();
        final DeathCause deathCause = victim.deathCause();

        return new MurderInvestigationDtoImp(
                uniqueIdentifier(),
                titlePlainText,
                statusString,
                createdAt,
                clueDtos,
                detectiveDtos,
                corpseDto,
                selfDefence,
                fight,
                deathCause
        );
    }

    @Override
    public @NotNull Optional<MurderCrimeScene> crimeScene() {
        return Optional.ofNullable(murderCrimeScene);
    }

    @Override
    public void setCrimeScene(@NotNull MurderCrimeScene crimeScene) {
        Objects.requireNonNull(crimeScene, "crimeScene");
        this.murderCrimeScene = crimeScene;
        onMutate.run(); // Trigger persistence callback
    }

    @Override
    public void clearCrimeScene() {
        this.corpse().destroy();
        this.murderCrimeScene = null;
        onMutate.run(); // Trigger persistence callback
    }

    @Override
    public @NotNull Map<String, String> placeholders() {
        Map<String, String> placeholders = super.placeholders();

        // Murder-specific placeholders
        placeholders.put("%death_cause%", DisplayValues.deathCause(victim.deathCause()));
        placeholders.put("%corpse_id%", CaseReference.of(corpse.uniqueIdentifier()));

        // Fight data, narrowed to this death. A fight can hold quarrels that merely happened near
        // this one; counting and naming off the whole of it told a detective that people who never
        // touched the deceased were involved in killing them.
        if (fight != null) {
            UUID victimId = victim.uniqueIdentifier();
            placeholders.put("%fight_id%", CaseReference.of(fight.fightUniqueIdentifier()));
            placeholders.put("%attack_count%",
                    String.valueOf(CaseAttribution.attacksInvolving(fight, victimId).size()));
            placeholders.put("%fight_start%", DisplayValues.dateTime(fight.fightStart().toEpochMilliUtc()));
            placeholders.put("%fight_end%", DisplayValues.dateTime(fight.fightEnd().toEpochMilliUtc()));
            placeholders.put("%involved_players%",
                    PlayerNames.displayNames(CaseAttribution.caseParticipantIds(fight, victimId)));
        }

        return placeholders;
    }
}
