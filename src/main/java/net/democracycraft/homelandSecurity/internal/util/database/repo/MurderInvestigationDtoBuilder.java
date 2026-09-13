package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.internal.data.damage.FightDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.DetectiveDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.MurderInvestigationDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Mutable builder for assembling a {@link MurderInvestigationDto} from database rows.
 * <p>
 * Each persistence module populates its relevant fields. Once all modules have contributed,
 * call {@link #build()} to create the immutable DTO.
 */
public final class MurderInvestigationDtoBuilder {

    private UUID uniqueIdentifier;
    private String titlePlainText;
    private String status;
    private TimestampDto createdAt;
    private final List<ClueDto> clues = new ArrayList<>();
    private final Map<UUID, Integer> detectiveProgress = new HashMap<>();
    private CorpseDto corpse;
    private boolean selfDefence;
    private DeathCause deathCause;

    // Fight data
    private UUID fightUniqueIdentifier;
    private TimestampDto fightStart;
    private TimestampDto fightEnd;
    private final List<AttackDto> attacks = new ArrayList<>();

    public MurderInvestigationDtoBuilder() {
    }

    // Base Investigation fields

    public MurderInvestigationDtoBuilder uniqueIdentifier(@NotNull UUID uniqueIdentifier) {
        this.uniqueIdentifier = uniqueIdentifier;
        return this;
    }

    public MurderInvestigationDtoBuilder titlePlainText(@NotNull String titlePlainText) {
        this.titlePlainText = titlePlainText;
        return this;
    }

    public MurderInvestigationDtoBuilder status(@NotNull String status) {
        this.status = status;
        return this;
    }

    public MurderInvestigationDtoBuilder createdAtEpochMs(long epochMs) {
        this.createdAt = TimestampDto.of(epochMs);
        return this;
    }

    // Murder-specific fields

    public MurderInvestigationDtoBuilder selfDefence(boolean selfDefence) {
        this.selfDefence = selfDefence;
        return this;
    }

    public MurderInvestigationDtoBuilder deathCause(@NotNull DeathCause deathCause) {
        this.deathCause = deathCause;
        return this;
    }

    public MurderInvestigationDtoBuilder deathCauseFromString(@Nullable String deathCauseName) {
        if (deathCauseName != null && !deathCauseName.isBlank()) {
            try {
                this.deathCause = DeathCause.valueOf(deathCauseName.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                this.deathCause = DeathCause.UNKNOWN;
            }
        }
        return this;
    }

    // Fight fields

    public MurderInvestigationDtoBuilder fightUniqueIdentifier(@NotNull UUID fightUniqueIdentifier) {
        this.fightUniqueIdentifier = fightUniqueIdentifier;
        return this;
    }

    public MurderInvestigationDtoBuilder fightStartEpochMs(long epochMs) {
        this.fightStart = TimestampDto.of(epochMs);
        return this;
    }

    public MurderInvestigationDtoBuilder fightEndEpochMs(long epochMs) {
        this.fightEnd = TimestampDto.of(epochMs);
        return this;
    }

    public MurderInvestigationDtoBuilder addAttack(@NotNull AttackDto attack) {
        this.attacks.add(attack);
        return this;
    }

    public MurderInvestigationDtoBuilder addAllAttacks(@NotNull Collection<? extends AttackDto> attacks) {
        this.attacks.addAll(attacks);
        return this;
    }

    // ---- Clue fields ----

    public MurderInvestigationDtoBuilder corpse(@NotNull CorpseDto corpse) {
        this.corpse = corpse;
        return this;
    }

    public MurderInvestigationDtoBuilder addClue(@NotNull ClueDto clue) {
        this.clues.add(clue);
        return this;
    }

    public MurderInvestigationDtoBuilder addAllClues(@NotNull Collection<? extends ClueDto> clues) {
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
    public MurderInvestigationDtoBuilder addDetective(@NotNull UUID detectiveUniqueIdentifier, int progress) {
        this.detectiveProgress.put(detectiveUniqueIdentifier, progress);
        return this;
    }

    /**
     * Adds a detective with default progress (0).
     *
     * @param detectiveUniqueIdentifier the detective's UUID
     * @return this builder
     */
    public MurderInvestigationDtoBuilder addDetective(@NotNull UUID detectiveUniqueIdentifier) {
        return addDetective(detectiveUniqueIdentifier, 0);
    }

    //  Getters for partial access

    public @Nullable UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    public @Nullable UUID getFightUniqueIdentifier() {
        return fightUniqueIdentifier;
    }

    public @NotNull List<AttackDto> getAttacks() {
        return attacks;
    }

    public @NotNull List<ClueDto> getClues() {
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
        // here, the one place every loaded fight passes through. Hits stamped in the same
        // millisecond keep their arrival order, which is the best the stored data can say.
        attacks.sort(Comparator.comparingLong(attack -> attack.getTimestamp().toEpochMilliUtc()));

        Set<UUID> involvedPlayers = new HashSet<>();
        for (AttackDto attack : attacks) {
            if (attack instanceof AttackerAttackDto attackerAttack) {
                involvedPlayers.add(attackerAttack.getAttackerUniqueIdentifier());
            }
            involvedPlayers.add(attack.getVictimUniqueIdentifier());
        }

        return new FightDtoImp(
                fightStart,
                fightEnd,
                attacks,
                involvedPlayers,
                fightUniqueIdentifier
        );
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

