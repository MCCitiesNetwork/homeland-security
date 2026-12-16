package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClueDto;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * What of one case is known to be in the database, so a save writes only what is new or changed.
 * <p>
 * Most of a case never changes after it opens: the fight, its attacks, the corpse and the item clues
 * are written once. A save used to send all of them again, as upserts that changed nothing, on every
 * progress award, status change and detective assignment.
 * <p>
 * Filled from what the boot read, and from a save only once its transaction has committed. A save
 * works on a {@link #copy()} and the copy replaces the stored state after the commit, so a save
 * that fails marks nothing, and its rows are written by the next one.
 */
public final class StoredCaseRows {

    /** The title and status last written to the investigation row; null when it is not known to exist. */
    private @Nullable String title;
    private @Nullable String status;
    private boolean subtype;
    private boolean fight;
    private boolean corpse;
    private final @NotNull Set<UUID> attacks;
    private final @NotNull Set<UUID> itemClues;
    /**
     * The detectives assigned in the stored rows, with the progress each row holds; null when not
     * known, so the rows are read first.
     */
    private @Nullable Map<UUID, Integer> detectives;

    /** Rows whose investigation row and detectives are not known to be stored. */
    private StoredCaseRows(boolean subtype, boolean fight, boolean corpse,
                           @NotNull Set<UUID> attacks, @NotNull Set<UUID> itemClues) {
        this.subtype = subtype;
        this.fight = fight;
        this.corpse = corpse;
        this.attacks = new HashSet<>(attacks);
        this.itemClues = new HashSet<>(itemClues);
    }

    /** A case nothing is known to have stored: the first save writes all of it. */
    @Contract(" -> new")
    public static @NotNull StoredCaseRows none() {
        return new StoredCaseRows(false, false, false, Set.of(), Set.of());
    }

    /** A case as the boot read it: every row it was built from is in the database. */
    @Contract("_ -> new")
    public static @NotNull StoredCaseRows loaded(@NotNull MurderInvestigationDto dto) {
        StoredCaseRows rows = new StoredCaseRows(
                true,
                true,
                true,
                dto.fight().attacks().stream().map(AttackDto::uniqueIdentifier).collect(Collectors.toSet()),
                dto.clues().stream()
                        .filter(ItemClueDto.class::isInstance)
                        .map(ClueDto::uniqueIdentifier)
                        .collect(Collectors.toSet()));
        rows.title = dto.titlePlainText();
        rows.status = dto.status();
        rows.detectives = new HashMap<>(detectiveProgress(dto));
        return rows;
    }

    @Contract(" -> new")
    public @NotNull StoredCaseRows copy() {
        StoredCaseRows copy = new StoredCaseRows(subtype, fight, corpse, attacks, itemClues);
        copy.title = title;
        copy.status = status;
        copy.detectives = detectives == null ? null : new HashMap<>(detectives);
        return copy;
    }

    /** Whether the investigation row holds this title and status. */
    public boolean hasInvestigation(@NotNull String title, @NotNull String status) {
        return Objects.equals(this.title, title) && Objects.equals(this.status, status);
    }

    public void investigationWritten(@NotNull String title, @NotNull String status) {
        this.title = title;
        this.status = status;
    }

    public boolean hasSubtype() {
        return subtype;
    }

    public void subtypeWritten() {
        this.subtype = true;
    }

    public boolean hasFight() {
        return fight;
    }

    public void fightWritten() {
        this.fight = true;
    }

    public boolean hasCorpse() {
        return corpse;
    }

    public void corpseWritten() {
        this.corpse = true;
    }

    public boolean hasAttack(@NotNull UUID attack) {
        return attacks.contains(attack);
    }

    public void attackWritten(@NotNull UUID attack) {
        attacks.add(attack);
    }

    public boolean hasItemClue(@NotNull UUID clue) {
        return itemClues.contains(clue);
    }

    public void itemClueWritten(@NotNull UUID clue) {
        itemClues.add(clue);
    }

    /**
     * Whether the stored rows assign exactly these detectives, each with this progress. False when
     * the rows are not known.
     */
    public boolean hasDetectives(@NotNull Map<UUID, Integer> assigned) {
        return assigned.equals(detectives);
    }

    public void detectivesWritten(@NotNull Map<UUID, Integer> assigned) {
        this.detectives = new HashMap<>(assigned);
    }

    /** The detectives of a case and their progress, as the stored rows key them. */
    public static @NotNull Map<UUID, Integer> detectiveProgress(@NotNull MurderInvestigationDto dto) {
        return dto.detectives().stream()
                .collect(Collectors.toMap(DetectiveDto::detectiveUniqueIdentifier, DetectiveDto::progress,
                        (first, _) -> first));
    }
}
