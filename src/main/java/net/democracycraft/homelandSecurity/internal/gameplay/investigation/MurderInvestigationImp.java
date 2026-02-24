package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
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
import net.democracycraft.homelandSecurity.internal.gameplay.scene.MurderCrimeSceneImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.*;

/**
 * Immutable implementation of a {@link MurderInvestigation}.
 */
public class MurderInvestigationImp extends InvestigationImp<MurderVictim, MurderPerpetrator> implements MurderInvestigation {

    private final MurderVictim victim;
    private final Collection<MurderPerpetrator> perpetrators;
    private final Location crimeLocation;
    private final boolean selfDefence;
    private final Corpse<?> corpse;
    private final FightDto fight;
    private final MurderCrimeScene murderCrimeScene;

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
                                  @NotNull HomelandSecurity plugin) {
        this(uniqueIdentifier, victim, perpetrators, crimeLocation, title, status, selfDefence,
             clues, corpse, fight, plugin, Collections.emptyList());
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
                                  @NotNull HomelandSecurity plugin,
                                  @NotNull Collection<DetectiveDto> detectives) {
        super(uniqueIdentifier, title, status, clues, detectives);
        this.victim = Objects.requireNonNull(victim, "victim");
        this.perpetrators = List.copyOf(Objects.requireNonNull(perpetrators, "perpetrators"));
        this.crimeLocation = Objects.requireNonNull(crimeLocation, "crimeLocation");
        this.selfDefence = selfDefence;
        this.corpse = Objects.requireNonNull(corpse, "corpse");
        this.fight = Objects.requireNonNull(fight, "fight");
        this.murderCrimeScene = new MurderCrimeSceneImp(this, plugin, plugin.getMurderCrimeSceneConfig());
        // ensure corpse is always a clue inside this investigation's manager
        this.clueManager.addClue(this.corpse);
    }

    @Override
    public @NonNull MurderVictim getVictim() {
        return victim;
    }

    @Override
    public @NonNull Collection<MurderPerpetrator> getPerpetrators() {
        return perpetrators;
    }

    @Override
    public @NonNull Location getCrimeLocation() {
        return crimeLocation;
    }

    @Override
    public @NonNull Collection<Clue<?>> getClues() {
        return clueManager.getClues();
    }

    @Override
    public boolean isClue(Clue<?> clue) {
        return clue != null && clueManager.getClues().contains(clue);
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
    public @NotNull MurderCrimeScene getCrimeScene() {
        return murderCrimeScene;
    }

    @Override
    public @NotNull Map<String, String> getPlaceholders() {
        Map<String, String> placeholders = super.getPlaceholders();

        // Murder-specific placeholders
        placeholders.put("%death_cause%", victim.getDeathCause().name());
        placeholders.put("%corpse_id%", corpse.getUniqueIdentifier().toString());

        // Fight data
        if (fight != null) {
            placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString());
            placeholders.put("%attack_count%", String.valueOf(fight.getAttacks().size()));
        }

        return placeholders;
    }
}
