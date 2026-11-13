package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.internal.data.investigation.DetectiveDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.MurderInvestigationDtoImp;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Implementation of a {@link MurderInvestigation}.
 * <p>
 * The crime scene is not automatically created - use {@link net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager}
 * to activate scenes when needed.
 */
public class MurderInvestigationImp extends InvestigationImp<MurderVictim, MurderPerpetrator> implements MurderInvestigation {

    private final MurderVictim victim;
    private final Collection<MurderPerpetrator> perpetrators;
    private final Location crimeLocation;
    private final boolean selfDefence;
    private final Corpse<?> corpse;
    private final FightDto fight;

    /**
     * The crime scene, managed by CrimeSceneManager. Empty when not active.
     */
    private volatile MurderCrimeScene murderCrimeScene;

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
    public @NotNull MurderVictim getVictim() {
        return victim;
    }

    @Override
    public @NotNull Collection<MurderPerpetrator> getPerpetrators() {
        return perpetrators;
    }

    @Override
    public boolean isPerpetrator(@NotNull UUID uniqueIdentifier){
        return perpetrators
                .stream()
                .anyMatch(perp ->
                        perp.getUniqueIdentifier()
                                .equals(uniqueIdentifier)
                );
    }

    @Override
    public @NotNull Location getCrimeLocation() {
        return crimeLocation;
    }

    @Override
    public @NotNull Collection<Clue<?>> getClues() {
        return clueManager.getClues();
    }

    @Override
    public boolean isClue(@NotNull Clue<?> clue) {
        return clueManager.getClues().contains(clue);
    }

    @Override
    public boolean isSelfDefence() {
        return selfDefence;
    }

    @Override
    public boolean isCorpse(@NotNull Corpse<?> corpse) {
        return this.corpse.getUniqueIdentifier().equals(corpse.getUniqueIdentifier());
    }

    @Override
    public @NotNull Corpse<?> getCorpse() {
        return corpse;
    }

    @Override
    public @NotNull FightDto getFight() {
        return fight;
    }

    @Override
    public @NotNull MurderInvestigationDto toDto() {
        // Base fields from superclass
        final String titlePlainText = PlainTextComponentSerializer.plainText().serialize(getTitle());
        final String statusString = getStatus().name();

        final List<? extends ClueDto> clueDtos = getClues().stream()
                .map(Clue::toDto)
                .toList();

        final List<DetectiveDto> detectiveDtos = getDetectives().stream()
                .map(police -> (DetectiveDto) new DetectiveDtoImp(police.getUniqueIdentifier(), police.getProgress()))
                .toList();

        final CorpseDto corpseDto = corpse.toDto();
        final DeathCause deathCause = victim.getDeathCause();

        return new MurderInvestigationDtoImp(
                getUniqueIdentifier(),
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
    public @NotNull Optional<MurderCrimeScene> getCrimeScene() {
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
        this.getCorpse().destroy();
        this.murderCrimeScene = null;
        onMutate.run(); // Trigger persistence callback
    }

    @Override
    public @NotNull Map<String, String> getPlaceholders() {
        Map<String, String> placeholders = super.getPlaceholders();

        // Murder-specific placeholders
        placeholders.put("%death_cause%", DisplayValues.deathCause(victim.getDeathCause()));
        placeholders.put("%corpse_id%", CaseReference.of(corpse.getUniqueIdentifier()));

        // Fight data, narrowed to this death. A fight can hold quarrels that merely happened near
        // this one; counting and naming off the whole of it told a detective that people who never
        // touched the deceased were involved in killing them.
        if (fight != null) {
            UUID victimId = victim.getUniqueIdentifier();
            placeholders.put("%fight_id%", CaseReference.of(fight.getFightUniqueIdentifier()));
            placeholders.put("%attack_count%",
                    String.valueOf(CaseAttribution.attacksInvolving(fight, victimId).size()));
            placeholders.put("%fight_start%", DisplayValues.dateTime(fight.getFightStart().toEpochMilliUtc()));
            placeholders.put("%fight_end%", DisplayValues.dateTime(fight.getFightEnd().toEpochMilliUtc()));
            placeholders.put("%involved_players%",
                    PlayerNames.displayNames(CaseAttribution.caseParticipantIds(fight, victimId)));
        }

        return placeholders;
    }
}
