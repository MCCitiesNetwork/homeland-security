package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseDetectiveAssignedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseDetectiveUnassignedEvent;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.data.investigation.InvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.internal.data.investigation.DetectiveDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.InvestigationDtoImp;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ClueManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.ClueManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import org.bukkit.Location;

/**
 * Base Investigation implementation.
 * <p>
 * Provides a per-investigation {@link ClueManager} instance.
 */
public abstract class InvestigationImp<VictimRoleType extends Victim, PerpetratorRoleType extends Perpetrator>
        implements Investigation<VictimRoleType, PerpetratorRoleType> {

    protected InvestigationStatus status;
    protected Component title;
    protected final UUID uniqueIdentifier;
    protected final ClueManager clueManager;
    protected final TimestampDto createdAt;
    protected final Map<UUID, PoliceRole> detectives;
    protected Runnable onMutate = () -> {};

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
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.title = Objects.requireNonNull(title, "title");
        this.status = Objects.requireNonNull(status, "status");

        this.clueManager = new ClueManagerImp();
        for (Clue<?> clue : Objects.requireNonNull(initialClues, "initialClues")) {
            this.clueManager.addClue(clue);
        }
        this.createdAt = TimestampDto.now();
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
    public @NotNull Component getTitle() {
        return title;
    }

    @Override
    public @NotNull UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull InvestigationStatus getStatus() {
        return status;
    }

    @Override
    public @NotNull ClueManager getClueManager() {
        return clueManager;
    }

    //  Detective Management

    @Override
    public void assignDetective(@NotNull PoliceRole detective) {
        Objects.requireNonNull(detective, "detective");
        // Announced from here, like a status change: a claim and an admin assignment both land
        // here, and a case loaded from the database fills the map directly and announces nothing.
        boolean added = detectives.put(detective.getUniqueIdentifier(), detective) == null;
        if (added) {
            new CaseDetectiveAssignedEvent(this, detective.getUniqueIdentifier()).callEvent();
        }
        onMutate.run(); // Trigger persistence callback
    }

    @Override
    public void removeDetective(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        boolean removed = detectives.remove(detectiveUniqueIdentifier) != null;
        if (removed) {
            new CaseDetectiveUnassignedEvent(this, detectiveUniqueIdentifier).callEvent();
        }
        onMutate.run(); // Trigger persistence callback
    }

    @Override
    public @NotNull Collection<PoliceRole> getDetectives() {
        return Collections.unmodifiableCollection(detectives.values());
    }

    @Override
    public @Nullable PoliceRole getDetective(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        return detectives.get(detectiveUniqueIdentifier);
    }

    @Override
    public boolean isDetective(@NotNull PoliceRole detective) {
        Objects.requireNonNull(detective, "detective");
        return detectives.containsKey(detective.getUniqueIdentifier());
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
        return detective != null ? detective.getProgress() : 0;
    }

    @Override
    public void setDetectiveProgress(@NotNull UUID detectiveUniqueIdentifier, int progress) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        PoliceRole detective = detectives.get(detectiveUniqueIdentifier);
        if (detective instanceof DetectiveRoleImp mutableDetective) {
            mutableDetective.setProgress(progress);
            onMutate.run(); // Trigger persistence callback
        }
    }

    @Override
    public @NotNull InvestigationDto toDto() {
        final String titlePlainText = PlainTextComponentSerializer.plainText().serialize(getTitle());
        final String statusString = getStatus().name();

        final List<? extends ClueDto> clueDtos = getClues().stream()
                .map(Clue::toDto)
                .toList();

        final List<DetectiveDto> detectiveDtos = detectives.values().stream()
                .map(police -> (DetectiveDto) new DetectiveDtoImp(police.getUniqueIdentifier(), police.getProgress()))
                .toList();

        return new InvestigationDtoImp(
                getUniqueIdentifier(),
                titlePlainText,
                statusString,
                createdAt,
                clueDtos,
                detectiveDtos
        );
    }


    @Override
    public @NotNull Map<String, String> getPlaceholders() {
        Map<String, String> placeholders = new HashMap<>();

        // Base investigation data
        placeholders.put("%investigation_id%", CaseReference.of(getUniqueIdentifier()));
        placeholders.put("%investigation_title%", InvestigationTitles.display(getTitle()));
        // The styled form: the one screen that renders this key composes it rather than binding
        // it, so the status keeps the colour its label carries.
        placeholders.put("%investigation_status%", DisplayValues.statusMarkup(getStatus()));
        placeholders.put("%clue_count%", String.valueOf(getClues().size()));
        placeholders.put("%suspect_count%", String.valueOf(getPerpetrators().size()));
        placeholders.put("%detective_count%", String.valueOf(getDetectives().size()));
        placeholders.put("%self_defence%", DisplayValues.yesNo(isSelfDefence()));

        // Timestamp data
        if (createdAt != null) {
            placeholders.put("%created_at%", DisplayValues.since(createdAt.toEpochMilliUtc()));
        }

        // Victim info
        getVictim();
        // The victim is a player, so this names them rather than leaking their account id.
        placeholders.put("%victim_id%", PlayerNames.displayName(getVictim().getUniqueIdentifier()));
        // Crime location
        Location loc = getCrimeLocation();
        String worldName = loc.getWorld() != null ? loc.getWorld().getName() : "unknown";
        placeholders.put("%crime_location%", worldName + " " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
        placeholders.put("%crime_world%", worldName);
        placeholders.put("%crime_x%", String.valueOf(loc.getBlockX()));
        placeholders.put("%crime_y%", String.valueOf(loc.getBlockY()));
        placeholders.put("%crime_z%", String.valueOf(loc.getBlockZ()));

        return placeholders;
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
