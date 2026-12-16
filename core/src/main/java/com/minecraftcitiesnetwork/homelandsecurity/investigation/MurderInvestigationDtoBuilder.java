package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.CorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Mutable builder for assembling a {@link MurderInvestigationDto} from database rows.
 * <p>
 * Each persistence module populates its relevant fields. Once all modules have contributed,
 * call {@link #build()} to create the immutable DTO.
 */
public final class MurderInvestigationDtoBuilder {

    private @Nullable UUID uniqueIdentifier;
    private @Nullable String titlePlainText;
    private @Nullable String status;
    private @Nullable TimestampDto createdAt;
    private final @NotNull List<ClueDto> clues = new ArrayList<>();
    private final @NotNull Map<UUID, Integer> detectiveProgress = new HashMap<>();
    private @Nullable CorpseDto corpse;
    private boolean selfDefence;
    private @Nullable DeathCause deathCause;

    // Fight data
    private @Nullable UUID fightUniqueIdentifier;
    private @Nullable TimestampDto fightStart;
    private @Nullable TimestampDto fightEnd;
    private final @NotNull List<AttackDto> attacks = new ArrayList<>();
    private final @NotNull List<StepInNotice> stepInNotices = new ArrayList<>();

    public MurderInvestigationDtoBuilder() {
    }

    // Base Investigation fields

    public @NotNull MurderInvestigationDtoBuilder uniqueIdentifier(@NotNull UUID uniqueIdentifier) {
        this.uniqueIdentifier = uniqueIdentifier;
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder titlePlainText(@NotNull String titlePlainText) {
        this.titlePlainText = titlePlainText;
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder status(@NotNull String status) {
        this.status = status;
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder createdAtEpochMs(long epochMs) {
        this.createdAt = TimestampDto.of(epochMs);
        return this;
    }

    // Murder-specific fields

    public @NotNull MurderInvestigationDtoBuilder selfDefence(boolean selfDefence) {
        this.selfDefence = selfDefence;
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder deathCause(@NotNull DeathCause deathCause) {
        this.deathCause = deathCause;
        return this;
    }

    // Fight fields

    public @NotNull MurderInvestigationDtoBuilder fightUniqueIdentifier(@NotNull UUID fightUniqueIdentifier) {
        this.fightUniqueIdentifier = fightUniqueIdentifier;
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder fightStartEpochMs(long epochMs) {
        this.fightStart = TimestampDto.of(epochMs);
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder fightEndEpochMs(long epochMs) {
        this.fightEnd = TimestampDto.of(epochMs);
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder addStepInNotice(@NotNull StepInNotice notice) {
        this.stepInNotices.add(notice);
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder addAttack(@NotNull AttackDto attack) {
        this.attacks.add(attack);
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder addAllAttacks(@NotNull Collection<? extends AttackDto> attacks) {
        this.attacks.addAll(attacks);
        return this;
    }

    // ---- Clue fields ----

    public @NotNull MurderInvestigationDtoBuilder corpse(@NotNull CorpseDto corpse) {
        this.corpse = corpse;
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder addClue(@NotNull ClueDto clue) {
        this.clues.add(clue);
        return this;
    }

    public @NotNull MurderInvestigationDtoBuilder addAllClues(@NotNull Collection<? extends ClueDto> clues) {
        this.clues.addAll(clues);
        return this;
    }

    // Detective fields

    /**
     * Adds a detective with their progress on this investigation.
     *
     * @param detectiveUniqueIdentifier the detective's UUID
     * @param progress the detective's progress value
     * @return this builder
     */
    public @NotNull MurderInvestigationDtoBuilder addDetective(@NotNull UUID detectiveUniqueIdentifier, int progress) {
        this.detectiveProgress.put(detectiveUniqueIdentifier, progress);
        return this;
    }

    /**
     * Adds a detective with default progress (0).
     *
     * @param detectiveUniqueIdentifier the detective's UUID
     * @return this builder
     */
    public @NotNull MurderInvestigationDtoBuilder addDetective(@NotNull UUID detectiveUniqueIdentifier) {
        return addDetective(detectiveUniqueIdentifier, 0);
    }

    //  Getters for partial access

    public @NotNull Optional<UUID> uniqueIdentifier() {
        return Optional.ofNullable(uniqueIdentifier);
    }

    public @NotNull Optional<UUID> fightUniqueIdentifier() {
        return Optional.ofNullable(fightUniqueIdentifier);
    }

    public @NotNull List<AttackDto> attacks() {
        return attacks;
    }

    public @NotNull List<ClueDto> clues() {
        return clues;
    }

    // Build

    /**
     * Builds the immutable {@link MurderInvestigationDto}.
     *
     * @throws IllegalStateException if required fields are missing
     */
    public @NotNull MurderInvestigationDto build() {
        Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier is required");
        Objects.requireNonNull(titlePlainText, "titlePlainText is required");
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(createdAt, "createdAt is required");
        Objects.requireNonNull(corpse, "corpse is required");
        Objects.requireNonNull(deathCause, "deathCause is required");

        // Build fight DTO
        FightDto fight = buildFight();

        // Build detective DTOs from the map
        List<DetectiveDto> detectives = detectiveProgress.entrySet().stream()
                .map(entry -> new DetectiveDtoImp(entry.getKey(), entry.getValue()))
                .map(dto -> (DetectiveDto) dto)
                .toList();

        return new MurderInvestigationDtoImp(
                uniqueIdentifier,
                titlePlainText,
                status,
                createdAt,
                List.copyOf(clues),
                detectives,
                corpse,
                selfDefence,
                fight,
                deathCause
        );
    }

    @Contract(" -> new")
    private @NotNull FightDto buildFight() {
        if (fightUniqueIdentifier == null) {
            throw new IllegalStateException("fightUniqueIdentifier is required");
        }
        if (fightStart == null) {
            fightStart = TimestampDto.of(0);
        }
        if (fightEnd == null) {
            fightEnd = fightStart;
        }

        // The rules downstream read the list order as the order the hits were dealt - self-defence
        // asks who struck first, the killing blow is the last lethal hit - and that was true only of
        // the fight as it was recorded. The attack rows come back from the database in whatever
        // order the engine returns them, which with UUID keys is no order at all, so a case reloaded
        // after a restart was re-judged on a shuffled fight: a kill plainly begun by the deceased -
        // the replay shows them swinging first - read as not self-defence, even in a 1v1. Sorted
        // here, the one place every loaded fight passes through. A time is stored to the second, and
        // most fights have several hits in one, so the time alone cannot order them: the mapper
        // returns a case's hits by dealtOrder, each hit's place in its fight, and this sort is stable,
        // so it keeps that order inside a second. The attack itself does not carry dealtOrder, which
        // is why the order comes from the mapper and not from a second key here. Rows stored before
        // dealtOrder have none, and keep the order the database gives them.
        attacks.sort(Comparator.comparingLong(attack -> attack.timestamp().toEpochMilliUtc()));

        Set<UUID> involvedPlayers = new HashSet<>();
        for (AttackDto attack : attacks) {
            if (attack instanceof AttackerAttackDto attackerAttack) {
                involvedPlayers.add(attackerAttack.attackerUniqueIdentifier());
            }
            involvedPlayers.add(attack.victimUniqueIdentifier());
            // And whoever answers for either, as the fight held them while it was recorded.
            attack.answeringAttacker().ifPresent(involvedPlayers::add);
            involvedPlayers.add(attack.answeringVictim());
        }

        FightDtoImp fight = new FightDtoImp(
                fightStart,
                fightEnd,
                attacks,
                involvedPlayers,
                fightUniqueIdentifier
        );
        stepInNotices.forEach(fight::addStepInNotice);
        return fight;
    }

    /**
     * Checks if this builder has enough data to build a valid DTO.
     */
    public boolean isComplete() {
        return uniqueIdentifier != null
                && titlePlainText != null
                && status != null
                && createdAt != null
                && corpse != null
                && deathCause != null
                && fightUniqueIdentifier != null;
    }
}

