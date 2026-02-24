package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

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
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import org.bukkit.Location;
import org.jspecify.annotations.NonNull;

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

    protected InvestigationImp(@NotNull UUID uniqueIdentifier,
                               @NotNull Component title,
                               @NotNull InvestigationStatus status,
                               @NotNull Collection<Clue<?>> initialClues) {
        this(uniqueIdentifier, title, status, initialClues, Collections.emptyList());
    }

    protected InvestigationImp(@NotNull UUID uniqueIdentifier,
                               @NotNull Component title,
                               @NotNull InvestigationStatus status,
                               @NotNull Collection<Clue<?>> initialClues,
                               @NotNull Collection<DetectiveDto> detectives) {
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
    public void setStatus(InvestigationStatus status) {
        InvestigationStatus oldStatus = this.status;
        this.status = Objects.requireNonNull(status, "status");

        // Fire event if status actually changed
        if (oldStatus != status) {
            Bukkit.getPluginManager().callEvent(new InvestigationStatusChangeEvent(this, oldStatus, status));
        }
    }

    @Override
    public void setTitle(Component title) {
        this.title = Objects.requireNonNull(title, "title");
    }

    @Override
    public @NonNull Component getTitle() {
        return title;
    }

    @Override
    public @NonNull UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NonNull InvestigationStatus getStatus() {
        return status;
    }

    @Override
    public @NonNull ClueManager getClueManager() {
        return clueManager;
    }

    // ==================== Detective Management ====================

    @Override
    public void assignDetective(@NotNull PoliceRole detective) {
        Objects.requireNonNull(detective, "detective");
        detectives.put(detective.getUniqueIdentifier(), detective);
    }

    @Override
    public void removeDetective(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        detectives.remove(detectiveUniqueIdentifier);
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

    // ==================== Placeholder Support ====================

    @Override
    public @NotNull Map<String, String> getPlaceholders() {
        Map<String, String> placeholders = new HashMap<>();

        // Base investigation data
        placeholders.put("%investigation_id%", getUniqueIdentifier().toString());
        placeholders.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(getTitle()));
        placeholders.put("%investigation_status%", getStatus().name());
        placeholders.put("%clue_count%", String.valueOf(getClues().size()));
        placeholders.put("%suspect_count%", String.valueOf(getPerpetrators().size()));
        placeholders.put("%detective_count%", String.valueOf(getDetectives().size()));
        placeholders.put("%self_defence%", String.valueOf(isSelfDefence()));

        // Timestamp data
        if (createdAt != null) {
            placeholders.put("%created_at%", String.valueOf(createdAt.toEpochMilliUtc()));
        }

        // Victim info
        if (getVictim() != null) {
            placeholders.put("%victim_id%", getVictim().getUniqueIdentifier().toString());
            String victimName = Bukkit.getOfflinePlayer(getVictim().getUniqueIdentifier()).getName();
            if (victimName != null) {
                placeholders.put("%victim_name%", victimName);
            } else {
                placeholders.put("%victim_name%", getVictim().getUniqueIdentifier().toString().substring(0, 8));
            }
        }

        // Crime location
        Location loc = getCrimeLocation();
        if (loc != null) {
            placeholders.put("%crime_world%", loc.getWorld() != null ? loc.getWorld().getName() : "unknown");
            placeholders.put("%crime_x%", String.valueOf(loc.getBlockX()));
            placeholders.put("%crime_y%", String.valueOf(loc.getBlockY()));
            placeholders.put("%crime_z%", String.valueOf(loc.getBlockZ()));
        }

        return placeholders;
    }
}
