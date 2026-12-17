package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatusChangeEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.role.police.DetectiveRoleImp;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.Perpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.Victim;
import org.bukkit.Location;

/**
 * Base Investigation implementation.
 * <p>
 * Provides a per-investigation {@link ClueManager} instance.
 */
public abstract class InvestigationImp<VictimRoleType extends Victim, PerpetratorRoleType extends Perpetrator>
        implements Investigation<VictimRoleType, PerpetratorRoleType> {

    protected @NotNull InvestigationStatus status;
    protected @NotNull Component title;
    protected final @NotNull UUID uniqueIdentifier;
    protected final @NotNull ClueManager clueManager;
    protected final @NotNull TimestampDto createdAt;
    protected final @NotNull Map<UUID, PoliceRole> detectives;
    protected @NotNull Runnable onMutate = () -> {};
    private volatile @NotNull Runnable onDetectivesChanged = () -> {};

    protected InvestigationImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull Component title,
            @NotNull InvestigationStatus status,
            @NotNull Collection<Clue<?>> initialClues
    ) {
        this(uniqueIdentifier, title, status, initialClues, Collections.emptyList());
    }

    protected InvestigationImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull Component title,
            @NotNull InvestigationStatus status,
            @NotNull Collection<Clue<?>> initialClues,
            @NotNull Collection<DetectiveDto> detectives
    ) {
        this(uniqueIdentifier, title, status, initialClues, detectives, TimestampDto.now());
    }

    /**
     * {@code createdAt} is when the case was opened. A case loaded from the database passes the
     * stored time: given {@code now()}, every loaded case read as opened at boot, and the next save
     * wrote that back over the real date.
     */
    protected InvestigationImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull Component title,
            @NotNull InvestigationStatus status,
            @NotNull Collection<Clue<?>> initialClues,
            @NotNull Collection<DetectiveDto> detectives,
            @NotNull TimestampDto createdAt
    ) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.title = Objects.requireNonNull(title, "title");
        this.status = Objects.requireNonNull(status, "status");

        this.clueManager = new ClueManagerImp();
        for (Clue<?> clue : Objects.requireNonNull(initialClues, "initialClues")) {
            this.clueManager.addClue(clue);
        }
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.detectives = new ConcurrentHashMap<>();

        // Convert DetectiveDto to PoliceRole
        for (DetectiveDto dto : Objects.requireNonNull(detectives, "detectives")) {
            this.detectives.put(dto.detectiveUniqueIdentifier(),
                    new DetectiveRoleImp(dto.detectiveUniqueIdentifier(), dto.progress()));
        }
    }

    @Override
    public void setStatus(@NotNull InvestigationStatus status) {
        InvestigationStatus oldStatus = this.status;
        this.status = Objects.requireNonNull(status, "status");

        // Only on a real transition: re-setting SEARCHED on an already-searched case must not
        // clear the scene reference again - no event fires then, so nothing would deactivate the
        // registered scene, and a live scene the investigation does not point at is unbrushable.
        if (oldStatus != status) {
            if (status.equals(InvestigationStatus.SEARCHED)) {
                clearCrimeScene();
            }
            new InvestigationStatusChangeEvent(this, oldStatus, status).callEvent();
        }

        onMutate.run();
    }

    @Override
    public void setTitle(@NotNull Component title) {
        this.title = Objects.requireNonNull(title, "title");
        onMutate.run(); // Trigger persistence callback
    }

    @Override
    public @NotNull Component title() {
        return title;
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull InvestigationStatus status() {
        return status;
    }

    @Override
    public @NotNull ClueManager clueManager() {
        return clueManager;
    }

    //  Detective Management

    @Override
    public void assignDetective(@NotNull PoliceRole detective) {
        Objects.requireNonNull(detective, "detective");
        // Announced from here, like a status change: a claim and an admin assignment both land
        // here, and a case loaded from the database fills the map directly and announces nothing.
        boolean added = detectives.put(detective.uniqueIdentifier(), detective) == null;
        if (added) {
            onDetectivesChanged.run();
            new CaseDetectiveAssignedEvent(this, detective.uniqueIdentifier()).callEvent();
        }
        onMutate.run(); // Trigger persistence callback
    }

    @Override
    public void removeDetective(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        boolean removed = detectives.remove(detectiveUniqueIdentifier) != null;
        if (removed) {
            onDetectivesChanged.run();
            new CaseDetectiveUnassignedEvent(this, detectiveUniqueIdentifier).callEvent();
        }
        onMutate.run(); // Trigger persistence callback
    }

    @Override
    public @NotNull Collection<PoliceRole> detectives() {
        return Collections.unmodifiableCollection(detectives.values());
    }

    @Override
    public @NotNull Optional<PoliceRole> getDetective(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        return Optional.ofNullable(detectives.get(detectiveUniqueIdentifier));
    }

    @Override
    public boolean isDetective(@NotNull PoliceRole detective) {
        Objects.requireNonNull(detective, "detective");
        return detectives.containsKey(detective.uniqueIdentifier());
    }

    @Override
    public boolean isDetective(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        return detectives.containsKey(detectiveUniqueIdentifier);
    }

    @Override
    public int getDetectiveProgress(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        PoliceRole detective = detectives.get(detectiveUniqueIdentifier);
        return detective != null ? detective.progress() : 0;
    }

    @Override
    public void setDetectiveProgress(@NotNull UUID detectiveUniqueIdentifier, int progress) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        PoliceRole detective = detectives.get(detectiveUniqueIdentifier);
        if (detective instanceof DetectiveRoleImp mutableDetective && mutableDetective.progress() != progress) {
            mutableDetective.setProgress(progress);
            onMutate.run(); // Trigger persistence callback
        }
    }

    /**
     * Puts back progress read from the database, without saving the case. The value came from the
     * progress session tables, so saving it would write nothing new; it would re-send the whole case.
     */
    public void restoreDetectiveProgress(@NotNull UUID detectiveUniqueIdentifier, int progress) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        if (detectives.get(detectiveUniqueIdentifier) instanceof DetectiveRoleImp mutableDetective) {
            mutableDetective.setProgress(progress);
        }
    }

    @Override
    public @NotNull InvestigationDto toDto() {
        final String titlePlainText = PlainTextComponentSerializer.plainText().serialize(title());
        final String statusString = status().name();

        final List<? extends ClueDto> clueDtos = clues().stream()
                .map(Clue::toDto)
                .toList();

        final List<DetectiveDto> detectiveDtos = detectives.values().stream()
                .map(police -> (DetectiveDto) new DetectiveDtoImp(police.uniqueIdentifier(), police.progress()))
                .toList();

        return new InvestigationDtoImp(
                uniqueIdentifier(),
                titlePlainText,
                statusString,
                createdAt,
                clueDtos,
                detectiveDtos
        );
    }


    @Override
    public @NotNull Map<String, String> placeholders() {
        Map<String, String> placeholders = new HashMap<>();

        // Base investigation data
        // Plain: it is what a click runs (/hs investigation open %investigation_id%), and a command cannot take the #.
        placeholders.put("%investigation_id%", CaseReference.of(uniqueIdentifier()));
        // The reference as a player reads it, with its #: what titles and lines show.
        placeholders.put("%case_reference%", CaseReference.label(uniqueIdentifier()));
        placeholders.put("%investigation_title%", InvestigationTitles.display(title()));
        // The styled form: the one screen that renders this key composes it rather than binding
        // it, so the status keeps the colour its label carries.
        placeholders.put("%investigation_status%", DisplayValues.statusMarkup(status()));
        placeholders.put("%clue_count%", String.valueOf(clues().size()));
        placeholders.put("%suspect_count%", String.valueOf(perpetrators().size()));
        placeholders.put("%detective_count%", String.valueOf(detectives().size()));
        placeholders.put("%self_defence%", DisplayValues.yesNo(isSelfDefence()));

        // Timestamp data
        if (createdAt != null) {
            placeholders.put("%created_at%", DisplayValues.since(createdAt.toEpochMilliUtc()));
        }

        // Victim info
        victim();
        // The victim is a player, so this names them rather than leaking their account id.
        placeholders.put("%victim_id%", PlayerNames.displayName(victim().uniqueIdentifier()));
        // Crime location
        Location loc = crimeLocation();
        String worldName = loc.getWorld() != null ? loc.getWorld().getName() : "unknown";
        placeholders.put("%crime_location%", worldName + " " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
        placeholders.put("%crime_world%", worldName);
        placeholders.put("%crime_x%", String.valueOf(loc.getBlockX()));
        placeholders.put("%crime_y%", String.valueOf(loc.getBlockY()));
        placeholders.put("%crime_z%", String.valueOf(loc.getBlockZ()));

        return placeholders;
    }

    /**
     * Keeps the manager's detective index current before assignment events are delivered. Separate
     * from persistence: progress and title changes do not change membership, and event handlers
     * must already see the new assignment when they look it up.
     */
    public void setOnDetectivesChangedCallback(@NotNull Runnable callback) {
        this.onDetectivesChanged = Objects.requireNonNull(callback, "callback");
    }

    /**
     * Sets the callback to be triggered whenever this investigation's mutable state changes.
     * This is used to trigger automatic persistence saves.
     *
     * @param callback the callback to run on mutations
     */
    public void setOnMutateCallback(@NotNull Runnable callback) {
        this.onMutate = Objects.requireNonNull(callback, "callback");
    }
}
